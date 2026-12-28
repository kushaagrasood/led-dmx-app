package com.kushaagra.leddmx.ble

import android.content.Context
import android.os.SystemClock
import com.kushaagra.leddmx.data.ActiveLightSource
import com.kushaagra.leddmx.data.AppColorScheme
import com.kushaagra.leddmx.data.BeatPalette
import com.kushaagra.leddmx.data.BleConnectionState
import com.kushaagra.leddmx.data.DEFAULT_SWATCHES
import com.kushaagra.leddmx.data.DefaultQuickScenes
import com.kushaagra.leddmx.data.HexDirection
import com.kushaagra.leddmx.data.HexLogEntry
import com.kushaagra.leddmx.data.MAX_HARDWARE_SCHEDULES
import com.kushaagra.leddmx.data.MAX_SLEEP_MINUTES
import com.kushaagra.leddmx.data.MIN_SLEEP_MINUTES
import com.kushaagra.leddmx.data.ModeCatalog
import com.kushaagra.leddmx.data.NowPlayingTrack
import com.kushaagra.leddmx.data.QuickScene
import com.kushaagra.leddmx.data.RgbColor
import com.kushaagra.leddmx.data.RgbOrder
import com.kushaagra.leddmx.data.ScannedStrip
import com.kushaagra.leddmx.data.SceneTargetType
import com.kushaagra.leddmx.data.ScheduleAlertEvent
import com.kushaagra.leddmx.data.ScheduleItem
import com.kushaagra.leddmx.data.SleepDuration
import com.kushaagra.leddmx.data.StripMicEqMode
import com.kushaagra.leddmx.data.StripPreferences
import com.kushaagra.leddmx.data.StripPreferencesStore
import com.kushaagra.leddmx.data.StripState
import com.kushaagra.leddmx.data.SyncSource
import com.kushaagra.leddmx.data.SyncState
import com.kushaagra.leddmx.data.WeekdayMask
import com.kushaagra.leddmx.data.db.FavoriteModeEntity
import com.kushaagra.leddmx.data.db.LedDmxDatabase
import com.kushaagra.leddmx.data.db.QuickSceneEntity
import com.kushaagra.leddmx.data.db.ScheduleEntity
import com.kushaagra.leddmx.engine.BeatColorAnalyzer
import com.kushaagra.leddmx.engine.hasSignificantColorDelta
import com.kushaagra.leddmx.service.AppForegroundTracker
import com.kushaagra.leddmx.service.LedControlService
import com.kushaagra.leddmx.service.NowPlayingListenerService
import com.kushaagra.leddmx.service.ScheduleAlarmScheduler
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

internal fun buildPowerOnCommands(restoreFullBrightness: Boolean): List<Pair<ByteArray, String>> =
    if (restoreFullBrightness) {
        listOf(
            LedDmxProtocol.power(true) to "Power ON",
            LedDmxProtocol.brightness(LedDmxProtocol.MAX_BRIGHTNESS) to "Post-Sleep Restore Brightness 100%",
        )
    } else {
        listOf(LedDmxProtocol.power(true) to "Power ON")
    }

internal fun canStartSleepFade(isPowerOn: Boolean): Boolean = isPowerOn

internal fun startSleepFadeIfPoweredOn(
    isPowerOn: Boolean,
    minutes: Int,
    currentBrightness: Int,
    sleepFadeController: SleepFadeController,
    onStarted: () -> Unit = {},
): Boolean {
    if (!canStartSleepFade(isPowerOn)) return false
    val clampedMinutes = minutes.coerceIn(MIN_SLEEP_MINUTES, MAX_SLEEP_MINUTES)
    val clampedBrightness = currentBrightness.coerceIn(
        LedDmxProtocol.MIN_BRIGHTNESS,
        LedDmxProtocol.MAX_BRIGHTNESS,
    )
    sleepFadeController.start(clampedMinutes, clampedBrightness)
    onStarted()
    return true
}

class LedRepository private constructor(context: Context) {

    private val appContext: Context = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val preferencesStore = StripPreferencesStore(appContext)
    private val database = LedDmxDatabase.getInstance(appContext)
    private val favoriteModeDao = database.favoriteModeDao()
    private val scheduleDao = database.scheduleDao()
    private val quickSceneDao = database.quickSceneDao()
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

    private val beatAnalyzerLock = Any()
    private val beatAnalyzer = BeatColorAnalyzer()

