package com.kushaagra.leddmx.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kushaagra.leddmx.data.BleConnectionState
import com.kushaagra.leddmx.ui.theme.LedDmxThemeTokens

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
) {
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
                onClick = onBlePillClick,
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SettingsIconButton(onClick = onSettingsClick)
            PowerToggleButton(
                isPowerOn = isPowerOn,
                activeLedColor = activeLedColor,
                onClick = onPowerToggle,
            )
        }
    }
}

@Composable
private fun BleStatusPill(
    connectionState: BleConnectionState,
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
            borderColor = Color.Transparent,
            accessibilityLabel = "Bluetooth error: ${connectionState.message}. Tap to reconnect.",
        )

        BleConnectionState.Disconnected -> StatusPillStyle(
            container = colors.surfaceContainerHigh,
            content = colors.onSurfaceVariant,
            icon = Icons.Rounded.BluetoothDisabled,
            label = "Offline",
            borderColor = colors.outlineVariant,
            accessibilityLabel = "Bluetooth offline. Tap to connect.",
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
                    style = MaterialTheme.typography.labelSmall,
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
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = tween(durationMillis = 100, easing = EaseOut),
        label = "powerScale",
    )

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
        targetValue = if (isPowerOn) activeLedColor.copy(alpha = 0.42f) else Color.Transparent,
        animationSpec = tween(durationMillis = 300, easing = EaseInOut),
        label = "powerGlowColor",
    )
    val iconTint = if (isPowerOn) {
        if (activeLedColor.luminance() > 0.45f) Color(0xFF1A160B) else Color(0xFFFFF8F1)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Box(
        modifier = Modifier
            .size(48.dp)
            .drawBehind {
                if (glowColor.alpha > 0.01f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glowColor, Color.Transparent),
                            center = center,
                            radius = size.maxDimension * 0.95f,
                        ),
                        radius = size.maxDimension * 0.95f,
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .size(48.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .semantics {
                    role = Role.Switch
                    contentDescription = if (isPowerOn) "Turn LED strip off" else "Turn LED strip on"
                },
            onClick = onClick,
            interactionSource = interactionSource,
            shape = CircleShape,
            color = containerColor,
            border = if (isPowerOn) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.PowerSettingsNew,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(24.dp),
                )
            }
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
