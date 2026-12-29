package com.abood.buds4pro.protocol

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.util.UUID

/**
 * Thread-safe coroutine Bluetooth RFCOMM client for Galaxy Buds4 Pro.
 * Connects to verified UUID B4A9D6A0-B2E3-4E40-976D-A69F167EA895 (with legacy fallback),
 * handles automatic Buds4 ExtendedStatus handshake, and emits real-time BudsState & BudsEvent streams.
 */
class BudsRfcommClient {
    companion object {
        private const val TAG = "BudsRfcommClient"
        private const val MAX_LOG_ENTRIES = 80
        private val CANDIDATE_UUIDS = listOf(
            UUID.fromString(BudsMsgIds.RFCOMM_UUID_BUDS4),
            UUID.fromString(BudsMsgIds.RFCOMM_UUID_LEGACY),
            UUID.fromString(BudsMsgIds.RFCOMM_UUID_SPP)
        )
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeMutex = Mutex()
    private val decoder = BudsPacketStreamDecoder()

    private val _state = MutableStateFlow(BudsState())
    val state: StateFlow<BudsState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<BudsEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<BudsEvent> = _events.asSharedFlow()

    @Volatile
    private var socket: BluetoothSocket? = null
    private var readerJob: Job? = null

    @SuppressLint("MissingPermission")
    fun connect(device: BluetoothDevice) {
        readerJob?.cancel()
        closeSocketQuietly()
        decoder.reset()

        val name = try { device.name ?: "Galaxy Buds4 Pro" } catch (_: SecurityException) { "Galaxy Buds4 Pro" }
        val mac = device.address ?: ""

        _state.update {
            it.copy(
                connectionState = ConnectionState.CONNECTING,
                deviceName = name,
                macAddress = mac
            )
        }

        readerJob = scope.launch {
            var connectedSocket: BluetoothSocket? = null
            var lastError: Exception? = null

            for (uuid in CANDIDATE_UUIDS) {
                try {
                    Log.i(TAG, "Attempting RFCOMM connect to $mac UUID=$uuid")
                    val candidate = device.createRfcommSocketToServiceRecord(uuid)
                    candidate.connect()
                    connectedSocket = candidate
                    Log.i(TAG, "RFCOMM connected via UUID=$uuid")
                    break
                } catch (e: Exception) {
                    lastError = e
                    Log.w(TAG, "RFCOMM connect failed for UUID=$uuid: ${e.message}")
                }
            }

            if (connectedSocket == null) {
                val conflictLikely = lastError is IOException
                _state.update {
                    it.copy(
                        connectionState = if (conflictLikely) {
                            ConnectionState.CONFLICT_WITH_OFFICIAL_APP
                        } else {
                            ConnectionState.DISCONNECTED
                        }
                    )
                }
                return@launch
            }

            socket = connectedSocket
            _state.update { it.copy(connectionState = ConnectionState.CONNECTED) }

            // Perform initial Buds4 Pro info & manager handshake
            launch {
                delay(150)
                send(BudsProtocolEncoder.setManagerInfo(Build.VERSION.SDK_INT))
                delay(80)
                send(BudsProtocolEncoder.requestVersion())
                delay(80)
                send(BudsProtocolEncoder.requestSerialNumbers())
                delay(80)
                send(BudsProtocolEncoder.requestCradleSerial())
            }

            val input = connectedSocket.inputStream
            val readBuf = ByteArray(1024)
            try {
                while (isActive && connectedSocket.isConnected) {
                    val count = input.read(readBuf)
                    if (count <= 0) break
                    val packets = decoder.feed(readBuf, count)
                    for (pkt in packets) {
                        appendLog("RX", pkt)
                        val result = BudsProtocolParser.parse(pkt, _state.value)
                        _state.value = result.state
                        result.event?.let { ev ->
                            if (ev is BudsEvent.ExtendedStatusNeedsAck) {
                                launch { send(BudsProtocolEncoder.extendedStatusAck(oneUi8Plus = true)) }
                            } else {
                                _events.tryEmit(ev)
                            }
                        }
                    }
                }
            } catch (e: IOException) {
                Log.w(TAG, "RFCOMM stream closed: ${e.message}")
            } finally {
                closeSocketQuietly()
                _state.update { it.copy(connectionState = ConnectionState.DISCONNECTED) }
            }
        }
    }

    suspend fun send(packet: BudsPacket): Boolean = writeMutex.withLock {
        val activeSocket = socket
        if (activeSocket == null || !activeSocket.isConnected) {
            return@withLock false
        }
        return@withLock try {
            val raw = packet.toBytes()
            activeSocket.outputStream.write(raw)
            activeSocket.outputStream.flush()
            appendLog("TX", packet)
            true
        } catch (e: IOException) {
            Log.e(TAG, "RFCOMM write failed: ${e.message}")
            false
        }
    }

    fun sendAsync(packet: BudsPacket, optimisticUpdate: ((BudsState) -> BudsState)? = null) {
        if (optimisticUpdate != null) {
            _state.update(optimisticUpdate)
        }
        scope.launch { send(packet) }
    }

    fun updateState(transform: (BudsState) -> BudsState) {
        _state.update(transform)
    }

    fun disconnect() {
        readerJob?.cancel()
        closeSocketQuietly()
        _state.update { it.copy(connectionState = ConnectionState.DISCONNECTED) }
    }

    private fun closeSocketQuietly() {
        try {
            socket?.close()
        } catch (_: Exception) {
        }
        socket = null
    }

    private fun appendLog(dir: String, pkt: BudsPacket) {
        val entry = ProtocolLogEntry(
            timestampMs = System.currentTimeMillis(),
            direction = dir,
            msgIdHex = "0x%02X".format(pkt.msgId.toInt() and 0xFF),
            hex = pkt.toHexString()
        )
        _state.update { cur ->
            val next = (cur.protocolLogs + entry).takeLast(MAX_LOG_ENTRIES)
            cur.copy(protocolLogs = next)
        }
    }
}