    @Volatile
    private var lastStreamedColor: RgbColor? = null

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
            stopActiveSoftwareSync(resetStripMic = true)
            updatePreferencesInMemory {
                it.copy(
                    isPowerOn = false,
                    restoreFullBrightnessOnPowerOn = true,
                )
            }
            scope.launch {
                preferencesStore.completeSleepPowerOff()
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

    private val _state = MutableStateFlow(
        StripState(
            canScheduleExactAlarms = ScheduleAlarmScheduler.canScheduleExactAlarms(appContext),
            syncState = SyncState(
                isNotificationAccessGranted = NowPlayingListenerService.isNotificationAccessGranted(appContext)
            )
        )
    )
    val state: StateFlow<StripState> = _state.asStateFlow()

    private val _scheduleAlerts = MutableSharedFlow<ScheduleAlertEvent>(extraBufferCapacity = 8)
    val scheduleAlerts: SharedFlow<ScheduleAlertEvent> = _scheduleAlerts.asSharedFlow()

    val isScanning: StateFlow<Boolean> = scanner.isScanning
    val scannedDevices: StateFlow<List<ScannedStrip>> = scanner.scannedDevices
    val scanError: StateFlow<String?> = scanner.scanError

    init {
        AppForegroundTracker.install()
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
                    stopActiveSoftwareSync(resetStripMic = true)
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
                val items = entities.map { it.toScheduleItem() }
                _state.update { current -> current.copy(schedules = items) }
                ScheduleAlarmScheduler.syncAll(appContext, items)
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
        scope.launch {
            val prefs = preferencesStore.preferences.first()
            if (!prefs.quickScenesSeeded) {
                if (quickSceneDao.count() == 0) {
                    quickSceneDao.insertAll(DefaultQuickScenes.map { it.toEntity() })
                }
                preferencesStore.setQuickScenesSeeded(true)
            }
            quickSceneDao.observeAll().collect { entities ->
                _state.update { current ->
                    current.copy(quickScenes = entities.map { it.toQuickScene() })
                }
            }
        }
        scope.launch {
            while (true) {
                delay(SCHEDULE_WATCHER_INTERVAL_MS.milliseconds)
                if (!AppForegroundTracker.isInForeground) continue
                val now = LocalDateTime.now()
                val schedules = _state.value.schedules
                for (schedule in schedules) {
                    if (!ScheduleAlarmScheduler.isScheduleDueAt(schedule, now)) continue
                    val occurrenceKey = ScheduleAlarmScheduler.computeOccurrenceKey(
                        date = now.toLocalDate(),
                        hour = schedule.hour,
                        minute = schedule.minute,
                    )
                    if (!ScheduleAlarmScheduler.tryClaimTrigger(appContext, schedule.id, occurrenceKey)) {
                        continue
                    }
                    val timeLabel = ScheduleAlarmScheduler.formatTimeLabel(schedule.hour, schedule.minute)
                    val actionLabel = ScheduleAlarmScheduler.formatActionLabel(schedule.actionCode)
                    emitScheduleAlert(
                        ScheduleAlertEvent(
                            scheduleId = schedule.id,
                            timeLabel = timeLabel,
                            actionLabel = actionLabel,
                            message = "$timeLabel · $actionLabel",
                        )
                    )
                    if ((schedule.daysBitmask and WeekdayMask.EVERY_DAY) == 0) {
                        scheduleDao.setEnabled(schedule.id, false)
                    }
                }
            }
        }
    }

    fun autoConnectLastDevice() {
        scope.launch {
            val prefs = preferencesStore.preferences.first()
            if (prefs.deviceMac.isBlank()) return@launch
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
        stopActiveSoftwareSync(resetStripMic = true)
        commandQueue.clearPendingStream()
        gattClient.disconnect()
    }

    suspend fun hasPairedStrip(): Boolean =
        preferencesStore.preferences.first().deviceMac.isNotBlank()

    suspend fun togglePowerFromTile(): Boolean {
        val persistedPrefs = preferencesStore.preferences.first()
        if (persistedPrefs.deviceMac.isBlank()) return false

        if (_state.value.connectionState !is BleConnectionState.Connected) {
            val previousState = gattClient.connectionState.value
            gattClient.connect(persistedPrefs.deviceMac, persistedPrefs.deviceName)
            val settled = withTimeoutOrNull(TILE_CONNECT_TIMEOUT_MS.milliseconds) {
                gattClient.connectionState.first { next ->
                    next is BleConnectionState.Connected ||
                        (next is BleConnectionState.Error && next !== previousState)
                }
            }
            if (settled !is BleConnectionState.Connected) {
                return false
            }
        }

        val nextPower = !persistedPrefs.isPowerOn
        val shouldRestore100 = nextPower && (
            persistedPrefs.restoreFullBrightnessOnPowerOn ||
                _state.value.preferences.restoreFullBrightnessOnPowerOn
            )
        if (shouldRestore100) {
            updatePreferencesInMemory {
                it.copy(
                    isPowerOn = true,
                    brightness = LedDmxProtocol.MAX_BRIGHTNESS,
                    restoreFullBrightnessOnPowerOn = false,
                )
            }
            preferencesStore.wakePowerOnWithFullBrightness()
            for ((frame, label) in buildPowerOnCommands(true)) {
                enqueueCritical(bytes = frame, label = label)
            }
            delay(TILE_QUEUE_FLUSH_RESTORE_DELAY_MS.milliseconds)
        } else {
            setPower(nextPower)
            delay(TILE_QUEUE_FLUSH_DELAY_MS.milliseconds)
        }
        return true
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
            stopActiveSoftwareSync(resetStripMic = true)
            updatePreferencesInMemory {
                it.copy(
                    isPowerOn = false,
                    restoreFullBrightnessOnPowerOn = false,
                )
            }
            scope.launch {
                preferencesStore.setPowerOffAndClearRestore()
            }
            enqueueCritical(
                bytes = LedDmxProtocol.power(false),
                label = "Power OFF"
            )
            return
        }

        val shouldRestore100 = _state.value.preferences.restoreFullBrightnessOnPowerOn
        if (shouldRestore100) {
            updatePreferencesInMemory {
                it.copy(
                    isPowerOn = true,
                    brightness = LedDmxProtocol.MAX_BRIGHTNESS,
                    restoreFullBrightnessOnPowerOn = false,
                )
            }
            scope.launch {
                preferencesStore.wakePowerOnWithFullBrightness()
            }
        } else {
            updatePreferencesInMemory { it.copy(isPowerOn = true) }
            scope.launch {
                preferencesStore.setPowerOn(true)
            }
        }
        for ((frame, label) in buildPowerOnCommands(shouldRestore100)) {
            enqueueCritical(bytes = frame, label = label)
        }
    }

    fun setRgb(color: RgbColor, persist: Boolean = false) {
        stopActiveSoftwareSync(resetStripMic = true)
        val clamped = color.clamped()
        val sourceChanged = _state.value.preferences.activeLightSource != ActiveLightSource.SOLID_COLOR
        updatePreferencesInMemory {
            it.copy(
                color = clamped,
                activeLightSource = ActiveLightSource.SOLID_COLOR,
            )
        }
        if (persist) {
            scope.launch {
                preferencesStore.setColor(clamped)
                preferencesStore.setActiveLightSource(ActiveLightSource.SOLID_COLOR)
            }
        } else if (sourceChanged) {
            scope.launch {
                preferencesStore.setActiveLightSource(ActiveLightSource.SOLID_COLOR)
            }
        }
        enqueueStream(
            bytes = LedDmxProtocol.staticRgb(clamped),
            label = "RGB ${clamped.toHex()}"
        )
    }

    fun setKelvin(kelvin: Int, persist: Boolean = false) {
        stopActiveSoftwareSync(resetStripMic = true)
        val clampedKelvin = kelvin.coerceIn(LedDmxProtocol.MIN_KELVIN, LedDmxProtocol.MAX_KELVIN)
        val rgb = LedDmxProtocol.kelvinToRgb(clampedKelvin)
        val sourceChanged = _state.value.preferences.activeLightSource != ActiveLightSource.SOLID_COLOR
        updatePreferencesInMemory {
            it.copy(
                kelvin = clampedKelvin,
                color = rgb,
                activeLightSource = ActiveLightSource.SOLID_COLOR,
            )
        }
        if (persist) {
            scope.launch {
                preferencesStore.setKelvinAndColor(clampedKelvin, rgb)
                preferencesStore.setActiveLightSource(ActiveLightSource.SOLID_COLOR)
            }
        } else if (sourceChanged) {
            scope.launch {
                preferencesStore.setActiveLightSource(ActiveLightSource.SOLID_COLOR)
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
        val wasRestorePending = _state.value.preferences.restoreFullBrightnessOnPowerOn
        updatePreferencesInMemory {
            it.copy(
                brightness = clamped,
                restoreFullBrightnessOnPowerOn = false,
            )
        }
        if (persist) {
            scope.launch {
                preferencesStore.setBrightness(clamped)
            }
        } else if (wasRestorePending) {
            scope.launch {
                preferencesStore.setRestoreFullBrightnessOnPowerOn(false)
            }
        }
        enqueueStream(
            bytes = LedDmxProtocol.brightness(clamped),
            label = "Brightness $clamped%"
        )
    }

    fun applyQuickScene(scene: QuickScene) {
        sleepFadeController.cancel()
        stopActiveSoftwareSync(resetStripMic = true)
        val clampedBrightness = scene.brightness.coerceIn(
            LedDmxProtocol.MIN_BRIGHTNESS,
            LedDmxProtocol.MAX_BRIGHTNESS
        )
        val clampedKelvin = scene.kelvin?.coerceIn(
            LedDmxProtocol.MIN_KELVIN,
            LedDmxProtocol.MAX_KELVIN
        )
        val resolvedColor = if (scene.targetType == SceneTargetType.KELVIN && clampedKelvin != null) {
            LedDmxProtocol.kelvinToRgb(clampedKelvin)
        } else {
            scene.color.clamped()
        }
        val clampedModeCode = scene.modeCode?.coerceIn(0, 255)
        val clampedSpeed = scene.modeSpeed.coerceIn(0, 100)
        val dmxModeCode = if (scene.targetType == SceneTargetType.DMX_MODE) clampedModeCode else null
        val targetSource = if (scene.targetType == SceneTargetType.DMX_MODE) {
            ActiveLightSource.DMX_MODE
        } else {
            ActiveLightSource.SOLID_COLOR
        }
        val wasOff = !_state.value.preferences.isPowerOn

        updatePreferencesInMemory { current ->
            current.copy(
                isPowerOn = true,
                restoreFullBrightnessOnPowerOn = false,
                color = resolvedColor,
                brightness = clampedBrightness,
                kelvin = clampedKelvin ?: current.kelvin,
                activeLightSource = targetSource,
                activeModeCode = dmxModeCode ?: current.activeModeCode,
                modeSpeed = if (dmxModeCode != null) clampedSpeed else current.modeSpeed,
                isModePlaying = if (dmxModeCode != null) true else current.isModePlaying,
            )
        }
        scope.launch {
            preferencesStore.applyQuickScene(scene)
        }

        commandQueue.clearPendingStream()
        if (wasOff) {
            enqueueCritical(LedDmxProtocol.power(true), "Scene ${scene.label} Power ON")
        }
        if (dmxModeCode != null) {
            enqueueCritical(
                LedDmxProtocol.mode(dmxModeCode),
                "Scene ${scene.label} Mode #$dmxModeCode"
            )
            enqueueCritical(
                LedDmxProtocol.modeSpeed(clampedSpeed),
                "Scene ${scene.label} Speed $clampedSpeed%"
            )
            enqueueCritical(
                LedDmxProtocol.brightness(clampedBrightness),
                "Scene ${scene.label} $clampedBrightness%"
            )
        } else {
            enqueueCritical(
                LedDmxProtocol.staticRgb(resolvedColor),
                "Scene ${scene.label} RGB"
            )
            enqueueCritical(
                LedDmxProtocol.brightness(clampedBrightness),
                "Scene ${scene.label} $clampedBrightness%"
            )
        }
    }

    fun saveQuickScene(scene: QuickScene) {
        val trimmedLabel = scene.label.trim()
        if (trimmedLabel.isEmpty()) return
        val clampedBrightness = scene.brightness.coerceIn(
            LedDmxProtocol.MIN_BRIGHTNESS,
            LedDmxProtocol.MAX_BRIGHTNESS,
        )
        val clampedSpeed = scene.modeSpeed.coerceIn(0, 100)
        val clampedKelvin = scene.kelvin?.coerceIn(
            LedDmxProtocol.MIN_KELVIN,
            LedDmxProtocol.MAX_KELVIN,
        )
        val resolvedColor = if (scene.targetType == SceneTargetType.KELVIN && clampedKelvin != null) {
            LedDmxProtocol.kelvinToRgb(clampedKelvin)
        } else {
            scene.color.clamped()
        }
        val clampedModeCode = if (scene.targetType == SceneTargetType.DMX_MODE) {
            scene.modeCode?.coerceIn(0, 255)
        } else {
            null
        }
        scope.launch {
            val sortOrder = if (scene.id == 0L) {
                quickSceneDao.maxSortOrder() + 1
            } else {
                scene.sortOrder
            }
            quickSceneDao.upsert(
                scene.copy(
                    label = trimmedLabel,
                    color = resolvedColor,
                    brightness = clampedBrightness,
                    kelvin = clampedKelvin,
                    modeCode = clampedModeCode,
                    modeSpeed = clampedSpeed,
                    sortOrder = sortOrder,
                ).toEntity()
            )
        }
    }

    fun deleteQuickScene(id: Long) {
        if (id <= 0L) return
        scope.launch {
            quickSceneDao.deleteById(id)
        }
    }

    fun resetQuickScenesToDefaults() {
        scope.launch {
            quickSceneDao.replaceAll(DefaultQuickScenes.map { it.toEntity() })
            preferencesStore.setQuickScenesSeeded(true)
        }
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

    fun resetCustomSwatchesToDefaults() {
        updatePreferencesInMemory { it.copy(customSwatches = DEFAULT_SWATCHES) }
        scope.launch {
            preferencesStore.resetCustomSwatchesToDefaults()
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
        stopActiveSoftwareSync(resetStripMic = true)
        val clampedCode = modeCode.coerceIn(0, 255)
        val currentPrefs = _state.value.preferences
        val wasOff = !currentPrefs.isPowerOn
        val shouldRestore100 = wasOff && currentPrefs.restoreFullBrightnessOnPowerOn
        updatePreferencesInMemory { current ->
            current.copy(
                isPowerOn = true,
                brightness = if (shouldRestore100) LedDmxProtocol.MAX_BRIGHTNESS else current.brightness,
                restoreFullBrightnessOnPowerOn = if (shouldRestore100) false else current.restoreFullBrightnessOnPowerOn,
                activeModeCode = clampedCode,
                isModePlaying = true,
                activeLightSource = ActiveLightSource.DMX_MODE,
            )
        }
        scope.launch {
            if (shouldRestore100) {
                preferencesStore.wakePowerOnWithFullBrightness()
            } else if (wasOff) {
                preferencesStore.setPowerOn(true)
            }
            preferencesStore.setActiveModeAndPlaying(clampedCode, true)
            preferencesStore.setActiveLightSource(ActiveLightSource.DMX_MODE)
        }
        if (wasOff) {
            enqueuePowerOnFor("Mode Power ON", shouldRestore100)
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

    fun activateStripMic(
        mode: StripMicEqMode = _state.value.preferences.stripMicEqMode,
        @Suppress("UNUSED_PARAMETER") isMusicChannel: Boolean = false,
    ) {
        stopActiveSoftwareSync(resetStripMic = false)
        val currentPrefs = _state.value.preferences
        val wasOff = !currentPrefs.isPowerOn
        val shouldRestore100 = wasOff && currentPrefs.restoreFullBrightnessOnPowerOn
        val sensitivity = currentPrefs.stripMicSensitivity.coerceIn(0, 100)

        _state.update { current ->
            current.copy(
                preferences = current.preferences.copy(
                    isPowerOn = true,
                    brightness = if (shouldRestore100) LedDmxProtocol.MAX_BRIGHTNESS else current.preferences.brightness,
                    restoreFullBrightnessOnPowerOn = if (shouldRestore100) false else current.preferences.restoreFullBrightnessOnPowerOn,
                    stripMicEqMode = mode,
                    stripMicMusicChannel = false,
                    activeLightSource = ActiveLightSource.STRIP_MIC,
                ),
                syncState = current.syncState.copy(
                    activeSource = SyncSource.STRIP_MIC,
                    spectrumBands = ZERO_BANDS,
                    bpm = 0,
                    isBeatActive = false,
                    micSampleRateHz = 0,
                    micError = null,
                ),
            )
        }
        scope.launch {
            if (shouldRestore100) {
                preferencesStore.wakePowerOnWithFullBrightness()
            } else if (wasOff) {
                preferencesStore.setPowerOn(true)
            }
            preferencesStore.setStripMicEqMode(mode)
            preferencesStore.setStripMicMusicChannel(false)
            preferencesStore.setActiveLightSource(ActiveLightSource.STRIP_MIC)
        }

        if (wasOff) {
            enqueuePowerOnFor("Strip Mic Power ON", shouldRestore100)
        }
        enqueueCritical(
            bytes = LedDmxProtocol.micEq(mode.code, isMusicChannel = false),
            label = "Strip Mic ${mode.title} (ch0)",
        )
        enqueueCritical(
            bytes = LedDmxProtocol.micSensitivity(sensitivity, isMusicChannel = false),
            label = "Strip Mic Sens $sensitivity%",
        )
    }

    fun setStripMicSensitivity(
        sensitivity: Int,
        @Suppress("UNUSED_PARAMETER") isMusicChannel: Boolean = false,
        persist: Boolean = false,
    ) {
        val clamped = sensitivity.coerceIn(0, 100)
        updatePreferencesInMemory { current ->
            current.copy(
                stripMicSensitivity = clamped,
                stripMicMusicChannel = false,
            )
        }
        if (persist) {
            scope.launch {
                preferencesStore.setStripMicSensitivity(clamped)
                preferencesStore.setStripMicMusicChannel(false)
            }
        }
        enqueueStream(
            bytes = LedDmxProtocol.micSensitivity(clamped, isMusicChannel = false),
            label = "Strip Mic Sens $clamped%",
        )
    }

    fun exitStripMicToStaticRgb() {
        stopActiveSoftwareSync(resetStripMic = true)
        updatePreferencesInMemory { it.copy(activeLightSource = ActiveLightSource.SOLID_COLOR) }
        scope.launch {
            preferencesStore.setActiveLightSource(ActiveLightSource.SOLID_COLOR)
        }
        val color = _state.value.preferences.color.clamped()
        enqueueCritical(
            bytes = LedDmxProtocol.staticRgb(color),
            label = "Exit Mic RGB ${color.toHex()}",
        )
    }

    fun exitStripMicToDmxMode() {
        stopActiveSoftwareSync(resetStripMic = true)
        updatePreferencesInMemory { it.copy(activeLightSource = ActiveLightSource.DMX_MODE) }
        scope.launch {
            preferencesStore.setActiveLightSource(ActiveLightSource.DMX_MODE)
        }
        val modeCode = _state.value.preferences.activeModeCode.coerceIn(0, 255)
        val modeLabel = ModeCatalog.findByCode(modeCode)?.badgeLabel ?: "#$modeCode"
        enqueueCritical(
            bytes = LedDmxProtocol.mode(modeCode),
            label = "Exit Mic Mode $modeLabel",
        )
    }

    fun startPhoneMicSync() {
        synchronized(beatAnalyzerLock) { beatAnalyzer.reset() }
        lastStreamedColor = null
        commandQueue.clearPendingStream()

        val currentPrefs = _state.value.preferences
        val wasOff = !currentPrefs.isPowerOn
        val shouldRestore100 = wasOff && currentPrefs.restoreFullBrightnessOnPowerOn
        _state.update { current ->
            current.copy(
                preferences = current.preferences.copy(
                    isPowerOn = if (wasOff) true else current.preferences.isPowerOn,
                    brightness = if (shouldRestore100) LedDmxProtocol.MAX_BRIGHTNESS else current.preferences.brightness,
                    restoreFullBrightnessOnPowerOn = if (shouldRestore100) false else current.preferences.restoreFullBrightnessOnPowerOn,
                    activeLightSource = ActiveLightSource.PHONE_MIC,
                ),
                syncState = current.syncState.copy(
                    activeSource = SyncSource.PHONE_MIC,
                    spectrumBands = ZERO_BANDS,
                    bpm = 0,
                    isBeatActive = false,
                    micSampleRateHz = 0,
                    micError = null,
                ),
            )
        }
        scope.launch {
            if (shouldRestore100) {
                preferencesStore.wakePowerOnWithFullBrightness()
            } else if (wasOff) {
                preferencesStore.setPowerOn(true)
            }
            preferencesStore.setActiveLightSource(ActiveLightSource.PHONE_MIC)
        }
        if (wasOff) {
            enqueuePowerOnFor("Phone Mic Power ON", shouldRestore100)
        }
        LedControlService.ensureRunning(appContext)
    }

    fun stopPhoneMicSync() {
        synchronized(beatAnalyzerLock) { beatAnalyzer.reset() }
        lastStreamedColor = null
        commandQueue.clearPendingStream()
        _state.update { current ->
            if (current.syncState.activeSource == SyncSource.PHONE_MIC) {
                current.copy(
                    syncState = current.syncState.copy(
                        activeSource = SyncSource.NONE,
                        spectrumBands = ZERO_BANDS,
                        bpm = 0,
                        isBeatActive = false,
                        micSampleRateHz = 0,
                    )
                )
            } else {
                current
            }
        }
    }

    fun setBeatPalette(palette: BeatPalette) {
        updatePreferencesInMemory { it.copy(beatPalette = palette) }
        scope.launch {
            preferencesStore.setBeatPalette(palette)
        }
    }

    fun setBeatReactivity(reactivity: Int, persist: Boolean = false) {
        val clamped = reactivity.coerceIn(0, 100)
        updatePreferencesInMemory { it.copy(beatReactivity = clamped) }
        if (persist) {
            scope.launch {
                preferencesStore.setBeatReactivity(clamped)
            }
        }
    }

    fun setNowPlayingSyncEnabled(enabled: Boolean) {
        if (!enabled) {
            lastStreamedColor = null
            commandQueue.clearPendingStream()
            _state.update { current ->
                if (current.syncState.activeSource == SyncSource.NOW_PLAYING) {
                    current.copy(
                        syncState = current.syncState.copy(activeSource = SyncSource.NONE)
                    )
                } else {
                    current
                }
            }
            return
        }

        synchronized(beatAnalyzerLock) { beatAnalyzer.reset() }
        lastStreamedColor = null
        commandQueue.clearPendingStream()

        val accessGranted = NowPlayingListenerService.isNotificationAccessGranted(appContext)
        val currentPrefs = _state.value.preferences
        val wasOff = !currentPrefs.isPowerOn
        val shouldRestore100 = wasOff && currentPrefs.restoreFullBrightnessOnPowerOn
        _state.update { current ->
            current.copy(
                preferences = current.preferences.copy(
                    isPowerOn = if (wasOff) true else current.preferences.isPowerOn,
                    brightness = if (shouldRestore100) LedDmxProtocol.MAX_BRIGHTNESS else current.preferences.brightness,
                    restoreFullBrightnessOnPowerOn = if (shouldRestore100) false else current.preferences.restoreFullBrightnessOnPowerOn,
                    activeLightSource = ActiveLightSource.NOW_PLAYING,
                ),
                syncState = current.syncState.copy(
                    activeSource = SyncSource.NOW_PLAYING,
                    spectrumBands = ZERO_BANDS,
                    bpm = 0,
                    isBeatActive = false,
                    micSampleRateHz = 0,
                    micError = null,
                    isNotificationAccessGranted = accessGranted,
                ),
            )
        }
        scope.launch {
            if (shouldRestore100) {
                preferencesStore.wakePowerOnWithFullBrightness()
            } else if (wasOff) {
                preferencesStore.setPowerOn(true)
            }
            preferencesStore.setActiveLightSource(ActiveLightSource.NOW_PLAYING)
        }
        if (wasOff) {
            enqueuePowerOnFor("Now Playing Power ON", shouldRestore100)
        }

        val currentTrack = _state.value.syncState.nowPlayingTrack
        val primary = currentTrack?.takeIf { it.isPlaying }?.primaryColor
        if (primary != null && hasSignificantColorDelta(lastStreamedColor, primary, COLOR_DELTA_THRESHOLD)) {
            lastStreamedColor = primary
            enqueueStream(
                bytes = LedDmxProtocol.staticRgb(primary),
                label = "Now Playing ${primary.toHex()}",
            )
        }
    }

    fun refreshNotificationAccessState() {
        val granted = NowPlayingListenerService.isNotificationAccessGranted(appContext)
        _state.update { current ->
            current.copy(syncState = current.syncState.copy(isNotificationAccessGranted = granted))
        }
    }

    internal fun onNowPlayingTrackUpdated(track: NowPlayingTrack?) {
        _state.update { current ->
            current.copy(syncState = current.syncState.copy(nowPlayingTrack = track))
        }
        val snapshot = _state.value
        if (snapshot.syncState.activeSource == SyncSource.NOW_PLAYING &&
            track?.isPlaying == true &&
            snapshot.preferences.isPowerOn
        ) {
            val primary = track.primaryColor ?: return
            if (hasSignificantColorDelta(lastStreamedColor, primary, COLOR_DELTA_THRESHOLD)) {
                lastStreamedColor = primary
                enqueueStream(
                    bytes = LedDmxProtocol.staticRgb(primary),
                    label = "Now Playing ${primary.toHex()}",
                )
            }
        }
    }

    internal fun onPhoneMicStarted(sampleRateHz: Int) {
        _state.update { current ->
            current.copy(
                syncState = current.syncState.copy(
                    micSampleRateHz = sampleRateHz,
                    micError = null,
                )
            )
        }
    }

    internal fun onPhoneMicFrame(pcm: ShortArray, sampleRateHz: Int, nowMs: Long) {
        val snapshot = _state.value
        if (snapshot.syncState.activeSource != SyncSource.PHONE_MIC) return

        val prefs = snapshot.preferences
        val result = synchronized(beatAnalyzerLock) {
            beatAnalyzer.analyze(
                pcm = pcm,
                sampleRateHz = sampleRateHz,
                palette = prefs.beatPalette,
                reactivity = prefs.beatReactivity,
                nowMs = nowMs,
            )
        }

        _state.update { current ->
            if (current.syncState.activeSource != SyncSource.PHONE_MIC) {
                current
            } else {
                current.copy(
                    syncState = current.syncState.copy(
                        spectrumBands = result.bands,
                        bpm = result.bpm,
                        isBeatActive = result.isBeat,
                    )
                )
            }
        }

        val outputColor = result.outputColor
        if (!result.isSilent &&
            outputColor != null &&
            prefs.isPowerOn &&
            hasSignificantColorDelta(lastStreamedColor, outputColor, COLOR_DELTA_THRESHOLD)
        ) {
            lastStreamedColor = outputColor
            enqueueStream(
                bytes = LedDmxProtocol.staticRgb(outputColor),
                label = "Mic Beat ${outputColor.toHex()}",
            )
        }
    }

    internal fun onPhoneMicError(message: String) {
        synchronized(beatAnalyzerLock) { beatAnalyzer.reset() }
        lastStreamedColor = null
        commandQueue.clearPendingStream()
        _state.update { current ->
            current.copy(
                syncState = current.syncState.copy(
                    activeSource = if (current.syncState.activeSource == SyncSource.PHONE_MIC) {
                        SyncSource.NONE
                    } else {
                        current.syncState.activeSource
                    },
                    spectrumBands = ZERO_BANDS,
                    bpm = 0,
                    isBeatActive = false,
                    micSampleRateHz = 0,
                    micError = message,
                )
            )
        }
    }

    fun setScheduleAlertsEnabled(enabled: Boolean) {
        updatePreferencesInMemory { it.copy(scheduleAlertsEnabled = enabled) }
        scope.launch {
            preferencesStore.setScheduleAlertsEnabled(enabled)
        }
    }

    internal fun emitScheduleAlert(event: ScheduleAlertEvent) {
        _scheduleAlerts.tryEmit(event)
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
        stopActiveSoftwareSync(resetStripMic = true)
        val clamped = color.clamped()
        val currentPrefs = _state.value.preferences
        val wasOff = !currentPrefs.isPowerOn
        val shouldRestore100 = wasOff && currentPrefs.restoreFullBrightnessOnPowerOn
        if (wasOff) {
            updatePreferencesInMemory {
                it.copy(
                    isPowerOn = true,
                    brightness = if (shouldRestore100) LedDmxProtocol.MAX_BRIGHTNESS else it.brightness,
                    restoreFullBrightnessOnPowerOn = if (shouldRestore100) false else it.restoreFullBrightnessOnPowerOn,
                )
            }
            if (shouldRestore100) {
                scope.launch { preferencesStore.wakePowerOnWithFullBrightness() }
            }
            enqueuePowerOnFor("Calibration Power ON", shouldRestore100)
        }
        enqueueCritical(
            bytes = LedDmxProtocol.staticRgb(clamped),
            label = "Calibrate $label ${clamped.toHex()}",
        )
    }

    private fun enqueuePowerOnFor(label: String, restoreFullBrightness: Boolean) {
        val commands = buildPowerOnCommands(restoreFullBrightness)
        commands.forEachIndexed { index, (bytes, defaultLabel) ->
            enqueueCritical(bytes, if (index == 0) label else defaultLabel)
        }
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
        startSleepTimerMinutes(duration.minutes)
    }

    fun startSleepTimerMinutes(minutes: Int) {
        val prefs = _state.value.preferences
        if (!canStartSleepFade(prefs.isPowerOn)) return
        startSleepFadeIfPoweredOn(
            isPowerOn = prefs.isPowerOn,
            minutes = minutes,
            currentBrightness = prefs.brightness,
            sleepFadeController = sleepFadeController,
            onStarted = { LedControlService.ensureRunning(appContext) },
        )
    }

    fun cancelSleepTimer() {
        sleepFadeController.cancel()
        if (_state.value.preferences.restoreFullBrightnessOnPowerOn) {
            updatePreferencesInMemory { it.copy(restoreFullBrightnessOnPowerOn = false) }
            scope.launch {
                preferencesStore.setRestoreFullBrightnessOnPowerOn(false)
            }
        }
    }

    fun refreshExactAlarmPermissionState() {
        val allowed = ScheduleAlarmScheduler.canScheduleExactAlarms(appContext)
        _state.update { current -> current.copy(canScheduleExactAlarms = allowed) }
    }

    fun shutdown() {
        sleepFadeController.cancel()
        stopActiveSoftwareSync(resetStripMic = true)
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

    private fun stopActiveSoftwareSync(resetStripMic: Boolean) {
        val currentSource = _state.value.syncState.activeSource
        val shouldReset = when (currentSource) {
            SyncSource.PHONE_MIC, SyncSource.NOW_PLAYING -> true
            SyncSource.STRIP_MIC -> resetStripMic
            SyncSource.NONE -> false
        }
        if (!shouldReset) return

        synchronized(beatAnalyzerLock) { beatAnalyzer.reset() }
        lastStreamedColor = null
        commandQueue.clearPendingStream()
        _state.update { current ->
            current.copy(
                syncState = current.syncState.copy(
                    activeSource = SyncSource.NONE,
                    spectrumBands = ZERO_BANDS,
                    bpm = 0,
                    isBeatActive = false,
                    micSampleRateHz = 0,
                    micError = null,
                )
            )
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
        stripMicEqMode = if (incoming.stripMicEqMode != previous.stripMicEqMode) {
            incoming.stripMicEqMode
        } else {
            current.stripMicEqMode
        },
        stripMicMusicChannel = if (incoming.stripMicMusicChannel != previous.stripMicMusicChannel) {
            incoming.stripMicMusicChannel
        } else {
            current.stripMicMusicChannel
        },
        stripMicSensitivity = if (incoming.stripMicSensitivity != previous.stripMicSensitivity) {
            incoming.stripMicSensitivity
        } else {
            current.stripMicSensitivity
        },
        beatPalette = if (incoming.beatPalette != previous.beatPalette) {
            incoming.beatPalette
        } else {
            current.beatPalette
        },
        beatReactivity = if (incoming.beatReactivity != previous.beatReactivity) {
            incoming.beatReactivity
        } else {
            current.beatReactivity
        },
        scheduleAlertsEnabled = if (incoming.scheduleAlertsEnabled != previous.scheduleAlertsEnabled) {
            incoming.scheduleAlertsEnabled
        } else {
            current.scheduleAlertsEnabled
        },
        activeLightSource = if (incoming.activeLightSource != previous.activeLightSource) {
            incoming.activeLightSource
        } else {
            current.activeLightSource
        },
        restoreFullBrightnessOnPowerOn = if (incoming.restoreFullBrightnessOnPowerOn != previous.restoreFullBrightnessOnPowerOn) {
            incoming.restoreFullBrightnessOnPowerOn
        } else {
            current.restoreFullBrightnessOnPowerOn
        },
        quickScenesSeeded = if (incoming.quickScenesSeeded != previous.quickScenesSeeded) {
            incoming.quickScenesSeeded
        } else {
            current.quickScenesSeeded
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

    private fun QuickSceneEntity.toQuickScene(): QuickScene = QuickScene(
        id = id,
        label = label,
        targetType = SceneTargetType.fromId(targetType),
        color = RgbColor(colorR, colorG, colorB).clamped(),
        brightness = brightness.coerceIn(
            LedDmxProtocol.MIN_BRIGHTNESS,
            LedDmxProtocol.MAX_BRIGHTNESS,
        ),
        kelvin = kelvin?.coerceIn(LedDmxProtocol.MIN_KELVIN, LedDmxProtocol.MAX_KELVIN),
        modeCode = modeCode?.coerceIn(0, 255),
        modeSpeed = modeSpeed.coerceIn(0, 100),
        sortOrder = sortOrder,
        isBuiltIn = isBuiltIn,
    )

    private fun QuickScene.toEntity(): QuickSceneEntity = QuickSceneEntity(
        id = id,
        label = label,
        targetType = targetType.id,
        colorR = color.r.coerceIn(0, 255),
        colorG = color.g.coerceIn(0, 255),
        colorB = color.b.coerceIn(0, 255),
        brightness = brightness.coerceIn(
            LedDmxProtocol.MIN_BRIGHTNESS,
            LedDmxProtocol.MAX_BRIGHTNESS,
        ),
        kelvin = kelvin?.coerceIn(LedDmxProtocol.MIN_KELVIN, LedDmxProtocol.MAX_KELVIN),
        modeCode = modeCode?.coerceIn(0, 255),
        modeSpeed = modeSpeed.coerceIn(0, 100),
        sortOrder = sortOrder,
        isBuiltIn = isBuiltIn,
    )

    companion object {
        private const val MAX_HEX_LOG_ENTRIES = 50
        private const val MAX_PENDING_LABELS = 64
        private const val DEFAULT_PIXEL_COUNT = 200
        private const val COLOR_DELTA_THRESHOLD = 4
        private const val TILE_CONNECT_TIMEOUT_MS = 7_000L
        private const val TILE_QUEUE_FLUSH_DELAY_MS = 65L
        private const val TILE_QUEUE_FLUSH_RESTORE_DELAY_MS = 130L
        private const val SCHEDULE_WATCHER_INTERVAL_MS = 1_000L
        private val ZERO_BANDS = List(BeatColorAnalyzer.BAND_COUNT) { 0f }

        @Volatile
        private var instance: LedRepository? = null

        fun getInstance(context: Context): LedRepository =
            instance ?: synchronized(this) {
                instance ?: LedRepository(context.applicationContext).also { instance = it }
            }
    }
}
