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
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kushaagra.leddmx.ble.LedDmxProtocol
import com.kushaagra.leddmx.data.DEFAULT_SWATCHES
import com.kushaagra.leddmx.data.DefaultQuickScenes
import com.kushaagra.leddmx.data.ModeCatalog
import com.kushaagra.leddmx.data.QuickScene
import com.kushaagra.leddmx.data.RgbColor
import com.kushaagra.leddmx.data.SceneTargetType
import com.kushaagra.leddmx.ui.components.ExpressiveSectionCard
import com.kushaagra.leddmx.ui.components.ExpressiveSlider
import com.kushaagra.leddmx.ui.components.rememberAppHaptics
import com.kushaagra.leddmx.ui.theme.LedDmxTheme
import com.kushaagra.leddmx.ui.theme.LedDmxThemeTokens
import com.kushaagra.leddmx.ui.theme.LedExpressiveStyles
import com.kushaagra.leddmx.ui.theme.LedMonoStyles
import kotlin.math.abs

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
    bottomBarClearance: Dp = 0.dp,
    onAddQuickScene: () -> Unit = {},
    onEditQuickScene: (QuickScene) -> Unit = {},
    onResetQuickScenes: () -> Unit = {},
    onResetSwatches: () -> Unit = {},
) {
    val haptics = rememberAppHaptics()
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
    var showResetScenesDialog by rememberSaveable { mutableStateOf(false) }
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
            .padding(top = 8.dp, bottom = bottomBarClearance + 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Screen header
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Colour Studio",
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "RGBIC desk strip control",
                style = LedExpressiveStyles.editorialSubtitle,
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
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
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
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f),
                                shape = CircleShape,
                            ),
                    )
                    Text(
                        text = "${selectedColor.toHex()} · ${selectedColor.toRgbLabel()}",
                        style = LedMonoStyles.monoMd,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        // Elevated Tonal Card: Brightness slider (1..100 strictly clamped)
        ExpressiveSectionCard(verticalSpacing = 6.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Brightness",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "$clampedBrightness%",
                    style = LedMonoStyles.monoMd,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            ExpressiveSlider(
                value = clampedBrightness,
                valueRange = LedDmxProtocol.MIN_BRIGHTNESS..LedDmxProtocol.MAX_BRIGHTNESS,
                onValueChange = { next ->
                    onBrightnessChange(
                        next.coerceIn(LedDmxProtocol.MIN_BRIGHTNESS, LedDmxProtocol.MAX_BRIGHTNESS),
                    )
                },
                onValueChangeFinished = { next ->
                    onBrightnessChangeFinished(
                        next.coerceIn(LedDmxProtocol.MIN_BRIGHTNESS, LedDmxProtocol.MAX_BRIGHTNESS),
                    )
                },
                activeColor = activeColor,
                contentDescription = "Brightness, $clampedBrightness percent",
            )
        }

        // Editable Quick Scenes 2-column grid (T-14)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Quick Scenes",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TextButton(
                        onClick = {
                            haptics.tap()
                            showResetScenesDialog = true
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = "Reset",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Surface(
                        onClick = {
                            haptics.tap()
                            onAddQuickScene()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics {
                                role = Role.Button
                                contentDescription = "Create a new quick scene"
                            },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "New",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            if (quickScenes.isEmpty()) {
                ExpressiveSectionCard {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "No quick scenes saved",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Create a custom scene or restore the built-in presets.",
                            style = LedExpressiveStyles.editorialSubtitle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = {
                                haptics.confirm()
                                onResetQuickScenes()
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = CircleShape,
                        ) {
                            Text(
                                text = "Restore Defaults",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    quickScenes.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            pair.forEach { scene ->
                                val isSelected = isPowerOn && when (scene.targetType) {
                                    SceneTargetType.SOLID_RGB -> {
                                        abs(clampedBrightness - scene.brightness.coerceIn(1, 100)) <= 2 &&
                                            colorsMatch(selectedColor, scene.color)
                                    }
                                    SceneTargetType.KELVIN -> {
                                        val targetK = scene.kelvin
                                        targetK != null &&
                                            abs(clampedBrightness - scene.brightness.coerceIn(1, 100)) <= 2 &&
                                            abs(clampedKelvin - targetK) <= 80 &&
                                            colorsMatch(selectedColor, LedDmxProtocol.kelvinToRgb(targetK))
                                    }
                                    SceneTargetType.DMX_MODE -> false
                                }
                                QuickSceneCard(
                                    scene = scene,
                                    selected = isSelected,
                                    onApply = { onApplyQuickScene(scene) },
                                    onEdit = { onEditQuickScene(scene) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Custom Swatches horizontal row
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Custom Swatches",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    TextButton(
                        onClick = {
                            haptics.confirm()
                            onResetSwatches()
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = "Reset",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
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
        ExpressiveSectionCard(
            contentPadding = PaddingValues(0.dp),
            verticalSpacing = 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .semantics { role = Role.Button }
                    .clickable {
                        haptics.tap()
                        isKelvinExpanded = !isKelvinExpanded
                    }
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

    if (showResetScenesDialog) {
        AlertDialog(
            onDismissRequest = { showResetScenesDialog = false },
            title = {
                Text(
                    text = "Reset Quick Scenes?",
                    style = MaterialTheme.typography.headlineMedium,
                )
            },
            text = {
                Text(
                    text = "This replaces your custom scenes with the 4 built-in presets.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        haptics.tap()
                        showResetScenesDialog = false
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        text = "Cancel",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        haptics.confirm()
                        showResetScenesDialog = false
                        onResetQuickScenes()
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        text = "Reset",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
        )
    }
}

@Composable
private fun KelvinSliderSection(
    kelvin: Int,
    onKelvinChange: (Int) -> Unit,
    onKelvinChangeFinished: (Int) -> Unit,
) {
    val extended = LedDmxThemeTokens.extendedColors
    val kelvinGradient = remember(extended) {
        Brush.horizontalGradient(
            listOf(extended.ledSunset, extended.ledWarmWhite, extended.ledCoolBlue),
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ExpressiveSlider(
            value = kelvin.coerceIn(LedDmxProtocol.MIN_KELVIN, LedDmxProtocol.MAX_KELVIN),
            valueRange = LedDmxProtocol.MIN_KELVIN..LedDmxProtocol.MAX_KELVIN,
            onValueChange = { next ->
                onKelvinChange(next.coerceIn(LedDmxProtocol.MIN_KELVIN, LedDmxProtocol.MAX_KELVIN))
            },
            onValueChangeFinished = { next ->
                onKelvinChangeFinished(next.coerceIn(LedDmxProtocol.MIN_KELVIN, LedDmxProtocol.MAX_KELVIN))
            },
            activeBrush = kelvinGradient,
            contentDescription = "White Kelvin, $kelvin Kelvin",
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickSceneCard(
    scene: QuickScene,
    selected: Boolean,
    onApply: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberAppHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = tween(durationMillis = 100, easing = EaseOut),
        label = "sceneScale",
    )

    val safeBrightness = scene.brightness.coerceIn(
        LedDmxProtocol.MIN_BRIGHTNESS,
        LedDmxProtocol.MAX_BRIGHTNESS,
    )
    val subtitle = remember(scene) {
        when (scene.targetType) {
            SceneTargetType.KELVIN -> "${scene.kelvin ?: 4200}K · $safeBrightness%"
            SceneTargetType.DMX_MODE -> {
                val code = scene.modeCode ?: ModeCatalog.AUTO_MODE_CODE
                val badge = if (code == ModeCatalog.AUTO_MODE_CODE) {
                    "AUTO"
                } else {
                    "DMX #${code.toString().padStart(3, '0')}"
                }
                "$badge · $safeBrightness%"
            }
            SceneTargetType.SOLID_RGB -> "${scene.color.toHex()} · $safeBrightness%"
        }
    }

    val swatchBrush = remember(scene) {
        when (scene.targetType) {
            SceneTargetType.DMX_MODE -> {
                val raw = ModeCatalog.findByCode(scene.modeCode ?: ModeCatalog.AUTO_MODE_CODE)
                    ?.previewColors
                    ?.map { Color(it.toArgbInt()) }
                    .orEmpty()
                when (raw.size) {
                    0 -> Brush.horizontalGradient(listOf(Color(0xFFDCC487), Color(0xFF80DEEA)))
                    1 -> Brush.horizontalGradient(listOf(raw[0], raw[0].copy(alpha = 0.72f)))
                    else -> Brush.horizontalGradient(raw)
                }
            }
            SceneTargetType.KELVIN -> {
                val kColor = Color(LedDmxProtocol.kelvinToRgb(scene.kelvin ?: 4200).toArgbInt())
                Brush.horizontalGradient(listOf(kColor, kColor))
            }
            SceneTargetType.SOLID_RGB -> {
                val c = Color(scene.color.toArgbInt())
                Brush.horizontalGradient(listOf(c, c))
            }
        }
    }

    Surface(
        modifier = modifier
            .heightIn(min = 104.dp)
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
            }
            .clip(RoundedCornerShape(22.dp))
            .semantics {
                role = Role.Button
                contentDescription = "${scene.label} scene, $subtitle. Tap to apply, long press to edit."
            }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptics.tap()
                    onApply()
                },
                onLongClick = {
                    haptics.longPress()
                    onEdit()
                },
            ),
        shape = RoundedCornerShape(22.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.62f)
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
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(12.dp)
                        .clip(CircleShape)
                        .background(swatchBrush)
                        .border(
                            width = 0.75.dp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f),
                            shape = CircleShape,
                        ),
                )
                IconButton(
                    onClick = {
                        haptics.tap()
                        onEdit()
                    },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit ${scene.label} scene",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Text(
                text = scene.label,
                style = LedExpressiveStyles.cardTitleBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 10.dp),
            )
            Text(
                text = subtitle,
                style = LedMonoStyles.monoSm,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 10.dp),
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
    val haptics = rememberAppHaptics()

    LazyRow(
        contentPadding = PaddingValues(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(
            items = swatches,
            key = { it.toHex() },
            contentType = { "swatch" },
        ) { swatch ->
            val color = remember(swatch) { Color(swatch.toArgbInt()) }
            val isSelected = colorsMatch(swatch, selectedColor)
            val innerRingColor = if (color.luminance() > 0.55f) {
                Color.Black.copy(alpha = 0.45f)
            } else {
                Color.White.copy(alpha = 0.7f)
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(
                        width = if (isSelected) 3.dp else 1.5.dp,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.26f)
                        },
                        shape = CircleShape,
                    )
                    .semantics {
                        role = Role.Button
                        contentDescription = "Apply swatch ${swatch.toHex()}. Long press to remove."
                    }
                    .combinedClickable(
                        onClick = {
                            haptics.tap()
                            onSelectSwatch(swatch)
                        },
                        onLongClick = {
                            haptics.longPress()
                            onRemoveSwatch(swatch)
                        },
                    ),
            ) {
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(3.dp)
                            .border(
                                width = 1.5.dp,
                                color = innerRingColor,
                                shape = CircleShape,
                            ),
                    )
                }
            }
        }

        item(key = "add_swatch_button", contentType = "add_swatch") {
            Surface(
                onClick = {
                    haptics.tap()
                    onAddSwatch()
                },
                modifier = Modifier
                    .size(48.dp)
                    .semantics {
                        role = Role.Button
                        contentDescription = "Save current colour as custom swatch"
                    },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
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

private fun colorsMatch(a: RgbColor, b: RgbColor): Boolean =
    abs(a.r - b.r) <= 3 && abs(a.g - b.g) <= 3 && abs(a.b - b.b) <= 3

@Preview(
    name = "Colour Studio (Pastel Charcoal)",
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
