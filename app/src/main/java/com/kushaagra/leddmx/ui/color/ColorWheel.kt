package com.kushaagra.leddmx.ui.color

import android.graphics.Color as AndroidColor
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kushaagra.leddmx.data.RgbColor
import com.kushaagra.leddmx.ui.components.rememberAppHaptics
import com.kushaagra.leddmx.ui.theme.LedDmxTheme
import com.kushaagra.leddmx.ui.theme.LedDmxThemeTokens
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private val HueSweepColors = listOf(
    Color(0xFFFF0000), // 0°   Red
    Color(0xFFFFFF00), // 60°  Yellow
    Color(0xFF00FF00), // 120° Green
    Color(0xFF00FFFF), // 180° Cyan
    Color(0xFF0000FF), // 240° Blue
    Color(0xFFFF00FF), // 300° Magenta
    Color(0xFFFF0000), // 360° Red
)

private val WheelRimColor = Color.White.copy(alpha = 0.14f)

/**
 * Stateless interactive HSV Color Wheel rendered with Canvas.
 * Emits [onColorChange] on press/drag and [onColorChangeFinished] when the gesture ends.
 */
@Composable
fun ColorWheel(
    selectedColor: RgbColor,
    isPowerOn: Boolean,
    onColorChange: (RgbColor) -> Unit,
    onColorChangeFinished: (RgbColor) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LedDmxThemeTokens.extendedColors
    val haptics = rememberAppHaptics()
    val currentHaptics by rememberUpdatedState(haptics)
    val currentOnChange by rememberUpdatedState(onColorChange)
    val currentOnFinished by rememberUpdatedState(onColorChangeFinished)

    // Preserve hue angle cleanly when saturation approaches zero (white).
    var lastHue by remember { mutableFloatStateOf(43f) }
    val hsv = remember(selectedColor) {
        FloatArray(3).also { out ->
            AndroidColor.RGBToHSV(
                selectedColor.r.coerceIn(0, 255),
                selectedColor.g.coerceIn(0, 255),
                selectedColor.b.coerceIn(0, 255),
                out,
            )
        }
    }
    SideEffect {
        if (hsv[1] > 0.02f) {
            lastHue = hsv[0]
        }
    }
    val thumbHue = if (hsv[1] > 0.02f) hsv[0] else lastHue
    val thumbSat = hsv[1].coerceIn(0f, 1f)

    val activeComposeColor = remember(selectedColor) {
        Color(selectedColor.toArgbInt())
    }
    val glowColor by animateColorAsState(
        targetValue = if (isPowerOn) activeComposeColor.copy(alpha = 0.34f) else Color.Transparent,
        animationSpec = tween(durationMillis = 300, easing = EaseInOut),
        label = "wheelGlow",
    )

    Box(
        modifier = modifier
            .semantics {
                contentDescription = "Colour wheel, selected ${selectedColor.toHex()}, RGB ${selectedColor.toRgbLabel()}"
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val wheelRadius = (minOf(size.width, size.height) / 2f) * 0.86f
                        val distance = hypot(down.position.x - center.x, down.position.y - center.y)
                        if (distance > wheelRadius + 20.dp.toPx()) {
                            return@awaitEachGesture
                        }

                        var latest = pointToRgb(down.position, center, wheelRadius)
                        down.consume()
                        currentHaptics.tap()
                        currentOnChange(latest)

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                change.consume()
                                currentOnFinished(latest)
                                break
                            }
                            change.consume()
                            if (change.position != change.previousPosition) {
                                latest = pointToRgb(change.position, center, wheelRadius)
                                currentOnChange(latest)
                            }
                        }
                    }
                },
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val wheelRadius = (size.minDimension / 2f) * 0.86f
            val glowRadius = size.minDimension / 2f

            // Ambient outer glow
            if (glowColor.alpha > 0.01f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.55f to glowColor,
                            1f to Color.Transparent,
                        ),
                        center = center,
                        radius = glowRadius,
                    ),
                    radius = glowRadius,
                    center = center,
                )
            }

            // Hue sweep gradient disc
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = HueSweepColors,
                    center = center,
                ),
                radius = wheelRadius,
                center = center,
            )

            // Radial white-to-transparent overlay for saturation
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, Color.White.copy(alpha = 0f)),
                    center = center,
                    radius = wheelRadius,
                ),
                radius = wheelRadius,
                center = center,
            )

            // Crisp hairline border for OLED edge definition
            drawCircle(
                color = WheelRimColor,
                radius = wheelRadius,
                center = center,
                style = Stroke(width = 1.dp.toPx()),
            )

            // Dim gently when strip power is OFF
            if (!isPowerOn) {
                drawCircle(
                    color = Color.Black.copy(alpha = 0.28f),
                    radius = wheelRadius,
                    center = center,
                )
            }

            // Tactile 24.dp white-ringed thumb
            val angleRad = Math.toRadians(thumbHue.toDouble())
            val thumbOffset = Offset(
                x = center.x + (cos(angleRad) * thumbSat * wheelRadius).toFloat(),
                y = center.y + (sin(angleRad) * thumbSat * wheelRadius).toFloat(),
            )
            val thumbRadius = 12.dp.toPx()

            drawCircle(
                color = Color.Black.copy(alpha = 0.35f),
                radius = thumbRadius + 2.dp.toPx(),
                center = thumbOffset,
            )
            drawCircle(
                color = activeComposeColor,
                radius = thumbRadius,
                center = thumbOffset,
            )
            drawCircle(
                color = extended.thumbFill,
                radius = thumbRadius,
                center = thumbOffset,
                style = Stroke(width = 3.dp.toPx()),
            )
        }
    }
}

private fun pointToRgb(position: Offset, center: Offset, radius: Float): RgbColor {
    val dx = position.x - center.x
    val dy = position.y - center.y
    val dist = hypot(dx, dy)
    val saturation = if (radius > 0f) (dist / radius).coerceIn(0f, 1f) else 0f
    var hue = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
    if (hue < 0f) hue += 360f
    val argb = AndroidColor.HSVToColor(floatArrayOf(hue, saturation, 1f))
    return RgbColor(
        r = AndroidColor.red(argb),
        g = AndroidColor.green(argb),
        b = AndroidColor.blue(argb),
    )
}

@Preview(name = "Colour Wheel (Pastel Charcoal)", showBackground = true, backgroundColor = 0xFF100E08)
@Composable
private fun ColorWheelPreview() {
    LedDmxTheme {
        Box(
            modifier = Modifier
                .size(300.dp)
                .padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            ColorWheel(
                selectedColor = RgbColor(220, 196, 135),
                isPowerOn = true,
                onColorChange = {},
                onColorChangeFinished = {},
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
