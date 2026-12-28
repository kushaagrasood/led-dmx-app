package com.kushaagra.leddmx.ui

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.kushaagra.leddmx.ble.LedDmxProtocol
import com.kushaagra.leddmx.ble.LedRepository
import com.kushaagra.leddmx.data.AppColorScheme
import com.kushaagra.leddmx.data.BeatPalette
import com.kushaagra.leddmx.data.BleConnectionState
import com.kushaagra.leddmx.data.DEFAULT_DEVICE_NAME
import com.kushaagra.leddmx.data.DEFAULT_MAC
import com.kushaagra.leddmx.data.DefaultQuickScenes
import com.kushaagra.leddmx.data.DmxMode
import com.kushaagra.leddmx.data.HexLogEntry
import com.kushaagra.leddmx.data.MAX_SLEEP_MINUTES
import com.kushaagra.leddmx.data.MIN_SLEEP_MINUTES
import com.kushaagra.leddmx.data.ModeCatalog
import com.kushaagra.leddmx.data.ModeCategory
import com.kushaagra.leddmx.data.QuickScene
import com.kushaagra.leddmx.data.RgbColor
import com.kushaagra.leddmx.data.RgbOrder
import com.kushaagra.leddmx.data.ScannedStrip
import com.kushaagra.leddmx.data.ScheduleAlertEvent
import com.kushaagra.leddmx.data.ScheduleItem
import com.kushaagra.leddmx.data.ScheduleSyncState
import com.kushaagra.leddmx.data.SleepDuration
import com.kushaagra.leddmx.data.SleepTimerState
import com.kushaagra.leddmx.data.StripMicEqMode
import com.kushaagra.leddmx.data.StripPreferences
import com.kushaagra.leddmx.data.SyncState
import com.kushaagra.leddmx.data.SyncTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

enum class AppTab(val label: String) {
    COLOR("Color"),
    MODES("Modes"),
    SYNC("Sync"),
    SCHEDULE("Schedule"),
}

@Immutable
data class MainUiState(
    val connectionState: BleConnectionState = BleConnectionState.Disconnected,
    val preferences: StripPreferences = defaultPreferences(),
    val hexLog: List<HexLogEntry> = emptyList(),
    val isScanning: Boolean = false,
    val scannedDevices: List<ScannedStrip> = emptyList(),
    val scanError: String? = null,
    val selectedTab: AppTab = AppTab.COLOR,
    val showAllDevices: Boolean = false,
    val isDevicePickerOpen: Boolean = false,
    val isSettingsOpen: Boolean = false,
    val rawHexInput: String = "",
    val rawHexError: String? = null,
    val hasBlePermissions: Boolean = false,
    val favoriteModeCodes: Set<Int> = emptySet(),
    val modeSearchQuery: String = "",
    val selectedModeCategory: ModeCategory? = null,
    val showFavoritesOnly: Boolean = false,
    val filteredModes: List<DmxMode> = ModeCatalog.allModes,
    val quickScenes: List<QuickScene> = DefaultQuickScenes,
    val isQuickSceneEditorOpen: Boolean = false,
    val editingQuickScene: QuickScene? = null,
    val schedules: List<ScheduleItem> = emptyList(),
    val scheduleSyncState: ScheduleSyncState = ScheduleSyncState.Idle,
    val sleepTimer: SleepTimerState = SleepTimerState(),
    val isScheduleEditorOpen: Boolean = false,
    val editingSchedule: ScheduleItem? = null,
    val canScheduleExactAlarms: Boolean = true,
    val selectedSyncTab: SyncTab = SyncTab.STRIP_MIC,
    val syncState: SyncState = SyncState(),
    val hasRecordAudioPermission: Boolean = false,
    val hasPostNotificationsPermission: Boolean = false,
) {
    val visibleScannedDevices: List<ScannedStrip>
        get() = if (showAllDevices) {
            scannedDevices
        } else {
            scannedDevices.filter { it.isLedDmx }
        }
}

