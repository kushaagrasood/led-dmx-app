package com.kushaagra.leddmx.ui.modes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kushaagra.leddmx.ble.LedDmxProtocol
import com.kushaagra.leddmx.data.DmxMode
import com.kushaagra.leddmx.data.ModeCatalog
import com.kushaagra.leddmx.data.ModeCategory
import com.kushaagra.leddmx.data.RgbColor
import com.kushaagra.leddmx.ui.components.ExpressiveSectionCard
import com.kushaagra.leddmx.ui.components.ExpressiveSlider
import com.kushaagra.leddmx.ui.components.rememberAppHaptics
import com.kushaagra.leddmx.ui.theme.LedDmxTheme
import com.kushaagra.leddmx.ui.theme.LedExpressiveStyles
import com.kushaagra.leddmx.ui.theme.LedMonoStyles

@Composable
fun ModesScreen(
    modes: List<DmxMode>,
    totalModesCount: Int,
    activeModeCode: Int,
    searchQuery: String,
    selectedCategory: ModeCategory?,
    showFavoritesOnly: Boolean,
    favoriteModeCodes: Set<Int>,
    modeSpeed: Int,
    brightness: Int,
    isModePlaying: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSelectCategory: (ModeCategory?) -> Unit,
    onToggleFavoritesOnly: () -> Unit,
    onSelectMode: (Int) -> Unit,
    onToggleFavorite: (Int) -> Unit,
    onSpeedChange: (Int) -> Unit,
    onSpeedChangeFinished: (Int) -> Unit,
    onBrightnessChange: (Int) -> Unit,
    onBrightnessChangeFinished: (Int) -> Unit,
    onTogglePlayPause: () -> Unit,
    modifier: Modifier = Modifier,
    bottomBarClearance: Dp = 0.dp,
    isActivePage: Boolean = true,
) {
    val haptics = rememberAppHaptics()
    val activeModeBadge = remember(activeModeCode) {
        ModeCatalog.findByCode(activeModeCode)?.badgeLabel
            ?: if (activeModeCode == ModeCatalog.AUTO_MODE_CODE) "AUTO" else "#$activeModeCode"
    }
    var isTuneExpanded by rememberSaveable { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 8.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Modes",
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "$totalModesCount RGBIC lighting effects",
                    style = LedExpressiveStyles.editorialSubtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Borderless tonal search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .heightIn(min = 52.dp),
                singleLine = true,
                shape = CircleShape,
                textStyle = MaterialTheme.typography.bodyMedium,
                placeholder = {
                    Text(
                        text = "Search name or code (e.g. 198)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                haptics.tap()
                                onSearchQueryChange("")
                            },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = Color.Transparent,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                ),
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Category filter chips (borderless tonal when unselected)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "filter_all", contentType = "filter_chip") {
                    ModeFilterChip(
                        label = "All",
                        selected = !showFavoritesOnly && selectedCategory == null,
                        onClick = {
                            haptics.tap()
                            onSelectCategory(null)
                        },
                    )
                }
                item(key = "filter_favorites", contentType = "filter_chip") {
                    ModeFilterChip(
                        label = "Favourites",
                        selected = showFavoritesOnly,
                        onClick = {
                            haptics.tap()
                            onToggleFavoritesOnly()
                        },
                        leadingIcon = if (showFavoritesOnly) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    )
                }
                items(
                    items = ModeCategory.entries,
                    key = { "filter_${it.name}" },
                    contentType = { "filter_chip" },
                ) { category ->
                    ModeFilterChip(
                        label = category.label,
                        selected = !showFavoritesOnly && selectedCategory == category,
                        onClick = {
                            haptics.tap()
                            onSelectCategory(category)
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Grid or Empty state — padded above both the ModesFloatingToolbar and detached BottomNavBar
            val scrollBottomClearance = (if (isTuneExpanded) 356.dp else 96.dp) + bottomBarClearance
            if (modes.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = scrollBottomClearance),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    EmptyModesCard(
                        showFavoritesOnly = showFavoritesOnly,
                        hasSearchQuery = searchQuery.isNotBlank(),
                        onResetFilters = {
                            haptics.tap()
                            onSearchQueryChange("")
                            onSelectCategory(null)
                        },
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 2.dp,
                        bottom = scrollBottomClearance,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(
                        items = modes,
                        key = { it.code },
                        contentType = { "mode_card" },
                    ) { mode ->
                        ModeCard(
                            mode = mode,
                            isSelected = mode.code == activeModeCode,
                            isFavorite = mode.code in favoriteModeCodes,
                            onClick = {
                                haptics.tap()
                                onSelectMode(mode.code)
                            },
                            onToggleFavorite = {
                                haptics.tap()
                                onToggleFavorite(mode.code)
                            },
                        )
                    }
                }
            }
        }

        // Compact borderless floating 2-button pill + expandable Tune panel above detached BottomNavBar
        ModesFloatingToolbar(
            modeSpeed = modeSpeed,
            brightness = brightness,
            isModePlaying = isModePlaying,
            isTuneExpanded = isTuneExpanded,
            activeModeBadge = activeModeBadge,
            onSpeedChange = onSpeedChange,
            onSpeedChangeFinished = onSpeedChangeFinished,
            onBrightnessChange = onBrightnessChange,
            onBrightnessChangeFinished = onBrightnessChangeFinished,
            onTogglePlayPause = {
                haptics.tap()
                onTogglePlayPause()
            },
            onToggleTune = {
                haptics.tap()
                isTuneExpanded = !isTuneExpanded
            },
            onDismissTune = {
                haptics.tap()
                isTuneExpanded = false
            },
            isActivePage = isActivePage,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 16.dp, end = 16.dp, bottom = bottomBarClearance + 12.dp),
        )
    }
}

