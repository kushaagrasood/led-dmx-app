package com.kushaagra.leddmx.ui

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.kushaagra.leddmx.ble.LedDmxProtocol
import com.kushaagra.leddmx.ble.LedRepository
import com.kushaagra.leddmx.data.AppColorScheme
import com.kushaagra.leddmx.data.BleConnectionState
import com.kushaagra.leddmx.data.DEFAULT_DEVICE_NAME
import com.kushaagra.leddmx.data.DEFAULT_MAC
import com.kushaagra.leddmx.data.DmxMode
import com.kushaagra.leddmx.data.HexLogEntry
import com.kushaagra.leddmx.data.ModeCatalog
import com.kushaagra.leddmx.data.ModeCategory
import com.kushaagra.leddmx.data.QuickScene
import com.kushaagra.leddmx.data.RgbColor
import com.kushaagra.leddmx.data.RgbOrder
import com.kushaagra.leddmx.data.ScannedStrip
import com.kushaagra.leddmx.data.ScheduleItem
import com.kushaagra.leddmx.data.ScheduleSyncState
import com.kushaagra.leddmx.data.SleepDuration
import com.kushaagra.leddmx.data.SleepTimerState
import com.kushaagra.leddmx.data.StripPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

enum class AppTab(val label: String) {
    COLOR("Color"),
    MODES("Modes"),
    SYNC("Sync"),
    SCHEDULE("Schedule"),
}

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
    val schedules: List<ScheduleItem> = emptyList(),
    val scheduleSyncState: ScheduleSyncState = ScheduleSyncState.Idle,
    val sleepTimer: SleepTimerState = SleepTimerState(),
    val isScheduleEditorOpen: Boolean = false,
    val editingSchedule: ScheduleItem? = null,
) {
    val visibleScannedDevices: List<ScannedStrip>
        get() = if (showAllDevices) {
            scannedDevices
        } else {
            scannedDevices.filter { it.isLedDmx }
        }
}

val DefaultQuickScenes: List<QuickScene> = listOf(
    QuickScene(
        id = "focus",
        label = "Focus",
        color = LedDmxProtocol.kelvinToRgb(5200),
        brightness = 85,
        kelvin = 5200,
    ),
    QuickScene(
        id = "gaming",
        label = "Gaming",
        color = RgbColor(0x80, 0xDE, 0xEA),
        brightness = 90,
        kelvin = null,
    ),
    QuickScene(
        id = "sunset",
        label = "Sunset",
        color = RgbColor(0xFF, 0xB4, 0xAB),
        brightness = 70,
        kelvin = null,
    ),
    QuickScene(
        id = "night",
        label = "Night",
        color = LedDmxProtocol.kelvinToRgb(2700),
        brightness = 15,
        kelvin = 2700,
    ),
)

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
    val isScheduleEditorOpen: Boolean = false,
    val editingSchedule: ScheduleItem? = null,
)

class MainViewModel(
    private val repository: LedRepository,
) : ViewModel() {

    private val localState = MutableStateFlow(LocalUiState())
    private var autoConnectAttempted = false

    val quickScenes: List<QuickScene> = DefaultQuickScenes
    val totalModesCount: Int = ModeCatalog.allModes.size

    val uiState: StateFlow<MainUiState> = combine(
        repository.state,
        repository.isScanning,
        repository.scannedDevices,
        repository.scanError,
        localState,
    ) { stripState, isScanning, scannedDevices, scanError, local ->
        val filteredModes = ModeCatalog.filterModes(
            query = local.modeSearchQuery,
            category = local.selectedModeCategory,
            favoritesOnly = local.showFavoritesOnly,
            favoriteCodes = stripState.favoriteModeCodes,
        )
        MainUiState(
            connectionState = stripState.connectionState,
            preferences = stripState.preferences,
            hexLog = stripState.hexLog,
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
            schedules = stripState.schedules,
            scheduleSyncState = stripState.scheduleSyncState,
            sleepTimer = stripState.sleepTimer,
            isScheduleEditorOpen = local.isScheduleEditorOpen,
            editingSchedule = local.editingSchedule,
        )
    }.stateIn(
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

    fun applyQuickScene(scene: QuickScene) {
        repository.applyQuickScene(scene)
    }

    fun addCustomSwatch(color: RgbColor) {
        repository.addCustomSwatch(color.clamped())
    }

    fun removeCustomSwatch(color: RgbColor) {
        repository.removeCustomSwatch(color.clamped())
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

    fun cancelSleepTimer() {
        repository.cancelSleepTimer()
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
