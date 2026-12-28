package com.kushaagra.leddmx.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kushaagra.leddmx.ui.theme.LedDmxThemeTokens
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Borderless tonal Material 3 Expressive container card.
 * Shows a `1.5.dp` primary border only when [highlighted] is true.
 */
@Composable
fun ExpressiveSectionCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    shape: Shape = RoundedCornerShape(26.dp),
    contentPadding: PaddingValues = PaddingValues(16.dp),
    verticalSpacing: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = containerColor,
        border = if (highlighted) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(verticalSpacing),
            content = content,
        )
    }
}

/**
 * Chunky `18.dp` Material 3 Expressive capsule slider with optional animated sinusoidal
 * active wave and a tactile `6.dp × 28.dp` vertical capsule thumb.
 *
 * Uses `awaitHorizontalTouchSlopOrCancellation` so vertical scrolling inside parent containers
 * stays responsive while still supporting crisp taps and horizontal drags.
 */
@Composable
fun ExpressiveSlider(
    value: Int,
    valueRange: IntRange,
    onValueChange: (Int) -> Unit,
    onValueChangeFinished: (Int) -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    activeBrush: Brush? = null,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    thumbColor: Color = LedDmxThemeTokens.extendedColors.thumbFill,
    wavy: Boolean = false,
) {
    val minVal = valueRange.first
    val maxVal = valueRange.last.coerceAtLeast(minVal + 1)
    val effectiveRange = minVal..maxVal
    val span = (maxVal - minVal).toFloat()
    val clamped = value.coerceIn(minVal, maxVal)
    val fraction = ((clamped - minVal) / span).coerceIn(0f, 1f)

    val latestValue = remember { mutableIntStateOf(clamped) }
    SideEffect { latestValue.intValue = clamped }

    val haptics = rememberAppHaptics()
    val latestHaptics by rememberUpdatedState(haptics)
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)
    val outlineHintColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f)
    val density = LocalDensity.current
    val wavePath = remember { Path() }
    val resolvedActiveBrush = remember(activeBrush, activeColor) {
        activeBrush ?: SolidColor(activeColor)
    }
    val waveStroke = remember(density) {
        Stroke(width = with(density) { 6.dp.toPx() }, cap = StrokeCap.Round)
    }
    val thumbRingStroke = remember(density) {
        Stroke(width = with(density) { 1.dp.toPx() })
    }

    val wavePhaseState: State<Float>? = if (wavy) {
        val transition = rememberInfiniteTransition(label = "expressiveSliderWave")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "wavePhase",
        )
    } else {
        null
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics {
                this.contentDescription = contentDescription
                this.stateDescription = clamped.toString()
                this.progressBarRangeInfo = ProgressBarRangeInfo(
                    current = clamped.toFloat(),
                    range = minVal.toFloat()..maxVal.toFloat(),
                )
            }
            .pointerInput(minVal, maxVal) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val thumbInsetPx = 10.dp.toPx()
                    val usableWidth = (size.width.toFloat() - (thumbInsetPx * 2f)).coerceAtLeast(1f)
                    fun xToValue(x: Float): Int {
                        val frac = ((x - thumbInsetPx) / usableWidth).coerceIn(0f, 1f)
                        return (minVal + frac * span).roundToInt().coerceIn(minVal, maxVal)
                    }

                    val initialX = down.position.x
                    val downValue = latestValue.intValue
                    var lastTickDetent = detentKey(downValue, effectiveRange)
                    val dragStart = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ ->
                        change.consume()
                    }
                    if (dragStart != null) {
                        var currentVal = xToValue(dragStart.position.x)
                        var lastX = dragStart.position.x
                        val startPrevValue = latestValue.intValue
                        if (currentVal != startPrevValue) {
                            val startDetent = detentKey(currentVal, effectiveRange)
                            if (currentVal == effectiveRange.first ||
                                currentVal == effectiveRange.last ||
                                startDetent != detentKey(startPrevValue, effectiveRange)
                            ) {
                                latestHaptics.tick()
                                lastTickDetent = startDetent
                            }
                        }
                        latestValue.intValue = currentVal
                        latestOnValueChange(currentVal)
                        while (true) {
                            val event = awaitPointerEvent()
                            val pointer = event.changes.firstOrNull { it.id == dragStart.id } ?: break
                            if (!pointer.pressed) {
                                pointer.consume()
                                break
                            }
                            if (pointer.position.x != lastX) {
                                pointer.consume()
                                lastX = pointer.position.x
                                currentVal = xToValue(lastX)
                                val prevValue = latestValue.intValue
                                if (currentVal != prevValue) {
                                    val nextDetent = detentKey(currentVal, effectiveRange)
                                    if (currentVal == effectiveRange.first ||
                                        currentVal == effectiveRange.last ||
                                        nextDetent != lastTickDetent
                                    ) {
                                        latestHaptics.tick()
                                        lastTickDetent = nextDetent
                                    }
                                    latestValue.intValue = currentVal
                                    latestOnValueChange(currentVal)
                                }
                            } else {
                                pointer.consume()
                            }
                        }
                        latestOnValueChangeFinished(latestValue.intValue.coerceIn(minVal, maxVal))
                    } else {
                        val upChange = currentEvent.changes.firstOrNull { it.id == down.id }
                        if (upChange == null || (!upChange.pressed && !upChange.isConsumed)) {
                            val tappedVal = xToValue(initialX)
                            if (tappedVal != downValue) {
                                if (tappedVal == effectiveRange.first || tappedVal == effectiveRange.last) {
                                    latestHaptics.tick()
                                } else {
                                    latestHaptics.tap()
                                }
                            }
                            latestValue.intValue = tappedVal
                            latestOnValueChange(tappedVal)
                            latestOnValueChangeFinished(tappedVal)
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp),
        ) {
            val centerY = size.height / 2f
            val trackHeightPx = 18.dp.toPx()
            val trackRadiusPx = trackHeightPx / 2f
            val thumbWidthPx = 6.dp.toPx()
            val thumbHeightPx = 28.dp.toPx()
            val thumbInsetPx = 10.dp.toPx()
            val thumbGapPx = 5.dp.toPx()
            val usableWidth = (size.width - thumbInsetPx * 2f).coerceAtLeast(1f)
            val thumbCenterX = thumbInsetPx + usableWidth * fraction

            if (wavy) {
                val wavePhase = wavePhaseState?.value ?: 0f
                // Slim rounded inactive track behind the tail so the animated wave reads crisply.
                val inactiveTrackH = 12.dp.toPx()
                val inactiveStart = (thumbCenterX + thumbWidthPx / 2f + thumbGapPx).coerceAtMost(size.width)
                if (inactiveStart < size.width) {
                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset(inactiveStart, centerY - inactiveTrackH / 2f),
                        size = Size((size.width - inactiveStart).coerceAtLeast(0f), inactiveTrackH),
                        cornerRadius = CornerRadius(inactiveTrackH / 2f, inactiveTrackH / 2f),
                    )
                }

                val waveStartX = 4.dp.toPx()
                val waveEndX = (thumbCenterX - thumbWidthPx / 2f - thumbGapPx).coerceAtLeast(waveStartX)
                val waveStrokePx = waveStroke.width
                val amplitudePx = 3.2.dp.toPx()
                val wavelengthPx = 24.dp.toPx()
                if (waveEndX - waveStartX > 2.dp.toPx()) {
                    wavePath.rewind()
                    val stepPx = 2.dp.toPx()
                    var x = waveStartX
                    var first = true
                    while (x <= waveEndX) {
                        val angle = ((x - waveStartX) / wavelengthPx) * (2.0 * PI).toFloat() - wavePhase
                        val y = centerY + sin(angle) * amplitudePx
                        if (first) {
                            wavePath.moveTo(x, y)
                            first = false
                        } else {
                            wavePath.lineTo(x, y)
                        }
                        x += stepPx
                    }
                    val endAngle = ((waveEndX - waveStartX) / wavelengthPx) * (2.0 * PI).toFloat() - wavePhase
                    wavePath.lineTo(waveEndX, centerY + sin(endAngle) * amplitudePx)
                    drawPath(
                        path = wavePath,
                        brush = resolvedActiveBrush,
                        style = waveStroke,
                    )
                } else {
                    drawLine(
                        brush = resolvedActiveBrush,
                        start = Offset(waveStartX, centerY),
                        end = Offset(waveEndX, centerY),
                        strokeWidth = waveStrokePx,
                        cap = StrokeCap.Round,
                    )
                }
            } else {
                // Chunky 18.dp capsule track + solid/gradient active fill
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(0f, centerY - trackHeightPx / 2f),
                    size = Size(size.width, trackHeightPx),
                    cornerRadius = CornerRadius(trackRadiusPx, trackRadiusPx),
                )

                val fillEndX = (thumbCenterX - thumbWidthPx / 2f - 2.dp.toPx()).coerceAtLeast(0f)
                if (fillEndX > 2.dp.toPx()) {
                    drawRoundRect(
                        brush = resolvedActiveBrush,
                        topLeft = Offset(0f, centerY - trackHeightPx / 2f),
                        size = Size(fillEndX, trackHeightPx),
                        cornerRadius = CornerRadius(trackRadiusPx, trackRadiusPx),
                    )
                }
            }

            // Tactile vertical capsule thumb (6.dp × 28.dp) with subtle ring for light/dark legibility
            val thumbLeft = thumbCenterX - thumbWidthPx / 2f
            val thumbTop = centerY - thumbHeightPx / 2f
            val thumbCorner = CornerRadius(thumbWidthPx / 2f, thumbWidthPx / 2f)
            drawRoundRect(
                color = thumbColor,
                topLeft = Offset(thumbLeft, thumbTop),
                size = Size(thumbWidthPx, thumbHeightPx),
                cornerRadius = thumbCorner,
            )
            drawRoundRect(
                color = outlineHintColor,
                topLeft = Offset(thumbLeft, thumbTop),
                size = Size(thumbWidthPx, thumbHeightPx),
                cornerRadius = thumbCorner,
                style = thumbRingStroke,
            )
        }
    }
}

