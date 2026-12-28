package com.kushaagra.leddmx.ui.schedule

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.kushaagra.leddmx.ui.components.rememberAppHaptics
import com.kushaagra.leddmx.ui.theme.LedDmxTheme
import com.kushaagra.leddmx.ui.theme.LedMonoStyles
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

private val WHEEL_ROW_HEIGHT = 56.dp
private const val WHEEL_VISIBLE_ROWS = 3
private val WHEEL_HEIGHT = WHEEL_ROW_HEIGHT * WHEEL_VISIBLE_ROWS // 168.dp explicit fixed height
private const val VIRTUAL_CYCLES = 400

/**
 * Dual-column infinite-wraparound snapping wheel time picker (`0 ↔ 23`, `0 ↔ 59`) with an
 * explicit fixed height of `168.dp` (3 visible rows × 56.dp) so it never triggers
 * unbounded-height crashes inside an outer `verticalScroll` column.
 */
@Composable
fun WheelTimePicker(
    hour: Int,
    minute: Int,
    onHourChange: (Int) -> Unit,
    onMinuteChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clampedHour = hour.coerceIn(0, 23)
    val clampedMinute = minute.coerceIn(0, 59)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(WHEEL_HEIGHT),
        contentAlignment = Alignment.Center,
    ) {
        // Center selection tonal pill spanning both wheels (borderless M3 Expressive)
        Surface(
            modifier = Modifier
                .width(216.dp)
                .height(WHEEL_ROW_HEIGHT),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
        ) {}

        Row(
            modifier = Modifier.height(WHEEL_HEIGHT),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SnappingNumberWheel(
                value = clampedHour,
                count = 24,
                label = "Hour",
                onValueChange = onHourChange,
                modifier = Modifier
                    .width(76.dp)
                    .height(WHEEL_HEIGHT),
            )

            Text(
                text = ":",
                style = LedMonoStyles.monoHeadline,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(16.dp),
            )

            SnappingNumberWheel(
                value = clampedMinute,
                count = 60,
                label = "Minute",
                onValueChange = onMinuteChange,
                modifier = Modifier
                    .width(76.dp)
                    .height(WHEEL_HEIGHT),
            )
        }
    }
}

