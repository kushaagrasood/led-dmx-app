package com.kushaagra.leddmx.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kushaagra.leddmx.ble.LedDmxProtocol
import com.kushaagra.leddmx.data.RgbColor
import com.kushaagra.leddmx.data.RgbOrder
import com.kushaagra.leddmx.ui.components.ExpressiveSectionCard
import com.kushaagra.leddmx.ui.components.ExpressiveSlider
import com.kushaagra.leddmx.ui.components.rememberAppHaptics
import com.kushaagra.leddmx.ui.theme.LedDmxTheme
import com.kushaagra.leddmx.ui.theme.LedMonoStyles

private const val DEFAULT_PIXEL_COUNT = 200
private val DEFAULT_RGB_ORDER = RgbOrder.GRB

private val TestRed = RgbColor(0xFF, 0x00, 0x00)
private val TestGreen = RgbColor(0x00, 0xFF, 0x00)
private val TestBlue = RgbColor(0x00, 0x00, 0xFF)

@Composable
fun CalibrationWizardCard(
    pixelCount: Int,
    rgbOrder: RgbOrder,
    onApply: (Int, RgbOrder) -> Unit,
    onResetDefaults: () -> Unit,
    onTestColor: (RgbColor, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberAppHaptics()
    val safePersistedPixels = pixelCount.coerceIn(LedDmxProtocol.MIN_PIXELS, LedDmxProtocol.MAX_PIXELS)
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    var draftPixels by remember(safePersistedPixels) { mutableIntStateOf(safePersistedPixels) }
    var draftPixelText by remember(safePersistedPixels) { mutableStateOf(safePersistedPixels.toString()) }
    var draftOrder by remember(rgbOrder) { mutableStateOf(rgbOrder) }

    val latestPixels = remember { mutableIntStateOf(draftPixels) }
    SideEffect { latestPixels.intValue = draftPixels }

    val updateDraftPixels: (Int) -> Unit = { value ->
        val clamped = value.coerceIn(LedDmxProtocol.MIN_PIXELS, LedDmxProtocol.MAX_PIXELS)
        draftPixels = clamped
        draftPixelText = clamped.toString()
        latestPixels.intValue = clamped
    }

    ExpressiveSectionCard(
        modifier = modifier,
        contentPadding = PaddingValues(0.dp),
        verticalSpacing = 0.dp,
    ) {
        // Collapsible Header (collapsed by default — T-16)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .semantics { role = Role.Button }
                .clickable {
                    haptics.tap()
                    isExpanded = !isExpanded
                }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = "Calibration Wizard",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
            ) {
                Text(
                    text = "$safePersistedPixels px · ${rgbOrder.label}",
                    style = LedMonoStyles.monoSm,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    maxLines = 1,
                )
            }

            Icon(
                imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (isExpanded) {
                    "Collapse Calibration Wizard"
                } else {
                    "Expand Calibration Wizard"
                },
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Pixel count section
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Pixel Count (SETPIX)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Range: 1–1024 addressable LEDs",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        OutlinedTextField(
                            value = draftPixelText,
                            onValueChange = { raw ->
                                val digitsOnly = raw.filter { it.isDigit() }.take(4)
                                draftPixelText = digitsOnly
                                val parsed = digitsOnly.toIntOrNull()
                                if (parsed != null) {
                                    val clamped = parsed.coerceIn(
                                        LedDmxProtocol.MIN_PIXELS,
                                        LedDmxProtocol.MAX_PIXELS,
                                    )
                                    draftPixels = clamped
                                    latestPixels.intValue = clamped
                                }
                            },
                            modifier = Modifier.width(104.dp),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            textStyle = LedMonoStyles.monoMd.copy(textAlign = TextAlign.Center),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = Color.Transparent,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            ),
                        )
                    }

                    ExpressiveSlider(
                        value = draftPixels,
                        valueRange = LedDmxProtocol.MIN_PIXELS..LedDmxProtocol.MAX_PIXELS,
                        onValueChange = updateDraftPixels,
                        onValueChangeFinished = updateDraftPixels,
                        activeColor = MaterialTheme.colorScheme.primary,
                        contentDescription = "Pixel count, $draftPixels pixels",
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PixelStepButton("-10", Modifier.weight(1f)) {
                            haptics.tap()
                            updateDraftPixels(draftPixels - 10)
                        }
                        PixelStepButton("-1", Modifier.weight(1f)) {
                            haptics.tap()
                            updateDraftPixels(draftPixels - 1)
                        }
                        PixelStepButton("+1", Modifier.weight(1f)) {
                            haptics.tap()
                            updateDraftPixels(draftPixels + 1)
                        }
                        PixelStepButton("+10", Modifier.weight(1f)) {
                            haptics.tap()
                            updateDraftPixels(draftPixels + 10)
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                // 4x3 RGB Channel Order Grid (12 options)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "RGB Channel Order",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val rows = RgbOrder.entries.chunked(3)
                    rows.forEach { trio ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            trio.forEach { order ->
                                val selected = order == draftOrder
                                Surface(
                                    onClick = {
                                        if (order != draftOrder) {
                                            haptics.tap()
                                        }
                                        draftOrder = order
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp),
                                    shape = if (selected) CircleShape else RoundedCornerShape(14.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                    },
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = order.label,
                                            style = LedMonoStyles.monoSm,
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
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                // Pure #FF0000 / #00FF00 / #0000FF R / G / B Test Swatches
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Channel Test Swatches",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Tap R, G, B — if strip colour differs, pick the matching RGB order and apply.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ChannelTestButton(
                            label = "Test R",
                            swatchColor = TestRed,
                            onClick = {
                                haptics.tap()
                                onTestColor(TestRed, "Test R (#FF0000)")
                            },
                            modifier = Modifier.weight(1f),
                        )
                        ChannelTestButton(
                            label = "Test G",
                            swatchColor = TestGreen,
                            onClick = {
                                haptics.tap()
                                onTestColor(TestGreen, "Test G (#00FF00)")
                            },
                            modifier = Modifier.weight(1f),
                        )
                        ChannelTestButton(
                            label = "Test B",
                            swatchColor = TestBlue,
                            onClick = {
                                haptics.tap()
                                onTestColor(TestBlue, "Test B (#0000FF)")
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Apply & Reset Actions
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val safePixels = latestPixels.intValue.coerceIn(
                                LedDmxProtocol.MIN_PIXELS,
                                LedDmxProtocol.MAX_PIXELS,
                            )
                            draftPixelText = safePixels.toString()
                            haptics.confirm()
                            onApply(safePixels, draftOrder)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                    ) {
                        Text(
                            text = "Apply Calibration (0x05)",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }

                    Surface(
                        onClick = {
                            updateDraftPixels(DEFAULT_PIXEL_COUNT)
                            draftOrder = DEFAULT_RGB_ORDER
                            haptics.confirm()
                            onResetDefaults()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Reset to Defaults (200 px · GRB)",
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
private fun PixelStepButton(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Box(contentAlignment = Alignment.Center) {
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
private fun ChannelTestButton(
    label: String,
    swatchColor: RgbColor,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val color = remember(swatchColor) { Color(swatchColor.toArgbInt()) }

    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = CircleShape,
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.5.dp, color),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(
                        width = 0.75.dp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f),
                        shape = CircleShape,
                    ),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

@Preview(
    name = "Calibration Wizard Collapsed",
    showBackground = true,
    backgroundColor = 0xFF100E08,
    widthDp = 390,
)
@Composable
private fun CalibrationWizardCardPreview() {
    LedDmxTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            CalibrationWizardCard(
                pixelCount = 200,
                rgbOrder = RgbOrder.GRB,
                onApply = { _, _ -> },
                onResetDefaults = {},
                onTestColor = { _, _ -> },
            )
        }
    }
}
