package com.kushaagra.leddmx.ui.color

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kushaagra.leddmx.ble.LedDmxProtocol
import com.kushaagra.leddmx.data.DEFAULT_SWATCHES
import com.kushaagra.leddmx.data.DmxMode
import com.kushaagra.leddmx.data.ModeCatalog
import com.kushaagra.leddmx.data.QuickScene
import com.kushaagra.leddmx.data.RgbColor
import com.kushaagra.leddmx.data.SceneTargetType
import com.kushaagra.leddmx.ui.components.ExpressiveSectionCard
import com.kushaagra.leddmx.ui.components.ExpressiveSegmentedRow
import com.kushaagra.leddmx.ui.components.ExpressiveSlider
import com.kushaagra.leddmx.ui.components.rememberAppHaptics
import com.kushaagra.leddmx.ui.theme.LedDmxThemeTokens
import com.kushaagra.leddmx.ui.theme.LedMonoStyles

private val ScenePresetColors: List<RgbColor> = DEFAULT_SWATCHES + listOf(
    RgbColor(0xFF, 0x7E, 0x5F),
    RgbColor(0x64, 0xB5, 0xF6),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickSceneEditorSheet(
    initialScene: QuickScene?,
    currentColor: RgbColor,
    currentKelvin: Int,
    currentBrightness: Int,
    onDismiss: () -> Unit,
    onSave: (QuickScene) -> Unit,
    onDelete: (Long) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = rememberAppHaptics()
    val isEditing = initialScene != null && initialScene.id > 0L

    var name by remember(initialScene) { mutableStateOf(initialScene?.label.orEmpty()) }
    var nameError by remember(initialScene) { mutableStateOf<String?>(null) }
    var targetType by remember(initialScene) {
        mutableStateOf(initialScene?.targetType ?: SceneTargetType.SOLID_RGB)
    }

    val startingColor = (initialScene?.color ?: currentColor).clamped()
    var hexInput by remember(initialScene) { mutableStateOf(startingColor.toHex()) }
    var hexError by remember(initialScene) { mutableStateOf<String?>(null) }
    var selectedColor by remember(initialScene) { mutableStateOf(startingColor) }

    var kelvin by remember(initialScene) {
        mutableIntStateOf(
            (initialScene?.kelvin ?: currentKelvin).coerceIn(
                LedDmxProtocol.MIN_KELVIN,
                LedDmxProtocol.MAX_KELVIN,
            ),
        )
    }
    var selectedModeCode by remember(initialScene) {
        mutableIntStateOf(initialScene?.modeCode ?: ModeCatalog.AUTO_MODE_CODE)
    }
    var modeSpeed by remember(initialScene) {
        mutableIntStateOf((initialScene?.modeSpeed ?: 50).coerceIn(0, 100))
    }
    var modeSearchQuery by remember(initialScene) { mutableStateOf("") }
    var brightness by remember(initialScene) {
        mutableIntStateOf(
            (initialScene?.brightness ?: currentBrightness).coerceIn(
                LedDmxProtocol.MIN_BRIGHTNESS,
                LedDmxProtocol.MAX_BRIGHTNESS,
            ),
        )
    }

    val filteredModes = remember(modeSearchQuery) {
        ModeCatalog.filterModes(query = modeSearchQuery)
    }
    val extended = LedDmxThemeTokens.extendedColors
    val kelvinGradient = remember(extended) {
        Brush.horizontalGradient(
            listOf(extended.ledSunset, extended.ledWarmWhite, extended.ledCoolBlue),
        )
    }

    fun applyColor(rgb: RgbColor) {
        val clamped = rgb.clamped()
        selectedColor = clamped
        hexInput = clamped.toHex()
        hexError = null
    }

    fun attemptSave() {
        val trimmedName = name.trim()
        if (trimmedName.isBlank()) {
            nameError = "Enter a scene name"
            return
        }
        val finalColor = when (targetType) {
            SceneTargetType.SOLID_RGB -> {
                val parsed = RgbColor.fromHex(hexInput)
                if (parsed == null) {
                    hexError = "Enter a valid #RRGGBB hex code"
                    return
                }
                parsed.clamped()
            }
            SceneTargetType.KELVIN -> LedDmxProtocol.kelvinToRgb(
                kelvin.coerceIn(LedDmxProtocol.MIN_KELVIN, LedDmxProtocol.MAX_KELVIN),
            )
            SceneTargetType.DMX_MODE -> {
                ModeCatalog.findByCode(selectedModeCode)?.previewColors?.firstOrNull()?.clamped()
                    ?: selectedColor.clamped()
            }
        }
        val safeBrightness = brightness.coerceIn(
            LedDmxProtocol.MIN_BRIGHTNESS,
            LedDmxProtocol.MAX_BRIGHTNESS,
        )
        haptics.confirm()
        onSave(
            QuickScene(
                id = initialScene?.id ?: 0L,
                label = trimmedName,
                targetType = targetType,
                color = finalColor,
                brightness = safeBrightness,
                kelvin = if (targetType == SceneTargetType.KELVIN) {
                    kelvin.coerceIn(LedDmxProtocol.MIN_KELVIN, LedDmxProtocol.MAX_KELVIN)
                } else {
                    null
                },
                modeCode = if (targetType == SceneTargetType.DMX_MODE) selectedModeCode else null,
                modeSpeed = modeSpeed.coerceIn(0, 100),
                sortOrder = initialScene?.sortOrder ?: 0,
                isBuiltIn = initialScene?.isBuiltIn ?: false,
            ),
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        scrimColor = MaterialTheme.colorScheme.scrim.copy(alpha = 0.65f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (isEditing) "Edit Scene" else "New Scene",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(
                    onClick = {
                        haptics.tap()
                        onDismiss()
                    },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close scene editor",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Name input
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it.take(28)
                    nameError = null
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                label = { Text("Scene Name") },
                placeholder = { Text("e.g. Reading Warm") },
                isError = nameError != null,
                supportingText = if (nameError != null) {
                    { Text(nameError!!, style = MaterialTheme.typography.bodySmall) }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = Color.Transparent,
                ),
            )

            // Target type segmented row
            ExpressiveSegmentedRow(
                items = SceneTargetType.entries,
                selectedItem = targetType,
                onSelectItem = { targetType = it },
                labelFor = { type ->
                    when (type) {
                        SceneTargetType.SOLID_RGB -> "Solid"
                        SceneTargetType.KELVIN -> "Kelvin"
                        SceneTargetType.DMX_MODE -> "DMX"
                    }
                },
            )

            // Target-specific editor
            when (targetType) {
                SceneTargetType.SOLID_RGB -> {
                    ExpressiveSectionCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color(selectedColor.toArgbInt()))
                                        .border(
                                            width = 1.dp,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f),
                                            shape = CircleShape,
                                        ),
                                )
                                Column {
                                    Text(
                                        text = "Solid Colour",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = selectedColor.toHex(),
                                        style = LedMonoStyles.monoSm,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    haptics.tap()
                                    applyColor(currentColor)
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "Use Current",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(vertical = 2.dp),
                        ) {
                            items(items = ScenePresetColors, key = { it.toHex() }) { preset ->
                                val isMatch = preset.toHex().equals(selectedColor.toHex(), ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(Color(preset.toArgbInt()))
                                        .border(
                                            width = if (isMatch) 3.dp else 1.5.dp,
                                            color = if (isMatch) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.26f)
                                            },
                                            shape = CircleShape,
                                        )
                                        .semantics {
                                            role = Role.Button
                                            contentDescription = "Select preset ${preset.toHex()}"
                                        }
                                        .clickable {
                                            haptics.tap()
                                            applyColor(preset)
                                        },
                                )
                            }
                        }

                        OutlinedTextField(
                            value = hexInput,
                            onValueChange = { raw ->
                                val sanitized = raw.take(7)
                                hexInput = sanitized
                                val parsed = RgbColor.fromHex(sanitized)
                                if (parsed != null) {
                                    selectedColor = parsed.clamped()
                                    hexError = null
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            label = { Text("Hex Colour") },
                            placeholder = { Text("#RRGGBB") },
                            isError = hexError != null,
                            supportingText = if (hexError != null) {
                                { Text(hexError!!, style = MaterialTheme.typography.bodySmall) }
                            } else {
                                null
                            },
                            textStyle = LedMonoStyles.monoMd.copy(color = MaterialTheme.colorScheme.onSurface),
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = Color.Transparent,
                            ),
                        )
                    }
                }

                SceneTargetType.KELVIN -> {
                    val previewColor = remember(kelvin) {
                        Color(LedDmxProtocol.kelvinToRgb(kelvin).toArgbInt())
                    }
                    ExpressiveSectionCard(verticalSpacing = 8.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(previewColor)
                                        .border(
                                            width = 1.dp,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f),
                                            shape = CircleShape,
                                        ),
                                )
                                Text(
                                    text = "White Temperature",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Text(
                                text = "${kelvin}K",
                                style = LedMonoStyles.monoMd,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }

                        ExpressiveSlider(
                            value = kelvin,
                            valueRange = LedDmxProtocol.MIN_KELVIN..LedDmxProtocol.MAX_KELVIN,
                            onValueChange = { kelvin = it },
                            onValueChangeFinished = { kelvin = it },
                            activeBrush = kelvinGradient,
                            contentDescription = "Scene Kelvin, $kelvin Kelvin",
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

                SceneTargetType.DMX_MODE -> {
                    ExpressiveSectionCard(verticalSpacing = 10.dp) {
                        val activeMode = remember(selectedModeCode) {
                            ModeCatalog.findByCode(selectedModeCode)
                        }
                        if (activeMode != null) {
                            SceneModePreviewRow(mode = activeMode, selected = true, onClick = {})
                        }

                        OutlinedTextField(
                            value = modeSearchQuery,
                            onValueChange = { modeSearchQuery = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            textStyle = MaterialTheme.typography.bodyMedium,
                            placeholder = {
                                Text(
                                    text = "Search AUTO or mode 1–210",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                if (modeSearchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            haptics.tap()
                                            modeSearchQuery = ""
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
                            ),
                        )

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            if (filteredModes.isEmpty()) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "No DMX modes match \"$modeSearchQuery\"",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentPadding = PaddingValues(vertical = 4.dp),
                                ) {
                                    items(items = filteredModes, key = { it.code }) { mode ->
                                        SceneModePreviewRow(
                                            mode = mode,
                                            selected = mode.code == selectedModeCode,
                                            onClick = {
                                                haptics.tap()
                                                selectedModeCode = mode.code
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Mode Speed",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "$modeSpeed%",
                                style = LedMonoStyles.monoMd,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }

                        ExpressiveSlider(
                            value = modeSpeed,
                            valueRange = 0..100,
                            onValueChange = { modeSpeed = it },
                            onValueChangeFinished = { modeSpeed = it },
                            activeColor = MaterialTheme.colorScheme.secondary,
                            wavy = true,
                            contentDescription = "Mode speed, $modeSpeed percent",
                        )
                    }
                }
            }

            // Brightness card (strictly 1..100)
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
                        text = "$brightness%",
                        style = LedMonoStyles.monoMd,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                ExpressiveSlider(
                    value = brightness.coerceIn(
                        LedDmxProtocol.MIN_BRIGHTNESS,
                        LedDmxProtocol.MAX_BRIGHTNESS,
                    ),
                    valueRange = LedDmxProtocol.MIN_BRIGHTNESS..LedDmxProtocol.MAX_BRIGHTNESS,
                    onValueChange = {
                        brightness = it.coerceIn(
                            LedDmxProtocol.MIN_BRIGHTNESS,
                            LedDmxProtocol.MAX_BRIGHTNESS,
                        )
                    },
                    onValueChangeFinished = {
                        brightness = it.coerceIn(
                            LedDmxProtocol.MIN_BRIGHTNESS,
                            LedDmxProtocol.MAX_BRIGHTNESS,
                        )
                    },
                    activeColor = MaterialTheme.colorScheme.primary,
                    contentDescription = "Scene brightness, $brightness percent",
                )
            }

            // Footer actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (isEditing) {
                    Button(
                        onClick = {
                            haptics.confirm()
                            onDelete(initialScene.id)
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Delete",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                } else {
                    Surface(
                        onClick = {
                            haptics.tap()
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Cancel",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                Button(
                    onClick = { attemptSave() },
                    modifier = Modifier
                        .weight(1.3f)
                        .heightIn(min = 48.dp),
                    shape = CircleShape,
                ) {
                    Text(
                        text = "Save Scene",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun SceneModePreviewRow(
    mode: DmxMode,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val extended = LedDmxThemeTokens.extendedColors
    val gradientColors = remember(mode.previewColors, extended) {
        val raw = mode.previewColors.map { Color(it.toArgbInt()) }
        when (raw.size) {
            0 -> listOf(extended.ledCyan, extended.ledViolet)
            1 -> listOf(raw[0], raw[0].copy(alpha = 0.72f))
            else -> raw
        }
    }

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            Color.Transparent
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(24.dp)
                    .height(14.dp)
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(gradientColors)),
            )
            Text(
                text = mode.badgeLabel,
                style = LedMonoStyles.monoSm,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Text(
                text = mode.displayTitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selected mode",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
