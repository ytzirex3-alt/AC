package com.example.ui.screens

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.FloatingPosition
import com.example.ui.MainUiState
import com.example.ui.components.BlockActionButton
import com.example.ui.components.ButtonGlyph
import com.example.ui.components.ObsidianCard
import com.example.ui.components.PixelNotchShape
import com.example.ui.components.PixelSectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.ClarkBlue
import com.example.ui.theme.ClarkBlueInk
import com.example.ui.theme.ClarkBlueShadow
import com.example.ui.theme.ClarkCobalt
import com.example.ui.theme.ClarkCobaltShadow
import com.example.ui.theme.ClarkYellow
import com.example.ui.theme.ClarkYellowInk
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
                PixelSectionHeader(title = stringResource(R.string.position_title))
                Text(
                    text = stringResource(R.string.position_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Button selector pixel chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                settings.buttons.forEach { btn ->
                    val accent = Color(btn.colorHex)
                    val isSelected = btn.id == selected.id
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(PixelNotchShape(3.dp))
                            .background(if (isSelected) ClarkCobaltShadow else MaterialTheme.colorScheme.outline)
                            .clickable(role = Role.Button) { onSelectButton(btn.id) }
                            .padding(start = 1.5.dp, end = 1.5.dp, top = 1.5.dp, bottom = 3.dp)
                            .testTag("pos_select_btn_${btn.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .height(43.dp)
                                .clip(PixelNotchShape(2.dp))
                                .background(if (isSelected) ClarkCobalt else MaterialTheme.colorScheme.surface)
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .background(if (isSelected) Color.White else accent)
                            )
                            Text(
                                text = btn.displayBadge(),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            StatusPill(
                label = stringResource(R.string.position_locked_note),
                dotColor = ClarkBlueShadow,
                containerColor = ClarkBlue.copy(alpha = 0.25f),
                contentColor = ClarkBlueInk
            )

            // Multi-Button Interactive Phone Screen Preview
            ObsidianCard {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(240.dp)
                            .height(410.dp)
                            .clip(PixelNotchShape(8.dp))
                            .background(ClarkCobaltShadow)
                            .padding(start = 3.dp, end = 3.dp, top = 3.dp, bottom = 6.dp)
                    ) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(PixelNotchShape(6.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                .padding(10.dp)
                                .semantics { contentDescription = previewCd }
                                .testTag("position_preview_canvas")
                        ) {
                            val density = LocalDensity.current
                            val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                            val heightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
                            val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                            val selectedAccent = Color(selected.colorHex)

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(PixelNotchShape(4.dp))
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
                                        drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.5f)
                                        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5f)
                                    }
                                    val cx = size.width * position.xFraction
                                    val cy = size.height * position.yFraction
                                    drawLine(selectedAccent.copy(alpha = 0.55f), Offset(cx, 0f), Offset(cx, size.height), strokeWidth = 2f)
                                    drawLine(selectedAccent.copy(alpha = 0.55f), Offset(0f, cy), Offset(size.width, cy), strokeWidth = 2f)
                                }

                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(top = 8.dp)
                                        .width(56.dp)
                                        .height(6.dp)
                                        .background(MaterialTheme.colorScheme.outlineVariant)
                                )

                                settings.buttons.forEach { btn ->
                                    val isSelected = btn.id == selected.id
                                    val accent = Color(btn.colorHex)
                                    val previewSize = (btn.sizeDp * 0.72f).coerceIn(26f, 64f).dp
                                    val btnPx = with(density) { previewSize.toPx() }
                                    val offsetX = ((widthPx - btnPx) * btn.position.xFraction).roundToInt()
                                    val offsetY = ((heightPx - btnPx) * btn.position.yFraction).roundToInt()
                                    Box(
                                        modifier = Modifier
                                            .offset { IntOffset(offsetX, offsetY) }
                                            .size(previewSize)
                                            .clip(PixelNotchShape(3.dp))
                                            .background(if (isSelected) Color.Black else accent.copy(alpha = if (btn.enabled) 1f else 0.45f))
                                            .clickable { onSelectButton(btn.id) }
                                            .padding(start = 1.5.dp, end = 1.5.dp, top = 1.5.dp, bottom = if (isSelected) 4.dp else 3.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(PixelNotchShape(2.dp))
                                                .background(if (isSelected) accent else accent.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            ButtonGlyph(
                                                icon = btn.icon,
                                                fallbackLabel = btn.displayBadge(),
                                                tint = if (isSelected) Color.White else accent,
                                                iconModifier = Modifier.size((previewSize.value * 0.56f).dp),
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
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.label_pos_x), style = MaterialTheme.typography.labelLarge)
                    Box(
                        modifier = Modifier
                            .clip(PixelNotchShape(2.dp))
                            .background(ClarkYellow)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${(position.xFraction * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = ClarkYellowInk
                        )
                    }
                }
                Slider(
                    value = position.xFraction,
                    onValueChange = { onPositionChanged(selected.id, position.copy(xFraction = it).clamped()) },
                    valueRange = 0.06f..0.94f,
                    modifier = Modifier.testTag("position_x_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.label_pos_y), style = MaterialTheme.typography.labelLarge)
                    Box(
                        modifier = Modifier
                            .clip(PixelNotchShape(2.dp))
                            .background(ClarkYellow)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${(position.yFraction * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = ClarkYellowInk
                        )
                    }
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
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = ClarkCobalt, modifier = Modifier.size(18.dp))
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
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    presets.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { (labelRes, targetPos, tag) ->
                                val isSelected =
                                    kotlin.math.abs(position.xFraction - targetPos.xFraction) < 0.05f &&
                                        kotlin.math.abs(position.yFraction - targetPos.yFraction) < 0.05f
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(PixelNotchShape(3.dp))
                                        .background(if (isSelected) ClarkCobaltShadow else MaterialTheme.colorScheme.outline)
                                        .clickable(role = Role.Button) { onPositionChanged(selected.id, targetPos) }
                                        .padding(start = 1.5.dp, end = 1.5.dp, top = 1.5.dp, bottom = 3.dp)
                                        .testTag(tag)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(43.dp)
                                            .clip(PixelNotchShape(2.dp))
                                            .background(if (isSelected) ClarkCobalt else MaterialTheme.colorScheme.surface),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = stringResource(labelRes),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                BlockActionButton(
                    onClick = onResetPosition,
                    baseColor = MaterialTheme.colorScheme.surfaceVariant,
                    topHighlight = MaterialTheme.colorScheme.surface,
                    bottomShadow = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reset_position_button")
                ) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        stringResource(R.string.btn_reset_position),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
