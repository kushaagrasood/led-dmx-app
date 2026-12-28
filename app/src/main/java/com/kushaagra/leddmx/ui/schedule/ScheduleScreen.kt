package com.kushaagra.leddmx.ui.schedule

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kushaagra.leddmx.data.MAX_HARDWARE_SCHEDULES
import com.kushaagra.leddmx.data.MAX_SLEEP_MINUTES
import com.kushaagra.leddmx.data.MIN_SLEEP_MINUTES
import com.kushaagra.leddmx.data.ModeCatalog
import com.kushaagra.leddmx.data.ScheduleItem
import com.kushaagra.leddmx.data.ScheduleSyncState
import com.kushaagra.leddmx.data.SleepDuration
import com.kushaagra.leddmx.data.SleepTimerState
import com.kushaagra.leddmx.data.TimerAction
import com.kushaagra.leddmx.data.WeekdayMask
import com.kushaagra.leddmx.ui.components.ExpressiveSectionCard
import com.kushaagra.leddmx.ui.components.rememberAppHaptics
import com.kushaagra.leddmx.ui.theme.LedDmxTheme
import com.kushaagra.leddmx.ui.theme.LedDmxThemeTokens
import com.kushaagra.leddmx.ui.theme.LedExpressiveStyles
import com.kushaagra.leddmx.ui.theme.LedMonoStyles
import java.util.Locale

@Composable
fun ScheduleScreen(
    schedules: List<ScheduleItem>,
    syncState: ScheduleSyncState,
    sleepTimer: SleepTimerState,
    scheduleAlertsEnabled: Boolean,
    onStartSleepTimer: (SleepDuration) -> Unit,
    onStartCustomSleepTimer: (Int) -> Unit,
    onCancelSleepTimer: () -> Unit,
    onToggleScheduleAlerts: (Boolean) -> Unit,
    onAddSchedule: () -> Unit,
    onEditSchedule: (ScheduleItem) -> Unit,
    onToggleScheduleEnabled: (Long, Boolean) -> Unit,
    onDeleteSchedule: (Long) -> Unit,
    onSyncToHardware: () -> Unit,
    onClearHardwareTimers: () -> Unit,
    modifier: Modifier = Modifier,
    isPowerOn: Boolean = true,
    canScheduleExactAlarms: Boolean = true,
    onRequestExactAlarmPermission: () -> Unit = {},
    bottomBarClearance: Dp = 0.dp,
) {
    val haptics = rememberAppHaptics()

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
        // Screen header
        item(key = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Schedules",
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Sleep timers & weekly routines",
                    style = LedExpressiveStyles.editorialSubtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Sleep Fade-Out card
        item(key = "sleep_fade") {
            SleepFadeOutCard(
                sleepTimer = sleepTimer,
                isPowerOn = isPowerOn,
                onStartSleepTimer = onStartSleepTimer,
                onStartCustomSleepTimer = onStartCustomSleepTimer,
                onCancelSleepTimer = onCancelSleepTimer,
            )
        }

        // Weekly Schedules header + Add button
        item(key = "schedules_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Weekly Schedules",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        Text(
                            text = "${schedules.size} / $MAX_HARDWARE_SCHEDULES",
                            style = LedMonoStyles.monoSm,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }

                val canAdd = schedules.size < MAX_HARDWARE_SCHEDULES
                Surface(
                    onClick = {
                        if (canAdd) {
                            haptics.tap()
                            onAddSchedule()
                        }
                    },
                    enabled = canAdd,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = CircleShape,
                    color = if (canAdd) {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f)
                    },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = if (canAdd) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            },
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Add",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (canAdd) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            },
                        )
                    }
                }
            }
        }

        // Hardware Sync Card
        item(key = "hardware_sync") {
            HardwareSyncCard(
                syncState = syncState,
                onSyncToHardware = onSyncToHardware,
                onClearHardwareTimers = onClearHardwareTimers,
            )
        }

        // Schedule Execution Alerts & Exact Alarms Card (T-09v2)
        item(key = "schedule_alerts") {
            ScheduleAlertsCard(
                enabled = scheduleAlertsEnabled,
                canScheduleExactAlarms = canScheduleExactAlarms,
                onToggle = onToggleScheduleAlerts,
                onRequestExactAlarmPermission = onRequestExactAlarmPermission,
            )
        }

        // Schedule list or Empty state
        if (schedules.isEmpty()) {
            item(key = "empty_schedules") {
                EmptySchedulesCard(onAddSchedule = onAddSchedule)
            }
        } else {
            items(
                items = schedules,
                key = { it.id },
            ) { item ->
                ScheduleItemCard(
                    item = item,
                    onClick = { onEditSchedule(item) },
                    onToggleEnabled = { enabled -> onToggleScheduleEnabled(item.id, enabled) },
                    onDelete = { onDeleteSchedule(item.id) },
                )
            }
        }
    }
}

