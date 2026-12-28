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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kushaagra.leddmx.ble.LedDmxProtocol
import com.kushaagra.leddmx.data.RgbColor
import com.kushaagra.leddmx.data.RgbOrder
import com.kushaagra.leddmx.ui.theme.LedDmxTheme
import com.kushaagra.leddmx.ui.theme.LedDmxThemeTokens
import com.kushaagra.leddmx.ui.theme.LedMonoStyles
import kotlin.math.roundToInt

private const val DEFAULT_PIXEL_COUNT = 200
private val DEFAULT_RGB_ORDER = RgbOrder.GRB

private val TestRed = RgbColor(0xFF, 0x00, 0x00)
private val TestGreen = RgbColor(0x00, 0xFF, 0x00)
private val TestBlue = RgbColor(0x00, 0x00, 0xFF)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalibrationWizardCard(
    pixelCount: Int,
    rgbOrder: RgbOrder,
    onApply: (Int, RgbOrder) -> Unit,
    onResetDefaults: () -> Unit,
    onTestColor: (RgbColor, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val safePersistedPixels = pixelCount.coerceIn(LedDmxProtocol.MIN_PIXELS, LedDmxProtocol.MAX_PIXELS)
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

    val extended = LedDmxThemeTokens.extendedColors
    val pixelFraction = (draftPixels - LedDmxProtocol.MIN_PIXELS).toFloat() /
        (LedDmxProtocol.MAX_PIXELS - LedDmxProtocol.MIN_PIXELS).toFloat()

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header + Live badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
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
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Text(
                        text = "$draftPixels px · ${draftOrder.label}",
                        style = LedMonoStyles.monoSm,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        maxLines = 1,
                    )
                }
            }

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
                        shape = RoundedCornerShape(12.dp),
                        textStyle = LedMonoStyles.monoMd.copy(textAlign = TextAlign.Center),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    )
                }

                Slider(
                    value = draftPixels.toFloat(),
                    onValueChange = {
                        val next = it.roundToInt().coerceIn(
                            LedDmxProtocol.MIN_PIXELS,
                            LedDmxProtocol.MAX_PIXELS,
                        )
                        updateDraftPixels(next)
                    },
                    onValueChangeFinished = {
                        updateDraftPixels(latestPixels.intValue)
                    },
                    valueRange = LedDmxProtocol.MIN_PIXELS.toFloat()..LedDmxProtocol.MAX_PIXELS.toFloat(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .semantics {
                            contentDescription = "Pixel count, $draftPixels pixels"
                        },
                    thumb = {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(extended.thumbFill)
                                .border(
                                    width = 3.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = CircleShape,
                                ),
                        )
                    },
                    track = {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(12.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(pixelFraction.coerceIn(0f, 1f))
                                    .height(12.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                        }
                    },
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PixelStepButton("-10", Modifier.weight(1f)) { updateDraftPixels(draftPixels - 10) }
                    PixelStepButton("-1", Modifier.weight(1f)) { updateDraftPixels(draftPixels - 1) }
                    PixelStepButton("+1", Modifier.weight(1f)) { updateDraftPixels(draftPixels + 1) }
                    PixelStepButton("+10", Modifier.weight(1f)) { updateDraftPixels(draftPixels + 10) }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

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
                                onClick = { draftOrder = order },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                },
                                border = if (selected) {
                                    null
                                } else {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // R / G / B Test Swatches
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Channel Test Swatches",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Tap R, G, B — if strip color differs, pick the matching RGB order and apply.",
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
                        onClick = { onTestColor(TestRed, "Test R (#FF0000)") },
                        modifier = Modifier.weight(1f),
                    )
                    ChannelTestButton(
                        label = "Test G",
                        swatchColor = TestGreen,
                        onClick = { onTestColor(TestGreen, "Test G (#00FF00)") },
                        modifier = Modifier.weight(1f),
                    )
                    ChannelTestButton(
                        label = "Test B",
                        swatchColor = TestBlue,
                        onClick = { onTestColor(TestBlue, "Test B (#0000FF)") },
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

                OutlinedButton(
                    onClick = {
                        updateDraftPixels(DEFAULT_PIXEL_COUNT)
                        draftOrder = DEFAULT_RGB_ORDER
                        onResetDefaults()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Reset to Defaults (200 px · GRB)",
                        style = MaterialTheme.typography.labelLarge,
                    )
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
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
    name = "Calibration Wizard (Pastel Charcoal)",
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