/**
 * Material 3 Expressive button group where the selected item morphs into a pill (full-round
 * radius) and unselected items rest as soft `14.dp` squircles with zero noisy grey borders.
 */
@Composable
fun <T> ExpressiveSegmentedRow(
    items: List<T>,
    selectedItem: T,
    onSelectItem: (T) -> Unit,
    labelFor: (T) -> String,
    modifier: Modifier = Modifier,
    iconFor: ((T) -> ImageVector)? = null,
    selectedContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    selectedContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    unselectedContainerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    unselectedContentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val haptics = rememberAppHaptics()

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { item ->
            val isSelected = item == selectedItem
            val cornerRadius by animateDpAsState(
                targetValue = if (isSelected) 24.dp else 14.dp,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
                label = "segmentRadius",
            )
            val containerColor by animateColorAsState(
                targetValue = if (isSelected) selectedContainerColor else unselectedContainerColor,
                animationSpec = tween(durationMillis = 160),
                label = "segmentContainer",
            )
            val contentColor by animateColorAsState(
                targetValue = if (isSelected) selectedContentColor else unselectedContentColor,
                animationSpec = tween(durationMillis = 160),
                label = "segmentContent",
            )
            val icon = iconFor?.invoke(item)

            Surface(
                onClick = {
                    if (item != selectedItem) {
                        haptics.tap()
                    }
                    onSelectItem(item)
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .semantics {
                        role = Role.Tab
                        selected = isSelected
                    },
                shape = RoundedCornerShape(cornerRadius),
                color = containerColor,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = labelFor(item),
                        style = MaterialTheme.typography.labelLarge,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun detentKey(v: Int, range: IntRange): Int {
    if (v <= range.first) return -1
    if (v >= range.last) return 11
    val span = (range.last - range.first).coerceAtLeast(1)
    return (((v - range.first).toLong() * 10L) / span.toLong()).toInt().coerceIn(0, 9)
}
