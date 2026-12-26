package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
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
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.roundToInt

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

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 700.dp),
            shape = RoundedCornerShape(4.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(if (isNew) R.string.dialog_add_button else R.string.dialog_edit_button),
                        style = MaterialTheme.typography.titleLarge
                    )
                    // Live scaled blocky button preview
                    Surface(
                        modifier = Modifier.size(sizeDp.coerceIn(32, 76).dp),
                        shape = RoundedCornerShape(4.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(2.dp, Color(colorHex))
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            ButtonGlyph(
                                icon = selectedIcon,
                                fallbackLabel = label.trim().take(3).ifEmpty { "A" },
                                tint = Color(colorHex),
                                iconModifier = Modifier.size((sizeDp * 0.56f).coerceIn(18f, 44f).dp),
                                textSize = (sizeDp * 0.25f).coerceIn(10f, 19f).sp
                            )
                        }
                    }
                }

                // Button Icon Picker (Sword, Plus, Bolt, or Text)
                Text(
                    text = stringResource(R.string.label_button_icon),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        ButtonIcon.SWORD,
                        ButtonIcon.PLUS,
                        ButtonIcon.BOLT,
                        ButtonIcon.NONE
                    ).forEach { iconOption ->
                        val isSelected = selectedIcon == iconOption
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clickable { selectedIcon = iconOption }
                                .testTag("editor_icon_${iconOption.id}"),
                            shape = RoundedCornerShape(3.dp),
                            color = if (isSelected) Color(colorHex) else MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                ButtonGlyph(
                                    icon = iconOption,
                                    fallbackLabel = label.trim().take(3).ifEmpty { "A" },
                                    tint = if (isSelected) Color(0xFF171615) else MaterialTheme.colorScheme.onSurface,
                                    iconModifier = Modifier.size(20.dp),
                                    textSize = 12.sp
                                )
                                Text(
                                    text = stringResource(buttonIconLabelRes(iconOption)),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color(0xFF171615) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Short label
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it.take(3) },
                    label = { Text(stringResource(R.string.label_button_name)) },
                    placeholder = { Text(stringResource(R.string.hint_button_name)) },
                    singleLine = true,
                    shape = RoundedCornerShape(3.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_label_input")
                )

                // Color block swatches
                Text(
                    text = stringResource(R.string.label_button_color),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ButtonPalette.all.forEach { hex ->
                        val selected = colorHex == hex
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color(hex).copy(alpha = if (selected) 1f else 0.42f))
                                .clickable { colorHex = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = Color(0xFF171615),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // Button Size Control
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.label_button_size),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${sizeDp}dp",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.tertiary
                    )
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
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(36, 48, 56, 68, 84).forEach { preset ->
                        FilterChip(
                            selected = sizeDp == preset,
                            onClick = { sizeDp = preset },
                            label = { Text("${preset}", fontFamily = JetBrainsMonoFontFamily) },
                            shape = RoundedCornerShape(3.dp),
                            modifier = Modifier.testTag("editor_size_preset_$preset")
                        )
                    }
                }

                // Write Mode Toggle: Single Text vs Series/Rotation
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = writeMode == ButtonWriteMode.SINGLE,
                        onClick = { writeMode = ButtonWriteMode.SINGLE },
                        label = { Text(stringResource(R.string.mode_single), maxLines = 1) },
                        shape = RoundedCornerShape(3.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("editor_mode_single")
                    )
                    FilterChip(
                        selected = writeMode == ButtonWriteMode.SERIES,
                        onClick = { writeMode = ButtonWriteMode.SERIES },
                        label = { Text(stringResource(R.string.mode_series), maxLines = 1) },
                        shape = RoundedCornerShape(3.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("editor_mode_series")
                    )
                }

                if (writeMode == ButtonWriteMode.SINGLE) {
                    // Text to write continuously while held
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text(stringResource(R.string.section_target_text)) },
                        placeholder = { Text(stringResource(R.string.hint_target_text)) },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(3.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editor_text_input")
                    )
                } else {
                    // Series / Rotation Sequence Builder
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(3.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f))
                    ) {
                        Text(
                            text = if (seriesItems.isNotEmpty()) {
                                "${seriesItems.joinToString(" → ")} → ↻"
                            } else {
                                stringResource(R.string.series_empty_note)
                            },
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newStepText,
                            onValueChange = { newStepText = it },
                            label = { Text(stringResource(R.string.series_hint_input)) },
                            singleLine = true,
                            shape = RoundedCornerShape(3.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("editor_series_step_input")
                        )
                        BlockActionButton(
                            onClick = {
                                val parsed = if (newStepText.contains(',')) {
                                    newStepText.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                                } else {
                                    listOfNotNull(newStepText.takeIf { it.isNotEmpty() })
                                }
                                if (parsed.isNotEmpty()) {
                                    seriesItems = (seriesItems + parsed).take(64)
                                    newStepText = ""
                                }
                            },
                            modifier = Modifier.testTag("editor_series_add_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Text(stringResource(R.string.series_add_step), color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Quick Series Presets
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.series_presets_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FilterChip(
                            selected = seriesItems == listOf("1", "2", "3"),
                            onClick = { seriesItems = listOf("1", "2", "3") },
                            label = { Text(stringResource(R.string.series_preset_123), maxLines = 1) },
                            shape = RoundedCornerShape(3.dp),
                            modifier = Modifier.testTag("series_preset_123")
                        )
                        FilterChip(
                            selected = seriesItems == listOf("1", "2", "3", "4", "5"),
                            onClick = { seriesItems = listOf("1", "2", "3", "4", "5") },
                            label = { Text(stringResource(R.string.series_preset_12345), maxLines = 1) },
                            shape = RoundedCornerShape(3.dp),
                            modifier = Modifier.testTag("series_preset_12345")
                        )
                        FilterChip(
                            selected = seriesItems == listOf("A", "B", "C"),
                            onClick = { seriesItems = listOf("A", "B", "C") },
                            label = { Text(stringResource(R.string.series_preset_abc), maxLines = 1) },
                            shape = RoundedCornerShape(3.dp),
                            modifier = Modifier.testTag("series_preset_abc")
                        )
                    }

                    // Ordered Step Chips with Delete Action
                    if (seriesItems.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            seriesItems.forEachIndexed { idx, step ->
                                Surface(
                                    shape = RoundedCornerShape(3.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    border = BorderStroke(1.dp, Color(colorHex).copy(alpha = 0.7f))
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .clickable {
                                                seriesItems = seriesItems.filterIndexed { i, _ -> i != idx }
                                            }
                                            .padding(horizontal = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "${idx + 1}:",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = step,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = Color(colorHex)
                                        )
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = stringResource(R.string.cd_remove_step),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Separator between repeats
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        RepeatSeparator.SPACE to R.string.separator_space,
                        RepeatSeparator.NEWLINE to R.string.separator_newline,
                        RepeatSeparator.NONE to R.string.separator_none
                    ).forEach { (sep, resId) ->
                        FilterChip(
                            selected = separator == sep,
                            onClick = { separator = sep },
                            label = { Text(stringResource(resId), maxLines = 1) },
                            shape = RoundedCornerShape(3.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Speed Unit selector
                Text(
                    text = stringResource(R.string.section_speed_control),
                    style = MaterialTheme.typography.titleMedium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = speedUnit == SpeedUnit.WORDS_PER_SEC,
                        onClick = { speedUnit = SpeedUnit.WORDS_PER_SEC },
                        label = {
                            Text(
                                stringResource(
                                    if (writeMode == ButtonWriteMode.SERIES) R.string.speed_unit_steps
                                    else R.string.speed_unit_words
                                ),
                                maxLines = 1
                            )
                        },
                        shape = RoundedCornerShape(3.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("speed_unit_words")
                    )
                    FilterChip(
                        selected = speedUnit == SpeedUnit.CHARS_PER_SEC,
                        onClick = { speedUnit = SpeedUnit.CHARS_PER_SEC },
                        label = { Text(stringResource(R.string.speed_unit_chars), maxLines = 1) },
                        shape = RoundedCornerShape(3.dp),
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
                    label = { Text(stringResource(R.string.label_custom_speed)) },
                    suffix = {
                        Text(
                            text = speedUnit.shortTag,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(3.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_custom_speed_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(10, 30, 100, 300, 500, 600, 1000).forEach { preset ->
                        FilterChip(
                            selected = speedValue == preset,
                            onClick = {
                                speedValue = preset
                                speedText = preset.toString()
                            },
                            label = { Text("$preset", fontFamily = JetBrainsMonoFontFamily) },
                            shape = RoundedCornerShape(3.dp),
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

                // Append mode switch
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
                    Switch(checked = appendMode, onCheckedChange = { appendMode = it })
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(3.dp)
                    ) {
                        Text(stringResource(R.string.btn_cancel))
                    }
                    BlockActionButton(
                        onClick = {
                            val finalSpeed = speedText.toIntOrNull()
                                ?.coerceIn(1, FloatingButtonProfile.MAX_SPEED_VALUE)
                                ?: speedValue.coerceIn(1, FloatingButtonProfile.MAX_SPEED_VALUE)
                            val cleanSeries = seriesItems.filter { it.isNotEmpty() }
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
                                    appendMode = appendMode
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
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
