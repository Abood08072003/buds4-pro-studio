package com.abood.buds4pro.service

import com.abood.buds4pro.data.CustomVoiceCommand
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin lightweight acoustic feature extractor (12-band log-mel spectrum + CMVN)
 * and Sakoe-Chiba banded Dynamic Time Warping (DTW) matcher.
 * Runs 100% locally offline on raw PCM-16 audio with zero network calls and zero AudioFocus impact.
 */
object AcousticMatcher {
    private const val FRAME_SIZE = 512
    private const val HOP_SIZE = 256
    private const val NUM_BANDS = 12
    private const val MIN_RMS_SPEECH = 450.0

    fun hasSpeechEnergy(pcm16: ShortArray): Boolean {
        if (pcm16.size < FRAME_SIZE) return false
        var sumSq = 0.0
        for (s in pcm16) {
            val d = s.toDouble()
            sumSq += d * d
        }
        val rms = sqrt(sumSq / pcm16.size)
        return rms >= MIN_RMS_SPEECH
    }

    fun extractFeatures(pcm16: ShortArray, sampleRate: Int = 16000): List<FloatArray> {
        if (!hasSpeechEnergy(pcm16)) return emptyList()

        // Trim leading/trailing silence by frame RMS
        val rawFrames = mutableListOf<FloatArray>()
        val window = DoubleArray(FRAME_SIZE) { i -> 0.54 - 0.46 * cos(2.0 * PI * i / (FRAME_SIZE - 1)) }
        val real = DoubleArray(FRAME_SIZE)
        val imag = DoubleArray(FRAME_SIZE)

        // Precompute log-spaced mel-like bin edges (120Hz..6500Hz)
        val minMel = hzToMel(120.0)
        val maxMel = hzToMel(minOf(6500.0, sampleRate / 2.0))
        val binEdges = IntArray(NUM_BANDS + 2) { idx ->
            val mel = minMel + (maxMel - minMel) * idx / (NUM_BANDS + 1)
            val hz = melToHz(mel)
            ((hz * FRAME_SIZE) / sampleRate).toInt().coerceIn(1, FRAME_SIZE / 2 - 1)
        }

        var pos = 0
        while (pos + FRAME_SIZE <= pcm16.size) {
            var frameSq = 0.0
            for (i in 0 until FRAME_SIZE) {
                val s = pcm16[pos + i].toDouble()
                frameSq += s * s
                real[i] = (s / 32768.0) * window[i]
                imag[i] = 0.0
            }
            val rms = sqrt(frameSq / FRAME_SIZE)
            if (rms >= MIN_RMS_SPEECH * 0.5) {
                fftRadix2(real, imag)
                val bandVec = FloatArray(NUM_BANDS)
                for (b in 0 until NUM_BANDS) {
                    val start = binEdges[b]
                    val end = maxOf(start + 1, binEdges[b + 2])
                    var energy = 1e-8
                    for (k in start until end) {
                        energy += real[k] * real[k] + imag[k] * imag[k]
                    }
                    bandVec[b] = ln(energy).toFloat()
                }
                rawFrames += bandVec
            }
            pos += HOP_SIZE
        }

        if (rawFrames.size < 4) return emptyList()

        // Normalize per-frame spectral vector (L2 unit norm after zero-meaning across bands)
        // This makes matching invariant to microphone volume / music level while preserving spectral shape
        return rawFrames.map { vec ->
            var mean = 0f
            for (v in vec) mean += v
            mean /= vec.size
            var normSq = 0f
            val centered = FloatArray(vec.size) { i ->
                val c = vec[i] - mean
                normSq += c * c
                c
            }
            val norm = sqrt(normSq).coerceAtLeast(1e-5f)
            FloatArray(vec.size) { i -> centered[i] / norm }
        }
    }

    fun dtwDistance(a: List<FloatArray>, b: List<FloatArray>): Float {
        if (a.isEmpty() || b.isEmpty()) return Float.MAX_VALUE
        val n = a.size
        val m = b.size
        // Reject extreme duration mismatch (>2.2x)
        val ratio = maxOf(n, m).toFloat() / minOf(n, m).toFloat()
        if (ratio > 2.2f) return Float.MAX_VALUE

        val band = maxOf(abs(n - m) + 4, maxOf(n, m) / 3)
        val dp = Array(n + 1) { FloatArray(m + 1) { Float.MAX_VALUE } }
        dp[0][0] = 0f

        for (i in 1..n) {
            val jStart = maxOf(1, i - band)
            val jEnd = minOf(m, i + band)
            for (j in jStart..jEnd) {
                val cost = cosineDistance(a[i - 1], b[j - 1])
                val prev = minOf(dp[i - 1][j], dp[i][j - 1], dp[i - 1][j - 1])
                if (prev < Float.MAX_VALUE) {
                    dp[i][j] = cost + prev
                }
            }
        }
        val total = dp[n][m]
        if (total == Float.MAX_VALUE) return Float.MAX_VALUE
        return total / (n + m)
    }

    fun match(
        utterancePcm: ShortArray,
        commands: List<CustomVoiceCommand>,
        threshold: Float = 0.24f
    ): CustomVoiceCommand? {
        val features = extractFeatures(utterancePcm)
        if (features.isEmpty()) return null

        var bestCmd: CustomVoiceCommand? = null
        var bestScore = Float.MAX_VALUE

        for (cmd in commands) {
            if (!cmd.enabled || cmd.voiceTemplates.isEmpty()) continue
            for (template in cmd.voiceTemplates) {
                val score = dtwDistance(features, template)
                if (score < bestScore) {
                    bestScore = score
                    bestCmd = cmd
                }
            }
        }
        return if (bestScore <= threshold) bestCmd else null
    }

    private fun cosineDistance(u: FloatArray, v: FloatArray): Float {
        val len = minOf(u.size, v.size)
        var dot = 0f
        for (i in 0 until len) dot += u[i] * v[i]
        return (1f - dot.coerceIn(-1f, 1f))
    }

    private fun hzToMel(hz: Double): Double = 2595.0 * ln(1.0 + hz / 700.0) / ln(10.0)
    private fun melToHz(mel: Double): Double = 700.0 * (10.0.pow(mel / 2595.0) - 1.0)

    private fun fftRadix2(real: DoubleArray, imag: DoubleArray) {
        val n = real.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]; real[i] = real[j]; real[j] = tr
                val ti = imag[i]; imag[i] = imag[j]; imag[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wLenR = cos(ang)
            val wLenI = sin(ang)
            var i = 0
            while (i < n) {
                var wR = 1.0
                var wI = 0.0
                for (k in 0 until len / 2) {
                    val uR = real[i + k]
                    val uI = imag[i + k]
                    val vR = real[i + k + len / 2] * wR - imag[i + k + len / 2] * wI
                    val vI = real[i + k + len / 2] * wI + imag[i + k + len / 2] * wR
                    real[i + k] = uR + vR
                    imag[i + k] = uI + vI
                    real[i + k + len / 2] = uR - vR
                    imag[i + k + len / 2] = uI - vI
                    val nextWR = wR * wLenR - wI * wLenI
                    wI = wR * wLenI + wI * wLenR
                    wR = nextWR
                }
                i += len
            }
            len = len shl 1
        }
    }
}