@Composable
private fun ModeFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    leadingIcon: ImageVector? = null,
) {
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Surface(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 48.dp),
        shape = CircleShape,
        color = containerColor,
        border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ModeCard(
    mode: DmxMode,
    isSelected: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val gradientBrush = remember(mode.code) {
        val raw = mode.previewColors.map { Color(it.toArgbInt()) }
        val colors = when (raw.size) {
            0 -> listOf(Color(0xFFDCC487), Color(0xFFABCFB8))
            1 -> listOf(raw[0], raw[0].copy(alpha = 0.72f))
            else -> raw
        }
        Brush.horizontalGradient(colors)
    }

    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = "${mode.displayTitle}, ${mode.badgeLabel}" +
                    if (isSelected) ", active" else ""
            },
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        border = if (isSelected) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // 64.dp preview gradient strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(gradientBrush),
            )

            // Badge + 48.dp favorite toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                ) {
                    Text(
                        text = mode.badgeLabel,
                        style = LedMonoStyles.monoSm,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        maxLines = 1,
                    )
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = if (isFavorite) {
                            "Remove ${mode.displayTitle} from favourites"
                        } else {
                            "Add ${mode.displayTitle} to favourites"
                        },
                        tint = if (isFavorite) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Text(
                text = mode.displayTitle,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun EmptyModesCard(
    showFavoritesOnly: Boolean,
    hasSearchQuery: Boolean,
    onResetFilters: () -> Unit,
) {
    ExpressiveSectionCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (showFavoritesOnly && !hasSearchQuery) {
                        Icons.Rounded.StarOutline
                    } else {
                        Icons.Rounded.AutoAwesome
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
            }
            Text(
                text = if (showFavoritesOnly && !hasSearchQuery) {
                    "No favourite modes yet"
                } else {
                    "No matching modes"
                },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = if (showFavoritesOnly && !hasSearchQuery) {
                    "Tap the star on any effect card to pin your favourites here."
                } else {
                    "Try searching by another name, a mode code (1–210), or reset your filters."
                },
                style = LedExpressiveStyles.editorialSubtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Button(
                onClick = onResetFilters,
                modifier = Modifier.heightIn(min = 48.dp),
                shape = CircleShape,
            ) {
                Text(
                    text = "Show All Modes",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun ModesFloatingToolbar(
    modeSpeed: Int,
    brightness: Int,
    isModePlaying: Boolean,
    isTuneExpanded: Boolean,
    activeModeBadge: String,
    onSpeedChange: (Int) -> Unit,
    onSpeedChangeFinished: (Int) -> Unit,
    onBrightnessChange: (Int) -> Unit,
    onBrightnessChangeFinished: (Int) -> Unit,
    onTogglePlayPause: () -> Unit,
    onToggleTune: () -> Unit,
    onDismissTune: () -> Unit,
    modifier: Modifier = Modifier,
    isActivePage: Boolean = true,
) {
    val clampedSpeed = modeSpeed.coerceIn(0, 100)
    val clampedBrightness = brightness.coerceIn(
        LedDmxProtocol.MIN_BRIGHTNESS,
        LedDmxProtocol.MAX_BRIGHTNESS,
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AnimatedVisibility(
            visible = isTuneExpanded,
            enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
            exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut(),
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                shadowElevation = 8.dp,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = activeModeBadge,
                                style = LedExpressiveStyles.badgeCondensed,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                maxLines = 1,
                            )
                        }

                        Text(
                            text = "Speed & Brightness",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )

                        IconButton(
                            onClick = onDismissTune,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close speed and brightness controls",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Speed",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "$clampedSpeed%",
                            style = LedMonoStyles.monoMd,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    ExpressiveSlider(
                        value = clampedSpeed,
                        valueRange = 0..100,
                        onValueChange = { onSpeedChange(it.coerceIn(0, 100)) },
                        onValueChangeFinished = { onSpeedChangeFinished(it.coerceIn(0, 100)) },
                        activeColor = MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainer,
                        wavy = isActivePage && isTuneExpanded && isModePlaying,
                        contentDescription = "Mode speed, $clampedSpeed percent",
                    )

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
                        onValueChange = {
                            onBrightnessChange(
                                it.coerceIn(LedDmxProtocol.MIN_BRIGHTNESS, LedDmxProtocol.MAX_BRIGHTNESS),
                            )
                        },
                        onValueChangeFinished = {
                            onBrightnessChangeFinished(
                                it.coerceIn(LedDmxProtocol.MIN_BRIGHTNESS, LedDmxProtocol.MAX_BRIGHTNESS),
                            )
                        },
                        activeColor = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentDescription = "Brightness, $clampedBrightness percent",
                    )
                }
            }
        }

        // Compact borderless floating 2-button pill
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            shadowElevation = 8.dp,
        ) {
            Row(
                modifier = Modifier.padding(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val playContainerColor = if (isModePlaying) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                }
                val playContentColor = if (isModePlaying) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                }

                // Hardware polarity: 0x00 = Play/Resume, 0x01 = Pause (verified on LEDDMX-03-6BC8)
                Surface(
                    onClick = onTogglePlayPause,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics {
                            role = Role.Button
                            contentDescription = if (isModePlaying) "Pause mode" else "Play mode"
                        },
                    shape = CircleShape,
                    color = playContainerColor,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (isModePlaying) {
                                Icons.Rounded.Pause
                            } else {
                                Icons.Rounded.PlayArrow
                            },
                            contentDescription = null,
                            tint = playContentColor,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = if (isModePlaying) "Pause" else "Play",
                            style = MaterialTheme.typography.labelLarge,
                            color = playContentColor,
                            maxLines = 1,
                        )
                    }
                }

                val tuneContainerColor = if (isTuneExpanded) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                }
                val tuneContentColor = if (isTuneExpanded) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                }

                Surface(
                    onClick = onToggleTune,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics {
                            role = Role.Button
                            contentDescription = if (isTuneExpanded) {
                                "Collapse speed and brightness controls"
                            } else {
                                "Expand speed and brightness controls"
                            }
                        },
                    shape = CircleShape,
                    color = tuneContainerColor,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = tuneContentColor,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Tune",
                            style = MaterialTheme.typography.labelLarge,
                            color = tuneContentColor,
                            maxLines = 1,
                        )
                        Text(
                            text = activeModeBadge,
                            style = LedExpressiveStyles.badgeCondensed,
                            color = tuneContentColor.copy(alpha = 0.85f),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Preview(
    name = "Modes Browser (Pastel Charcoal)",
    showBackground = true,
    backgroundColor = 0xFF100E08,
    widthDp = 390,
    heightDp = 844,
)
@Composable
private fun ModesScreenPreview() {
    val sampleModes = listOf(
        DmxMode(
            code = ModeCatalog.AUTO_MODE_CODE,
            rawLabel = "AUTO",
            displayTitle = "Auto Cycle",
            badgeLabel = "AUTO",
            categories = setOf(ModeCategory.RAINBOW),
            previewColors = listOf(
                RgbColor(0xDC, 0xC4, 0x87),
                RgbColor(0x80, 0xDE, 0xEA),
                RgbColor(0xD0, 0xBC, 0xFF),
            ),
        ),
        DmxMode(
            code = 198,
            rawLabel = "198 Rainbow Chase",
            displayTitle = "Rainbow Chase",
            badgeLabel = "#198",
            categories = setOf(ModeCategory.CHASE, ModeCategory.RAINBOW),
            previewColors = listOf(
                RgbColor(0xFF, 0x5E, 0x62),
                RgbColor(0xFF, 0xE0, 0x82),
                RgbColor(0x80, 0xDE, 0xEA),
            ),
        ),
        DmxMode(
            code = 12,
            rawLabel = "12 Cyan Breathing",
            displayTitle = "Cyan Breathing",
            badgeLabel = "#012",
            categories = setOf(ModeCategory.BREATHING),
            previewColors = listOf(
                RgbColor(0x00, 0x60, 0x64),
                RgbColor(0x80, 0xDE, 0xEA),
            ),
        ),
        DmxMode(
            code = 45,
            rawLabel = "45 Neon Strobe",
            displayTitle = "Neon Strobe",
            badgeLabel = "#045",
            categories = setOf(ModeCategory.STROBE),
            previewColors = listOf(
                RgbColor(0xD0, 0xBC, 0xFF),
                RgbColor(0xFF, 0xB4, 0xAB),
            ),
        ),
    )

    LedDmxTheme {
        ModesScreen(
            modes = sampleModes,
            totalModesCount = 211,
            activeModeCode = 198,
            searchQuery = "",
            selectedCategory = null,
            showFavoritesOnly = false,
            favoriteModeCodes = setOf(ModeCatalog.AUTO_MODE_CODE, 198),
            modeSpeed = 68,
            brightness = 84,
            isModePlaying = true,
            onSearchQueryChange = {},
            onSelectCategory = {},
            onToggleFavoritesOnly = {},
            onSelectMode = {},
            onToggleFavorite = {},
            onSpeedChange = {},
            onSpeedChangeFinished = {},
            onBrightnessChange = {},
            onBrightnessChangeFinished = {},
            onTogglePlayPause = {},
        )
    }
}