private fun defaultPreferences(): StripPreferences = StripPreferences(
    deviceMac = DEFAULT_MAC,
    deviceName = DEFAULT_DEVICE_NAME,
    pixelCount = 200,
    rgbOrder = RgbOrder.GRB,
    isPowerOn = false,
    color = RgbColor(220, 196, 135),
    brightness = 84,
    kelvin = 4200,
    customSwatches = emptyList(),
    colorScheme = AppColorScheme.PASTEL_CHARCOAL,
)

private data class LocalUiState(
    val selectedTab: AppTab = AppTab.COLOR,
    val showAllDevices: Boolean = false,
    val isDevicePickerOpen: Boolean = false,
    val isSettingsOpen: Boolean = false,
    val rawHexInput: String = "",
    val rawHexError: String? = null,
    val hasBlePermissions: Boolean = false,
    val modeSearchQuery: String = "",
    val selectedModeCategory: ModeCategory? = null,
    val showFavoritesOnly: Boolean = false,
    val isQuickSceneEditorOpen: Boolean = false,
    val editingQuickScene: QuickScene? = null,
    val isScheduleEditorOpen: Boolean = false,
    val editingSchedule: ScheduleItem? = null,
    val selectedSyncTab: SyncTab = SyncTab.STRIP_MIC,
    val hasRecordAudioPermission: Boolean = false,
    val hasPostNotificationsPermission: Boolean = false,
)

private data class ModeFilterInputs(
    val query: String,
    val category: ModeCategory?,
    val favoritesOnly: Boolean,
    val favoriteCodes: Set<Int>,
)

