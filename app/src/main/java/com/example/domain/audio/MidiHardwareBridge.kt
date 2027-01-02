package com.example.domain.audio

import android.content.Context
import android.content.pm.PackageManager
import android.media.midi.MidiDevice
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiManager
import android.media.midi.MidiOutputPort
import android.media.midi.MidiReceiver
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.example.domain.diagnostics.StudioErrorLogger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

data class MidiControllerInfo(
    val id: Int,
    val name: String,
    val manufacturer: String,
    val isBluetooth: Boolean,
    val outputPortCount: Int,
    val connected: Boolean = false,
)

sealed class ParsedMidiMessage {
    data class NoteOn(val channel: Int, val note: Int, val velocity: Float) : ParsedMidiMessage()
    data class NoteOff(val channel: Int, val note: Int) : ParsedMidiMessage()
    data class ControlChange(val channel: Int, val controller: Int, val valueNormalized: Float) : ParsedMidiMessage()
    data class PitchBend(val channel: Int, val bendNormalized: Float) : ParsedMidiMessage()
}

interface MidiInputCallbacks {
    fun onNoteOn(midiNote: Int, velocity: Float)
    fun onNoteOff(midiNote: Int)
    fun onControlChange(controller: Int, valueNormalized: Float)
    fun onPitchBend(bendNormalized: Float)
}

/**
 * Hardware USB & paired Bluetooth MIDI keyboard bridge built on Android's native MidiManager API.
 * Gracefully degrades on emulators, Robolectric, and non-MIDI hardware without extra Play permissions.
 */
