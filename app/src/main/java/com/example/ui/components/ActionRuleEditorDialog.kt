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
import androidx.compose.material.icons.filled.FlashOn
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.ActionTriggerRule
import com.example.data.ActionTriggerType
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
import kotlin.math.roundToInt

private fun parseActionSteps(raw: String): List<String> {
    if (raw.isEmpty()) return emptyList()
    return if (raw.contains(',')) {
        raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    } else {
        raw.trim().takeIf { it.isNotEmpty() }?.let { listOf(it) }.orEmpty()
    }
}

@Composable
fun ActionRuleEditorDialog(
    initialRule: ActionTriggerRule,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (ActionTriggerRule) -> Unit
) {
    var label by remember(initialRule.id) { mutableStateOf(initialRule.label) }
    var text by remember(initialRule.id) { mutableStateOf(initialRule.text) }
    var writeMode by remember(initialRule.id) { mutableStateOf(initialRule.writeMode) }
    var seriesItems by remember(initialRule.id) {
        mutableStateOf(
            if (initialRule.seriesItems.isNotEmpty()) initialRule.seriesItems
            else listOf("1", "2", "3")
        )
    }
    var newStepText by remember(initialRule.id) { mutableStateOf("") }
    var triggerType by remember(initialRule.id) { mutableStateOf(initialRule.triggerType) }
    var speedValue by remember(initialRule.id) { mutableIntStateOf(initialRule.speedCps) }
    var speedText by remember(initialRule.id) { mutableStateOf(initialRule.speedCps.toString()) }
    var speedUnit by remember(initialRule.id) { mutableStateOf(initialRule.speedUnit) }
    var separator by remember(initialRule.id) { mutableStateOf(initialRule.separator) }
    var blockOriginalKey by remember(initialRule.id) { mutableStateOf(initialRule.blockOriginalKey) }
    var pressEnterAfter by remember(initialRule.id) { mutableStateOf(initialRule.pressEnterAfter) }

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
                // Sticky Header
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(PixelNotchShape(3.dp))
                                .background(ClarkYellowShadow)
                                .padding(bottom = 3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clip(PixelNotchShape(2.dp))
                                    .background(ClarkYellow),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.FlashOn,
                                    contentDescription = null,
                                    tint = ClarkYellowInk,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    if (isNew) R.string.action_editor_title_new
                                    else R.string.action_editor_title_edit
                                ),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = initialRule.keyDisplayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = ClarkCobalt,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.outline)

                // Scrollable body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Section 1: Trigger Type
                    ActionEditorCard(title = stringResource(R.string.action_editor_section_trigger)) {
                        OutlinedTextField(
                            value = label,
                            onValueChange = { label = it.take(24) },
                            label = { Text(stringResource(R.string.action_editor_label), maxLines = 1) },
                            placeholder = { Text(stringResource(R.string.action_editor_label_hint)) },
                            singleLine = true,
                            shape = PixelNotchShape(3.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("action_label_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ActionChipButton(
                                label = stringResource(R.string.action_trigger_single),
                                selected = triggerType == ActionTriggerType.SINGLE_TAP,
                                onClick = { triggerType = ActionTriggerType.SINGLE_TAP },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("action_trigger_single")
                            )
                            ActionChipButton(
                                label = stringResource(R.string.action_trigger_hold),
                                selected = triggerType == ActionTriggerType.HOLD_REPEAT,
                                onClick = { triggerType = ActionTriggerType.HOLD_REPEAT },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("action_trigger_hold")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ActionChipButton(
                                label = stringResource(R.string.action_trigger_double),
                                selected = triggerType == ActionTriggerType.DOUBLE_TAP,
                                onClick = { triggerType = ActionTriggerType.DOUBLE_TAP },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("action_trigger_double")
                            )
                            ActionChipButton(
                                label = stringResource(R.string.action_trigger_long),
                                selected = triggerType == ActionTriggerType.LONG_PRESS,
                                onClick = { triggerType = ActionTriggerType.LONG_PRESS },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("action_trigger_long")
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
                                    when (triggerType) {
                                        ActionTriggerType.SINGLE_TAP -> R.string.action_trigger_desc_single
                                        ActionTriggerType.HOLD_REPEAT -> R.string.action_trigger_desc_hold
                                        ActionTriggerType.DOUBLE_TAP -> R.string.action_trigger_desc_double
                                        ActionTriggerType.LONG_PRESS -> R.string.action_trigger_desc_long
                                    }
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Section 2: What to write
                    ActionEditorCard(title = stringResource(R.string.editor_section_action)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ActionModeButton(
                                label = stringResource(R.string.mode_single),
                                selected = writeMode == ButtonWriteMode.SINGLE,
                                selectedBg = ClarkMint,
                                selectedLip = ClarkMintShadow,
                                selectedInk = ClarkMintInk,
                                onClick = { writeMode = ButtonWriteMode.SINGLE },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("action_mode_single")
                            )
                            ActionModeButton(
                                label = stringResource(R.string.mode_series),
                                selected = writeMode == ButtonWriteMode.SERIES,
                                selectedBg = ClarkYellow,
                                selectedLip = ClarkYellowShadow,
                                selectedInk = ClarkYellowInk,
                                onClick = { writeMode = ButtonWriteMode.SERIES },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("action_mode_series")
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
                                    .testTag("action_text_input")
                            )
                        } else {
                            SeriesEditorSection(
                                seriesItems = seriesItems,
                                newStepText = newStepText,
                                accentColor = ClarkCobalt,
                                onNewStepTextChange = { newStepText = it },
                                onAddStep = {
                                    val parsed = parseActionSteps(newStepText)
                                    if (parsed.isNotEmpty()) {
                                        seriesItems = (seriesItems + parsed).take(64)
                                        newStepText = ""
                                    }
                                },
                                onApplyPreset = { seriesItems = it },
                                onClearAll = { seriesItems = emptyList() },
                                onMoveUp = { idx ->
                                    if (idx > 0) {
                                        val m = seriesItems.toMutableList()
                                        val item = m.removeAt(idx)
                                        m.add(idx - 1, item)
                                        seriesItems = m
                                    }
                                },
                                onMoveDown = { idx ->
                                    if (idx < seriesItems.lastIndex) {
                                        val m = seriesItems.toMutableList()
                                        val item = m.removeAt(idx)
                                        m.add(idx + 1, item)
                                        seriesItems = m
                                    }
                                },
                                onRemoveAt = { idx ->
                                    seriesItems = seriesItems.filterIndexed { i, _ -> i != idx }
                                }
                            )
                        }
                    }

                    // Section 3: Speed & Separator
                    ActionEditorCard(title = stringResource(R.string.editor_section_speed)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ActionChipButton(
                                label = stringResource(
                                    if (writeMode == ButtonWriteMode.SERIES) R.string.speed_unit_steps
                                    else R.string.speed_unit_words
                                ),
                                selected = speedUnit == SpeedUnit.WORDS_PER_SEC,
                                onClick = { speedUnit = SpeedUnit.WORDS_PER_SEC },
                                modifier = Modifier.weight(1f)
                            )
                            ActionChipButton(
                                label = stringResource(R.string.speed_unit_chars),
                                selected = speedUnit == SpeedUnit.CHARS_PER_SEC,
                                onClick = { speedUnit = SpeedUnit.CHARS_PER_SEC },
                                modifier = Modifier.weight(1f)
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
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(5, 10, 20, 30, 60, 120, 300).forEach { preset ->
                                ActionChipButton(
                                    label = "$preset",
                                    selected = speedValue == preset,
                                    onClick = {
                                        speedValue = preset
                                        speedText = preset.toString()
                                    }
                                )
                            }
                        }

                        Slider(
                            value = speedValue.coerceIn(1, 500).toFloat(),
                            onValueChange = {
                                val v = it.roundToInt().coerceIn(1, 500)
                                speedValue = v
                                speedText = v.toString()
                            },
                            valueRange = 1f..500f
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
                                RepeatSeparator.NONE to R.string.separator_none,
                                RepeatSeparator.SPACE to R.string.separator_space,
                                RepeatSeparator.NEWLINE to R.string.separator_newline
                            ).forEach { (sep, resId) ->
                                ActionChipButton(
                                    label = stringResource(resId),
                                    selected = separator == sep,
                                    onClick = { separator = sep },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Section 4: Extra Options
                    ActionEditorCard(title = stringResource(R.string.editor_section_options)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    stringResource(R.string.action_block_original_title),
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Text(
                                    stringResource(R.string.action_block_original_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = blockOriginalKey,
                                onCheckedChange = { blockOriginalKey = it },
                                modifier = Modifier.testTag("action_block_original_switch")
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    stringResource(R.string.label_press_enter),
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Text(
                                    stringResource(R.string.label_press_enter_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = pressEnterAfter,
                                onCheckedChange = { pressEnterAfter = it }
                            )
                        }
                    }
                }

                // Sticky Footer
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
                                .padding(start = 2.dp, end = 2.dp, top = 2.dp, bottom = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clip(PixelNotchShape(2.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                            )
                            Text(
                                text = stringResource(R.string.btn_cancel),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }

                        BlockActionButton(
                            onClick = {
                                val finalSpeed = speedText.toIntOrNull()
                                    ?.coerceIn(1, FloatingButtonProfile.MAX_SPEED_VALUE)
                                    ?: speedValue.coerceIn(1, FloatingButtonProfile.MAX_SPEED_VALUE)
                                val pendingSteps = if (writeMode == ButtonWriteMode.SERIES) {
                                    parseActionSteps(newStepText)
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
                                    initialRule.copy(
                                        label = label.trim(),
                                        text = fallbackText,
                                        writeMode = writeMode,
                                        seriesItems = cleanSeries,
                                        triggerType = triggerType,
                                        speedCps = finalSpeed,
                                        speedUnit = speedUnit,
                                        separator = separator,
                                        blockOriginalKey = blockOriginalKey,
                                        pressEnterAfter = pressEnterAfter
                                    )
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("action_save_button")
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
private fun ActionEditorCard(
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
private fun ActionModeButton(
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
            .height(50.dp)
            .clip(PixelNotchShape(3.dp))
            .background(lip)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 1.5.dp, end = 1.5.dp, top = 1.5.dp, bottom = 4.dp),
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
            style = MaterialTheme.typography.titleMedium,
            color = fg,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp)
        )
    }
}

@Composable
private fun ActionChipButton(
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
            modifier = Modifier.padding(horizontal = 10.dp)
        )
    }
}