class MainViewModel(
    private val repository: LedRepository,
) : ViewModel() {

    private val localState = MutableStateFlow(LocalUiState())
    private var autoConnectAttempted = false

    val totalModesCount: Int = ModeCatalog.allModes.size
    val scheduleAlerts: SharedFlow<ScheduleAlertEvent> = repository.scheduleAlerts

    private val modeFilterInputsFlow = combine(
        localState.map {
            Triple(it.modeSearchQuery, it.selectedModeCategory, it.showFavoritesOnly)
        }.distinctUntilChanged(),
        repository.state.map { it.favoriteModeCodes }.distinctUntilChanged(),
    ) { (query, category, favoritesOnly), favoriteCodes ->
        ModeFilterInputs(
            query = query,
            category = category,
            favoritesOnly = favoritesOnly,
            favoriteCodes = favoriteCodes,
        )
    }.distinctUntilChanged()

    private val filteredModesFlow = modeFilterInputsFlow.map { inputs ->
        ModeCatalog.filterModes(
            query = inputs.query,
            category = inputs.category,
            favoritesOnly = inputs.favoritesOnly,
            favoriteCodes = inputs.favoriteCodes,
        )
    }

    val uiState: StateFlow<MainUiState> = combine(
        repository.state,
        repository.isScanning,
        repository.scannedDevices,
        combine(repository.scanError, localState, filteredModesFlow, ::Triple),
    ) { stripState, isScanning, scannedDevices, (scanError, local, filteredModes) ->
        MainUiState(
            connectionState = stripState.connectionState,
            preferences = stripState.preferences,
            hexLog = if (local.isSettingsOpen) stripState.hexLog else emptyList(),
            isScanning = isScanning,
            scannedDevices = scannedDevices,
            scanError = scanError,
            selectedTab = local.selectedTab,
            showAllDevices = local.showAllDevices,
            isDevicePickerOpen = local.isDevicePickerOpen,
            isSettingsOpen = local.isSettingsOpen,
            rawHexInput = local.rawHexInput,
            rawHexError = local.rawHexError,
            hasBlePermissions = local.hasBlePermissions,
            favoriteModeCodes = stripState.favoriteModeCodes,
            modeSearchQuery = local.modeSearchQuery,
            selectedModeCategory = local.selectedModeCategory,
            showFavoritesOnly = local.showFavoritesOnly,
            filteredModes = filteredModes,
            quickScenes = stripState.quickScenes,
            isQuickSceneEditorOpen = local.isQuickSceneEditorOpen,
            editingQuickScene = local.editingQuickScene,
            schedules = stripState.schedules,
            scheduleSyncState = stripState.scheduleSyncState,
            sleepTimer = stripState.sleepTimer,
            isScheduleEditorOpen = local.isScheduleEditorOpen,
            editingSchedule = local.editingSchedule,
            canScheduleExactAlarms = stripState.canScheduleExactAlarms,
            selectedSyncTab = local.selectedSyncTab,
            syncState = stripState.syncState,
            hasRecordAudioPermission = local.hasRecordAudioPermission,
            hasPostNotificationsPermission = local.hasPostNotificationsPermission,
        )
    }.distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = MainUiState(),
        )

    fun onPermissionsUpdated(granted: Boolean) {
        localState.update { it.copy(hasBlePermissions = granted) }
        if (granted && !autoConnectAttempted) {
            autoConnectAttempted = true
            repository.autoConnectLastDevice()
        }
    }

    fun onRecordAudioPermissionUpdated(granted: Boolean) {
        localState.update { it.copy(hasRecordAudioPermission = granted) }
    }

    fun onPostNotificationsPermissionUpdated(granted: Boolean) {
        localState.update { it.copy(hasPostNotificationsPermission = granted) }
    }

    fun refreshNotificationAccessState() {
        repository.refreshNotificationAccessState()
    }

    fun refreshExactAlarmPermissionState() {
        repository.refreshExactAlarmPermissionState()
    }

    fun selectTab(tab: AppTab) {
        localState.update { it.copy(selectedTab = tab) }
    }

    fun openDevicePicker() {
        localState.update { it.copy(isDevicePickerOpen = true) }
    }

    fun closeDevicePicker() {
        repository.stopScan()
        localState.update { it.copy(isDevicePickerOpen = false) }
    }

    fun openSettings() {
        localState.update { it.copy(isSettingsOpen = true) }
    }

    fun closeSettings() {
        localState.update { it.copy(isSettingsOpen = false) }
    }

    fun setShowAllDevices(show: Boolean) {
        localState.update { it.copy(showAllDevices = show) }
    }

    fun startScan() {
        repository.startScan()
    }

    fun stopScan() {
        repository.stopScan()
    }

    fun connectToDevice(mac: String, name: String? = null) {
        repository.stopScan()
        repository.connectToDevice(mac, name)
        localState.update { it.copy(isDevicePickerOpen = false) }
    }

    fun reconnectLastDevice() {
        val prefs = uiState.value.preferences
        if (prefs.deviceMac.isBlank()) return
        repository.connectToDevice(prefs.deviceMac, prefs.deviceName)
    }

    fun disconnect() {
        repository.disconnect()
    }

    fun togglePower() {
        repository.setPower(!uiState.value.preferences.isPowerOn)
    }

    fun setPower(on: Boolean) {
        repository.setPower(on)
    }

    fun onColorChange(color: RgbColor) {
        repository.setRgb(color.clamped(), persist = false)
    }

    fun onColorChangeFinished(color: RgbColor) {
        repository.setRgb(color.clamped(), persist = true)
    }

    fun onKelvinChange(kelvin: Int) {
        repository.setKelvin(kelvin.coerceIn(2700, 6500), persist = false)
    }

    fun onKelvinChangeFinished(kelvin: Int) {
        repository.setKelvin(kelvin.coerceIn(2700, 6500), persist = true)
    }

    fun onBrightnessChange(percent: Int) {
        repository.setBrightness(percent.coerceIn(1, 100), persist = false)
    }

    fun onBrightnessChangeFinished(percent: Int) {
        repository.setBrightness(percent.coerceIn(1, 100), persist = true)
    }

    // Quick Scenes CRUD & Apply (T-14)
    fun applyQuickScene(scene: QuickScene) {
        repository.applyQuickScene(scene)
    }

    fun openNewQuickSceneEditor() {
        localState.update { it.copy(isQuickSceneEditorOpen = true, editingQuickScene = null) }
    }

    fun openEditQuickSceneEditor(scene: QuickScene) {
        localState.update { it.copy(isQuickSceneEditorOpen = true, editingQuickScene = scene) }
    }

    fun closeQuickSceneEditor() {
        localState.update { it.copy(isQuickSceneEditorOpen = false, editingQuickScene = null) }
    }

    fun saveQuickScene(scene: QuickScene) {
        repository.saveQuickScene(scene)
        closeQuickSceneEditor()
    }

    fun deleteQuickScene(id: Long) {
        repository.deleteQuickScene(id)
        closeQuickSceneEditor()
    }

    fun resetQuickScenesToDefaults() {
        repository.resetQuickScenesToDefaults()
    }

    fun addCustomSwatch(color: RgbColor) {
        repository.addCustomSwatch(color.clamped())
    }

    fun removeCustomSwatch(color: RgbColor) {
        repository.removeCustomSwatch(color.clamped())
    }

    fun resetCustomSwatchesToDefaults() {
        repository.resetCustomSwatchesToDefaults()
    }

    // Modes Browser actions
    fun onModeSearchQueryChange(query: String) {
        localState.update { it.copy(modeSearchQuery = query) }
    }

    fun selectModeCategory(category: ModeCategory?) {
        localState.update {
            it.copy(
                selectedModeCategory = category,
                showFavoritesOnly = false,
            )
        }
    }

    fun toggleFavoritesOnly() {
        localState.update {
            val next = !it.showFavoritesOnly
            it.copy(
                showFavoritesOnly = next,
                selectedModeCategory = if (next) null else it.selectedModeCategory,
            )
        }
    }

    fun selectMode(modeCode: Int) {
        repository.selectMode(modeCode)
    }

    fun toggleFavoriteMode(modeCode: Int) {
        repository.toggleFavoriteMode(modeCode)
    }

    fun onModeSpeedChange(speed: Int) {
        repository.setModeSpeed(speed.coerceIn(0, 100), persist = false)
    }

    fun onModeSpeedChangeFinished(speed: Int) {
        repository.setModeSpeed(speed.coerceIn(0, 100), persist = true)
    }

    fun toggleModeDirection() {
        repository.setModeDirection(!uiState.value.preferences.isModeReverse)
    }

    fun toggleModePlayPause() {
        repository.setModePlaying(!uiState.value.preferences.isModePlaying)
    }

    // Calibration actions
    fun applyChipConfig(pixelCount: Int, rgbOrder: RgbOrder) {
        repository.applyChipConfig(
            pixelCount.coerceIn(LedDmxProtocol.MIN_PIXELS, LedDmxProtocol.MAX_PIXELS),
            rgbOrder,
        )
    }

    fun resetChipConfigDefaults() {
        repository.resetChipConfigDefaults()
    }

    fun sendCalibrationTestColor(color: RgbColor, label: String) {
        repository.sendCalibrationTestColor(color.clamped(), label)
    }

    // Schedules & Sleep Timer actions
    fun openNewScheduleEditor() {
        localState.update { it.copy(isScheduleEditorOpen = true, editingSchedule = null) }
    }

    fun openEditScheduleEditor(item: ScheduleItem) {
        localState.update { it.copy(isScheduleEditorOpen = true, editingSchedule = item) }
    }

    fun closeScheduleEditor() {
        localState.update { it.copy(isScheduleEditorOpen = false, editingSchedule = null) }
    }

    fun saveSchedule(item: ScheduleItem) {
        repository.saveSchedule(item)
        closeScheduleEditor()
    }

    fun deleteSchedule(id: Long) {
        repository.deleteSchedule(id)
    }

    fun setScheduleEnabled(id: Long, enabled: Boolean) {
        repository.setScheduleEnabled(id, enabled)
    }

    fun syncSchedulesToHardware() {
        repository.syncSchedulesToHardware()
    }

    fun clearHardwareTimers() {
        repository.clearHardwareTimers()
    }

    fun startSleepTimer(duration: SleepDuration) {
        repository.startSleepTimer(duration)
    }

    fun startSleepTimerMinutes(minutes: Int) {
        repository.startSleepTimerMinutes(minutes.coerceIn(MIN_SLEEP_MINUTES, MAX_SLEEP_MINUTES))
    }

    fun cancelSleepTimer() {
        repository.cancelSleepTimer()
    }

    fun setScheduleAlertsEnabled(enabled: Boolean) {
        repository.setScheduleAlertsEnabled(enabled)
    }

    // Audio & Media Sync actions (T-17: single controller onboard mic ch 0x00)
    fun selectSyncTab(tab: SyncTab) {
        localState.update { it.copy(selectedSyncTab = tab) }
    }

    fun activateStripMic(eqMode: StripMicEqMode) {
        repository.activateStripMic(eqMode)
    }

    fun onStripMicSensitivityChange(sensitivity: Int) {
        repository.setStripMicSensitivity(sensitivity.coerceIn(0, 100), persist = false)
    }

    fun onStripMicSensitivityChangeFinished(sensitivity: Int) {
        repository.setStripMicSensitivity(sensitivity.coerceIn(0, 100), persist = true)
    }

    fun exitStripMicToStaticRgb() {
        repository.exitStripMicToStaticRgb()
    }

    fun exitStripMicToDmxMode() {
        repository.exitStripMicToDmxMode()
    }

    fun startPhoneMicSync() {
        repository.startPhoneMicSync()
    }

    fun stopPhoneMicSync() {
        repository.stopPhoneMicSync()
    }

    fun selectBeatPalette(palette: BeatPalette) {
        repository.setBeatPalette(palette)
    }

    fun onBeatReactivityChange(reactivity: Int) {
        repository.setBeatReactivity(reactivity.coerceIn(0, 100), persist = false)
    }

    fun onBeatReactivityChangeFinished(reactivity: Int) {
        repository.setBeatReactivity(reactivity.coerceIn(0, 100), persist = true)
    }

    fun setNowPlayingSyncEnabled(enabled: Boolean) {
        repository.setNowPlayingSyncEnabled(enabled)
    }

    fun setColorScheme(scheme: AppColorScheme) {
        repository.setColorScheme(scheme)
    }

    fun onRawHexInputChange(input: String) {
        localState.update { it.copy(rawHexInput = input, rawHexError = null) }
    }

    fun sendRawHex(hexInput: String = localState.value.rawHexInput, label: String = "Raw Hex") {
        val result = repository.sendRawHex(hexInput, label)
        result.fold(
            onSuccess = {
                localState.update { it.copy(rawHexError = null) }
            },
            onFailure = { err ->
                localState.update {
                    it.copy(rawHexError = err.message ?: "Enter 9 valid hex bytes (e.g. 7B FF 04 01 FF FF FF FF BF)")
                }
            },
        )
    }

    fun sendProtocolFrame(bytes: ByteArray, label: String) {
        repository.sendProtocolFrame(bytes, label)
        localState.update { it.copy(rawHexError = null) }
    }

    fun sendDimWhite50() {
        repository.sendProtocolFrame(LedDmxProtocol.dimWhite(50), "Dim White 50% (0x09)")
        localState.update { it.copy(rawHexError = null) }
    }

    fun clearHexLog() {
        repository.clearHexLog()
    }
}

class MainViewModelFactory(
    private val application: Application,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(MainViewModel::class.java)) {
            "Unknown ViewModel class: ${modelClass.name}"
        }
        return MainViewModel(LedRepository.getInstance(application)) as T
    }
}
