package com.kushaagra.leddmx.ble

import android.content.Context
import com.kushaagra.leddmx.data.AppColorScheme
import com.kushaagra.leddmx.data.BleConnectionState
import com.kushaagra.leddmx.data.HexDirection
import com.kushaagra.leddmx.data.HexLogEntry
import com.kushaagra.leddmx.data.QuickScene
import com.kushaagra.leddmx.data.RgbColor
import com.kushaagra.leddmx.data.ScannedStrip
import com.kushaagra.leddmx.data.StripPreferences
import com.kushaagra.leddmx.data.StripPreferencesStore
import com.kushaagra.leddmx.data.StripState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LedRepository private constructor(context: Context) {

    private val appContext: Context = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val preferencesStore = StripPreferencesStore(appContext)
    private val scanner = BleScanner(appContext, scope)
    private val gattClient = LedGattClient(
        context = appContext,
        scope = scope,
        onNotification = { payload ->
            appendHexLog(
                direction = HexDirection.RX,
                hex = LedDmxProtocol.formatHex(payload),
                label = "Notify 0xFFE2"
            )
        }
    )

    private val frameLabelLock = Any()
    private val pendingFrameLabels = object : LinkedHashMap<String, String>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
            size > MAX_PENDING_LABELS
    }

    private val commandQueue = BleCommandQueue(
        scope = scope,
        pacingDelayMs = BleCommandQueue.DEFAULT_PACING_MS
    ) { payload ->
        val hex = LedDmxProtocol.formatHex(payload)
        val label = synchronized(frameLabelLock) { pendingFrameLabels[hex] } ?: "Command"
        val sent = gattClient.write(payload)
        appendHexLog(
            direction = if (sent) HexDirection.TX else HexDirection.ERROR,
            hex = hex,
            label = if (sent) label else "$label (not sent)"
        )
        sent
    }

    private val _state = MutableStateFlow(StripState())
    val state: StateFlow<StripState> = _state.asStateFlow()

    val isScanning: StateFlow<Boolean> = scanner.isScanning
    val scannedDevices: StateFlow<List<ScannedStrip>> = scanner.scannedDevices
    val scanError: StateFlow<String?> = scanner.scanError

    init {
        scope.launch {
            var previousPrefs: StripPreferences? = null
            preferencesStore.preferences.collect { incoming ->
                val prev = previousPrefs
                previousPrefs = incoming
                _state.update { current ->
                    val merged = if (prev == null) {
                        incoming
                    } else {
                        mergePreferencesDiff(current.preferences, prev, incoming)
                    }
                    current.copy(preferences = merged)
                }
            }
        }
        scope.launch {
            var previous: BleConnectionState? = null
            gattClient.connectionState.collect { connectionState ->
                _state.update { current -> current.copy(connectionState = connectionState) }
                if (connectionState != previous) {
                    previous = connectionState
                    logConnectionState(connectionState)
                }
            }
        }
    }

    fun autoConnectLastDevice() {
        scope.launch {
            val prefs = preferencesStore.preferences.first()
            val currentConn = _state.value.connectionState
            val alreadyActive = when (currentConn) {
                is BleConnectionState.Connected ->
                    currentConn.mac.equals(prefs.deviceMac, ignoreCase = true)
                is BleConnectionState.Connecting ->
                    currentConn.mac.equals(prefs.deviceMac, ignoreCase = true)
                else -> false
            }
            if (!alreadyActive) {
                gattClient.connect(prefs.deviceMac, prefs.deviceName)
            }
        }
    }

    fun connectToDevice(mac: String, name: String? = null) {
        scanner.stopScan()
        val currentPrefs = _state.value.preferences
        val resolvedName = name?.takeIf { it.isNotBlank() }
            ?: if (mac.equals(currentPrefs.deviceMac, ignoreCase = true)) {
                currentPrefs.deviceName
            } else {
                mac
            }
        _state.update { current ->
            current.copy(
                preferences = current.preferences.copy(
                    deviceMac = mac,
                    deviceName = resolvedName
                )
            )
        }
        scope.launch {
            preferencesStore.setDevice(mac, resolvedName)
        }
        gattClient.connect(mac, resolvedName)
    }

    fun disconnect() {
        commandQueue.clearPendingStream()
        gattClient.disconnect()
    }

    fun startScan() {
        scanner.startScan()
    }

    fun stopScan() {
        scanner.stopScan()
    }

    fun setPower(on: Boolean) {
        updatePreferencesInMemory { it.copy(isPowerOn = on) }
        scope.launch {
            preferencesStore.setPowerOn(on)
        }
        enqueueCritical(
            bytes = LedDmxProtocol.power(on),
            label = if (on) "Power ON" else "Power OFF"
        )
    }

    fun setRgb(color: RgbColor, persist: Boolean = false) {
        val clamped = color.clamped()
        updatePreferencesInMemory { it.copy(color = clamped) }
        if (persist) {
            scope.launch {
                preferencesStore.setColor(clamped)
            }
        }
        enqueueStream(
            bytes = LedDmxProtocol.staticRgb(clamped),
            label = "RGB ${clamped.toHex()}"
        )
    }

    fun setKelvin(kelvin: Int, persist: Boolean = false) {
        val clampedKelvin = kelvin.coerceIn(LedDmxProtocol.MIN_KELVIN, LedDmxProtocol.MAX_KELVIN)
        val rgb = LedDmxProtocol.kelvinToRgb(clampedKelvin)
        updatePreferencesInMemory { it.copy(kelvin = clampedKelvin, color = rgb) }
        if (persist) {
            scope.launch {
                preferencesStore.setKelvinAndColor(clampedKelvin, rgb)
            }
        }
        enqueueStream(
            bytes = LedDmxProtocol.staticRgb(rgb),
            label = "White ${clampedKelvin}K"
        )
    }

    fun setBrightness(percent: Int, persist: Boolean = false) {
        val clamped = percent.coerceIn(
            LedDmxProtocol.MIN_BRIGHTNESS,
            LedDmxProtocol.MAX_BRIGHTNESS
        )
        updatePreferencesInMemory { it.copy(brightness = clamped) }
        if (persist) {
            scope.launch {
                preferencesStore.setBrightness(clamped)
            }
        }
        enqueueStream(
            bytes = LedDmxProtocol.brightness(clamped),
            label = "Brightness $clamped%"
        )
    }

    fun applyQuickScene(scene: QuickScene) {
        val clampedColor = scene.color.clamped()
        val clampedBrightness = scene.brightness.coerceIn(
            LedDmxProtocol.MIN_BRIGHTNESS,
            LedDmxProtocol.MAX_BRIGHTNESS
        )
        val clampedKelvin = scene.kelvin?.coerceIn(
            LedDmxProtocol.MIN_KELVIN,
            LedDmxProtocol.MAX_KELVIN
        )
        val wasOff = !_state.value.preferences.isPowerOn

        updatePreferencesInMemory { current ->
            current.copy(
                isPowerOn = true,
                color = clampedColor,
                brightness = clampedBrightness,
                kelvin = clampedKelvin ?: current.kelvin
            )
        }
        scope.launch {
            preferencesStore.applyQuickScene(scene)
        }

        commandQueue.clearPendingStream()
        if (wasOff) {
            enqueueCritical(LedDmxProtocol.power(true), "Scene ${scene.label} Power ON")
        }
        enqueueCritical(
            LedDmxProtocol.staticRgb(clampedColor),
            "Scene ${scene.label} RGB"
        )
        enqueueCritical(
            LedDmxProtocol.brightness(clampedBrightness),
            "Scene ${scene.label} $clampedBrightness%"
        )
    }

    fun addCustomSwatch(color: RgbColor) {
        val clamped = color.clamped()
        val hex = clamped.toHex()
        updatePreferencesInMemory { current ->
            if (current.customSwatches.any { it.toHex().equals(hex, ignoreCase = true) }) {
                current
            } else {
                val updated = (current.customSwatches + clamped)
                    .takeLast(StripPreferencesStore.MAX_CUSTOM_SWATCHES)
                current.copy(customSwatches = updated)
            }
        }
        scope.launch {
            preferencesStore.addCustomSwatch(clamped)
        }
    }

    fun removeCustomSwatch(color: RgbColor) {
        val hex = color.clamped().toHex()
        updatePreferencesInMemory { current ->
            current.copy(
                customSwatches = current.customSwatches.filterNot {
                    it.toHex().equals(hex, ignoreCase = true)
                }
            )
        }
        scope.launch {
            preferencesStore.removeCustomSwatch(color)
        }
    }

    fun setColorScheme(scheme: AppColorScheme) {
        updatePreferencesInMemory { it.copy(colorScheme = scheme) }
        scope.launch {
            preferencesStore.setColorScheme(scheme)
        }
    }

    fun sendRawHex(hexInput: String, label: String = "Raw Hex"): Result<String> {
        val parsed = LedDmxProtocol.parseHexFrame(hexInput)
        return parsed.fold(
            onSuccess = { bytes ->
                val formatted = LedDmxProtocol.formatHex(bytes)
                enqueueCritical(bytes, label)
                Result.success(formatted)
            },
            onFailure = { error ->
                appendHexLog(
                    direction = HexDirection.ERROR,
                    hex = hexInput.trim(),
                    label = error.message ?: "Invalid hex frame"
                )
                Result.failure(error)
            }
        )
    }

    fun sendProtocolFrame(bytes: ByteArray, label: String) {
        enqueueCritical(bytes, label)
    }

    fun clearHexLog() {
        _state.update { current -> current.copy(hexLog = emptyList()) }
    }

    fun shutdown() {
        scanner.stopScan()
        commandQueue.stop()
        gattClient.shutdown()
        scope.cancel()
        synchronized(LedRepository) {
            if (instance === this) {
                instance = null
            }
        }
    }

    private fun enqueueCritical(bytes: ByteArray, label: String) {
        recordFrameLabel(bytes, label)
        commandQueue.enqueueCritical(bytes)
    }

    private fun enqueueStream(bytes: ByteArray, label: String) {
        recordFrameLabel(bytes, label)
        commandQueue.enqueueStream(bytes)
    }

    private fun recordFrameLabel(bytes: ByteArray, label: String) {
        val hex = LedDmxProtocol.formatHex(bytes)
        synchronized(frameLabelLock) {
            pendingFrameLabels[hex] = label
        }
    }

    private fun mergePreferencesDiff(
        current: StripPreferences,
        previous: StripPreferences,
        incoming: StripPreferences
    ): StripPreferences = current.copy(
        deviceMac = if (incoming.deviceMac != previous.deviceMac) incoming.deviceMac else current.deviceMac,
        deviceName = if (incoming.deviceName != previous.deviceName) incoming.deviceName else current.deviceName,
        pixelCount = if (incoming.pixelCount != previous.pixelCount) incoming.pixelCount else current.pixelCount,
        rgbOrder = if (incoming.rgbOrder != previous.rgbOrder) incoming.rgbOrder else current.rgbOrder,
        isPowerOn = if (incoming.isPowerOn != previous.isPowerOn) incoming.isPowerOn else current.isPowerOn,
        color = if (incoming.color != previous.color) incoming.color else current.color,
        brightness = if (incoming.brightness != previous.brightness) incoming.brightness else current.brightness,
        kelvin = if (incoming.kelvin != previous.kelvin) incoming.kelvin else current.kelvin,
        customSwatches = if (incoming.customSwatches != previous.customSwatches) {
            incoming.customSwatches
        } else {
            current.customSwatches
        },
        colorScheme = if (incoming.colorScheme != previous.colorScheme) {
            incoming.colorScheme
        } else {
            current.colorScheme
        }
    )

    private fun updatePreferencesInMemory(transform: (StripPreferences) -> StripPreferences) {
        _state.update { current ->
            current.copy(preferences = transform(current.preferences))
        }
    }

    private fun logConnectionState(connectionState: BleConnectionState) {
        when (connectionState) {
            BleConnectionState.Disconnected -> appendHexLog(
                direction = HexDirection.INFO,
                hex = "--",
                label = "Disconnected"
            )
            is BleConnectionState.Connecting -> appendHexLog(
                direction = HexDirection.INFO,
                hex = connectionState.mac,
                label = "Connecting to ${connectionState.name}"
            )
            is BleConnectionState.Connected -> appendHexLog(
                direction = HexDirection.INFO,
                hex = connectionState.mac,
                label = "Connected to ${connectionState.name}"
            )
            is BleConnectionState.Error -> appendHexLog(
                direction = HexDirection.ERROR,
                hex = connectionState.mac ?: "--",
                label = connectionState.message
            )
        }
    }

    private fun appendHexLog(direction: HexDirection, hex: String, label: String) {
        val entry = HexLogEntry(
            timestampMs = System.currentTimeMillis(),
            direction = direction,
            hex = hex,
            label = label
        )
        _state.update { current ->
            current.copy(hexLog = (listOf(entry) + current.hexLog).take(MAX_HEX_LOG_ENTRIES))
        }
    }

    companion object {
        private const val MAX_HEX_LOG_ENTRIES = 50
        private const val MAX_PENDING_LABELS = 64

        @Volatile
        private var instance: LedRepository? = null

        fun getInstance(context: Context): LedRepository =
            instance ?: synchronized(this) {
                instance ?: LedRepository(context.applicationContext).also { instance = it }
            }
    }
}
