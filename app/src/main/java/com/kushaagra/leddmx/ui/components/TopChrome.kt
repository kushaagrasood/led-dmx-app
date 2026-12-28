package com.kushaagra.leddmx.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kushaagra.leddmx.data.ActiveLightSource
import com.kushaagra.leddmx.data.BleConnectionState
import com.kushaagra.leddmx.ui.theme.LedDmxThemeTokens
import com.kushaagra.leddmx.ui.theme.LedExpressiveStyles

@Composable
fun TopChrome(
    title: String,
    connectionState: BleConnectionState,
    isPowerOn: Boolean,
    activeLedColor: Color,
    onBlePillClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onPowerToggle: () -> Unit,
    modifier: Modifier = Modifier,
    hasPairedDevice: Boolean = true,
    activeLightSource: ActiveLightSource = ActiveLightSource.SOLID_COLOR,
    activePaletteColors: List<Color> = emptyList(),
) {
    val haptics = rememberAppHaptics()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            BleStatusPill(
                connectionState = connectionState,
                hasPairedDevice = hasPairedDevice,
                onClick = {
                    haptics.tap()
                    onBlePillClick()
                },
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SettingsIconButton(
                onClick = {
                    haptics.tap()
                    onSettingsClick()
                },
            )
            PowerToggleButton(
                isPowerOn = isPowerOn,
                activeLedColor = activeLedColor,
                activeLightSource = activeLightSource,
                activePaletteColors = activePaletteColors,
                onClick = {
                    haptics.tap()
                    onPowerToggle()
                },
            )
        }
    }
}

@Composable
private fun BleStatusPill(
    connectionState: BleConnectionState,
    hasPairedDevice: Boolean,
    onClick: () -> Unit,
) {
    val extended = LedDmxThemeTokens.extendedColors
    val colors = MaterialTheme.colorScheme

    val (container, content, icon, label, borderColor, a11y) = when (connectionState) {
        is BleConnectionState.Connected -> StatusPillStyle(
            container = extended.bleOnlineContainer,
            content = extended.onBleOnlineContainer,
            icon = Icons.Rounded.BluetoothConnected,
            label = "BLE",
            borderColor = Color.Transparent,
            accessibilityLabel = "Bluetooth connected to ${connectionState.name}. Tap to manage devices.",
        )

        is BleConnectionState.Connecting -> StatusPillStyle(
            container = extended.bleAmberContainer,
            content = extended.onBleAmberContainer,
            icon = Icons.AutoMirrored.Rounded.BluetoothSearching,
            label = "Connecting",
            borderColor = Color.Transparent,
            accessibilityLabel = "Connecting to ${connectionState.name}. Tap to view devices.",
        )

        is BleConnectionState.Error -> StatusPillStyle(
            container = colors.errorContainer,
            content = colors.onErrorContainer,
            icon = Icons.Rounded.BluetoothDisabled,
            label = "Error",
            borderColor = colors.error.copy(alpha = 0.65f),
            accessibilityLabel = "Bluetooth error: ${connectionState.message}. Tap to reconnect.",
        )

        BleConnectionState.Disconnected -> StatusPillStyle(
            container = colors.surfaceContainerHigh,
            content = colors.onSurfaceVariant,
            icon = if (hasPairedDevice) {
                Icons.Rounded.BluetoothDisabled
            } else {
                Icons.AutoMirrored.Rounded.BluetoothSearching
            },
            label = if (hasPairedDevice) "Offline" else "Pair Strip",
            borderColor = Color.Transparent,
            accessibilityLabel = if (hasPairedDevice) {
                "Bluetooth offline. Tap to connect."
            } else {
                "No strip paired yet. Tap to scan and pair."
            },
        )
    }

    val animatedContainer by animateColorAsState(
        targetValue = container,
        animationSpec = tween(durationMillis = 200, easing = EaseInOut),
        label = "blePillContainer",
    )

    // Outer 48dp minimum interactive touch target around the compact 36dp visual pill.
    Box(
        modifier = Modifier
            .height(48.dp)
            .semantics {
                role = Role.Button
                contentDescription = a11y
            }
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.height(36.dp),
            shape = CircleShape,
            color = animatedContainer,
            border = if (borderColor == Color.Transparent) null else BorderStroke(1.dp, borderColor),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = label,
                    style = LedExpressiveStyles.badgeCondensed,
                    color = content,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SettingsIconButton(
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = tween(durationMillis = 100, easing = EaseOut),
        label = "settingsScale",
    )

    Surface(
        modifier = Modifier
            .size(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .semantics {
                role = Role.Button
                contentDescription = "Open settings and raw hex console"
            },
        onClick = onClick,
        interactionSource = interactionSource,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun PowerToggleButton(
    isPowerOn: Boolean,
    activeLedColor: Color,
    activeLightSource: ActiveLightSource,
    activePaletteColors: List<Color>,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = tween(durationMillis = 100, easing = EaseOut),
        label = "powerScale",
    )

    val useGradient = isPowerOn &&
        activeLightSource != ActiveLightSource.SOLID_COLOR &&
        activePaletteColors.size >= 2
    val gradientStops = remember(activePaletteColors) {
        activePaletteColors.take(3)
    }
    val glowReferenceColor = if (useGradient) {
        gradientStops[gradientStops.size / 2]
    } else {
        activeLedColor
    }

    val containerTarget = if (isPowerOn) {
        activeLedColor
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val containerColor by animateColorAsState(
        targetValue = containerTarget,
        animationSpec = tween(durationMillis = 300, easing = EaseInOut),
        label = "powerContainerColor",
    )
    val glowColor by animateColorAsState(
        targetValue = if (isPowerOn) glowReferenceColor.copy(alpha = 0.36f) else Color.Transparent,
        animationSpec = tween(durationMillis = 300, easing = EaseInOut),
        label = "powerGlowColor",
    )

    val iconTint = if (isPowerOn) {
        val fillColors = if (useGradient) gradientStops else listOf(activeLedColor)
        val avgLuminance = fillColors.map { it.luminance().toDouble() }.average()
        val darkInk = Color(0xFF1A160B)
        val lightInk = Color(0xFFFFF8F1)
        val contrastWithDark = (avgLuminance + 0.05) / (darkInk.luminance().toDouble() + 0.05)
        val contrastWithLight = (lightInk.luminance().toDouble() + 0.05) / (avgLuminance + 0.05)
        if (contrastWithDark >= contrastWithLight) darkInk else lightInk
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Box(
        modifier = Modifier
            .width(68.dp)
            .height(48.dp)
            .drawBehind {
                if (glowColor.alpha > 0.01f) {
                    val radius = size.maxDimension * 0.9f
                    scale(scaleX = 1.25f, scaleY = 0.92f, pivot = center) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(glowColor, Color.Transparent),
                                center = center,
                                radius = radius,
                            ),
                            radius = radius,
                        )
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val fillModifier = if (useGradient) {
            Modifier.background(Brush.horizontalGradient(gradientStops))
        } else {
            Modifier.background(containerColor)
        }

        Box(
            modifier = Modifier
                .width(68.dp)
                .height(48.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .then(fillModifier)
                .semantics {
                    role = Role.Switch
                    contentDescription = if (isPowerOn) "Turn LED strip off" else "Turn LED strip on"
                }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.PowerSettingsNew,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

private data class StatusPillStyle(
    val container: Color,
    val content: Color,
    val icon: ImageVector,
    val label: String,
    val borderColor: Color,
    val accessibilityLabel: String,
)
