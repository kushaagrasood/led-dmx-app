package com.kushaagra.leddmx.ui.color

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kushaagra.leddmx.ble.LedDmxProtocol
import com.kushaagra.leddmx.data.DEFAULT_SWATCHES
import com.kushaagra.leddmx.data.QuickScene
import com.kushaagra.leddmx.data.RgbColor
import com.kushaagra.leddmx.ui.DefaultQuickScenes
import com.kushaagra.leddmx.ui.theme.LedDmxTheme
import com.kushaagra.leddmx.ui.theme.LedDmxThemeTokens
import com.kushaagra.leddmx.ui.theme.LedMonoStyles
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun ColorScreen(
    selectedColor: RgbColor,
    isPowerOn: Boolean,
    kelvin: Int,
    brightness: Int,
    quickScenes: List<QuickScene>,
    customSwatches: List<RgbColor>,
    onColorChange: (RgbColor) -> Unit,
    onColorChangeFinished: (RgbColor) -> Unit,
    onKelvinChange: (Int) -> Unit,
    onKelvinChangeFinished: (Int) -> Unit,
    onBrightnessChange: (Int) -> Unit,
    onBrightnessChangeFinished: (Int) -> Unit,
    onApplyQuickScene: (QuickScene) -> Unit,
    onAddSwatch: (RgbColor) -> Unit,
    onRemoveSwatch: (RgbColor) -> Unit,
    modifier: Modifier = Modifier,
    showAmbientGlow: Boolean = true,
) {
    val activeColor = remember(selectedColor) { Color(selectedColor.toArgbInt()) }
    val clampedBrightness = brightness.coerceIn(
        LedDmxProtocol.MIN_BRIGHTNESS,
        LedDmxProtocol.MAX_BRIGHTNESS,
    )
    val clampedKelvin = kelvin.coerceIn(
        LedDmxProtocol.MIN_KELVIN,
        LedDmxProtocol.MAX_KELVIN,
    )
    var isKelvinExpanded by rememberSaveable { mutableStateOf(false) }
    val ambientGlow by animateColorAsState(
        targetValue = if (isPowerOn) activeColor.copy(alpha = 0.28f) else Color.Transparent,
        animationSpec = tween(durationMillis = 300, easing = EaseInOut),
        label = "screenAmbientGlow",
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                if (showAmbientGlow && ambientGlow.alpha > 0.01f) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0f to ambientGlow,
                                0.65f to Color.Transparent,
                            ),
                            center = Offset(size.width / 2f, 0f),
                            radius = size.height * 0.62f,
                        ),
                    )
                }
            }
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Screen header
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Color Studio",
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "RGBIC desk strip control",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Interactive HSV Color Wheel + Hex/RGB readout pill
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ColorWheel(
                selectedColor = selectedColor,
                isPowerOn = isPowerOn,
                onColorChange = onColorChange,
                onColorChangeFinished = onColorChangeFinished,
                modifier = Modifier
                    .fillMaxWidth(0.82f)
                    .widthIn(min = 216.dp, max = 288.dp)
                    .aspectRatio(1f),
            )

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(activeColor)
                            .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape),
                    )
                    Text(
                        text = "${selectedColor.toHex()} · ${selectedColor.toRgbLabel()}",
                        style = LedMonoStyles.monoMd,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        // Elevated Control Card: Brightness slider
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                BrightnessSliderSection(
                    brightness = clampedBrightness,
                    activeColor = activeColor,
                    onBrightnessChange = onBrightnessChange,
                    onBrightnessChangeFinished = onBrightnessChangeFinished,
                )
            }
        }

        // Quick Scenes 4-tile row
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Quick Scenes",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                quickScenes.forEach { scene ->
                    val isSelected = isPowerOn &&
                        abs(clampedBrightness - scene.brightness) <= 2 &&
                        colorsMatch(selectedColor, scene.color)
                    QuickSceneTile(
                        scene = scene,
                        selected = isSelected,
                        onClick = { onApplyQuickScene(scene) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Custom Swatches horizontal row
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Custom Swatches",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Tap to apply · Hold to remove",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            CustomSwatchesRow(
                swatches = customSwatches,
                selectedColor = selectedColor,
                onSelectSwatch = onColorChangeFinished,
                onRemoveSwatch = onRemoveSwatch,
                onAddSwatch = { onAddSwatch(selectedColor) },
            )
        }

        // Collapsible White Kelvin card (default collapsed)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .semantics { role = Role.Button }
                        .clickable { isKelvinExpanded = !isKelvinExpanded }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Thermostat,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "White Kelvin",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Text(
                            text = "${clampedKelvin}K",
                            style = LedMonoStyles.monoMd,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            maxLines = 1,
                        )
                    }
                    Icon(
                        imageVector = if (isKelvinExpanded) {
                            Icons.Rounded.ExpandLess
                        } else {
                            Icons.Rounded.ExpandMore
                        },
                        contentDescription = if (isKelvinExpanded) {
                            "Collapse White Kelvin"
                        } else {
                            "Expand White Kelvin"
                        },
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }

                AnimatedVisibility(
                    visible = isKelvinExpanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    ) {
                        KelvinSliderSection(
                            kelvin = clampedKelvin,
                            onKelvinChange = onKelvinChange,
                            onKelvinChangeFinished = onKelvinChangeFinished,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KelvinSliderSection(
    kelvin: Int,
    onKelvinChange: (Int) -> Unit,
    onKelvinChangeFinished: (Int) -> Unit,
) {
    val extended = LedDmxThemeTokens.extendedColors
    val kelvinThumbBorder = remember(kelvin) {
        Color(LedDmxProtocol.kelvinToRgb(kelvin).toArgbInt())
    }
    val kelvinGradient = remember(extended) {
        Brush.horizontalGradient(
            listOf(extended.ledSunset, extended.ledWarmWhite, extended.ledCoolBlue),
        )
    }

    val latestKelvin = remember { mutableIntStateOf(kelvin) }
    SideEffect { latestKelvin.intValue = kelvin }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Slider(
            value = kelvin.toFloat(),
            onValueChange = {
                val next = it.roundToInt().coerceIn(LedDmxProtocol.MIN_KELVIN, LedDmxProtocol.MAX_KELVIN)
                latestKelvin.intValue = next
                onKelvinChange(next)
            },
            onValueChangeFinished = {
                onKelvinChangeFinished(
                    latestKelvin.intValue.coerceIn(LedDmxProtocol.MIN_KELVIN, LedDmxProtocol.MAX_KELVIN),
                )
            },
            valueRange = LedDmxProtocol.MIN_KELVIN.toFloat()..LedDmxProtocol.MAX_KELVIN.toFloat(),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .semantics {
                    contentDescription = "White Kelvin temperature, $kelvin Kelvin"
                },
            thumb = {
                TactileSliderThumb(borderColor = kelvinThumbBorder)
            },
            track = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(CircleShape)
                        .background(kelvinGradient),
                )
            },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "2700K Warm",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "6500K Cool",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrightnessSliderSection(
    brightness: Int,
    activeColor: Color,
    onBrightnessChange: (Int) -> Unit,
    onBrightnessChangeFinished: (Int) -> Unit,
) {
    val clamped = brightness.coerceIn(LedDmxProtocol.MIN_BRIGHTNESS, LedDmxProtocol.MAX_BRIGHTNESS)
    val latestBrightness = remember { mutableIntStateOf(clamped) }
    SideEffect { latestBrightness.intValue = clamped }
    val fraction = (clamped - LedDmxProtocol.MIN_BRIGHTNESS).toFloat() /
        (LedDmxProtocol.MAX_BRIGHTNESS - LedDmxProtocol.MIN_BRIGHTNESS).toFloat()

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Brightness",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "$clamped%",
                style = LedMonoStyles.monoMd,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        Slider(
            value = clamped.toFloat(),
            onValueChange = {
                // Hardware safety: never send 0 brightness (causes firmware wrap glitch).
                val next = it.roundToInt().coerceIn(LedDmxProtocol.MIN_BRIGHTNESS, LedDmxProtocol.MAX_BRIGHTNESS)
                latestBrightness.intValue = next
                onBrightnessChange(next)
            },
            onValueChangeFinished = {
                onBrightnessChangeFinished(
                    latestBrightness.intValue.coerceIn(LedDmxProtocol.MIN_BRIGHTNESS, LedDmxProtocol.MAX_BRIGHTNESS),
                )
            },
            valueRange = LedDmxProtocol.MIN_BRIGHTNESS.toFloat()..LedDmxProtocol.MAX_BRIGHTNESS.toFloat(),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .semantics {
                    contentDescription = "Brightness, $clamped percent"
                },
            thumb = {
                TactileSliderThumb(borderColor = activeColor)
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
                            .fillMaxWidth(fraction.coerceIn(0f, 1f))
                            .height(12.dp)
                            .clip(CircleShape)
                            .background(activeColor),
                    )
                }
            },
        )
    }
}

