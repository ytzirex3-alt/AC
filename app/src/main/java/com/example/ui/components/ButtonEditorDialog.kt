package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.ButtonIcon
import com.example.data.ButtonPalette
import com.example.data.ButtonWriteMode
import com.example.data.FloatingButtonProfile
import com.example.data.RepeatSeparator
import com.example.data.SpeedUnit
import com.example.ui.theme.ClarkCobalt
import com.example.ui.theme.ClarkCobaltShadow
import com.example.ui.theme.ClarkMint
import com.example.ui.theme.ClarkMintInk
import com.example.ui.theme.ClarkMintShadow
import com.example.ui.theme.ClarkYellow
import com.example.ui.theme.ClarkYellowInk
import com.example.ui.theme.ClarkYellowShadow
import java.util.Locale
import kotlin.math.roundToInt

private fun parseStepsInput(raw: String): List<String> {
    if (raw.isEmpty()) return emptyList()
    return if (raw.contains(',')) {
        raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    } else {
        raw.trim().takeIf { it.isNotEmpty() }?.let { listOf(it) }.orEmpty()
    }
}

@Composable
fun ButtonEditorDialog(
    initialProfile: FloatingButtonProfile,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (FloatingButtonProfile) -> Unit
) {
    var label by remember(initialProfile.id) { mutableStateOf(initialProfile.label) }
    var text by remember(initialProfile.id) { mutableStateOf(initialProfile.text) }
    var writeMode by remember(initialProfile.id) { mutableStateOf(initialProfile.writeMode) }
    var seriesItems by remember(initialProfile.id) {
        mutableStateOf(
            if (initialProfile.seriesItems.isNotEmpty()) initialProfile.seriesItems
            else listOf("1", "2", "3")
        )
    }
    var newStepText by remember(initialProfile.id) { mutableStateOf("") }
    var speedValue by remember(initialProfile.id) { mutableIntStateOf(initialProfile.speedCps) }
    var speedText by remember(initialProfile.id) { mutableStateOf(initialProfile.speedCps.toString()) }
    var speedUnit by remember(initialProfile.id) { mutableStateOf(initialProfile.speedUnit) }
    var sizeDp by remember(initialProfile.id) { mutableIntStateOf(initialProfile.sizeDp) }
    var separator by remember(initialProfile.id) { mutableStateOf(initialProfile.separator) }
    var colorHex by remember(initialProfile.id) { mutableLongStateOf(initialProfile.colorHex) }
    var selectedIcon by remember(initialProfile.id) { mutableStateOf(initialProfile.icon) }
    var appendMode by remember(initialProfile.id) { mutableStateOf(initialProfile.appendMode) }
    var pressEnterAfter by remember(initialProfile.id) { mutableStateOf(initialProfile.pressEnterAfter) }

    val accent = Color(colorHex)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 780.dp)
                .clip(PixelNotchShape(5.dp))
                .background(MaterialTheme.colorScheme.outlineVariant)
                .padding(start = 2.dp, end = 2.dp, top = 2.dp, bottom = 5.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(PixelNotchShape(4.dp))
                    .background(MaterialTheme.colorScheme.background)
            ) {
                // Sticky Header with live scaled pixel button preview
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .height(20.dp)
                                        .background(ClarkCobalt)
                                )
                                Text(
                                    text = stringResource(if (isNew) R.string.dialog_add_button else R.string.dialog_edit_button),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "${sizeDp}dp • $speedValue ${
                                    if (writeMode == ButtonWriteMode.SERIES && speedUnit == SpeedUnit.WORDS_PER_SEC) "خطوة/ث"
                                    else if (speedUnit == SpeedUnit.WORDS_PER_SEC) "كلمة/ث"
                                    else "حرف/ث"
                                }",
                                style = MaterialTheme.typography.labelMedium,
                                color = accent
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(sizeDp.coerceIn(38, 66).dp)
                                .clip(PixelNotchShape(3.dp))
                                .background(accent)
                                .padding(start = 2.dp, end = 2.dp, top = 2.dp, bottom = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(sizeDp.coerceIn(38, 66).dp)
                                    .clip(PixelNotchShape(2.dp))
                                    .background(accent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                ButtonGlyph(
                                    icon = selectedIcon,
                                    fallbackLabel = label.trim().take(3).ifEmpty { "A" },
                                    tint = accent,
                                    iconModifier = Modifier.size((sizeDp * 0.52f).coerceIn(18f, 36f).dp),
                                    textSize = (sizeDp * 0.25f).coerceIn(11f, 18f).sp
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.outline)

                // Organized scrollable sections
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Section 1: Look & Size
                    EditorSectionCard(title = stringResource(R.string.editor_section_look)) {
                        Text(
                            text = stringResource(R.string.label_button_icon),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ButtonIcon.allChoices.chunked(4).forEach { rowIcons ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowIcons.forEach { iconOption ->
                                        val isSelected = selectedIcon == iconOption
                                        val borderCol = if (isSelected) accent else MaterialTheme.colorScheme.outline
                                        val fillCol = if (isSelected) accent.copy(alpha = 0.20f) else MaterialTheme.colorScheme.surfaceContainerLowest
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(60.dp)
                                                .clip(PixelNotchShape(3.dp))
                                                .background(borderCol)
                                                .clickable(role = Role.Button) { selectedIcon = iconOption }
                                                .padding(start = 1.5.dp, end = 1.5.dp, top = 1.5.dp, bottom = 3.dp)
                                                .testTag("editor_icon_${iconOption.id}"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .matchParentSize()
                                                    .clip(PixelNotchShape(2.dp))
                                                    .background(fillCol)
                                            )
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                ButtonGlyph(
                                                    icon = iconOption,
                                                    fallbackLabel = label.trim().take(3).ifEmpty { "A" },
                                                    tint = if (isSelected) accent else MaterialTheme.colorScheme.onSurface,
                                                    iconModifier = Modifier.size(22.dp),
                                                    textSize = 12.sp
                                                )
                                                Text(
                                                    text = stringResource(buttonIconLabelRes(iconOption)),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                    repeat(4 - rowIcons.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = label,
                            onValueChange = { label = it.take(3) },
                            label = { Text(stringResource(R.string.label_button_name), maxLines = 1) },
                            placeholder = { Text(stringResource(R.string.hint_button_name)) },
                            singleLine = true,
                            shape = PixelNotchShape(3.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_label_input")
                        )

                        Text(
                            text = stringResource(R.string.label_button_color),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            ButtonPalette.all.forEach { hex ->
                                val selected = colorHex == hex
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(PixelNotchShape(3.dp))
                                        .background(Color(hex).copy(alpha = if (selected) 1f else 0.45f))
                                        .clickable(role = Role.Button) { colorHex = hex },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.label_button_size),
                                style = MaterialTheme.typography.labelLarge
                            )
                            Box(
                                modifier = Modifier
                                    .clip(PixelNotchShape(2.dp))
                                    .background(ClarkYellow)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "${sizeDp}dp",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ClarkYellowInk
                                )
                            }
                        }
                        Slider(
                            value = sizeDp.toFloat(),
                            onValueChange = {
                                sizeDp = it.roundToInt().coerceIn(
                                    FloatingButtonProfile.MIN_SIZE_DP,
                                    FloatingButtonProfile.MAX_SIZE_DP
                                )
                            },
                            valueRange = FloatingButtonProfile.MIN_SIZE_DP.toFloat()..FloatingButtonProfile.MAX_SIZE_DP.toFloat(),
                            modifier = Modifier.testTag("editor_size_slider")
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(36, 48, 56, 68, 84).forEach { preset ->
                                EditorPixelChip(
                                    label = "$preset",
                                    selected = sizeDp == preset,
                                    onClick = { sizeDp = preset },
                                    modifier = Modifier.testTag("editor_size_preset_$preset")
                                )
                            }
                        }
                    }

                    // Section 2: Action & Steps
                    EditorSectionCard(title = stringResource(R.string.editor_section_action)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val singleSelected = writeMode == ButtonWriteMode.SINGLE
                            ModePixelToggle(
                                label = stringResource(R.string.mode_single),
                                selected = singleSelected,
                                selectedBg = ClarkMint,
                                selectedLip = ClarkMintShadow,
                                selectedInk = ClarkMintInk,
                                onClick = { writeMode = ButtonWriteMode.SINGLE },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("editor_mode_single")
                            )

                            val seriesSelected = writeMode == ButtonWriteMode.SERIES
                            ModePixelToggle(
                                label = stringResource(R.string.mode_series),
                                selected = seriesSelected,
                                selectedBg = ClarkYellow,
                                selectedLip = ClarkYellowShadow,
                                selectedInk = ClarkYellowInk,
                                onClick = { writeMode = ButtonWriteMode.SERIES },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("editor_mode_series")
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(PixelNotchShape(2.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = stringResource(
                                    if (writeMode == ButtonWriteMode.SERIES) R.string.mode_series_desc
                                    else R.string.mode_single_desc
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (writeMode == ButtonWriteMode.SINGLE) {
                            OutlinedTextField(
                                value = text,
                                onValueChange = { text = it },
                                label = { Text(stringResource(R.string.section_target_text), maxLines = 1) },
                                placeholder = { Text(stringResource(R.string.hint_target_text)) },
                                minLines = 2,
                                maxLines = 4,
                                shape = PixelNotchShape(3.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("editor_text_input")
                            )
                        } else {
                            SeriesEditorSection(
                                seriesItems = seriesItems,
                                newStepText = newStepText,
                                accentColor = accent,
                                onNewStepTextChange = { newStepText = it },
                                onAddStep = {
                                    val parsed = parseStepsInput(newStepText)
                                    if (parsed.isNotEmpty()) {
                                        seriesItems = (seriesItems + parsed).take(64)
                                        newStepText = ""
                                    }
                                },
                                onApplyPreset = { preset -> seriesItems = preset },
                                onClearAll = { seriesItems = emptyList() },
                                onMoveUp = { idx ->
                                    if (idx > 0) {
                                        val mutable = seriesItems.toMutableList()
                                        val item = mutable.removeAt(idx)
                                        mutable.add(idx - 1, item)
                                        seriesItems = mutable
                                    }
                                },
                                onMoveDown = { idx ->
                                    if (idx < seriesItems.lastIndex) {
                                        val mutable = seriesItems.toMutableList()
                                        val item = mutable.removeAt(idx)
                                        mutable.add(idx + 1, item)
                                        seriesItems = mutable
                                    }
                                },
                                onRemoveAt = { idx ->
                                    seriesItems = seriesItems.filterIndexed { i, _ -> i != idx }
                                }
                            )
                        }
                    }

                    // Section 3: Speed & Separator
                    EditorSectionCard(title = stringResource(R.string.editor_section_speed)) {
                        val effectiveStepsCount = seriesItems.size + parseStepsInput(newStepText).size
                        if (writeMode == ButtonWriteMode.SERIES && effectiveStepsCount > 0) {
                            val safeSpeed = speedValue.coerceAtLeast(1)
                            val gapMs = (1000L / safeSpeed).coerceAtLeast(1L)
                            val totalSec = effectiveStepsCount.toDouble() / safeSpeed.toDouble()
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(PixelNotchShape(2.dp))
                                    .background(ClarkYellow)
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.series_speed_helper,
                                        gapMs,
                                        String.format(Locale.US, "%.2f", totalSec)
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ClarkYellowInk
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EditorPixelChip(
                                label = stringResource(
                                    if (writeMode == ButtonWriteMode.SERIES) R.string.speed_unit_steps
                                    else R.string.speed_unit_words
                                ),
                                selected = speedUnit == SpeedUnit.WORDS_PER_SEC,
                                onClick = { speedUnit = SpeedUnit.WORDS_PER_SEC },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("speed_unit_words")
                            )
                            EditorPixelChip(
                                label = stringResource(R.string.speed_unit_chars),
                                selected = speedUnit == SpeedUnit.CHARS_PER_SEC,
                                onClick = { speedUnit = SpeedUnit.CHARS_PER_SEC },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("speed_unit_chars")
                            )
                        }

                        OutlinedTextField(
                            value = speedText,
                            onValueChange = { raw ->
                                val digits = raw.filter { it.isDigit() }.take(4)
                                speedText = digits
                                digits.toIntOrNull()?.let { v ->
                                    speedValue = v.coerceIn(1, FloatingButtonProfile.MAX_SPEED_VALUE)
                                }
                            },
                            label = { Text(stringResource(R.string.label_custom_speed), maxLines = 1) },
                            suffix = {
                                Text(
                                    text = speedUnit.shortTag,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ClarkCobalt
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = PixelNotchShape(3.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_custom_speed_input")
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(2, 5, 10, 30, 100, 300, 600, 1000).forEach { preset ->
                                EditorPixelChip(
                                    label = "$preset",
                                    selected = speedValue == preset,
                                    onClick = {
                                        speedValue = preset
                                        speedText = preset.toString()
                                    },
                                    modifier = Modifier.testTag("editor_speed_preset_$preset")
                                )
                            }
                        }

                        Slider(
                            value = speedValue.coerceIn(1, 1000).toFloat(),
                            onValueChange = {
                                val v = it.roundToInt().coerceIn(1, 1000)
                                speedValue = v
                                speedText = v.toString()
                            },
                            valueRange = 1f..1000f
                        )

                        Text(
                            text = stringResource(R.string.label_separator),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                RepeatSeparator.SPACE to R.string.separator_space,
                                RepeatSeparator.NEWLINE to R.string.separator_newline,
                                RepeatSeparator.NONE to R.string.separator_none
                            ).forEach { (sep, resId) ->
                                EditorPixelChip(
                                    label = stringResource(resId),
                                    selected = separator == sep,
                                    onClick = { separator = sep },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Section 4: Extra Options
                    EditorSectionCard(title = stringResource(R.string.editor_section_options)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.label_append_mode), style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    stringResource(R.string.label_append_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(checked = appendMode, onCheckedChange = { appendMode = it })
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.label_press_enter), style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    stringResource(R.string.label_press_enter_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(checked = pressEnterAfter, onCheckedChange = { pressEnterAfter = it })
                        }
                    }
                }

                // Sticky Bottom Action Bar
                HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.outline)
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .clip(PixelNotchShape(3.dp))
                                .background(MaterialTheme.colorScheme.outline)
                                .clickable(role = Role.Button, onClick = onDismiss)
                                .padding(start = 2.dp, end = 2.dp, top = 2.dp, bottom = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .clip(PixelNotchShape(2.dp))
                                    .background(MaterialTheme.colorScheme.surface),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.btn_cancel),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }

                        BlockActionButton(
                            onClick = {
                                val finalSpeed = speedText.toIntOrNull()
                                    ?.coerceIn(1, FloatingButtonProfile.MAX_SPEED_VALUE)
                                    ?: speedValue.coerceIn(1, FloatingButtonProfile.MAX_SPEED_VALUE)
                                val pendingSteps = if (writeMode == ButtonWriteMode.SERIES) {
                                    parseStepsInput(newStepText)
                                } else {
                                    emptyList()
                                }
                                val cleanSeries = (seriesItems + pendingSteps)
                                    .filter { it.isNotEmpty() }
                                    .take(64)
                                val fallbackText = if (writeMode == ButtonWriteMode.SERIES && text.isEmpty()) {
                                    cleanSeries.joinToString(separator.token)
                                } else {
                                    text
                                }
                                onSave(
                                    initialProfile.copy(
                                        label = label.trim().take(3).ifEmpty { "A" },
                                        text = fallbackText,
                                        writeMode = writeMode,
                                        seriesItems = cleanSeries,
                                        speedCps = finalSpeed,
                                        speedUnit = speedUnit,
                                        sizeDp = sizeDp,
                                        separator = separator,
                                        colorHex = colorHex,
                                        icon = selectedIcon,
                                        appendMode = appendMode,
                                        pressEnterAfter = pressEnterAfter
                                    )
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("editor_save_button")
                        ) {
                            Text(
                                text = stringResource(R.string.btn_save),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorSectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    ObsidianCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(18.dp)
                    .background(ClarkCobalt)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

@Composable
private fun ModePixelToggle(
    label: String,
    selected: Boolean,
    selectedBg: Color,
    selectedLip: Color,
    selectedInk: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lip = if (selected) selectedLip else MaterialTheme.colorScheme.outline
    val bg = if (selected) selectedBg else MaterialTheme.colorScheme.surfaceContainerLowest
    val fg = if (selected) selectedInk else MaterialTheme.colorScheme.onSurface
    Box(
        modifier = modifier
            .height(52.dp)
            .clip(PixelNotchShape(3.dp))
            .background(lip)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 1.5.dp, end = 1.5.dp, top = 1.5.dp, bottom = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(PixelNotchShape(2.dp))
                .background(bg),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = fg,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EditorPixelChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val border = if (selected) ClarkCobaltShadow else MaterialTheme.colorScheme.outline
    val bg = if (selected) ClarkCobalt else MaterialTheme.colorScheme.surface
    val fg = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(PixelNotchShape(3.dp))
            .background(border)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 1.5.dp, end = 1.5.dp, top = 1.5.dp, bottom = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(PixelNotchShape(2.dp))
                .background(bg)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
    }
}
