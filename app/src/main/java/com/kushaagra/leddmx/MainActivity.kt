package com.kushaagra.leddmx

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kushaagra.leddmx.ui.AppTab
import com.kushaagra.leddmx.ui.MainViewModel
import com.kushaagra.leddmx.ui.MainViewModelFactory
import com.kushaagra.leddmx.ui.SyncPlaceholderTab
import com.kushaagra.leddmx.ui.color.ColorScreen
import com.kushaagra.leddmx.ui.components.BottomNavBar
import com.kushaagra.leddmx.ui.components.DevicePickerSheet
import com.kushaagra.leddmx.ui.components.TopChrome
import com.kushaagra.leddmx.ui.modes.ModesScreen
import com.kushaagra.leddmx.ui.schedule.ScheduleEditorSheet
import com.kushaagra.leddmx.ui.schedule.ScheduleScreen
import com.kushaagra.leddmx.ui.settings.SettingsSheet
import com.kushaagra.leddmx.ui.theme.LedDmxTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: MainViewModel = viewModel(
                factory = MainViewModelFactory(application),
            )
            LedDmxApp(
                activity = this,
                viewModel = viewModel,
            )
        }
    }
}

@Composable
private fun LedDmxApp(
    activity: ComponentActivity,
    viewModel: MainViewModel,
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val requiredBlePermissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
            )
        } else {
            emptyArray()
        }
    }

    fun checkBlePermissions(): Boolean {
        if (requiredBlePermissions.isEmpty()) return true
        return requiredBlePermissions.all { permission ->
            ContextCompat.checkSelfPermission(context, permission) ==
                PackageManager.PERMISSION_GRANTED
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val granted = requiredBlePermissions.isEmpty() || results.values.all { it }
        viewModel.onPermissionsUpdated(granted)
        if (!granted) {
            coroutineScope.launch {
                val res = snackbarHostState.showSnackbar(
                    message = "Bluetooth access is needed to connect to LEDDMX-03.",
                    actionLabel = "Devices",
                    duration = SnackbarDuration.Long,
                )
                if (res == SnackbarResult.ActionPerformed && requiredBlePermissions.isNotEmpty()) {
                    viewModel.openDevicePicker()
                }
            }
        }
    }

    val requestBlePermissions: () -> Unit = {
        if (requiredBlePermissions.isEmpty()) {
            viewModel.onPermissionsUpdated(true)
        } else {
            permissionLauncher.launch(requiredBlePermissions)
        }
    }

    // Initial check & runtime request (API 31+: BLUETOOTH_SCAN + BLUETOOTH_CONNECT only).
    LaunchedEffect(Unit) {
        val granted = checkBlePermissions()
        viewModel.onPermissionsUpdated(granted)
        if (!granted && requiredBlePermissions.isNotEmpty()) {
            permissionLauncher.launch(requiredBlePermissions)
        }
    }

    // Refresh permission state if the user toggles permissions in Android Settings.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onPermissionsUpdated(checkBlePermissions())
    }

    val isDark = uiState.preferences.colorScheme.isDark
    DisposableEffect(isDark) {
        val transparentBar = if (isDark) {
            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        } else {
            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        }
        activity.enableEdgeToEdge(
            statusBarStyle = transparentBar,
            navigationBarStyle = transparentBar,
        )
        onDispose {}
    }

    LedDmxTheme(appColorScheme = uiState.preferences.colorScheme) {
        val activeLedColor = remember(uiState.preferences.color) {
            Color(uiState.preferences.color.toArgbInt())
        }
        val showGlow = uiState.selectedTab == AppTab.COLOR && uiState.preferences.isPowerOn
        val ambientGlow by animateColorAsState(
            targetValue = if (showGlow) activeLedColor.copy(alpha = 0.28f) else Color.Transparent,
            animationSpec = tween(durationMillis = 300, easing = EaseInOut),
            label = "rootAmbientGlow",
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .drawBehind {
                    if (ambientGlow.alpha > 0.01f) {
                        drawRect(
                            brush = Brush.radialGradient(
                                colorStops = arrayOf(
                                    0f to ambientGlow,
                                    0.65f to Color.Transparent,
                                ),
                                center = Offset(size.width / 2f, 0f),
                                radius = size.height * 0.58f,
                            ),
                        )
                    }
                },
        ) {
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    TopChrome(
                        title = "LEDDMX-03",
                        connectionState = uiState.connectionState,
                        isPowerOn = uiState.preferences.isPowerOn,
                        activeLedColor = activeLedColor,
                        onBlePillClick = { viewModel.openDevicePicker() },
                        onSettingsClick = { viewModel.openSettings() },
                        onPowerToggle = { viewModel.togglePower() },
                        modifier = Modifier.statusBarsPadding(),
                    )
                },
                bottomBar = {
                    BottomNavBar(
                        selectedTab = uiState.selectedTab,
                        onSelectTab = { viewModel.selectTab(it) },
                    )
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    when (uiState.selectedTab) {
                        AppTab.COLOR -> ColorScreen(
                            selectedColor = uiState.preferences.color,
                            isPowerOn = uiState.preferences.isPowerOn,
                            kelvin = uiState.preferences.kelvin,
                            brightness = uiState.preferences.brightness,
                            quickScenes = viewModel.quickScenes,
                            customSwatches = uiState.preferences.customSwatches,
                            onColorChange = viewModel::onColorChange,
                            onColorChangeFinished = viewModel::onColorChangeFinished,
                            onKelvinChange = viewModel::onKelvinChange,
                            onKelvinChangeFinished = viewModel::onKelvinChangeFinished,
                            onBrightnessChange = viewModel::onBrightnessChange,
                            onBrightnessChangeFinished = viewModel::onBrightnessChangeFinished,
                            onApplyQuickScene = viewModel::applyQuickScene,
                            onAddSwatch = viewModel::addCustomSwatch,
                            onRemoveSwatch = viewModel::removeCustomSwatch,
                            showAmbientGlow = false,
                        )

                        AppTab.MODES -> ModesScreen(
                            modes = uiState.filteredModes,
                            totalModesCount = viewModel.totalModesCount,
                            activeModeCode = uiState.preferences.activeModeCode,
                            searchQuery = uiState.modeSearchQuery,
                            selectedCategory = uiState.selectedModeCategory,
                            showFavoritesOnly = uiState.showFavoritesOnly,
                            favoriteModeCodes = uiState.favoriteModeCodes,
                            modeSpeed = uiState.preferences.modeSpeed,
                            brightness = uiState.preferences.brightness,
                            isModeReverse = uiState.preferences.isModeReverse,
                            isModePlaying = uiState.preferences.isModePlaying,
                            onSearchQueryChange = viewModel::onModeSearchQueryChange,
                            onSelectCategory = viewModel::selectModeCategory,
                            onToggleFavoritesOnly = viewModel::toggleFavoritesOnly,
                            onSelectMode = viewModel::selectMode,
                            onToggleFavorite = viewModel::toggleFavoriteMode,
                            onSpeedChange = viewModel::onModeSpeedChange,
                            onSpeedChangeFinished = viewModel::onModeSpeedChangeFinished,
                            onBrightnessChange = viewModel::onBrightnessChange,
                            onBrightnessChangeFinished = viewModel::onBrightnessChangeFinished,
                            onToggleDirection = viewModel::toggleModeDirection,
                            onTogglePlayPause = viewModel::toggleModePlayPause,
                        )

                        AppTab.SYNC -> SyncPlaceholderTab()

                        AppTab.SCHEDULE -> ScheduleScreen(
                            schedules = uiState.schedules,
                            syncState = uiState.scheduleSyncState,
                            sleepTimer = uiState.sleepTimer,
                            onStartSleepTimer = viewModel::startSleepTimer,
                            onCancelSleepTimer = viewModel::cancelSleepTimer,
                            onAddSchedule = viewModel::openNewScheduleEditor,
                            onEditSchedule = viewModel::openEditScheduleEditor,
                            onToggleScheduleEnabled = viewModel::setScheduleEnabled,
                            onDeleteSchedule = viewModel::deleteSchedule,
                            onSyncToHardware = viewModel::syncSchedulesToHardware,
                            onClearHardwareTimers = viewModel::clearHardwareTimers,
                        )
                    }
                }
            }

            if (uiState.isDevicePickerOpen) {
                DevicePickerSheet(
                    connectionState = uiState.connectionState,
                    preferences = uiState.preferences,
                    visibleDevices = uiState.visibleScannedDevices,
                    isScanning = uiState.isScanning,
                    scanError = uiState.scanError,
                    showAllDevices = uiState.showAllDevices,
                    hasBlePermissions = uiState.hasBlePermissions,
                    onDismiss = viewModel::closeDevicePicker,
                    onRequestPermissions = requestBlePermissions,
                    onToggleShowAll = viewModel::setShowAllDevices,
                    onStartScan = viewModel::startScan,
                    onStopScan = viewModel::stopScan,
                    onConnectDevice = viewModel::connectToDevice,
                    onDisconnect = viewModel::disconnect,
                )
            }

            if (uiState.isSettingsOpen) {
                SettingsSheet(
                    connectionState = uiState.connectionState,
                    preferences = uiState.preferences,
                    hexLog = uiState.hexLog,
                    rawHexInput = uiState.rawHexInput,
                    rawHexError = uiState.rawHexError,
                    onDismiss = viewModel::closeSettings,
                    onSelectColorScheme = viewModel::setColorScheme,
                    onOpenDevicePicker = {
                        viewModel.closeSettings()
                        viewModel.openDevicePicker()
                    },
                    onReconnect = {
                        if (uiState.hasBlePermissions) {
                            viewModel.reconnectLastDevice()
                        } else {
                            requestBlePermissions()
                        }
                    },
                    onDisconnect = viewModel::disconnect,
                    onRawHexInputChange = viewModel::onRawHexInputChange,
                    onSendRawHex = { viewModel.sendRawHex() },
                    onSendProtocolFrame = viewModel::sendProtocolFrame,
                    onSendDimWhite50 = viewModel::sendDimWhite50,
                    onClearHexLog = viewModel::clearHexLog,
                    onApplyChipConfig = viewModel::applyChipConfig,
                    onResetChipConfigDefaults = viewModel::resetChipConfigDefaults,
                    onSendCalibrationTestColor = viewModel::sendCalibrationTestColor,
                )
            }

            if (uiState.isScheduleEditorOpen) {
                ScheduleEditorSheet(
                    initialItem = uiState.editingSchedule,
                    onDismiss = viewModel::closeScheduleEditor,
                    onSave = viewModel::saveSchedule,
                )
            }
        }
    }
}
