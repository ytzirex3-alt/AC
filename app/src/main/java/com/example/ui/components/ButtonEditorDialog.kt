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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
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
import com.example.data.ButtonPalette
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
    var speedValue by remember(initialProfile.id) { mutableIntStateOf(initialProfile.speedCps) }
    var speedText by remember(initialProfile.id) { mutableStateOf(initialProfile.speedCps.toString()) }
    var speedUnit by remember(initialProfile.id) { mutableStateOf(initialProfile.speedUnit) }
    var separator by remember(initialProfile.id) { mutableStateOf(initialProfile.separator) }
    var colorHex by remember(initialProfile.id) { mutableLongStateOf(initialProfile.colorHex) }
    var appendMode by remember(initialProfile.id) { mutableStateOf(initialProfile.appendMode) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 680.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                    Surface(
                        modifier = Modifier.size(44.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(2.dp, Color(colorHex))
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label.trim().take(3).ifEmpty { "A" },
                                color = Color(colorHex),
                                fontWeight = FontWeight.Bold,
                                fontSize = if (label.trim().length >= 3) 11.sp else 14.sp
                            )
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
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_label_input")
                )

                // Color picker
                Text(
                    text = stringResource(R.string.label_button_color),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ButtonPalette.all.forEach { hex ->
                        val selected = colorHex == hex
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color(hex).copy(alpha = if (selected) 1f else 0.35f))
                                .clickable { colorHex = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = Color(0xFF041A24),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // Text to write continuously while held
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(stringResource(R.string.section_target_text)) },
                    placeholder = { Text(stringResource(R.string.hint_target_text)) },
                    minLines = 2,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_text_input")
                )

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
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Speed Unit selector (Words/sec vs Chars/sec)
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
                        label = { Text(stringResource(R.string.speed_unit_words), maxLines = 1) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("speed_unit_words")
                    )
                    FilterChip(
                        selected = speedUnit == SpeedUnit.CHARS_PER_SEC,
                        onClick = { speedUnit = SpeedUnit.CHARS_PER_SEC },
                        label = { Text(stringResource(R.string.speed_unit_chars), maxLines = 1) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("speed_unit_chars")
                    )
                }

                // Direct Custom Speed Numeric Field + Presets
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
                    shape = RoundedCornerShape(12.dp),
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
                            label = {
                                Text("$preset", fontFamily = JetBrainsMonoFontFamily)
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
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(stringResource(R.string.btn_cancel))
                    }
                    Button(
                        onClick = {
                            val finalSpeed = speedText.toIntOrNull()
                                ?.coerceIn(1, FloatingButtonProfile.MAX_SPEED_VALUE)
                                ?: speedValue.coerceIn(1, FloatingButtonProfile.MAX_SPEED_VALUE)
                            onSave(
                                initialProfile.copy(
                                    label = label.trim().take(3).ifEmpty { "A" },
                                    text = text,
                                    speedCps = finalSpeed,
                                    speedUnit = speedUnit,
                                    separator = separator,
                                    colorHex = colorHex,
                                    appendMode = appendMode
                                )
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("editor_save_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(stringResource(R.string.btn_save))
                    }
                }
            }
        }
    }
}
