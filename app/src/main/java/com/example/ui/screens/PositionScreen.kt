package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.FloatingPosition
import com.example.ui.MainUiState
import com.example.ui.components.ButtonGlyph
import com.example.ui.components.ObsidianCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.roundToInt

@Composable
fun PositionScreen(
    uiState: MainUiState,
    onSelectButton: (String) -> Unit,
    onPositionChanged: (String, FloatingPosition) -> Unit,
    onResetPosition: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings = uiState.settings
    val selected = settings.selectedButton()
    val position = selected.position
    val previewCd = stringResource(R.string.cd_position_preview)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.OpenWith,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.position_title),
                        style = MaterialTheme.typography.headlineSmall
                    )
                }
                Text(
                    text = stringResource(R.string.position_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Button selector strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                settings.buttons.forEach { btn ->
                    val accent = Color(btn.colorHex)
                    FilterChip(
                        selected = btn.id == selected.id,
                        onClick = { onSelectButton(btn.id) },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(accent)
                            )
                        },
                        label = {
                            Text(
                                text = btn.displayBadge(),
                                fontWeight = FontWeight.Bold
                            )
                        },
                        modifier = Modifier.testTag("pos_select_btn_${btn.id}")
                    )
                }
            }

            StatusPill(
                label = stringResource(R.string.position_locked_note),
                dotColor = MaterialTheme.colorScheme.secondary,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            )

            // Multi-Button Interactive Phone Screen Preview
            ObsidianCard {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier
                            .width(240.dp)
                            .height(410.dp),
                        shape = RoundedCornerShape(30.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(3.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(10.dp)
                                .semantics { contentDescription = previewCd }
                                .testTag("position_preview_canvas")
                        ) {
                            val density = LocalDensity.current
                            val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                            val heightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
                            val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                            val selectedAccent = Color(selected.colorHex)

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(MaterialTheme.colorScheme.background)
                                    .pointerInput(selected.id, widthPx, heightPx) {
                                        detectTapGestures { offset ->
                                            onPositionChanged(
                                                selected.id,
                                                FloatingPosition(
                                                    xFraction = (offset.x / widthPx).coerceIn(0f, 1f),
                                                    yFraction = (offset.y / heightPx).coerceIn(0f, 1f)
                                                ).clamped()
                                            )
                                        }
                                    }
                                    .pointerInput(selected.id, widthPx, heightPx) {
                                        detectDragGestures { change, _ ->
                                            change.consume()
                                            onPositionChanged(
                                                selected.id,
                                                FloatingPosition(
                                                    xFraction = (change.position.x / widthPx).coerceIn(0f, 1f),
                                                    yFraction = (change.position.y / heightPx).coerceIn(0f, 1f)
                                                ).clamped()
                                            )
                                        }
                                    }
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    for (i in 1..3) {
                                        val x = size.width * (i / 4f)
                                        val y = size.height * (i / 4f)
                                        drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                                        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                                    }
                                    val cx = size.width * position.xFraction
                                    val cy = size.height * position.yFraction
                                    drawLine(selectedAccent.copy(alpha = 0.45f), Offset(cx, 0f), Offset(cx, size.height), strokeWidth = 1.5f)
                                    drawLine(selectedAccent.copy(alpha = 0.45f), Offset(0f, cy), Offset(size.width, cy), strokeWidth = 1.5f)
                                }

                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(top = 8.dp)
                                        .width(56.dp)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(MaterialTheme.colorScheme.outlineVariant)
                                )

                                // Render every floating button scaled by its real sizeDp
                                settings.buttons.forEach { btn ->
                                    val isSelected = btn.id == selected.id
                                    val accent = Color(btn.colorHex)
                                    val previewSize = (btn.sizeDp * 0.72f).coerceIn(24f, 64f).dp
                                    val btnPx = with(density) { previewSize.toPx() }
                                    val offsetX = ((widthPx - btnPx) * btn.position.xFraction).roundToInt()
                                    val offsetY = ((heightPx - btnPx) * btn.position.yFraction).roundToInt()
                                    Surface(
                                        modifier = Modifier
                                            .offset { IntOffset(offsetX, offsetY) }
                                            .size(previewSize)
                                            .clickable { onSelectButton(btn.id) },
                                        shape = RoundedCornerShape(4.dp),
                                        color = if (isSelected) accent else MaterialTheme.colorScheme.surfaceContainerLowest.copy(
                                            alpha = if (btn.enabled) 0.94f else 0.4f
                                        ),
                                        border = BorderStroke(
                                            if (isSelected) 3.dp else 1.5.dp,
                                            if (isSelected) Color.White else accent.copy(alpha = if (btn.enabled) 1f else 0.45f)
                                        ),
                                        shadowElevation = if (isSelected) 8.dp else 2.dp
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            ButtonGlyph(
                                                icon = btn.icon,
                                                fallbackLabel = btn.displayBadge(),
                                                tint = if (isSelected) Color(0xFF171615) else accent,
                                                iconModifier = Modifier.size((previewSize.value * 0.54f).dp),
                                                textSize = if (btn.displayBadge().length >= 3) 9.sp else 12.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.label_pos_x), style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = "${(position.xFraction * 100).roundToInt()}%",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        color = Color(selected.colorHex)
                    )
                }
                Slider(
                    value = position.xFraction,
                    onValueChange = { onPositionChanged(selected.id, position.copy(xFraction = it).clamped()) },
                    valueRange = 0.06f..0.94f,
                    modifier = Modifier.testTag("position_x_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.label_pos_y), style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = "${(position.yFraction * 100).roundToInt()}%",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        color = Color(selected.colorHex)
                    )
                }
                Slider(
                    value = position.yFraction,
                    onValueChange = { onPositionChanged(selected.id, position.copy(yFraction = it).clamped()) },
                    valueRange = 0.10f..0.88f,
                    modifier = Modifier.testTag("position_y_slider")
                )
            }

            // Quick Snap Presets
            ObsidianCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text(
                        text = "${stringResource(R.string.selected_button_label)} ${selected.displayBadge()}",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                val presets = listOf(
                    Triple(R.string.preset_top_right, FloatingPosition(0.92f, 0.16f), "preset_tr"),
                    Triple(R.string.preset_top_left, FloatingPosition(0.08f, 0.16f), "preset_tl"),
                    Triple(R.string.preset_mid_right, FloatingPosition(0.92f, 0.50f), "preset_mr"),
                    Triple(R.string.preset_mid_left, FloatingPosition(0.08f, 0.50f), "preset_ml"),
                    Triple(R.string.preset_bottom_right, FloatingPosition(0.92f, 0.80f), "preset_br"),
                    Triple(R.string.preset_bottom_left, FloatingPosition(0.08f, 0.80f), "preset_bl")
                )
                presets.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { (labelRes, targetPos, tag) ->
                            val isSelected =
                                kotlin.math.abs(position.xFraction - targetPos.xFraction) < 0.05f &&
                                    kotlin.math.abs(position.yFraction - targetPos.yFraction) < 0.05f
                            FilterChip(
                                selected = isSelected,
                                onClick = { onPositionChanged(selected.id, targetPos) },
                                label = { Text(stringResource(labelRes), maxLines = 1) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag(tag)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onResetPosition,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("reset_position_button"),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_reset_position))
                }
            }
        }
    }
}
