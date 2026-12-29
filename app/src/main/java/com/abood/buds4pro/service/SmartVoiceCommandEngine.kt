package com.abood.buds4pro.service

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import androidx.core.content.ContextCompat
import com.abood.buds4pro.data.BudsPreferencesRepository
import com.abood.buds4pro.protocol.BudsState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.sqrt

/**
 * Zero-Ducking Smart In-Ear Custom Voice Command Engine.
 *
 * Uses raw AudioRecord (AudioSource.VOICE_RECOGNITION) on the phone microphone with:
 *   - ZERO AudioManager.requestAudioFocus() -> Spotify/YouTube NEVER ducks or pauses!
 *   - ZERO Bluetooth SCO/HFP switching -> SSC 24-bit/48kHz stays 100% intact!
 *   - Strict wear-state & call gating -> only active while at least one earbud is worn in-ear
 *     and not in a phone call.
 */
class SmartVoiceCommandEngine(
    private val context: Context,
    private val prefs: BudsPreferencesRepository,
    private val actionExecutor: BudsActionExecutor
) {
    companion object {
        private const val TAG = "SmartVoiceEngine"
        private const val SAMPLE_RATE = 16000
        private const val CHUNK_SAMPLES = 1600 // 100ms chunks
        private const val MAX_UTTERANCE_SAMPLES = 36000 // 2.25s max phrase
        private const val MIN_UTTERANCE_SAMPLES = 4800 // 0.30s min phrase
        private const val SPEECH_START_RMS = 900.0
        private const val SPEECH_END_SILENCE_CHUNKS = 4 // 400ms trailing silence
        private const val TRIGGER_COOLDOWN_MS = 1400L

        fun shouldListen(
            enabled: Boolean,
            isConnected: Boolean,
            leftInEar: Boolean,
            rightInEar: Boolean,
            inCall: Boolean
        ): Boolean = enabled && isConnected && (leftInEar || rightInEar) && !inCall
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var listenJob: Job? = null
    private var lastTriggerMs = 0L

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _lastMatchedPhrase = MutableStateFlow<String?>(null)
    val lastMatchedPhrase: StateFlow<String?> = _lastMatchedPhrase.asStateFlow()

    fun updateEligibility(budsState: BudsState, inCall: Boolean) {
        val enabled = prefs.settings.value.smartInEarVoiceEnabled
        val hasTemplates = prefs.settings.value.customVoiceCommands.any { it.enabled && it.voiceTemplates.isNotEmpty() }
        val eligible = hasTemplates && shouldListen(
            enabled = enabled,
            isConnected = budsState.isConnected,
            leftInEar = budsState.wearLeft.wireValue == 1,
            rightInEar = budsState.wearRight.wireValue == 1,
            inCall = inCall
        )
        if (eligible) {
            startListening()
        } else {
            stop()
        }
    }

    @SuppressLint("MissingPermission")
    private fun startListening() {
        if (listenJob?.isActive == true) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Log.w(TAG, "RECORD_AUDIO permission missing; skipping smart voice listener")
            return
        }

        listenJob = scope.launch {
            val minBuf = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(CHUNK_SAMPLES * 4)

            val recorder = try {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf
                )
            } catch (e: Exception) {
                Log.e(TAG, "AudioRecord creation failed: ${e.message}")
                return@launch
            }

            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                return@launch
            }

            val chunk = ShortArray(CHUNK_SAMPLES)
            val utterance = ArrayList<Short>(MAX_UTTERANCE_SAMPLES)
            var capturing = false
            var silenceCount = 0

            try {
                recorder.startRecording()
                _isListening.value = true
                Log.i(TAG, "Zero-ducking smart in-ear listener ACTIVE")

                while (isActive) {
                    val read = recorder.read(chunk, 0, CHUNK_SAMPLES)
                    if (read <= 0) continue

                    val rms = computeRms(chunk, read)
                    if (!capturing) {
                        if (rms >= SPEECH_START_RMS) {
                            capturing = true
                            silenceCount = 0
                            utterance.clear()
                            for (i in 0 until read) utterance.add(chunk[i])
                        }
                    } else {
                        for (i in 0 until read) {
                            if (utterance.size < MAX_UTTERANCE_SAMPLES) utterance.add(chunk[i])
                        }
                        if (rms < SPEECH_START_RMS * 0.65) {
                            silenceCount++
                        } else {
                            silenceCount = 0
                        }
                        if (silenceCount >= SPEECH_END_SILENCE_CHUNKS || utterance.size >= MAX_UTTERANCE_SAMPLES) {
                            capturing = false
                            if (utterance.size >= MIN_UTTERANCE_SAMPLES) {
                                val now = System.currentTimeMillis()
                                if (now - lastTriggerMs >= TRIGGER_COOLDOWN_MS) {
                                    val pcm = ShortArray(utterance.size) { utterance[it] }
                                    val matched = AcousticMatcher.match(
                                        pcm,
                                        prefs.settings.value.customVoiceCommands
                                    )
                                    if (matched != null) {
                                        lastTriggerMs = now
                                        _lastMatchedPhrase.value = matched.phrase
                                        Log.i(TAG, "Matched custom voice command: ${matched.phrase}")
                                        actionExecutor.execute(matched.action)
                                    }
                                }
                            }
                            utterance.clear()
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Voice listener stopped: ${e.message}")
            } finally {
                _isListening.value = false
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                Log.i(TAG, "Zero-ducking smart in-ear listener STOPPED")
            }
        }
    }

    /**
     * Records a 2.0-second voice sample for enrolling a new custom Arabic/English voice command.
     */
    @SuppressLint("MissingPermission")
    suspend fun recordEnrollmentSample(durationMs: Long = 2000L): List<FloatArray>? = withContext(Dispatchers.IO) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return@withContext null
        }
        val wasListening = listenJob?.isActive == true
        listenJob?.cancelAndJoin()
        listenJob = null
        _isListening.value = false

        val totalSamples = ((SAMPLE_RATE * durationMs) / 1000L).toInt()
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(CHUNK_SAMPLES * 4)

        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf
            )
        } catch (e: Exception) {
            Log.e(TAG, "Enrollment AudioRecord creation failed: ${e.message}")
            if (wasListening) startListening()
            return@withContext null
        }
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            if (wasListening) startListening()
            return@withContext null
        }

        val buffer = ShortArray(totalSamples)
        var offset = 0
        try {
            recorder.startRecording()
            while (offset < totalSamples) {
                val n = recorder.read(buffer, offset, minOf(CHUNK_SAMPLES, totalSamples - offset))
                if (n <= 0) break
                offset += n
            }
        } finally {
            runCatching { recorder.stop() }
            runCatching { recorder.release() }
            if (wasListening) startListening()
        }

        val features = AcousticMatcher.extractFeatures(buffer.copyOf(offset), SAMPLE_RATE)
        return@withContext features.ifEmpty { null }
    }

    fun stop() {
        listenJob?.cancel()
        listenJob = null
        _isListening.value = false
    }

    private fun computeRms(buf: ShortArray, len: Int): Double {
        var sum = 0.0
        for (i in 0 until len) {
            val v = buf[i].toDouble()
            sum += v * v
        }
        return sqrt(sum / len)
    }
}
