package com.example.ui.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.ClarkCobalt
import com.example.ui.theme.ClarkCoral
import com.example.ui.theme.ClarkCoralInk
import com.example.ui.theme.ClarkCoralShadow
import com.example.ui.theme.ClarkYellow
import com.example.ui.theme.ClarkYellowInk
import com.example.ui.theme.ClarkYellowShadow

@Composable
fun SeriesEditorSection(
    seriesItems: List<String>,
    newStepText: String,
    accentColor: Color,
    onNewStepTextChange: (String) -> Unit,
    onAddStep: () -> Unit,
    onApplyPreset: (List<String>) -> Unit,
    onClearAll: () -> Unit,
    onMoveUp: (Int) -> Unit,
    onMoveDown: (Int) -> Unit,
    onRemoveAt: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Visual Flow Preview Card: [1] → [2] → [3] ■ (runs once then stops)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(PixelNotchShape(3.dp))
                .background(ClarkYellowShadow)
                .padding(start = 2.dp, end = 2.dp, top = 2.dp, bottom = 4.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(PixelNotchShape(2.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.series_preview_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        maxLines = 2
                    )
                    if (seriesItems.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .clip(PixelNotchShape(2.dp))
                                .background(ClarkYellow)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.series_steps_count, seriesItems.size),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = ClarkYellowInk,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                if (seriesItems.isEmpty()) {
                    Text(
                        text = stringResource(R.string.series_empty_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ClarkCoralShadow
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        seriesItems.forEachIndexed { idx, step ->
                            Box(
                                modifier = Modifier
                                    .clip(PixelNotchShape(2.dp))
                                    .background(accentColor)
                                    .padding(1.5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(PixelNotchShape(2.dp))
                                        .background(accentColor.copy(alpha = 0.14f))
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = step,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            if (idx < seriesItems.lastIndex) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(2.dp))
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(PixelNotchShape(2.dp))
                                .background(ClarkCoral.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Stop,
                                contentDescription = null,
                                tint = ClarkCoralShadow,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2. Add Step Input Row
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newStepText,
                    onValueChange = onNewStepTextChange,
                    label = { Text(stringResource(R.string.series_hint_input), maxLines = 1) },
                    singleLine = true,
                    shape = PixelNotchShape(3.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onAddStep() }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("editor_series_step_input")
                )
                BlockActionButton(
                    onClick = onAddStep,
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("editor_series_add_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = stringResource(R.string.series_add_step),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            if (newStepText.trim().isNotEmpty()) {
                Text(
                    text = stringResource(R.string.series_pending_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = ClarkYellowShadow
                )
            }
        }

        // 3. Quick Presets + Clear
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.series_presets_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )

            PresetPixelChip(
                label = stringResource(R.string.series_preset_123),
                selected = seriesItems == listOf("1", "2", "3"),
                onClick = { onApplyPreset(listOf("1", "2", "3")) },
                modifier = Modifier.testTag("series_preset_123")
            )
            PresetPixelChip(
                label = stringResource(R.string.series_preset_12345),
                selected = seriesItems == listOf("1", "2", "3", "4", "5"),
                onClick = { onApplyPreset(listOf("1", "2", "3", "4", "5")) },
                modifier = Modifier.testTag("series_preset_12345")
            )
            PresetPixelChip(
                label = stringResource(R.string.series_preset_abc),
                selected = seriesItems == listOf("A", "B", "C"),
                onClick = { onApplyPreset(listOf("A", "B", "C")) },
                modifier = Modifier.testTag("series_preset_abc")
            )

            if (seriesItems.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(PixelNotchShape(3.dp))
                        .background(ClarkCoralShadow)
                        .clickable(role = Role.Button, onClick = onClearAll)
                        .padding(bottom = 3.dp)
                        .testTag("series_clear_all")
                ) {
                    Box(
                        modifier = Modifier
                            .height(45.dp)
                            .clip(PixelNotchShape(2.dp))
                            .background(ClarkCoral)
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.series_clear_all),
                            color = ClarkCoralInk,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // 4. Clean Numbered Vertical Step Cards
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            seriesItems.forEachIndexed { idx, step ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(PixelNotchShape(3.dp))
                        .background(MaterialTheme.colorScheme.outline)
                        .padding(start = 1.5.dp, end = 1.5.dp, top = 1.5.dp, bottom = 3.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(PixelNotchShape(2.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(PixelNotchShape(2.dp))
                                .background(accentColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${idx + 1}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = Color.White,
                                maxLines = 1
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Text(
                            text = step,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        IconButton(
                            onClick = { onMoveUp(idx) },
                            enabled = idx > 0,
                            modifier = Modifier.testTag("series_move_up_$idx")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ArrowUpward,
                                contentDescription = stringResource(R.string.cd_move_step_up),
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        IconButton(
                            onClick = { onMoveDown(idx) },
                            enabled = idx < seriesItems.lastIndex,
                            modifier = Modifier.testTag("series_move_down_$idx")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ArrowDownward,
                                contentDescription = stringResource(R.string.cd_move_step_down),
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        IconButton(
                            onClick = { onRemoveAt(idx) },
                            modifier = Modifier.testTag("series_remove_$idx")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = stringResource(R.string.cd_remove_step),
                                tint = ClarkCoralShadow,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetPixelChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (selected) ClarkCobalt else MaterialTheme.colorScheme.surface
    val border = if (selected) ClarkCobalt else MaterialTheme.colorScheme.outline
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
                .clip(PixelNotchShape(2.dp))
                .background(bg)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = fg,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
