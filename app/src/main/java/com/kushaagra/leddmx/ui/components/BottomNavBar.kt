package com.kushaagra.leddmx.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Schedule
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kushaagra.leddmx.ui.AppTab
import com.kushaagra.leddmx.ui.theme.LedDmxTheme

private data class NavDestination(
    val tab: AppTab,
    val icon: ImageVector,
)

private val Destinations = listOf(
    NavDestination(AppTab.COLOR, Icons.Rounded.Palette),
    NavDestination(AppTab.MODES, Icons.Rounded.AutoAwesome),
    NavDestination(AppTab.SYNC, Icons.Rounded.GraphicEq),
    NavDestination(AppTab.SCHEDULE, Icons.Rounded.Schedule),
)

/**
 * Detached floating pill navigation bar styled after Material 3 Expressive / PixelPlayer.
 * Scrollable tab content should consume `bottomBarClearance` from `Scaffold.innerPadding`
 * so content scrolls gracefully beneath the floating dock.
 */
@Composable
fun BottomNavBar(
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberAppHaptics()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .height(64.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shadowElevation = 10.dp,
            tonalElevation = 4.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Destinations.forEach { destination ->
                    val isSelected = selectedTab == destination.tab
                    val pillColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            Color.Transparent
                        },
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                        label = "navPillColor_${destination.tab.name}",
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                        label = "navContentColor_${destination.tab.name}",
                    )
                    val interactionSource = remember { MutableInteractionSource() }

                    Surface(
                        modifier = Modifier
                            .height(52.dp)
                            .widthIn(min = 52.dp)
                            .clip(CircleShape)
                            .semantics {
                                role = Role.Tab
                                selected = isSelected
                                contentDescription = destination.tab.label
                            }
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = {
                                    if (!isSelected) {
                                        haptics.tap()
                                    }
                                    onSelectTab(destination.tab)
                                },
                            ),
                        shape = CircleShape,
                        color = pillColor,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = if (isSelected) 16.dp else 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        ) {
                            Icon(
                                imageVector = destination.icon,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(22.dp),
                            )
                            AnimatedVisibility(
                                visible = isSelected,
                                enter = fadeIn(
                                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                                ) + expandHorizontally(
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                ),
                                exit = fadeOut(
                                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                                ) + shrinkHorizontally(
                                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                                ),
                            ) {
                                Text(
                                    text = destination.tab.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = contentColor,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "Floating Nav Pill (Dark)", widthDp = 390)
@Composable
private fun BottomNavBarPreview() {
    LedDmxTheme {
        BottomNavBar(
            selectedTab = AppTab.COLOR,
            onSelectTab = {},
        )
    }
}