@Composable
private fun SnappingNumberWheel(
    value: Int,
    count: Int,
    label: String,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clamped = value.coerceIn(0, count - 1)
    val totalItems = count * VIRTUAL_CYCLES
    val midBase = (VIRTUAL_CYCLES / 2) * count

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = midBase + clamped)
    val flingBehavior = rememberSnapFlingBehavior(
        lazyListState = listState,
        snapPosition = SnapPosition.Center,
    )
    val coroutineScope = rememberCoroutineScope()
    val haptics = rememberAppHaptics()
    val latestHaptics by rememberUpdatedState(haptics)
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    var lastEmitted by remember { mutableIntStateOf(clamped) }
    var lastTickedVirtualIndex by remember { mutableIntStateOf(midBase + clamped) }
    var isProgrammaticScroll by remember { mutableStateOf(false) }

    // Sync external value changes (e.g. preset chips 07:00, 19:00, 23:30, +15m)
    // via shortest wraparound delta so animations stay snappy and never traverse 200 cycles.
    LaunchedEffect(clamped, count) {
        if (clamped != lastEmitted) {
            lastEmitted = clamped
            val currentCenter = centeredVirtualIndex(listState, totalItems)
                ?: listState.firstVisibleItemIndex
            if (virtualToValue(currentCenter, count) != clamped || listState.isScrollInProgress) {
                val targetVirtual = nearestVirtualIndex(
                    currentVirtual = currentCenter,
                    targetValue = clamped,
                    count = count,
                    totalItems = totalItems,
                )
                isProgrammaticScroll = true
                try {
                    listState.animateScrollToItem(targetVirtual)
                } finally {
                    lastTickedVirtualIndex = targetVirtual
                    isProgrammaticScroll = false
                }
            }
        }
    }

    // Fire crisp tick feedback only while user/fling scrolling crosses a new virtual row.
    LaunchedEffect(listState, totalItems) {
        snapshotFlow { listState.isScrollInProgress to centeredVirtualIndex(listState, totalItems) }
            .distinctUntilChanged()
            .collect { (isScrolling, centeredIdx) ->
                if (centeredIdx != null && centeredIdx != lastTickedVirtualIndex) {
                    lastTickedVirtualIndex = centeredIdx
                    if (isScrolling && !isProgrammaticScroll) {
                        latestHaptics.tick()
                    }
                }
            }
    }

    // Emit settled center value once a user fling or tap animation finishes.
    LaunchedEffect(listState, count, totalItems) {
        snapshotFlow {
            if (!listState.isScrollInProgress) {
                centeredVirtualIndex(listState, totalItems)?.let { virtualToValue(it, count) }
            } else {
                null
            }
        }
            .filterNotNull()
            .distinctUntilChanged()
            .collect { settled ->
                if (settled != lastEmitted) {
                    lastEmitted = settled
                    latestOnValueChange(settled)
                }
            }
    }

    LazyColumn(
        state = listState,
        flingBehavior = flingBehavior,
        contentPadding = PaddingValues(vertical = WHEEL_ROW_HEIGHT),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.semantics {
            contentDescription = "$label picker, currently $clamped"
        },
    ) {
        items(count = totalItems) { virtualIndex ->
            val actualValue = virtualToValue(virtualIndex, count)
            val formatted = remember(actualValue) { String.format(Locale.US, "%02d", actualValue) }
            val interactionSource = remember { MutableInteractionSource() }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(WHEEL_ROW_HEIGHT)
                    .graphicsLayer {
                        val layoutInfo = listState.layoutInfo
                        val itemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.index == virtualIndex }
                        if (itemInfo != null) {
                            val viewportCenter =
                                (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2f
                            val itemCenter = itemInfo.offset + itemInfo.size / 2f
                            val distancePx = abs(itemCenter - viewportCenter)
                            val normalized = (distancePx / itemInfo.size.coerceAtLeast(1)).coerceIn(0f, 1.5f)
                            alpha = (1f - normalized * 0.62f).coerceIn(0.28f, 1f)
                            val scale = (1f - normalized * 0.16f).coerceIn(0.82f, 1f)
                            scaleX = scale
                            scaleY = scale
                        }
                    }
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                    ) {
                        latestHaptics.tap()
                        coroutineScope.launch {
                            isProgrammaticScroll = true
                            try {
                                listState.animateScrollToItem(virtualIndex)
                            } finally {
                                lastTickedVirtualIndex = virtualIndex
                                isProgrammaticScroll = false
                            }
                        }
                    }
                    .semantics {
                        role = Role.Button
                        contentDescription = "Set $label to $formatted"
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = formatted,
                    style = LedMonoStyles.monoWheelDigit,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
    }
}

private fun virtualToValue(virtualIndex: Int, count: Int): Int =
    ((virtualIndex % count) + count) % count

private fun nearestVirtualIndex(
    currentVirtual: Int,
    targetValue: Int,
    count: Int,
    totalItems: Int,
): Int {
    val currentVal = virtualToValue(currentVirtual, count)
    var delta = targetValue - currentVal
    if (delta > count / 2) delta -= count
    if (delta < -count / 2) delta += count
    return (currentVirtual + delta).coerceIn(0, (totalItems - 1).coerceAtLeast(0))
}

private fun centeredVirtualIndex(listState: LazyListState, totalItems: Int): Int? {
    val layoutInfo = listState.layoutInfo
    val visibleItems = layoutInfo.visibleItemsInfo
    if (visibleItems.isEmpty()) return null
    val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
    val closest = visibleItems.minByOrNull { item ->
        abs((item.offset + item.size / 2) - viewportCenter)
    } ?: return null
    return closest.index.coerceIn(0, (totalItems - 1).coerceAtLeast(0))
}

@Preview(
    name = "Wheel Time Picker (Pastel Charcoal)",
    showBackground = true,
    backgroundColor = 0xFF1D1910,
    widthDp = 320,
)
@Composable
private fun WheelTimePickerPreview() {
    LedDmxTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            WheelTimePicker(
                hour = 8,
                minute = 30,
                onHourChange = {},
                onMinuteChange = {},
            )
        }
    }
}