@Composable
private fun SleepFadeOutCard(
    sleepTimer: SleepTimerState,
    isPowerOn: Boolean,
    onStartSleepTimer: (SleepDuration) -> Unit,
    onStartCustomSleepTimer: (Int) -> Unit,
    onCancelSleepTimer: () -> Unit,
) {
    val haptics = rememberAppHaptics()
    val focusManager = LocalFocusManager.current
    var customMinutesText by rememberSaveable { mutableStateOf("") }
    val parsedMinutes = customMinutesText.toIntOrNull()

    fun submitCustomMinutes() {
        if (!isPowerOn) return
        val raw = customMinutesText.toIntOrNull() ?: return
        val clamped = raw.coerceIn(MIN_SLEEP_MINUTES, MAX_SLEEP_MINUTES)
        customMinutesText = clamped.toString()
        focusManager.clearFocus()
        haptics.confirm()
        onStartCustomSleepTimer(clamped)
    }

    ExpressiveSectionCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bedtime,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Sleep Fade-Out",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Smooth dim-to-off",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SleepDuration.entries.forEach { duration ->
                val isSelected = sleepTimer.isActive &&
                    (sleepTimer.duration == duration || sleepTimer.durationMinutes == duration.minutes)
                Surface(
                    onClick = {
                        haptics.confirm()
                        onStartSleepTimer(duration)
                    },
                    enabled = isPowerOn,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .graphicsLayer { alpha = if (isPowerOn) 1f else 0.45f },
                    shape = if (isSelected) CircleShape else RoundedCornerShape(14.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = duration.label,
                            style = LedMonoStyles.monoMd,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Custom minutes input row (1–180)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = customMinutesText,
                onValueChange = { input ->
                    customMinutesText = input.filter { it.isDigit() }.take(3)
                },
                enabled = isPowerOn,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .semantics {
                        contentDescription = "Custom sleep timer minutes from $MIN_SLEEP_MINUTES to $MAX_SLEEP_MINUTES"
                    },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                textStyle = LedMonoStyles.monoMd.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                placeholder = {
                    Text(
                        text = "Custom ($MIN_SLEEP_MINUTES–$MAX_SLEEP_MINUTES min)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = { submitCustomMinutes() },
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = Color.Transparent,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                ),
            )

            Button(
                onClick = { submitCustomMinutes() },
                enabled = isPowerOn && parsedMinutes != null,
                modifier = Modifier.heightIn(min = 48.dp),
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 20.dp),
            ) {
                Text(
                    text = "Start",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        if (!isPowerOn) {
            Text(
                text = "Turn on the strip to start a sleep fade",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (sleepTimer.isActive) {
            val mins = (sleepTimer.remainingSeconds.coerceAtLeast(0)) / 60
            val secs = (sleepTimer.remainingSeconds.coerceAtLeast(0)) % 60
            val formatted = String.format(Locale.US, "%02d:%02d", mins, secs)

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = formatted,
                                style = LedMonoStyles.monoHeadline,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            ) {
                                Text(
                                    text = "${sleepTimer.durationMinutes}m",
                                    style = LedMonoStyles.monoSm,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                        Text(
                            text = "Fading at ${sleepTimer.currentBrightness.coerceIn(1, 100)}%",
                            style = LedMonoStyles.monoSm,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "Runs in background service",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        onClick = {
                            haptics.tap()
                            onCancelSleepTimer()
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Cancel",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleAlertsCard(
    enabled: Boolean,
    canScheduleExactAlarms: Boolean,
    onToggle: (Boolean) -> Unit,
    onRequestExactAlarmPermission: () -> Unit,
) {
    val haptics = rememberAppHaptics()

    ExpressiveSectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(20.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Schedule Alerts",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "In-app banner always shows while open; toggle notifications when closed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Switch(
                checked = enabled,
                onCheckedChange = { next ->
                    haptics.tap()
                    onToggle(next)
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics {
                        contentDescription = "Toggle Schedule Alerts"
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

        if (!canScheduleExactAlarms) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Allow exact alarms so schedule alerts fire on time without Android Doze delays.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        onClick = {
                            haptics.tap()
                            onRequestExactAlarmPermission()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics {
                                contentDescription = "Allow exact alarms in Android settings"
                            },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Alarm,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Allow Exact Alarms",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HardwareSyncCard(
    syncState: ScheduleSyncState,
    onSyncToHardware: () -> Unit,
    onClearHardwareTimers: () -> Unit,
) {
    val haptics = rememberAppHaptics()
    val extended = LedDmxThemeTokens.extendedColors
    val isSyncing = syncState is ScheduleSyncState.Syncing

    ExpressiveSectionCard {
        when (syncState) {
            is ScheduleSyncState.Idle -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Push enabled schedules to strip memory",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            is ScheduleSyncState.Syncing -> {
                val progress = if (syncState.totalCount > 0) {
                    (syncState.sentCount.toFloat() / syncState.totalCount.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Syncing to LEDDMX-03…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${syncState.sentCount} / ${syncState.totalCount}",
                            style = LedMonoStyles.monoSm,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    )
                }
            }

            is ScheduleSyncState.Success -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = extended.bleOnline,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = syncState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = extended.bleOnline,
                    )
                }
            }

            is ScheduleSyncState.Error -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = syncState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = {
                    haptics.tap()
                    onSyncToHardware()
                },
                enabled = !isSyncing,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
                shape = CircleShape,
            ) {
                Text(
                    text = "Sync to Strip",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
            }

            Surface(
                onClick = {
                    haptics.tap()
                    onClearHardwareTimers()
                },
                enabled = !isSyncing,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                    alpha = if (isSyncing) 0.5f else 1f,
                ),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "Clear Strip",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface.copy(
                            alpha = if (isSyncing) 0.5f else 1f,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun ScheduleItemCard(
    item: ScheduleItem,
    onClick: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    val haptics = rememberAppHaptics()
    val formattedTime = String.format(
        Locale.US,
        "%02d:%02d",
        item.hour.coerceIn(0, 23),
        item.minute.coerceIn(0, 59),
    )
    val actionLabel = ModeCatalog.actionLabel(item.actionCode)

    Surface(
        onClick = {
            haptics.tap()
            onClick()
        },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = if (item.isEnabled) {
            MaterialTheme.colorScheme.surfaceContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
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
                        text = formattedTime,
                        style = LedMonoStyles.monoHeadline,
                        color = if (item.isEnabled) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Box(
                        modifier = Modifier.size(width = 56.dp, height = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Switch(
                            checked = item.isEnabled,
                            onCheckedChange = { next ->
                                haptics.tap()
                                onToggleEnabled(next)
                            },
                            modifier = Modifier.semantics {
                                contentDescription = if (item.isEnabled) {
                                    "Disable schedule at $formattedTime"
                                } else {
                                    "Enable schedule at $formattedTime"
                                }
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

                    IconButton(
                        onClick = {
                            haptics.tap()
                            onDelete()
                        },
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete schedule at $formattedTime",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (item.daysBitmask == 0) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                ) {
                    Text(
                        text = "One-shot",
                        style = LedExpressiveStyles.badgeCondensed,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    WeekdayMask.orderedDays.forEach { (mask, label) ->
                        val active = (item.daysBitmask and mask) != 0
                        Surface(
                            modifier = Modifier.size(32.dp),
                            shape = CircleShape,
                            color = if (active) {
                                if (item.isEnabled) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                }
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active && item.isEnabled) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptySchedulesCard(
    onAddSchedule: () -> Unit,
) {
    val haptics = rememberAppHaptics()

    ExpressiveSectionCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
            }
            Text(
                text = "No schedules yet",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "Create up to $MAX_HARDWARE_SCHEDULES weekly routines and sync them directly to the LEDDMX-03 strip.",
                style = LedExpressiveStyles.editorialSubtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Button(
                onClick = {
                    haptics.tap()
                    onAddSchedule()
                },
                modifier = Modifier.heightIn(min = 48.dp),
                shape = CircleShape,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Add Schedule",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Preview(
    name = "Schedules & Sleep (Pastel Charcoal)",
    showBackground = true,
    backgroundColor = 0xFF100E08,
    widthDp = 390,
    heightDp = 844,
)
@Composable
private fun ScheduleScreenPreview() {
    val sampleSchedules = listOf(
        ScheduleItem(
            id = 1L,
            hour = 8,
            minute = 30,
            actionCode = TimerAction.TURN_ON,
            daysBitmask = WeekdayMask.MON or WeekdayMask.TUE or WeekdayMask.WED or WeekdayMask.THU or WeekdayMask.FRI,
            isEnabled = true,
        ),
        ScheduleItem(
            id = 2L,
            hour = 19,
            minute = 0,
            actionCode = 198,
            daysBitmask = WeekdayMask.EVERY_DAY,
            isEnabled = true,
        ),
        ScheduleItem(
            id = 3L,
            hour = 23,
            minute = 30,
            actionCode = TimerAction.TURN_OFF,
            daysBitmask = 0,
            isEnabled = false,
        ),
    )

    LedDmxTheme {
        ScheduleScreen(
            schedules = sampleSchedules,
            syncState = ScheduleSyncState.Success("Synced 2 schedules", 0L),
            sleepTimer = SleepTimerState(
                isActive = true,
                durationMinutes = 30,
                duration = SleepDuration.MIN_30,
                remainingSeconds = 1245,
                currentBrightness = 62,
            ),
            scheduleAlertsEnabled = true,
            canScheduleExactAlarms = false,
            onStartSleepTimer = {},
            onStartCustomSleepTimer = {},
            onCancelSleepTimer = {},
            onToggleScheduleAlerts = {},
            onAddSchedule = {},
            onEditSchedule = {},
            onToggleScheduleEnabled = { _, _ -> },
            onDeleteSchedule = {},
            onSyncToHardware = {},
            onClearHardwareTimers = {},
        )
    }
}
