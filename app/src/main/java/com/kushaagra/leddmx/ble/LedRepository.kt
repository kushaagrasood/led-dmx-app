package com.kushaagra.leddmx.ble

import android.content.Context
import android.os.SystemClock
import com.kushaagra.leddmx.data.AppColorScheme
import com.kushaagra.leddmx.data.BleConnectionState
import com.kushaagra.leddmx.data.HexDirection
import com.kushaagra.leddmx.data.HexLogEntry
import com.kushaagra.leddmx.data.MAX_HARDWARE_SCHEDULES
import com.kushaagra.leddmx.data.ModeCatalog
import com.kushaagra.leddmx.data.QuickScene
import com.kushaagra.leddmx.data.RgbColor
import com.kushaagra.leddmx.data.RgbOrder
import com.kushaagra.leddmx.data.ScannedStrip
import com.kushaagra.leddmx.data.ScheduleItem
import com.kushaagra.leddmx.data.SleepDuration
import com.kushaagra.leddmx.data.StripPreferences
import com.kushaagra.leddmx.data.StripPreferencesStore
import com.kushaagra.leddmx.data.StripState
import com.kushaagra.leddmx.data.WeekdayMask
import com.kushaagra.leddmx.data.db.FavoriteModeEntity
import com.kushaagra.leddmx.data.db.LedDmxDatabase
import com.kushaagra.leddmx.data.db.ScheduleEntity
import java.time.LocalDateTime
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
    private val database = LedDmxDatabase.getInstance(appContext)
    private val favoriteModeDao = database.favoriteModeDao()
    private val scheduleDao = database.scheduleDao()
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

    private val sleepFadeController = SleepFadeController(
        scope = scope,
        clockMs = { SystemClock.elapsedRealtime() },
        onSendBrightness = { target ->
            val clamped = target.coerceIn(
                LedDmxProtocol.MIN_BRIGHTNESS,
                LedDmxProtocol.MAX_BRIGHTNESS,
            )
            // Stream directly without cancelling the fade or overwriting saved DataStore brightness.
            enqueueStream(
                bytes = LedDmxProtocol.brightness(clamped),
                label = "Sleep Fade $clamped%",
            )
        },
        onCompletePowerOff = {
            updatePreferencesInMemory { it.copy(isPowerOn = false) }
            scope.launch {
                preferencesStore.setPowerOn(false)
            }
            enqueueCritical(
                bytes = LedDmxProtocol.power(false),
                label = "Sleep Timer Power OFF",
            )
        },
    )

    private val hardwareTimerSync = HardwareTimerSync(
        isConnected = { _state.value.connectionState is BleConnectionState.Connected },
        clearPendingStream = { commandQueue.clearPendingStream() },
        sendCritical = { frame, label -> enqueueCritical(frame, label) },
        nowProvider = {
            val now = LocalDateTime.now()
            LocalTimeSnapshot(
                currentDayIso = now.dayOfWeek.value, // ISO-8601: Monday=1..Sunday=7
                hour = now.hour,
                minute = now.minute,
                timestampMs = System.currentTimeMillis(),
            )
        },
    )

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
                if (connectionState is BleConnectionState.Disconnected ||
                    connectionState is BleConnectionState.Error
                ) {
                    sleepFadeController.cancel()
                }
                if (connectionState != previous) {
                    previous = connectionState
                    logConnectionState(connectionState)
                }
            }
        }
        scope.launch {
            favoriteModeDao.observeFavoriteCodes().collect { codes ->
                _state.update { current -> current.copy(favoriteModeCodes = codes.toSet()) }
            }
        }
        scope.launch {
            scheduleDao.observeAll().collect { entities ->
                _state.update { current ->
                    current.copy(schedules = entities.map { it.toScheduleItem() })
                }
            }
        }
        scope.launch {
            hardwareTimerSync.syncState.collect { syncState ->
                _state.update { current -> current.copy(scheduleSyncState = syncState) }
            }
        }
        scope.launch {
            sleepFadeController.state.collect { sleepTimer ->
                _state.update { current -> current.copy(sleepTimer = sleepTimer) }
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
        sleepFadeController.cancel()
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
        if (!on) {
            sleepFadeController.cancel()
        }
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
        sleepFadeController.cancel()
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
        sleepFadeController.cancel()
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

    fun selectMode(modeCode: Int) {
        val clampedCode = modeCode.coerceIn(0, 255)
        val wasOff = !_state.value.preferences.isPowerOn
        updatePreferencesInMemory { current ->
            current.copy(
                isPowerOn = true,
                activeModeCode = clampedCode,
                isModePlaying = true,
            )
        }
        scope.launch {
            if (wasOff) {
                preferencesStore.setPowerOn(true)
            }
            preferencesStore.setActiveModeAndPlaying(clampedCode, true)
        }
        if (wasOff) {
            enqueueCritical(LedDmxProtocol.power(true), "Mode Power ON")
        }
        val modeLabel = ModeCatalog.findByCode(clampedCode)?.badgeLabel ?: "#$clampedCode"
        enqueueCritical(LedDmxProtocol.mode(clampedCode), "Mode $modeLabel")
    }

    fun setModeSpeed(speed: Int, persist: Boolean = false) {
        val clamped = speed.coerceIn(0, 100)
        updatePreferencesInMemory { it.copy(modeSpeed = clamped) }
        if (persist) {
            scope.launch {
                preferencesStore.setModeSpeed(clamped)
            }
        }
        enqueueStream(
            bytes = LedDmxProtocol.modeSpeed(clamped),
            label = "Mode Speed $clamped%",
        )
    }

    fun setModeDirection(reverse: Boolean) {
        updatePreferencesInMemory { it.copy(isModeReverse = reverse) }
        scope.launch {
            preferencesStore.setModeDirection(reverse)
        }
        enqueueCritical(
            bytes = LedDmxProtocol.direction(reverse),
            label = if (reverse) "Direction Reverse" else "Direction Forward",
        )
    }

    fun setModePlaying(playing: Boolean) {
        updatePreferencesInMemory { it.copy(isModePlaying = playing) }
        scope.launch {
            preferencesStore.setModePlaying(playing)
        }
        // Verified on physical LEDDMX-03-6BC8 hardware: 0x01 = Pause, 0x00 = Play/Resume
        // (supersedes stock ModeFragment.java UI assumption).
        enqueueCritical(
            bytes = LedDmxProtocol.playPause(playing),
            label = if (playing) "Mode Play" else "Mode Pause",
        )
    }

    fun toggleFavoriteMode(modeCode: Int) {
        scope.launch {
            if (favoriteModeDao.isFavorite(modeCode)) {
                favoriteModeDao.delete(modeCode)
            } else {
                favoriteModeDao.insert(
                    FavoriteModeEntity(
                        modeCode = modeCode,
                        addedAtMs = System.currentTimeMillis(),
                    )
                )
            }
        }
    }

    fun applyChipConfig(pixelCount: Int, rgbOrder: RgbOrder) {
        val clampedPixels = pixelCount.coerceIn(
            LedDmxProtocol.MIN_PIXELS,
            LedDmxProtocol.MAX_PIXELS,
        )
        updatePreferencesInMemory { current ->
            current.copy(pixelCount = clampedPixels, rgbOrder = rgbOrder)
        }
        scope.launch {
            preferencesStore.setChipConfig(clampedPixels, rgbOrder)
        }
        enqueueCritical(
            bytes = LedDmxProtocol.chipConfig(clampedPixels, rgbOrder),
            label = "Chip $clampedPixels px ${rgbOrder.label}",
        )
    }

    fun resetChipConfigDefaults() {
        applyChipConfig(DEFAULT_PIXEL_COUNT, RgbOrder.GRB)
    }

    fun sendCalibrationTestColor(color: RgbColor, label: String) {
        val clamped = color.clamped()
        val wasOff = !_state.value.preferences.isPowerOn
        if (wasOff) {
            updatePreferencesInMemory { it.copy(isPowerOn = true) }
            enqueueCritical(LedDmxProtocol.power(true), "Calibration Power ON")
        }
        enqueueCritical(
            bytes = LedDmxProtocol.staticRgb(clamped),
            label = "Calibrate $label ${clamped.toHex()}",
        )
    }

    fun saveSchedule(item: ScheduleItem) {
        val sanitized = item.copy(
            hour = item.hour.coerceIn(0, 23),
            minute = item.minute.coerceIn(0, 59),
            actionCode = item.actionCode.coerceIn(0, 255),
            daysBitmask = item.daysBitmask and WeekdayMask.EVERY_DAY,
        )
        scope.launch {
            if (sanitized.id == 0L) {
                if (scheduleDao.count() >= MAX_HARDWARE_SCHEDULES) {
                    appendHexLog(
                        direction = HexDirection.ERROR,
                        hex = "--",
                        label = "Max $MAX_HARDWARE_SCHEDULES hardware schedules reached",
                    )
                    return@launch
                }
                scheduleDao.insert(sanitized.toEntity())
            } else {
                scheduleDao.update(sanitized.toEntity())
            }
        }
    }

    fun deleteSchedule(id: Long) {
        scope.launch {
            scheduleDao.deleteById(id)
        }
    }

    fun setScheduleEnabled(id: Long, enabled: Boolean) {
        scope.launch {
            scheduleDao.setEnabled(id, enabled)
        }
    }

    fun syncSchedulesToHardware() {
        scope.launch {
            hardwareTimerSync.sync(_state.value.schedules)
        }
    }

    fun clearHardwareTimers() {
        scope.launch {
            hardwareTimerSync.clearAll()
        }
    }

    fun startSleepTimer(duration: SleepDuration) {
        val currentBrightness = _state.value.preferences.brightness.coerceIn(
            LedDmxProtocol.MIN_BRIGHTNESS,
            LedDmxProtocol.MAX_BRIGHTNESS,
        )
        sleepFadeController.start(duration, currentBrightness)
    }

    fun cancelSleepTimer() {
        sleepFadeController.cancel()
    }

    fun shutdown() {
        sleepFadeController.cancel()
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
        },
        activeModeCode = if (incoming.activeModeCode != previous.activeModeCode) {
            incoming.activeModeCode
        } else {
            current.activeModeCode
        },
        modeSpeed = if (incoming.modeSpeed != previous.modeSpeed) {
            incoming.modeSpeed
        } else {
            current.modeSpeed
        },
        isModeReverse = if (incoming.isModeReverse != previous.isModeReverse) {
            incoming.isModeReverse
        } else {
            current.isModeReverse
        },
        isModePlaying = if (incoming.isModePlaying != previous.isModePlaying) {
            incoming.isModePlaying
        } else {
            current.isModePlaying
        },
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

    private fun ScheduleEntity.toScheduleItem(): ScheduleItem = ScheduleItem(
        id = id,
        hour = hour,
        minute = minute,
        actionCode = actionCode,
        daysBitmask = daysBitmask,
        isEnabled = isEnabled,
    )

    private fun ScheduleItem.toEntity(): ScheduleEntity = ScheduleEntity(
        id = id,
        hour = hour,
        minute = minute,
        actionCode = actionCode,
        daysBitmask = daysBitmask,
        isEnabled = isEnabled,
    )

    companion object {
        private const val MAX_HEX_LOG_ENTRIES = 50
        private const val MAX_PENDING_LABELS = 64
        private const val DEFAULT_PIXEL_COUNT = 200

        @Volatile
        private var instance: LedRepository? = null

        fun getInstance(context: Context): LedRepository =
            instance ?: synchronized(this) {
                instance ?: LedRepository(context.applicationContext).also { instance = it }
            }
    }
}
