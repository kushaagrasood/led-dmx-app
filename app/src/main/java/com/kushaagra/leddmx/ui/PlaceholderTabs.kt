package com.kushaagra.leddmx.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.kushaagra.leddmx.ui.theme.LedDmxThemeTokens

@Composable
fun ModesPlaceholderTab(modifier: Modifier = Modifier) {
    val extended = LedDmxThemeTokens.extendedColors
    MilestonePlaceholder(
        title = "Modes",
        subtitle = "211 built-in DMX effects",
        milestoneBadge = "Milestone 2",
        description = "Searchable catalog covering AUTO plus all 210 numbered LEDDMX-03 patterns with favorites, speed, brightness, direction, and play/pause controls.",
        icon = Icons.Rounded.AutoAwesome,
        previewColors = listOf(extended.ledViolet, extended.ledCyan, MaterialTheme.colorScheme.primary),
        highlights = listOf("Favorites, Chase, Breathing, Rainbow, Strobe", "Speed (0–100) & Direction (0x0D)", "Play / Pause hardware toggle (0x06)"),
        modifier = modifier,
    )
}

@Composable
fun SyncPlaceholderTab(modifier: Modifier = Modifier) {
    val extended = LedDmxThemeTokens.extendedColors
    MilestonePlaceholder(
        title = "Audio Sync",
        subtitle = "Hardware mic, beat detection & media",
        milestoneBadge = "Milestone 3",
        description = "Switch seamlessly between the controller's onboard microphone EQ modes, phone beat detection, and Now Playing ambient color extraction.",
        icon = Icons.Rounded.GraphicEq,
        previewColors = listOf(extended.ledCyan, MaterialTheme.colorScheme.secondary, extended.ledViolet),
        highlights = listOf("4 Strip Mic EQ modes (0x0B) & Sensitivity (0x0C)", "Opt-in Phone Mic FFT beat tracking", "Now Playing album art gradient sync"),
        modifier = modifier,
    )
}

@Composable
fun SchedulePlaceholderTab(modifier: Modifier = Modifier) {
    val extended = LedDmxThemeTokens.extendedColors
    MilestonePlaceholder(
        title = "Schedules",
        subtitle = "Hardware timers & sleep fade-out",
        milestoneBadge = "Milestone 2",
        description = "Sync up to 16 weekly on-device schedules with automatic clock calibration and smooth software sleep fade-outs.",
        icon = Icons.Rounded.Schedule,
        previewColors = listOf(extended.ledSunset, extended.ledWarmWhite, extended.ledCoolBlue),
        highlights = listOf("15m / 30m / 60m smooth dim-to-off", "16 hardware timer slots (0x8B frames)", "One-tap clock sync commit (0x10)"),
        modifier = modifier,
    )
}

@Composable
private fun MilestonePlaceholder(
    title: String,
    subtitle: String,
    milestoneBadge: String,
    description: String,
    icon: ImageVector,
    previewColors: List<Color>,
    highlights: List<String>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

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
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.horizontalGradient(previewColors.map { it.copy(alpha = 0.28f) })),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            modifier = Modifier.size(44.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = milestoneBadge,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Spacer(modifier = Modifier.height(2.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    highlights.forEach { item ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondary),
                            )
                            Text(
                                text = item,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
