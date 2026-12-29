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
import kotlinx.coroutines.cancelAndJoin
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
import java.util.concurrent.atomic.AtomicLong

/**
 * Thread-safe coroutine Bluetooth RFCOMM client for Galaxy Buds4 Pro.
 * Serializes connection lifecycles, closes failed candidate sockets, applies atomic state
 * transitions, and clears wear telemetry on disconnect so voice/audio engines stop immediately.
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
    private val connectMutex = Mutex()
    private val writeMutex = Mutex()
    private val connectionGen = AtomicLong(0L)

    private val _state = MutableStateFlow(BudsState())
    val state: StateFlow<BudsState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<BudsEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<BudsEvent> = _events.asSharedFlow()

    @Volatile
    private var socket: BluetoothSocket? = null
    private var readerJob: Job? = null

    @SuppressLint("MissingPermission")
    fun connect(device: BluetoothDevice, isOfficialPluginActive: Boolean = false) {
        val mac = device.address ?: ""
        // Avoid tearing down an already healthy connection to the same earbuds
        if (_state.value.isConnected && _state.value.macAddress.equals(mac, ignoreCase = true) && socket?.isConnected == true) {
            return
        }

        val name = try { device.name ?: "Galaxy Buds4 Pro" } catch (_: SecurityException) { "Galaxy Buds4 Pro" }
        val gen = connectionGen.incrementAndGet()

        scope.launch {
            connectMutex.withLock {
                if (connectionGen.get() != gen) return@withLock
                closeSocketQuietly()
                readerJob?.cancelAndJoin()

                _state.update {
                    it.copy(
                        connectionState = ConnectionState.CONNECTING,
                        deviceName = name,
                        macAddress = mac
                    )
                }

                var connectedSocket: BluetoothSocket? = null
                var lastError: Exception? = null

                for (uuid in CANDIDATE_UUIDS) {
                    if (connectionGen.get() != gen) break
                    var candidate: BluetoothSocket? = null
                    try {
                        Log.i(TAG, "Attempting RFCOMM connect to $mac UUID=$uuid")
                        candidate = device.createRfcommSocketToServiceRecord(uuid)
                        candidate.connect()
                        connectedSocket = candidate
                        Log.i(TAG, "RFCOMM connected via UUID=$uuid")
                        break
                    } catch (e: Exception) {
                        lastError = e
                        Log.w(TAG, "RFCOMM connect failed for UUID=$uuid: ${e.message}")
                        runCatching { candidate?.close() }
                    }
                }

                if (connectionGen.get() != gen) {
                    runCatching { connectedSocket?.close() }
                    return@withLock
                }

                if (connectedSocket == null) {
                    val conflictLikely = isOfficialPluginActive && lastError is IOException
                    _state.update {
                        it.copy(
                            connectionState = if (conflictLikely) {
                                ConnectionState.CONFLICT_WITH_OFFICIAL_APP
                            } else {
                                ConnectionState.DISCONNECTED
                            },
                            wearLeft = WearState.UNKNOWN,
                            wearRight = WearState.UNKNOWN
                        )
                    }
                    return@withLock
                }

                socket = connectedSocket
                _state.update { it.copy(connectionState = ConnectionState.CONNECTED) }

                readerJob = scope.launch {
                    val localDecoder = BudsPacketStreamDecoder()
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
                            val packets = localDecoder.feed(readBuf, count)
                            for (pkt in packets) {
                                var emittedEvent: BudsEvent? = null
                                _state.update { cur ->
                                    val withLog = appendLogLocked(cur, "RX", pkt)
                                    val parsed = BudsProtocolParser.parse(pkt, withLog)
                                    emittedEvent = parsed.event
                                    parsed.state
                                }
                                emittedEvent?.let { ev ->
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
                        if (socket === connectedSocket) {
                            closeSocketQuietly()
                        } else {
                            runCatching { connectedSocket.close() }
                        }
                        if (connectionGen.get() == gen) {
                            _state.update {
                                it.copy(
                                    connectionState = ConnectionState.DISCONNECTED,
                                    wearLeft = WearState.UNKNOWN,
                                    wearRight = WearState.UNKNOWN
                                )
                            }
                        }
                    }
                }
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
            _state.update { appendLogLocked(it, "TX", packet) }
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
        connectionGen.incrementAndGet()
        scope.launch {
            connectMutex.withLock {
                closeSocketQuietly()
                readerJob?.cancelAndJoin()
                _state.update {
                    it.copy(
                        connectionState = ConnectionState.DISCONNECTED,
                        wearLeft = WearState.UNKNOWN,
                        wearRight = WearState.UNKNOWN
                    )
                }
            }
        }
    }

    private fun closeSocketQuietly() {
        runCatching { socket?.close() }
        socket = null
    }

    private fun appendLogLocked(cur: BudsState, dir: String, pkt: BudsPacket): BudsState {
        val entry = ProtocolLogEntry(
            timestampMs = System.currentTimeMillis(),
            direction = dir,
            msgIdHex = "0x%02X".format(pkt.msgId.toInt() and 0xFF),
            hex = pkt.toHexString()
        )
        return cur.copy(protocolLogs = (cur.protocolLogs + entry).takeLast(MAX_LOG_ENTRIES))
    }
}