@Composable
private fun TactileSliderThumb(borderColor: Color) {
    val extended = LedDmxThemeTokens.extendedColors
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(extended.thumbFill)
            .border(width = 3.dp, color = borderColor, shape = CircleShape),
    )
}

@Composable
private fun QuickSceneTile(
    scene: QuickScene,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = tween(durationMillis = 100, easing = EaseOut),
        label = "sceneScale",
    )
    val sceneColor = remember(scene.color) { Color(scene.color.toArgbInt()) }
    val icon = sceneIcon(scene.id)

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier
            .heightIn(min = 76.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .semantics {
                role = Role.Button
                contentDescription = "${scene.label} scene, ${scene.brightness}% brightness"
            },
        shape = RoundedCornerShape(16.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(sceneColor.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = sceneColor,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = scene.label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CustomSwatchesRow(
    swatches: List<RgbColor>,
    selectedColor: RgbColor,
    onSelectSwatch: (RgbColor) -> Unit,
    onRemoveSwatch: (RgbColor) -> Unit,
    onAddSwatch: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current

    LazyRow(
        contentPadding = PaddingValues(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(items = swatches, key = { it.toHex() }) { swatch ->
            val color = remember(swatch) { Color(swatch.toArgbInt()) }
            val isSelected = colorsMatch(swatch, selectedColor)

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(
                        width = if (isSelected) 3.dp else 1.dp,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color.White.copy(alpha = 0.2f)
                        },
                        shape = CircleShape,
                    )
                    .semantics {
                        role = Role.Button
                        contentDescription = "Apply swatch ${swatch.toHex()}. Long press to remove."
                    }
                    .combinedClickable(
                        onClick = { onSelectSwatch(swatch) },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onRemoveSwatch(swatch)
                        },
                    ),
            )
        }

        item(key = "add_swatch_button") {
            Surface(
                onClick = onAddSwatch,
                modifier = Modifier
                    .size(48.dp)
                    .semantics {
                        role = Role.Button
                        contentDescription = "Save current color as custom swatch"
                    },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

private fun sceneIcon(sceneId: String): ImageVector = when (sceneId) {
    "focus" -> Icons.Rounded.WbSunny
    "gaming" -> Icons.Rounded.SportsEsports
    "sunset" -> Icons.Rounded.WbTwilight
    "night" -> Icons.Rounded.Bedtime
    else -> Icons.Rounded.WbSunny
}

private fun colorsMatch(a: RgbColor, b: RgbColor): Boolean =
    abs(a.r - b.r) <= 3 && abs(a.g - b.g) <= 3 && abs(a.b - b.b) <= 3

@Preview(
    name = "Color Studio (Pastel Charcoal)",
    showBackground = true,
    backgroundColor = 0xFF100E08,
    widthDp = 390,
    heightDp = 844,
)
@Composable
private fun ColorScreenPreview() {
    LedDmxTheme {
        ColorScreen(
            selectedColor = RgbColor(220, 196, 135),
            isPowerOn = true,
            kelvin = 4200,
            brightness = 84,
            quickScenes = DefaultQuickScenes,
            customSwatches = DEFAULT_SWATCHES,
            onColorChange = {},
            onColorChangeFinished = {},
            onKelvinChange = {},
            onKelvinChangeFinished = {},
            onBrightnessChange = {},
            onBrightnessChangeFinished = {},
            onApplyQuickScene = {},
            onAddSwatch = {},
            onRemoveSwatch = {},
        )
    }
}
