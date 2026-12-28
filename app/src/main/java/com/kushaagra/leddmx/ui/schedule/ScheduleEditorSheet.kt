package com.kushaagra.leddmx.ui.schedule

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kushaagra.leddmx.data.DmxMode
import com.kushaagra.leddmx.data.ModeCatalog
import com.kushaagra.leddmx.data.ScheduleItem
import com.kushaagra.leddmx.data.TimerAction
import com.kushaagra.leddmx.data.WeekdayMask
import com.kushaagra.leddmx.ui.theme.LedDmxThemeTokens
import com.kushaagra.leddmx.ui.theme.LedMonoStyles
import java.util.Locale

private enum class EditorActionType(val label: String) {
    TURN_ON("Turn On"),
    TURN_OFF("Turn Off"),
    AUTO("AUTO"),
    DMX_MODE("DMX Mode"),
}

private const val WEEKDAYS_MASK =
    WeekdayMask.MON or WeekdayMask.TUE or WeekdayMask.WED or WeekdayMask.THU or WeekdayMask.FRI

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleEditorSheet(
    initialItem: ScheduleItem?,
    onDismiss: () -> Unit,
    onSave: (ScheduleItem) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var hour by remember(initialItem) {
        mutableIntStateOf((initialItem?.hour ?: 8).coerceIn(0, 23))
    }
    var minute by remember(initialItem) {
        mutableIntStateOf((initialItem?.minute ?: 0).coerceIn(0, 59))
    }
    var daysBitmask by remember(initialItem) {
        mutableIntStateOf(initialItem?.daysBitmask ?: WeekdayMask.EVERY_DAY)
    }
    val initialActionCode = initialItem?.actionCode ?: TimerAction.TURN_ON
    var actionType by remember(initialItem) {
        mutableStateOf(
            when (initialActionCode) {
                TimerAction.TURN_ON -> EditorActionType.TURN_ON
                TimerAction.TURN_OFF -> EditorActionType.TURN_OFF
                TimerAction.AUTO -> EditorActionType.AUTO
                else -> EditorActionType.DMX_MODE
            },
        )
    }
    var selectedModeCode by remember(initialItem) {
        mutableIntStateOf(
            if (initialActionCode in 1..210) initialActionCode else 1,
        )
    }
    var modeSearchQuery by remember(initialItem) { mutableStateOf("") }

    val filteredDmxModes = remember(modeSearchQuery) {
        ModeCatalog.filterModes(query = modeSearchQuery)
            .filter { it.code != ModeCatalog.AUTO_MODE_CODE }
    }

    val resolvedActionCode = when (actionType) {
        EditorActionType.TURN_ON -> TimerAction.TURN_ON
        EditorActionType.TURN_OFF -> TimerAction.TURN_OFF
        EditorActionType.AUTO -> TimerAction.AUTO
        EditorActionType.DMX_MODE -> selectedModeCode.coerceIn(1, 210)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        scrimColor = MaterialTheme.colorScheme.scrim.copy(alpha = 0.65f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (initialItem == null) "New Schedule" else "Edit Schedule",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close editor",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Time stepper card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TimeUnitStepper(
                            label = "Hour",
                            value = hour,
                            onDecrement = { hour = (hour + 23) % 24 },
                            onIncrement = { hour = (hour + 1) % 24 },
                        )

                        Text(
                            text = ":",
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontFeatureSettings = "tnum",
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 18.dp),
                        )

                        TimeUnitStepper(
                            label = "Minute",
                            value = minute,
                            onDecrement = { minute = (minute + 59) % 60 },
                            onIncrement = { minute = (minute + 1) % 60 },
                        )
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        QuickTimeChip("07:00") { hour = 7; minute = 0 }
                        QuickTimeChip("19:00") { hour = 19; minute = 0 }
                        QuickTimeChip("23:30") { hour = 23; minute = 30 }
                        QuickTimeChip("+15m") {
                            val total = (hour * 60 + minute + 15) % (24 * 60)
                            hour = total / 60
                            minute = total % 60
                        }
                    }
                }
            }

            // Action selector
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Action",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                val actionRows = EditorActionType.entries.chunked(2)
                actionRows.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        pair.forEach { type ->
                            val selected = type == actionType
                            Surface(
                                onClick = { actionType = type },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                                shape = CircleShape,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                                border = if (selected) {
                                    null
                                } else {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = type.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) {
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
                }

                if (actionType == EditorActionType.DMX_MODE) {
                    OutlinedTextField(
                        value = modeSearchQuery,
                        onValueChange = { modeSearchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        textStyle = MaterialTheme.typography.bodyMedium,
                        placeholder = {
                            Text(
                                text = "Search mode name or code (1–210)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        trailingIcon = {
                            if (modeSearchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { modeSearchQuery = "" },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear mode search",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    )

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(216.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        if (filteredDmxModes.isEmpty()) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "No DMX modes match \"$modeSearchQuery\"",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                            ) {
                                items(
                                    items = filteredDmxModes,
                                    key = { it.code },
                                ) { mode ->
                                    SelectableModeRow(
                                        mode = mode,
                                        selected = mode.code == selectedModeCode,
                                        onClick = { selectedModeCode = mode.code },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Repeat days selector
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Repeat",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RepeatPresetChip(
                        label = "Every day",
                        selected = daysBitmask == WeekdayMask.EVERY_DAY,
                        onClick = { daysBitmask = WeekdayMask.EVERY_DAY },
                        modifier = Modifier.weight(1f),
                    )
                    RepeatPresetChip(
                        label = "Weekdays",
                        selected = daysBitmask == WEEKDAYS_MASK,
                        onClick = { daysBitmask = WEEKDAYS_MASK },
                        modifier = Modifier.weight(1f),
                    )
                    RepeatPresetChip(
                        label = "Once",
                        selected = daysBitmask == 0,
                        onClick = { daysBitmask = 0 },
                        modifier = Modifier.weight(1f),
                    )
                }

                // 7x 48.dp circular toggle pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WeekdayMask.orderedDays.forEach { (mask, label) ->
                        val active = (daysBitmask and mask) != 0
                        val fullName = dayFullName(mask)
                        Surface(
                            onClick = { daysBitmask = daysBitmask xor mask },
                            modifier = Modifier
                                .size(48.dp)
                                .semantics {
                                    contentDescription = "$fullName, ${if (active) "selected" else "not selected"}"
                                },
                            shape = CircleShape,
                            color = Color.Transparent,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Surface(
                                    modifier = Modifier.size(40.dp),
                                    shape = CircleShape,
                                    color = if (active) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                    },
                                    border = if (active) {
                                        null
                                    } else {
                                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    },
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (active) {
                                                MaterialTheme.colorScheme.onPrimary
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

            // Footer buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Text(
                        text = "Cancel",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                Button(
                    onClick = {
                        onSave(
                            ScheduleItem(
                                id = initialItem?.id ?: 0L,
                                hour = hour.coerceIn(0, 23),
                                minute = minute.coerceIn(0, 59),
                                actionCode = resolvedActionCode,
                                daysBitmask = daysBitmask and WeekdayMask.EVERY_DAY,
                                isEnabled = initialItem?.isEnabled ?: true,
                            ),
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = CircleShape,
                ) {
                    Text(
                        text = "Save Schedule",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun TimeUnitStepper(
    label: String,
    value: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Surface(
                onClick = onDecrement,
                modifier = Modifier
                    .size(48.dp)
                    .semantics { contentDescription = "Decrease $label" },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Box(
                modifier = Modifier.width(42.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = String.format(Locale.US, "%02d", value),
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Surface(
                onClick = onIncrement,
                modifier = Modifier
                    .size(48.dp)
                    .semantics { contentDescription = "Increase $label" },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickTimeChip(
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 48.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = LedMonoStyles.monoSm,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun RepeatPresetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = CircleShape,
        color = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.secondary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SelectableModeRow(
    mode: DmxMode,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val extended = LedDmxThemeTokens.extendedColors
    val gradientColors = remember(mode.previewColors, extended) {
        val raw = mode.previewColors.map { Color(it.toArgbInt()) }
        when (raw.size) {
            0 -> listOf(extended.ledCyan, extended.ledViolet)
            1 -> listOf(raw[0], raw[0].copy(alpha = 0.7f))
            else -> raw
        }
    }

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        } else {
            Color.Transparent
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(28.dp)
                    .height(16.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Brush.horizontalGradient(gradientColors)),
            )
            Text(
                text = mode.badgeLabel,
                style = LedMonoStyles.monoSm,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Text(
                text = mode.displayTitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

private fun dayFullName(mask: Int): String = when (mask) {
    WeekdayMask.SUN -> "Sunday"
    WeekdayMask.MON -> "Monday"
    WeekdayMask.TUE -> "Tuesday"
    WeekdayMask.WED -> "Wednesday"
    WeekdayMask.THU -> "Thursday"
    WeekdayMask.FRI -> "Friday"
    WeekdayMask.SAT -> "Saturday"
    else -> "Day"
}