class MidiHardwareBridge(
    private val context: Context,
    private val callbacks: MidiInputCallbacks,
) {
    private val midiManager: MidiManager? = runCatching {
        if (context.packageManager.hasSystemFeature(PackageManager.FEATURE_MIDI)) {
            context.getSystemService(MidiManager::class.java)
        } else {
            null
        }
    }.getOrNull()

    private val handler = Handler(Looper.getMainLooper())
    private val discoveredInfoMap = ConcurrentHashMap<Int, MidiDeviceInfo>()
    private var openDevice: MidiDevice? = null
    private var openOutputPort: MidiOutputPort? = null
    private var connectedDeviceId: Int? = null
    private var deviceCallbackRegistered = false

    private val _isMidiSupported = MutableStateFlow(midiManager != null)
    val isMidiSupported: StateFlow<Boolean> = _isMidiSupported.asStateFlow()
    val isSupported: StateFlow<Boolean> = _isMidiSupported.asStateFlow()

    private val _devices = MutableStateFlow<List<MidiControllerInfo>>(emptyList())
    val devices: StateFlow<List<MidiControllerInfo>> = _devices.asStateFlow()

    private val _lastActivityLabel = MutableStateFlow("Aucun événement MIDI")
    val lastActivityLabel: StateFlow<String> = _lastActivityLabel.asStateFlow()

    private val _connectedDeviceName = MutableStateFlow<String?>(null)
    val connectedDeviceName: StateFlow<String?> = _connectedDeviceName.asStateFlow()

    private val deviceCallback = object : MidiManager.DeviceCallback() {
        override fun onDeviceAdded(device: MidiDeviceInfo) {
            refreshDevices()
        }

        override fun onDeviceRemoved(device: MidiDeviceInfo) {
            if (connectedDeviceId == device.id) {
                disconnect()
            }
            refreshDevices()
        }
    }

    init {
        registerHotplugIfSupported()
        refreshDevices()
    }

    @Suppress("DEPRECATION")
    private fun registerHotplugIfSupported() {
        val mgr = midiManager ?: return
        if (deviceCallbackRegistered) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                mgr.registerDeviceCallback(
                    MidiManager.TRANSPORT_UNIVERSAL_MIDI_PACKETS,
                    context.mainExecutor,
                    deviceCallback,
                )
            }
            mgr.registerDeviceCallback(deviceCallback, handler)
            deviceCallbackRegistered = true
        }
    }

    @Suppress("DEPRECATION")
    fun refreshDevices() {
        val mgr = midiManager
        if (mgr == null) {
            _isMidiSupported.value = false
            _devices.value = emptyList()
            return
        }
        _isMidiSupported.value = true
        runCatching {
            val rawInfos = mutableListOf<MidiDeviceInfo>()
            rawInfos += mgr.devices.toList()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                rawInfos += mgr.getDevicesForTransport(MidiManager.TRANSPORT_MIDI_BYTE_STREAM)
            }
            val unique = rawInfos.distinctBy { it.id }
            discoveredInfoMap.clear()
            val mapped = unique.mapNotNull { info ->
                if (info.outputPortCount <= 0) return@mapNotNull null
                discoveredInfoMap[info.id] = info
                val props = info.properties
                val name = props?.getString(MidiDeviceInfo.PROPERTY_NAME)
                    ?: props?.getString(MidiDeviceInfo.PROPERTY_PRODUCT)
                    ?: "MIDI Keyboard #${info.id}"
                val mfg = props?.getString(MidiDeviceInfo.PROPERTY_MANUFACTURER) ?: "USB / BLE MIDI"
                val isBt = info.type == MidiDeviceInfo.TYPE_BLUETOOTH
                MidiControllerInfo(
                    id = info.id,
                    name = name,
                    manufacturer = mfg,
                    isBluetooth = isBt,
                    outputPortCount = info.outputPortCount,
                    connected = connectedDeviceId == info.id,
                )
            }
            _devices.value = mapped
        }.onFailure {
            StudioErrorLogger.warn("MidiBridge", "Erreur scan périphériques MIDI", it)
        }
    }

    fun connectDevice(deviceId: Int) {
        val mgr = midiManager ?: return
        val info = discoveredInfoMap[deviceId] ?: return
        disconnect()
        runCatching {
            mgr.openDevice(info, { device ->
                if (device == null) {
                    _lastActivityLabel.value = "Connexion MIDI refusée"
                    return@openDevice
                }
                val port = device.openOutputPort(0)
                if (port == null) {
                    runCatching { device.close() }
                    _lastActivityLabel.value = "Port de sortie MIDI indisponible"
                    return@openDevice
                }
                openDevice = device
                openOutputPort = port
                connectedDeviceId = deviceId
                val name = info.properties?.getString(MidiDeviceInfo.PROPERTY_NAME) ?: "MIDI #${info.id}"
                _connectedDeviceName.value = name
                _lastActivityLabel.value = "Connecté : $name"
                port.connect(object : MidiReceiver() {
                    override fun onSend(msg: ByteArray, offset: Int, count: Int, timestamp: Long) {
                        val parsed = parseMidiPacket(msg, offset, count)
                        parsed.forEach { ev ->
                            when (ev) {
                                is ParsedMidiMessage.NoteOn -> {
                                    _lastActivityLabel.value = "Note ${midiNoteLabel(ev.note)} • Vel ${(ev.velocity * 127).toInt()}"
                                    callbacks.onNoteOn(ev.note, ev.velocity)
                                }
                                is ParsedMidiMessage.NoteOff -> {
                                    callbacks.onNoteOff(ev.note)
                                }
                                is ParsedMidiMessage.ControlChange -> {
                                    _lastActivityLabel.value = "CC#${ev.controller} -> ${(ev.valueNormalized * 100).toInt()}%"
                                    callbacks.onControlChange(ev.controller, ev.valueNormalized)
                                }
                                is ParsedMidiMessage.PitchBend -> {
                                    callbacks.onPitchBend(ev.bendNormalized)
                                }
                            }
                        }
                    }
                })
                refreshDevices()
            }, handler)
        }.onFailure {
            StudioErrorLogger.warn("MidiBridge", "Impossible d'ouvrir le clavier MIDI", it)
        }
    }

    fun disconnect() {
        runCatching { openOutputPort?.close() }
        runCatching { openDevice?.close() }
        openOutputPort = null
        openDevice = null
        connectedDeviceId = null
        _connectedDeviceName.value = null
        refreshDevices()
    }

    @Suppress("DEPRECATION")
    fun release() {
        disconnect()
        if (deviceCallbackRegistered) {
            runCatching { midiManager?.unregisterDeviceCallback(deviceCallback) }
            deviceCallbackRegistered = false
        }
    }

    companion object {
        private val NOTE_NAMES = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

        fun midiNoteLabel(note: Int): String {
            val safe = note.coerceIn(0, 127)
            return "${NOTE_NAMES[safe % 12]}${(safe / 12) - 1}"
        }

        /**
         * Parses raw 1..N byte MIDI 1.0 stream packets cleanly (handles running status & multi-event bursts).
         */
        fun parseMidiPacket(bytes: ByteArray, offset: Int = 0, count: Int = bytes.size): List<ParsedMidiMessage> {
            val out = mutableListOf<ParsedMidiMessage>()
            val end = (offset + count).coerceAtMost(bytes.size)
            var idx = offset.coerceAtLeast(0)
            var runningStatus = 0
            while (idx < end) {
                val b = bytes[idx].toInt() and 0xFF
                if (b >= 0xF8) {
                    // System realtime messages (clock/active sensing) are 1 byte
                    idx++
                    continue
                }
                if (b == 0xF0) {
                    // Skip SysEx until 0xF7
                    while (idx < end && (bytes[idx].toInt() and 0xFF) != 0xF7) idx++
                    idx++
                    continue
                }
                val status = if (b and 0x80 != 0) {
                    runningStatus = b
                    idx++
                    b
                } else {
                    if (runningStatus == 0) {
                        idx++
                        continue
                    }
                    runningStatus
                }
                val type = status and 0xF0
                val channel = status and 0x0F
                when (type) {
                    0x90, 0x80, 0xB0, 0xE0 -> {
                        if (idx + 1 >= end) break
                        val d1 = bytes[idx].toInt() and 0x7F
                        val d2 = bytes[idx + 1].toInt() and 0x7F
                        idx += 2
                        when (type) {
                            0x90 -> {
                                if (d2 == 0) out += ParsedMidiMessage.NoteOff(channel, d1)
                                else out += ParsedMidiMessage.NoteOn(channel, d1, (d2 / 127f).coerceIn(0.05f, 1f))
                            }
                            0x80 -> out += ParsedMidiMessage.NoteOff(channel, d1)
                            0xB0 -> out += ParsedMidiMessage.ControlChange(channel, d1, (d2 / 127f).coerceIn(0f, 1f))
                            0xE0 -> {
                                val bend14 = (d2 shl 7) or d1
                                val norm = ((bend14 - 8192) / 8192f).coerceIn(-1f, 1f)
                                out += ParsedMidiMessage.PitchBend(channel, norm)
                            }
                        }
                    }
                    0xC0, 0xD0 -> {
                        if (idx >= end) break
                        idx += 1
                    }
                    else -> idx++
                }
            }
            return out
        }
    }
}
