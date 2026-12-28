package com.kushaagra.leddmx.ui.sync

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kushaagra.leddmx.data.BeatPalette
import com.kushaagra.leddmx.data.NowPlayingTrack
import com.kushaagra.leddmx.data.RgbColor
import com.kushaagra.leddmx.data.StripMicEqMode
import com.kushaagra.leddmx.data.SyncSource
import com.kushaagra.leddmx.data.SyncState
import com.kushaagra.leddmx.data.SyncTab
import com.kushaagra.leddmx.ui.components.ExpressiveSectionCard
import com.kushaagra.leddmx.ui.components.ExpressiveSegmentedRow
import com.kushaagra.leddmx.ui.components.ExpressiveSlider
import com.kushaagra.leddmx.ui.components.rememberAppHaptics
import com.kushaagra.leddmx.ui.theme.LedDmxTheme
import com.kushaagra.leddmx.ui.theme.LedDmxThemeTokens
import com.kushaagra.leddmx.ui.theme.LedExpressiveStyles
import com.kushaagra.leddmx.ui.theme.LedMonoStyles
import java.util.Locale

private const val SPECTRUM_BAR_COUNT = 8

@Composable
fun SyncScreen(
    selectedTab: SyncTab,
    syncState: SyncState,
    stripMicEqMode: StripMicEqMode,
    stripMicSensitivity: Int,
    beatPalette: BeatPalette,
    beatReactivity: Int,
    hasRecordAudioPermission: Boolean,
    onSelectTab: (SyncTab) -> Unit,
    onActivateStripMic: (StripMicEqMode) -> Unit,
    onStripMicSensitivityChange: (Int) -> Unit,
    onStripMicSensitivityChangeFinished: (Int) -> Unit,
    onExitStripMicToStaticRgb: () -> Unit,
    onExitStripMicToDmxMode: () -> Unit,
    onRequestRecordAudioPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onStartPhoneMicSync: () -> Unit,
    onStopPhoneMicSync: () -> Unit,
    onSelectBeatPalette: (BeatPalette) -> Unit,
    onBeatReactivityChange: (Int) -> Unit,
    onBeatReactivityChangeFinished: (Int) -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onToggleNowPlayingSync: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    bottomBarClearance: Dp = 0.dp,
    isActivePage: Boolean = true,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = bottomBarClearance + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Header + active sync source badge
        item(key = "header") {
            SyncHeader(activeSource = syncState.activeSource)
        }

        // M3 Expressive 3-way segmented selector
        item(key = "segmented_tabs") {
            ExpressiveSegmentedRow(
                items = SyncTab.entries,
                selectedItem = selectedTab,
                onSelectItem = onSelectTab,
                labelFor = { it.label },
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedContentColor = MaterialTheme.colorScheme.onPrimary,
                unselectedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        when (selectedTab) {
            SyncTab.STRIP_MIC -> {
                item(key = "strip_mic_note") {
                    ExpressiveSectionCard(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Uses the controller's onboard hardware microphone (0x0B · ch 0x00).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                item(key = "strip_mic_eq_grid") {
                    StripMicEqGrid(
                        selectedEqMode = stripMicEqMode,
                        isStripMicActive = syncState.activeSource == SyncSource.STRIP_MIC,
                        onSelectMode = { mode -> onActivateStripMic(mode) },
                    )
                }

                item(key = "strip_mic_sensitivity") {
                    PercentSliderCard(
                        title = "Mic Sensitivity",
                        subtitle = "Hardware onboard microphone gain (0x0C)",
                        value = stripMicSensitivity.coerceIn(0, 100),
                        contentDescriptionPrefix = "Mic Sensitivity",
                        wavy = isActivePage && syncState.activeSource == SyncSource.STRIP_MIC,
                        onValueChange = onStripMicSensitivityChange,
                        onValueChangeFinished = onStripMicSensitivityChangeFinished,
                    )
                }

                item(key = "strip_mic_exit") {
                    StripMicExitCard(
                        onExitToStaticRgb = onExitStripMicToStaticRgb,
                        onExitToDmxMode = onExitStripMicToDmxMode,
                    )
                }
            }

            SyncTab.PHONE_BEAT -> {
                if (!hasRecordAudioPermission) {
                    item(key = "mic_permission_card") {
                        MicPermissionCard(
                            onRequestPermission = onRequestRecordAudioPermission,
                            onOpenAppSettings = onOpenAppSettings,
                        )
                    }
                }

                item(key = "phone_beat_master") {
                    PhoneBeatMasterCard(
                        syncState = syncState,
                        beatPalette = beatPalette,
                        hasRecordAudioPermission = hasRecordAudioPermission,
                        onStart = onStartPhoneMicSync,
                        onStop = onStopPhoneMicSync,
                    )
                }

                item(key = "beat_palettes") {
                    BeatPaletteGrid(
                        selectedPalette = beatPalette,
                        onSelectPalette = onSelectBeatPalette,
                    )
                }

                item(key = "beat_reactivity") {
                    PercentSliderCard(
                        title = "Reactivity",
                        subtitle = "Beat threshold & color punch response",
                        value = beatReactivity.coerceIn(0, 100),
                        contentDescriptionPrefix = "Beat Reactivity",
                        wavy = isActivePage && syncState.activeSource == SyncSource.PHONE_MIC,
                        onValueChange = onBeatReactivityChange,
                        onValueChangeFinished = onBeatReactivityChangeFinished,
                    )
                }
            }

            SyncTab.NOW_PLAYING -> {
                if (!syncState.isNotificationAccessGranted) {
                    item(key = "notification_access_card") {
                        NotificationAccessCard(
                            onOpenNotificationAccess = onOpenNotificationAccess,
                        )
                    }
                }

                item(key = "now_playing_card") {
                    NowPlayingMediaCard(
                        track = syncState.nowPlayingTrack,
                        isNotificationAccessGranted = syncState.isNotificationAccessGranted,
                        isSyncEnabled = syncState.activeSource == SyncSource.NOW_PLAYING,
                        onToggleSync = { enabled ->
                            if (enabled && !syncState.isNotificationAccessGranted) {
                                onOpenNotificationAccess()
                            } else {
                                onToggleNowPlayingSync(enabled)
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SyncHeader(
    activeSource: SyncSource,
) {
    val extended = LedDmxThemeTokens.extendedColors
    val badgeLabel = when (activeSource) {
        SyncSource.STRIP_MIC -> "Strip Mic"
        SyncSource.PHONE_MIC -> "Phone Beat"
        SyncSource.NOW_PLAYING -> "Now Playing"
        SyncSource.NONE -> null
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Audio Sync",
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            if (badgeLabel != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = CircleShape,
                    color = extended.bleOnlineContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(extended.bleOnline),
                        )
                        Text(
                            text = badgeLabel,
                            style = LedExpressiveStyles.badgeCondensed,
                            color = extended.onBleOnlineContainer,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        Text(
            text = "Real-time reactive strip modes",
            style = LedExpressiveStyles.editorialSubtitle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StripMicEqGrid(
    selectedEqMode: StripMicEqMode,
    isStripMicActive: Boolean,
    onSelectMode: (StripMicEqMode) -> Unit,
) {
    val haptics = rememberAppHaptics()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Hardware EQ Modes",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )

        StripMicEqMode.entries.chunked(2).forEach { rowModes ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowModes.forEach { mode ->
                    val isActive = isStripMicActive && selectedEqMode == mode
                    StripMicEqCard(
                        mode = mode,
                        isActive = isActive,
                        onClick = {
                            haptics.tap()
                            onSelectMode(mode)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (rowModes.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun StripMicEqCard(
    mode: StripMicEqMode,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LedDmxThemeTokens.extendedColors
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = tween(durationMillis = 100),
        label = "eqCardScale_${mode.name}",
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val icon = remember(mode) {
        when (mode) {
            StripMicEqMode.CLASSIC_BARS -> Icons.Rounded.GraphicEq
            StripMicEqMode.CENTER_PULSE -> Icons.Rounded.RadioButtonChecked
            StripMicEqMode.SPECTRUM_FLOW -> Icons.Rounded.Waves
            StripMicEqMode.BASS_FLASH -> Icons.Rounded.Bolt
        }
    }
    val previewColors = remember(mode, primaryColor, secondaryColor, extended) {
        when (mode) {
            StripMicEqMode.CLASSIC_BARS -> listOf(primaryColor, secondaryColor)
            StripMicEqMode.CENTER_PULSE -> listOf(extended.ledCyan, extended.ledViolet)
            StripMicEqMode.SPECTRUM_FLOW -> listOf(extended.ledCyan, extended.ledWarmWhite, extended.ledSunset)
            StripMicEqMode.BASS_FLASH -> listOf(extended.ledSunset, primaryColor)
        }
    }
    val iconBgBrush = remember(previewColors) {
        Brush.linearGradient(previewColors.map { it.copy(alpha = 0.28f) })
    }

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier
            .heightIn(min = 122.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .semantics {
                role = Role.Button
                selected = isActive
                contentDescription = "${mode.title}. ${mode.subtitle}. Tap to activate strip microphone."
            },
        shape = RoundedCornerShape(22.dp),
        color = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = if (isActive) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(iconBgBrush),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isActive) MaterialTheme.colorScheme.primary else previewColors.first(),
                        modifier = Modifier.size(20.dp),
                    )
                }

                if (isActive) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Active EQ mode",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                } else {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        Text(
                            text = String.format(Locale.US, "0x%02X", mode.code),
                            style = LedMonoStyles.monoSm,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = mode.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = mode.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun StripMicExitCard(
    onExitToStaticRgb: () -> Unit,
    onExitToDmxMode: () -> Unit,
) {
    val haptics = rememberAppHaptics()

    ExpressiveSectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Quick Exit Strip Mic",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Return the controller from onboard mic mode to lighting control.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                onClick = {
                    haptics.tap()
                    onExitToStaticRgb()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Exit to Static Color",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            Surface(
                onClick = {
                    haptics.tap()
                    onExitToDmxMode()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Exit to DMX Mode",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun MicPermissionCard(
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
) {
    val haptics = rememberAppHaptics()

    ExpressiveSectionCard(
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.MicOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Microphone Access (Opt-In)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Local on-device FFT only",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Text(
            text = "Audio is analyzed in real time on your phone to detect beats and stream color frames to your LED strip. Audio is never recorded, saved, or uploaded.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )

        Button(
            onClick = {
                haptics.tap()
                onRequestPermission()
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            shape = CircleShape,
        ) {
            Icon(
                imageVector = Icons.Rounded.Mic,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Enable Microphone Access",
                style = MaterialTheme.typography.labelLarge,
            )
        }

        TextButton(
            onClick = {
                haptics.tap()
                onOpenAppSettings()
            },
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .heightIn(min = 48.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Open App Settings",
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun PhoneBeatMasterCard(
    syncState: SyncState,
    beatPalette: BeatPalette,
    hasRecordAudioPermission: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
) {
    val haptics = rememberAppHaptics()
    val isPhoneMicActive = syncState.activeSource == SyncSource.PHONE_MIC
    val paletteColors = remember(beatPalette) {
        paletteToComposeColors(beatPalette.colors)
    }
    val beatGlowAlphaState = animateFloatAsState(
        targetValue = if (isPhoneMicActive && syncState.isBeatActive) 0.72f else 0f,
        animationSpec = tween(durationMillis = if (syncState.isBeatActive) 65 else 240),
        label = "beatGlowAlpha",
    )
    val beatGlowAlphaProvider = remember(beatGlowAlphaState) {
        { beatGlowAlphaState.value }
    }

    ExpressiveSectionCard(
        highlighted = isPhoneMicActive && syncState.isBeatActive,
        verticalSpacing = 14.dp,
    ) {
        // Header + Start / Stop button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Phone Beat Sync",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (isPhoneMicActive) {
                        "Streaming live FFT beats to strip"
                    } else {
                        "8-band spectrum & beat detector"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            if (isPhoneMicActive) {
                Button(
                    onClick = {
                        haptics.tap()
                        onStop()
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                    contentPadding = PaddingValues(horizontal = 18.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Stop",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            } else {
                Button(
                    onClick = {
                        haptics.tap()
                        onStart()
                    },
                    enabled = hasRecordAudioPermission,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 18.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Start",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }

        // Visualizer well
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
        ) {
            SpectrumVisualizerCanvas(
                bands = syncState.spectrumBands,
                paletteColors = paletteColors,
                isActive = isPhoneMicActive,
                beatGlowAlphaProvider = beatGlowAlphaProvider,
                idleBarColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
            )
        }

        // BPM & sample rate badges
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val bpmText = when {
                isPhoneMicActive && syncState.bpm > 0 -> "${syncState.bpm} BPM"
                isPhoneMicActive -> "Listening…"
                else -> "-- BPM"
            }

            Surface(
                shape = CircleShape,
                color = if (isPhoneMicActive && syncState.isBeatActive) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                if (isPhoneMicActive && syncState.isBeatActive) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                },
                            ),
                    )
                    Text(
                        text = bpmText,
                        style = LedMonoStyles.monoMd,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            if (isPhoneMicActive && syncState.micSampleRateHz > 0) {
                val sampleRateLabel = if (syncState.micSampleRateHz >= 1000) {
                    String.format(
                        Locale.US,
                        "%.1f kHz",
                        syncState.micSampleRateHz / 1000f,
                    )
                } else {
                    "${syncState.micSampleRateHz} Hz"
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                ) {
                    Text(
                        text = sampleRateLabel,
                        style = LedMonoStyles.monoSm,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }

        // Inline error banner
        if (!syncState.micError.isNullOrBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer,
            ) {
                Text(
                    text = syncState.micError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun SpectrumVisualizerCanvas(
    bands: List<Float>,
    paletteColors: List<Color>,
    isActive: Boolean,
    beatGlowAlphaProvider: () -> Float,
    idleBarColor: Color,
    modifier: Modifier = Modifier,
) {
    val barColors = remember(paletteColors) {
        List(SPECTRUM_BAR_COUNT) { idx ->
            val t = idx.toFloat() / (SPECTRUM_BAR_COUNT - 1).toFloat()
            samplePaletteColor(paletteColors, t)
        }
    }
    val glowColor = paletteColors.firstOrNull() ?: MaterialTheme.colorScheme.primary

    Canvas(
        modifier = modifier.semantics {
            contentDescription = if (isActive) {
                "Live 8-band audio spectrum visualizer active"
            } else {
                "Audio spectrum visualizer idle"
            }
        },
    ) {
        val beatGlowAlpha = beatGlowAlphaProvider()
        if (beatGlowAlpha > 0.01f) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(glowColor.copy(alpha = beatGlowAlpha * 0.45f), Color.Transparent),
                    center = Offset(size.width / 2f, size.height),
                    radius = size.maxDimension * 0.85f,
                ),
            )
        }

        val gap = 8.dp.toPx()
        val barWidth = ((size.width - gap * (SPECTRUM_BAR_COUNT - 1)) / SPECTRUM_BAR_COUNT)
            .coerceAtLeast(4f)
        val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

        for (i in 0 until SPECTRUM_BAR_COUNT) {
            val raw = bands.getOrNull(i) ?: 0f
            val level = if (isActive) raw.coerceIn(0.08f, 1f) else 0.14f
            val barHeight = (size.height * level).coerceAtLeast(6.dp.toPx())
            val left = i * (barWidth + gap)
            val top = size.height - barHeight
            val color = if (isActive) barColors[i] else idleBarColor

            drawRoundRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = corner,
            )
        }
    }
}

@Composable
private fun BeatPaletteGrid(
    selectedPalette: BeatPalette,
    onSelectPalette: (BeatPalette) -> Unit,
) {
    val haptics = rememberAppHaptics()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Beat Palette",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )

        BeatPalette.entries.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                pair.forEach { palette ->
                    val isSelected = palette == selectedPalette
                    val gradientBrush = remember(palette) {
                        Brush.horizontalGradient(paletteToComposeColors(palette.colors))
                    }

                    Surface(
                        onClick = {
                            if (palette != selectedPalette) {
                                haptics.tap()
                            }
                            onSelectPalette(palette)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 84.dp)
                            .semantics {
                                role = Role.RadioButton
                                selected = isSelected
                            },
                        shape = RoundedCornerShape(22.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        border = if (isSelected) {
                            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                        } else {
                            null
                        },
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(28.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(gradientBrush),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = palette.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (isSelected) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Selected palette",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun NotificationAccessCard(
    onOpenNotificationAccess: () -> Unit,
) {
    val haptics = rememberAppHaptics()

    ExpressiveSectionCard(
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Notification Access Required",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Read media metadata & artwork locally",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Text(
            text = "Grant Android Notification Access so LEDDMX can read the active track title and album art palette from Spotify, YouTube Music, or other media players on your device.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )

        Button(
            onClick = {
                haptics.tap()
                onOpenNotificationAccess()
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            shape = CircleShape,
        ) {
            Text(
                text = "Open Notification Access",
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun NowPlayingMediaCard(
    track: NowPlayingTrack?,
    isNotificationAccessGranted: Boolean,
    isSyncEnabled: Boolean,
    onToggleSync: (Boolean) -> Unit,
) {
    val haptics = rememberAppHaptics()
    val extended = LedDmxThemeTokens.extendedColors
    val extractedColors = remember(track?.extractedColors) {
        val raw = track?.extractedColors.orEmpty().map { Color(it.toArgbInt()) }
        when (raw.size) {
            0 -> null
            1 -> listOf(raw[0], raw[0].copy(alpha = 0.72f))
            else -> raw
        }
    }
    val extractedLinearBrush = remember(extractedColors) {
        extractedColors?.let { Brush.linearGradient(it) }
    }
    val extractedHorizontalBrush = remember(extractedColors) {
        extractedColors?.let { Brush.horizontalGradient(it) }
    }
    val surfaceHighest = MaterialTheme.colorScheme.surfaceContainerHighest
    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh
    val fallbackBrush = remember(surfaceHighest, surfaceHigh) {
        Brush.horizontalGradient(
            listOf(surfaceHighest, surfaceHigh, surfaceHighest),
        )
    }

    ExpressiveSectionCard(verticalSpacing = 14.dp) {
        // Track info row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(14.dp),
                color = if (track != null && extractedLinearBrush != null) {
                    Color.Transparent
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (extractedLinearBrush != null) {
                                Modifier.background(extractedLinearBrush)
                            } else {
                                Modifier
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = if (extractedLinearBrush != null) {
                            Color(0xFF100E08).copy(alpha = 0.85f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = track?.title?.takeIf { it.isNotBlank() } ?: "Nothing playing",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (track != null) {
                        track.artist.ifBlank { track.packageName }
                    } else {
                        "Play music in Spotify, YouTube Music, or any media app"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (track != null) {
                Surface(
                    shape = CircleShape,
                    color = if (track.isPlaying) {
                        extended.bleOnlineContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                ) {
                    Text(
                        text = if (track.isPlaying) "Playing" else "Paused",
                        style = LedExpressiveStyles.badgeCondensed,
                        color = if (track.isPlaying) {
                            extended.onBleOnlineContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }

        // Extracted Strip Gradient bar (56.dp)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Extracted Strip Gradient",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(extractedHorizontalBrush ?: fallbackBrush),
                contentAlignment = Alignment.Center,
            ) {
                if (extractedHorizontalBrush == null) {
                    Text(
                        text = "Artwork colors appear here",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Ambient Color Sync toggle row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Ambient Color Sync",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (isNotificationAccessGranted) {
                        "Sync strip color automatically from album art"
                    } else {
                        "Requires Notification Access above"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Switch(
                checked = isSyncEnabled,
                onCheckedChange = { next ->
                    haptics.tap()
                    onToggleSync(next)
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics {
                        contentDescription = "Toggle Ambient Color Sync"
                    },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    uncheckedBorderColor = MaterialTheme.colorScheme.outline,
                ),
            )
        }
    }
}

@Composable
private fun PercentSliderCard(
    title: String,
    subtitle: String,
    value: Int,
    contentDescriptionPrefix: String,
    onValueChange: (Int) -> Unit,
    onValueChangeFinished: (Int) -> Unit,
    wavy: Boolean = true,
) {
    val clamped = value.coerceIn(0, 100)

    ExpressiveSectionCard(verticalSpacing = 8.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = "$clamped%",
                style = LedMonoStyles.monoMd,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        ExpressiveSlider(
            value = clamped,
            valueRange = 0..100,
            onValueChange = { onValueChange(it.coerceIn(0, 100)) },
            onValueChangeFinished = { onValueChangeFinished(it.coerceIn(0, 100)) },
            activeColor = MaterialTheme.colorScheme.primary,
            wavy = wavy,
            contentDescription = "$contentDescriptionPrefix, $clamped percent",
        )
    }
}

private fun paletteToComposeColors(colors: List<RgbColor>): List<Color> {
    val converted = colors.map { Color(it.toArgbInt()) }
    return when (converted.size) {
        0 -> listOf(Color(0xFFDCC487), Color(0xFFABCFB8))
        1 -> listOf(converted[0], converted[0])
        else -> converted
    }
}

private fun samplePaletteColor(colors: List<Color>, t: Float): Color {
    if (colors.isEmpty()) return Color(0xFFDCC487)
    if (colors.size == 1) return colors[0]
    val clamped = t.coerceIn(0f, 1f)
    val scaled = clamped * (colors.size - 1)
    val lower = scaled.toInt().coerceIn(0, colors.size - 2)
    val localT = (scaled - lower).coerceIn(0f, 1f)
    return lerp(colors[lower], colors[lower + 1], localT)
}

@Preview(
    name = "Audio Sync — Strip Mic (Pastel Charcoal)",
    showBackground = true,
    backgroundColor = 0xFF100E08,
    widthDp = 390,
    heightDp = 844,
)
@Composable
private fun SyncScreenStripMicPreview() {
    LedDmxTheme {
        SyncScreen(
            selectedTab = SyncTab.STRIP_MIC,
            syncState = SyncState(
                activeSource = SyncSource.STRIP_MIC,
                spectrumBands = emptyList(),
                bpm = 0,
                isBeatActive = false,
                micSampleRateHz = 0,
                micError = null,
                nowPlayingTrack = null,
                isNotificationAccessGranted = false,
            ),
            stripMicEqMode = StripMicEqMode.CLASSIC_BARS,
            stripMicSensitivity = 72,
            beatPalette = BeatPalette.PASTEL_GOLD,
            beatReactivity = 65,
            hasRecordAudioPermission = false,
            onSelectTab = {},
            onActivateStripMic = {},
            onStripMicSensitivityChange = {},
            onStripMicSensitivityChangeFinished = {},
            onExitStripMicToStaticRgb = {},
            onExitStripMicToDmxMode = {},
            onRequestRecordAudioPermission = {},
            onOpenAppSettings = {},
            onStartPhoneMicSync = {},
            onStopPhoneMicSync = {},
            onSelectBeatPalette = {},
            onBeatReactivityChange = {},
            onBeatReactivityChangeFinished = {},
            onOpenNotificationAccess = {},
            onToggleNowPlayingSync = {},
        )
    }
}

@Preview(
    name = "Audio Sync — Phone Beat Active (Pastel Charcoal)",
    showBackground = true,
    backgroundColor = 0xFF100E08,
    widthDp = 390,
    heightDp = 844,
)
@Composable
private fun SyncScreenPhoneBeatPreview() {
    LedDmxTheme {
        SyncScreen(
            selectedTab = SyncTab.PHONE_BEAT,
            syncState = SyncState(
                activeSource = SyncSource.PHONE_MIC,
                spectrumBands = listOf(0.88f, 0.72f, 0.56f, 0.64f, 0.45f, 0.34f, 0.52f, 0.28f),
                bpm = 124,
                isBeatActive = true,
                micSampleRateHz = 44100,
                micError = null,
                nowPlayingTrack = null,
                isNotificationAccessGranted = true,
            ),
            stripMicEqMode = StripMicEqMode.CLASSIC_BARS,
            stripMicSensitivity = 72,
            beatPalette = BeatPalette.NEON_CYBER,
            beatReactivity = 78,
            hasRecordAudioPermission = true,
            onSelectTab = {},
            onActivateStripMic = {},
            onStripMicSensitivityChange = {},
            onStripMicSensitivityChangeFinished = {},
            onExitStripMicToStaticRgb = {},
            onExitStripMicToDmxMode = {},
            onRequestRecordAudioPermission = {},
            onOpenAppSettings = {},
            onStartPhoneMicSync = {},
            onStopPhoneMicSync = {},
            onSelectBeatPalette = {},
            onBeatReactivityChange = {},
            onBeatReactivityChangeFinished = {},
            onOpenNotificationAccess = {},
            onToggleNowPlayingSync = {},
        )
    }
}
