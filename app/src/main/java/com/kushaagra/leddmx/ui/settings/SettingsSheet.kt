package com.kushaagra.leddmx.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.BluetoothSearching
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kushaagra.leddmx.ble.LedDmxProtocol
import com.kushaagra.leddmx.data.AppColorScheme
import com.kushaagra.leddmx.data.BleConnectionState
import com.kushaagra.leddmx.data.HexDirection
import com.kushaagra.leddmx.data.HexLogEntry
import com.kushaagra.leddmx.data.RgbColor
import com.kushaagra.leddmx.data.RgbOrder
import com.kushaagra.leddmx.data.StripPreferences
import com.kushaagra.leddmx.ui.components.ExpressiveSectionCard
import com.kushaagra.leddmx.ui.components.rememberAppHaptics
import com.kushaagra.leddmx.ui.theme.LedDmxThemeTokens
import com.kushaagra.leddmx.ui.theme.LedExpressiveStyles
import com.kushaagra.leddmx.ui.theme.LedMonoStyles
import com.kushaagra.leddmx.ui.theme.colorSchemeFor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class QuickHexCommand(
    val label: String,
    val execute: (onFrame: (ByteArray, String) -> Unit, onDimWhite50: () -> Unit) -> Unit,
)

private val SmokeTestCommands = listOf(
    QuickHexCommand("Power ON") { send, _ -> send(LedDmxProtocol.power(true), "Power ON") },
    QuickHexCommand("Power OFF") { send, _ -> send(LedDmxProtocol.power(false), "Power OFF") },
    QuickHexCommand("Red") { send, _ -> send(LedDmxProtocol.staticRgb(255, 0, 0), "Static Red") },
    QuickHexCommand("Green") { send, _ -> send(LedDmxProtocol.staticRgb(0, 255, 0), "Static Green") },
    QuickHexCommand("Blue") { send, _ -> send(LedDmxProtocol.staticRgb(0, 0, 255), "Static Blue") },
    QuickHexCommand("Dim White 50% (0x09)") { _, dimWhite50 -> dimWhite50() },
    QuickHexCommand("Brightness 50%") { send, _ -> send(LedDmxProtocol.brightness(50), "Brightness 50%") },
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    connectionState: BleConnectionState,
    preferences: StripPreferences,
    hexLog: List<HexLogEntry>,
    rawHexInput: String,
    rawHexError: String?,
    onDismiss: () -> Unit,
    onSelectColorScheme: (AppColorScheme) -> Unit,
    onOpenDevicePicker: () -> Unit,
    onReconnect: () -> Unit,
    onDisconnect: () -> Unit,
    onRawHexInputChange: (String) -> Unit,
    onSendRawHex: () -> Unit,
    onSendProtocolFrame: (ByteArray, String) -> Unit,
    onSendDimWhite50: () -> Unit,
    onClearHexLog: () -> Unit,
    onApplyChipConfig: (Int, RgbOrder) -> Unit,
    onResetChipConfigDefaults: () -> Unit,
    onSendCalibrationTestColor: (RgbColor, String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = rememberAppHaptics()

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
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(
                    onClick = {
                        haptics.tap()
                        onDismiss()
                    },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close settings",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Colour Scheme 2x2 Grid
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Colour Scheme",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val rows = AppColorScheme.entries.chunked(2)
                rows.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        pair.forEach { scheme ->
                            ColorSchemeCard(
                                scheme = scheme,
                                selected = preferences.colorScheme == scheme,
                                onClick = {
                                    if (preferences.colorScheme != scheme) {
                                        haptics.tap()
                                    }
                                    onSelectColorScheme(scheme)
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // Hardware & Connection Card
            HardwareConnectionCard(
                preferences = preferences,
                connectionState = connectionState,
                onOpenDevicePicker = onOpenDevicePicker,
                onReconnect = onReconnect,
                onDisconnect = onDisconnect,
            )

            // Collapsible Calibration Wizard Card (collapsed by default — T-16)
            CalibrationWizardCard(
                pixelCount = preferences.pixelCount,
                rgbOrder = preferences.rgbOrder,
                onApply = onApplyChipConfig,
                onResetDefaults = onResetChipConfigDefaults,
                onTestColor = onSendCalibrationTestColor,
            )

            // Raw Hex Console Card
            RawHexConsoleCard(
                rawHexInput = rawHexInput,
                rawHexError = rawHexError,
                hexLog = hexLog,
                onRawHexInputChange = onRawHexInputChange,
                onSendRawHex = onSendRawHex,
                onSendProtocolFrame = onSendProtocolFrame,
                onSendDimWhite50 = onSendDimWhite50,
                onClearHexLog = onClearHexLog,
            )
        }
    }
}

@Composable
private fun ColorSchemeCard(
    scheme: AppColorScheme,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val previewPalette = remember(scheme) { colorSchemeFor(scheme) }

    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 84.dp),
        shape = RoundedCornerShape(20.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = if (selected) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    SwatchDot(previewPalette.background, previewPalette.outlineVariant)
                    SwatchDot(previewPalette.surfaceContainer, previewPalette.outlineVariant)
                    SwatchDot(previewPalette.primary, previewPalette.outlineVariant)
                    SwatchDot(previewPalette.secondary, previewPalette.outlineVariant)
                }
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = scheme.displayName,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = scheme.subtitle,
                    style = LedMonoStyles.monoSm,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SwatchDot(
    fill: Color,
    border: Color,
) {
    Box(
        modifier = Modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(fill)
            .border(1.dp, border, CircleShape),
    )
}

@Composable
private fun HardwareConnectionCard(
    preferences: StripPreferences,
    connectionState: BleConnectionState,
    onOpenDevicePicker: () -> Unit,
    onReconnect: () -> Unit,
    onDisconnect: () -> Unit,
) {
    val haptics = rememberAppHaptics()
    val extended = LedDmxThemeTokens.extendedColors
    val hasPairedDevice = preferences.deviceMac.isNotBlank()
    val (statusText, statusColor) = when (connectionState) {
        is BleConnectionState.Connected -> "Connected" to extended.bleOnline
        is BleConnectionState.Connecting -> "Connecting…" to extended.bleAmber
        is BleConnectionState.Error -> "Error" to MaterialTheme.colorScheme.error
        BleConnectionState.Disconnected -> if (hasPairedDevice) {
            "Disconnected" to MaterialTheme.colorScheme.onSurfaceVariant
        } else {
            "Not paired" to MaterialTheme.colorScheme.onSurfaceVariant
        }
    }

    ExpressiveSectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Hardware & Connection",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = statusText,
                style = LedExpressiveStyles.badgeCondensed,
                color = statusColor,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = if (hasPairedDevice) preferences.deviceName else "No strip paired",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (hasPairedDevice) preferences.deviceMac else "Not configured",
                style = LedMonoStyles.monoSm,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InfoPill("${preferences.pixelCount} px")
            InfoPill(preferences.rgbOrder.label)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!hasPairedDevice) {
                Button(
                    onClick = {
                        haptics.tap()
                        onOpenDevicePicker()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = CircleShape,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.BluetoothSearching,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Devices",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            } else {
                Surface(
                    onClick = {
                        haptics.tap()
                        onOpenDevicePicker()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.BluetoothSearching,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Devices",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            if (connectionState is BleConnectionState.Connected ||
                connectionState is BleConnectionState.Connecting
            ) {
                Surface(
                    onClick = {
                        haptics.tap()
                        onDisconnect()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Disconnect",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            } else {
                Button(
                    onClick = {
                        haptics.tap()
                        onReconnect()
                    },
                    enabled = hasPairedDevice,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = CircleShape,
                ) {
                    Text(
                        text = "Reconnect",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoPill(text: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Text(
            text = text,
            style = LedMonoStyles.monoSm,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun RawHexConsoleCard(
    rawHexInput: String,
    rawHexError: String?,
    hexLog: List<HexLogEntry>,
    onRawHexInputChange: (String) -> Unit,
    onSendRawHex: () -> Unit,
    onSendProtocolFrame: (ByteArray, String) -> Unit,
    onSendDimWhite50: () -> Unit,
    onClearHexLog: () -> Unit,
) {
    val haptics = rememberAppHaptics()
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss.SSS", Locale.US) }

    ExpressiveSectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Raw Hex Console",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            TextButton(
                onClick = {
                    haptics.tap()
                    onClearHexLog()
                },
                modifier = Modifier.heightIn(min = 48.dp),
                enabled = hexLog.isNotEmpty(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Clear",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = rawHexInput,
                onValueChange = onRawHexInputChange,
                modifier = Modifier.weight(1f),
                textStyle = LedMonoStyles.monoMd.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                placeholder = {
                    Text(
                        text = "7B FF 04 01 FF FF FF FF BF",
                        style = LedMonoStyles.monoSm,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                isError = rawHexError != null,
                supportingText = if (rawHexError != null) {
                    { Text(text = rawHexError, style = MaterialTheme.typography.bodySmall) }
                } else {
                    null
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Send,
                ),
                keyboardActions = KeyboardActions(onSend = {
                    haptics.tap()
                    onSendRawHex()
                }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = Color.Transparent,
                ),
            )

            Button(
                onClick = {
                    haptics.tap()
                    onSendRawHex()
                },
                modifier = Modifier.heightIn(min = 56.dp),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Send hex frame",
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Send",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        // Quick smoke-test chips (includes Dim White 50% (0x09))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(items = SmokeTestCommands, key = { it.label }) { cmd ->
                Surface(
                    onClick = {
                        haptics.tap()
                        cmd.execute(onSendProtocolFrame, onSendDimWhite50)
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = cmd.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Hex log well (borderless recessed lowest tonal layer)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 108.dp, max = 220.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
        ) {
            if (hexLog.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No BLE frames logged yet",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(
                        items = hexLog,
                        key = { index, it -> "${index}_${it.timestampMs}_${it.direction}" },
                    ) { _, entry ->
                        HexLogRow(
                            entry = entry,
                            formattedTime = timeFormatter.format(Date(entry.timestampMs)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HexLogRow(
    entry: HexLogEntry,
    formattedTime: String,
) {
    val extended = LedDmxThemeTokens.extendedColors
    val (badgeBg, badgeFg) = when (entry.direction) {
        HexDirection.TX -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        HexDirection.RX -> extended.bleOnlineContainer to extended.onBleOnlineContainer
        HexDirection.INFO -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        HexDirection.ERROR -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = badgeBg,
            ) {
                Text(
                    text = entry.direction.name,
                    style = LedMonoStyles.monoSm,
                    color = badgeFg,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            Text(
                text = formattedTime,
                style = LedMonoStyles.monoSm,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = entry.label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        if (entry.hex.isNotBlank()) {
            Text(
                text = entry.hex,
                style = LedMonoStyles.monoSm,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
