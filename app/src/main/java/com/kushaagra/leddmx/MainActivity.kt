package com.kushaagra.leddmx

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kushaagra.leddmx.data.ActiveLightSource
import com.kushaagra.leddmx.data.ModeCatalog
import com.kushaagra.leddmx.ui.AppTab
import com.kushaagra.leddmx.ui.MainViewModel
import com.kushaagra.leddmx.ui.MainViewModelFactory
import com.kushaagra.leddmx.ui.color.ColorScreen
import com.kushaagra.leddmx.ui.color.QuickSceneEditorSheet
import com.kushaagra.leddmx.ui.components.BottomNavBar
import com.kushaagra.leddmx.ui.components.DevicePickerSheet
import com.kushaagra.leddmx.ui.components.TopChrome
import com.kushaagra.leddmx.ui.components.rememberAppHaptics
import com.kushaagra.leddmx.ui.modes.ModesScreen
import com.kushaagra.leddmx.ui.schedule.ScheduleEditorSheet
import com.kushaagra.leddmx.ui.schedule.ScheduleScreen
import com.kushaagra.leddmx.ui.settings.SettingsSheet
import com.kushaagra.leddmx.ui.sync.SyncScreen
import com.kushaagra.leddmx.ui.theme.LedDmxTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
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

    fun checkRecordAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun checkPostNotificationsPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }

    val openAppSettings: () -> Unit = remember(context) {
        {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
        }
    }

    val openExactAlarmSettings: () -> Unit = remember(context, openAppSettings) {
        {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val intent = Intent(
                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.parse("package:${context.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(intent) }
                    .onFailure { openAppSettings() }
            } else {
                openAppSettings()
            }
        }
    }

    val openNotificationListenerSettings: () -> Unit = remember(context) {
        {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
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

    val recordAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onRecordAudioPermissionUpdated(granted)
        if (granted) {
            viewModel.startPhoneMicSync()
        } else {
            coroutineScope.launch {
                val res = snackbarHostState.showSnackbar(
                    message = "Microphone access is needed for Phone Beat sync.",
                    actionLabel = "Settings",
                    duration = SnackbarDuration.Long,
                )
                if (res == SnackbarResult.ActionPerformed) {
                    openAppSettings()
                }
            }
        }
    }

    val postNotificationsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onPostNotificationsPermissionUpdated(granted)
        if (!granted) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    message = "Notifications disabled — in-app schedule alerts still show while open.",
                    duration = SnackbarDuration.Short,
                )
            }
        }
    }

    val requestBlePermissions: () -> Unit = remember(requiredBlePermissions, viewModel, permissionLauncher) {
        {
            if (requiredBlePermissions.isEmpty()) {
                viewModel.onPermissionsUpdated(true)
            } else {
                permissionLauncher.launch(requiredBlePermissions)
            }
        }
    }

    val requestRecordAudioPermission: () -> Unit = remember(context, viewModel, recordAudioLauncher) {
        {
            if (checkRecordAudioPermission()) {
                viewModel.onRecordAudioPermissionUpdated(true)
                viewModel.startPhoneMicSync()
            } else {
                recordAudioLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val onToggleScheduleAlerts: (Boolean) -> Unit = remember(context, viewModel, postNotificationsLauncher) {
        { enabled ->
            viewModel.setScheduleAlertsEnabled(enabled)
            if (enabled &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !checkPostNotificationsPermission()
            ) {
                postNotificationsLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Launch-time permission check is strictly BLE-only (never RECORD_AUDIO or POST_NOTIFICATIONS).
    LaunchedEffect(Unit) {
        val bleGranted = checkBlePermissions()
        viewModel.onPermissionsUpdated(bleGranted)
        viewModel.onRecordAudioPermissionUpdated(checkRecordAudioPermission())
        viewModel.onPostNotificationsPermissionUpdated(checkPostNotificationsPermission())
        viewModel.refreshNotificationAccessState()
        viewModel.refreshExactAlarmPermissionState()
        if (!bleGranted && requiredBlePermissions.isNotEmpty()) {
            permissionLauncher.launch(requiredBlePermissions)
        }
    }

    // In-app schedule alerts render strictly via Material 3 Snackbar (no Toast — T-09v2).
    LaunchedEffect(viewModel) {
        viewModel.scheduleAlerts.collect { event ->
            snackbarHostState.showSnackbar(
                message = "Schedule fired · ${event.message}",
                duration = SnackbarDuration.Short,
            )
        }
    }

    // Refresh permission, Notification Listener, and Exact Alarm state when returning from Settings.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onPermissionsUpdated(checkBlePermissions())
        viewModel.onRecordAudioPermissionUpdated(checkRecordAudioPermission())
        viewModel.onPostNotificationsPermissionUpdated(checkPostNotificationsPermission())
        viewModel.refreshNotificationAccessState()
        viewModel.refreshExactAlarmPermissionState()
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
        val haptics = rememberAppHaptics()
        val pagerState = rememberPagerState(
            initialPage = uiState.selectedTab.ordinal,
            pageCount = { AppTab.entries.size },
        )
        var programmaticTargetPage by remember { mutableStateOf<Int?>(null) }
        var pagerAnimationJob by remember { mutableStateOf<Job?>(null) }
        val currentSelectedTab by rememberUpdatedState(uiState.selectedTab)

        LaunchedEffect(pagerState) {
            snapshotFlow { pagerState.currentPage to (programmaticTargetPage != null) }
                .distinctUntilChanged()
                .collect { (page, isProgrammatic) ->
                    val pageTab = AppTab.entries[page]
                    if (!isProgrammatic && pageTab != currentSelectedTab) {
                        haptics.tap()
                        viewModel.selectTab(pageTab)
                    }
                }
        }

        LaunchedEffect(uiState.selectedTab) {
            val targetIndex = uiState.selectedTab.ordinal
            if (programmaticTargetPage == null &&
                !pagerState.isScrollInProgress &&
                pagerState.currentPage != targetIndex
            ) {
                programmaticTargetPage = targetIndex
                try {
                    pagerState.animateScrollToPage(targetIndex)
                } finally {
                    if (programmaticTargetPage == targetIndex) {
                        programmaticTargetPage = null
                    }
                }
            }
        }

        val activeLedColor = remember(uiState.preferences.color) {
            Color(uiState.preferences.color.toArgbInt())
        }
        val activePaletteColors = remember(
            uiState.preferences.activeLightSource,
            activeLedColor,
            uiState.preferences.activeModeCode,
            uiState.preferences.beatPalette,
            uiState.syncState.nowPlayingTrack?.extractedColors,
        ) {
            when (uiState.preferences.activeLightSource) {
                ActiveLightSource.SOLID_COLOR -> listOf(activeLedColor)
                ActiveLightSource.DMX_MODE -> ModeCatalog.findByCode(uiState.preferences.activeModeCode)
                    ?.previewColors
                    ?.map { Color(it.toArgbInt()) }
                    .orEmpty()
                ActiveLightSource.STRIP_MIC,
                ActiveLightSource.PHONE_MIC,
                -> uiState.preferences.beatPalette.colors.map { Color(it.toArgbInt()) }
                ActiveLightSource.NOW_PLAYING -> uiState.syncState.nowPlayingTrack
                    ?.extractedColors
                    ?.takeIf { it.isNotEmpty() }
                    ?.map { Color(it.toArgbInt()) }
                    ?: listOf(activeLedColor)
            }
        }
        val showGlow = uiState.selectedTab == AppTab.COLOR && uiState.preferences.isPowerOn
        val ambientGlowState = animateColorAsState(
            targetValue = if (showGlow) activeLedColor.copy(alpha = 0.28f) else Color.Transparent,
            animationSpec = tween(durationMillis = 300, easing = EaseInOut),
            label = "rootAmbientGlow",
        )
        val onSelectTabStable: (AppTab) -> Unit = remember(viewModel, pagerState, coroutineScope) {
            { targetTab ->
                viewModel.selectTab(targetTab)
                val targetPage = targetTab.ordinal
                pagerAnimationJob?.cancel()
                programmaticTargetPage = targetPage
                pagerAnimationJob = coroutineScope.launch {
                    try {
                        pagerState.animateScrollToPage(targetPage)
                    } finally {
                        if (programmaticTargetPage == targetPage) {
                            programmaticTargetPage = null
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .drawBehind {
                    val glow = ambientGlowState.value
                    if (glow.alpha > 0.01f) {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(glow, Color.Transparent),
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
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.padding(
                            bottom = if (uiState.selectedTab == AppTab.MODES) 76.dp else 0.dp,
                        ),
                    )
                },
                topBar = {
                    TopChrome(
                        title = "LEDDMX-03",
                        connectionState = uiState.connectionState,
                        isPowerOn = uiState.preferences.isPowerOn,
                        activeLedColor = activeLedColor,
                        hasPairedDevice = uiState.preferences.deviceMac.isNotBlank(),
                        activeLightSource = uiState.preferences.activeLightSource,
                        activePaletteColors = activePaletteColors,
                        onBlePillClick = viewModel::openDevicePicker,
                        onSettingsClick = viewModel::openSettings,
                        onPowerToggle = viewModel::togglePower,
                        modifier = Modifier.statusBarsPadding(),
                    )
                },
                bottomBar = {
                    BottomNavBar(
                        selectedTab = uiState.selectedTab,
                        onSelectTab = onSelectTabStable,
                    )
                },
            ) { innerPadding ->
                val bottomBarClearance = innerPadding.calculateBottomPadding()

                // Apply top inset only so scrollable screens flow cleanly behind the floating pill dock.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = innerPadding.calculateTopPadding()),
                ) {
                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 0,
                        key = { AppTab.entries[it].name },
                        modifier = Modifier.fillMaxSize(),
                    ) { page ->
                        val isActivePage by remember(pagerState, page) {
                            derivedStateOf {
                                pagerState.settledPage == page && !pagerState.isScrollInProgress
                            }
                        }
                        when (AppTab.entries[page]) {
                            AppTab.COLOR -> ColorScreen(
                                selectedColor = uiState.preferences.color,
                                isPowerOn = uiState.preferences.isPowerOn,
                                kelvin = uiState.preferences.kelvin,
                                brightness = uiState.preferences.brightness,
                                quickScenes = uiState.quickScenes,
                                customSwatches = uiState.preferences.customSwatches,
                                onColorChange = viewModel::onColorChange,
                                onColorChangeFinished = viewModel::onColorChangeFinished,
                                onKelvinChange = viewModel::onKelvinChange,
                                onKelvinChangeFinished = viewModel::onKelvinChangeFinished,
                                onBrightnessChange = viewModel::onBrightnessChange,
                                onBrightnessChangeFinished = viewModel::onBrightnessChangeFinished,
                                onApplyQuickScene = viewModel::applyQuickScene,
                                onAddQuickScene = viewModel::openNewQuickSceneEditor,
                                onEditQuickScene = viewModel::openEditQuickSceneEditor,
                                onResetQuickScenes = viewModel::resetQuickScenesToDefaults,
                                onAddSwatch = viewModel::addCustomSwatch,
                                onRemoveSwatch = viewModel::removeCustomSwatch,
                                onResetSwatches = viewModel::resetCustomSwatchesToDefaults,
                                showAmbientGlow = false,
                                bottomBarClearance = bottomBarClearance,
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
                                isModePlaying = uiState.preferences.isModePlaying,
                                isActivePage = isActivePage,
                                onSearchQueryChange = viewModel::onModeSearchQueryChange,
                                onSelectCategory = viewModel::selectModeCategory,
                                onToggleFavoritesOnly = viewModel::toggleFavoritesOnly,
                                onSelectMode = viewModel::selectMode,
                                onToggleFavorite = viewModel::toggleFavoriteMode,
                                onSpeedChange = viewModel::onModeSpeedChange,
                                onSpeedChangeFinished = viewModel::onModeSpeedChangeFinished,
                                onBrightnessChange = viewModel::onBrightnessChange,
                                onBrightnessChangeFinished = viewModel::onBrightnessChangeFinished,
                                onTogglePlayPause = viewModel::toggleModePlayPause,
                                bottomBarClearance = bottomBarClearance,
                            )

                            AppTab.SYNC -> SyncScreen(
                                selectedTab = uiState.selectedSyncTab,
                                syncState = uiState.syncState,
                                stripMicEqMode = uiState.preferences.stripMicEqMode,
                                stripMicSensitivity = uiState.preferences.stripMicSensitivity,
                                beatPalette = uiState.preferences.beatPalette,
                                beatReactivity = uiState.preferences.beatReactivity,
                                hasRecordAudioPermission = uiState.hasRecordAudioPermission,
                                isActivePage = isActivePage,
                                onSelectTab = viewModel::selectSyncTab,
                                onActivateStripMic = viewModel::activateStripMic,
                                onStripMicSensitivityChange = viewModel::onStripMicSensitivityChange,
                                onStripMicSensitivityChangeFinished = viewModel::onStripMicSensitivityChangeFinished,
                                onExitStripMicToStaticRgb = viewModel::exitStripMicToStaticRgb,
                                onExitStripMicToDmxMode = viewModel::exitStripMicToDmxMode,
                                onRequestRecordAudioPermission = requestRecordAudioPermission,
                                onOpenAppSettings = openAppSettings,
                                onStartPhoneMicSync = viewModel::startPhoneMicSync,
                                onStopPhoneMicSync = viewModel::stopPhoneMicSync,
                                onSelectBeatPalette = viewModel::selectBeatPalette,
                                onBeatReactivityChange = viewModel::onBeatReactivityChange,
                                onBeatReactivityChangeFinished = viewModel::onBeatReactivityChangeFinished,
                                onOpenNotificationAccess = openNotificationListenerSettings,
                                onToggleNowPlayingSync = viewModel::setNowPlayingSyncEnabled,
                                bottomBarClearance = bottomBarClearance,
                            )

                            AppTab.SCHEDULE -> ScheduleScreen(
                                schedules = uiState.schedules,
                                syncState = uiState.scheduleSyncState,
                                sleepTimer = uiState.sleepTimer,
                                scheduleAlertsEnabled = uiState.preferences.scheduleAlertsEnabled,
                                canScheduleExactAlarms = uiState.canScheduleExactAlarms,
                                isPowerOn = uiState.preferences.isPowerOn,
                                onRequestExactAlarmPermission = openExactAlarmSettings,
                                onStartSleepTimer = viewModel::startSleepTimer,
                                onStartCustomSleepTimer = viewModel::startSleepTimerMinutes,
                                onCancelSleepTimer = viewModel::cancelSleepTimer,
                                onToggleScheduleAlerts = onToggleScheduleAlerts,
                                onAddSchedule = viewModel::openNewScheduleEditor,
                                onEditSchedule = viewModel::openEditScheduleEditor,
                                onToggleScheduleEnabled = viewModel::setScheduleEnabled,
                                onDeleteSchedule = viewModel::deleteSchedule,
                                onSyncToHardware = viewModel::syncSchedulesToHardware,
                                onClearHardwareTimers = viewModel::clearHardwareTimers,
                                bottomBarClearance = bottomBarClearance,
                            )
                        }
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

            if (uiState.isQuickSceneEditorOpen) {
                QuickSceneEditorSheet(
                    initialScene = uiState.editingQuickScene,
                    currentColor = uiState.preferences.color,
                    currentKelvin = uiState.preferences.kelvin,
                    currentBrightness = uiState.preferences.brightness,
                    onDismiss = viewModel::closeQuickSceneEditor,
                    onSave = viewModel::saveQuickScene,
                    onDelete = viewModel::deleteQuickScene,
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
