package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AutoWritePhase
import com.example.data.ButtonWriteMode
import com.example.engine.AutoWriterEngine
import com.example.ui.MainUiState
import com.example.ui.components.BlockActionButton
import com.example.ui.components.ObsidianCard
import com.example.ui.components.PixelNotchShape
import com.example.ui.components.PixelSectionHeader
import com.example.ui.components.SpeedGauge
import com.example.ui.components.StatusPill
import com.example.ui.components.formatCps
import com.example.ui.theme.ClarkBlue
import com.example.ui.theme.ClarkBlueInk
import com.example.ui.theme.ClarkBlueShadow
import com.example.ui.theme.ClarkCobalt
import com.example.ui.theme.ClarkCobaltShadow
import com.example.ui.theme.ClarkCoral
import com.example.ui.theme.ClarkCoralInk
import com.example.ui.theme.ClarkCoralShadow
import com.example.ui.theme.ClarkMint
import com.example.ui.theme.ClarkMintInk
import com.example.ui.theme.ClarkMintShadow
import com.example.ui.theme.ClarkYellow
import com.example.ui.theme.ClarkYellowInk
import com.example.ui.theme.ClarkYellowShadow

@Composable
fun LabScreen(
    uiState: MainUiState,
    onSelectButton: (String) -> Unit,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStopImmediately: () -> Unit,
    onClearOutput: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snapshot = uiState.writerSnapshot
    val settings = uiState.settings
    val selectedButton = settings.selectedButton()
    val outputScroll = rememberScrollState()

    LaunchedEffect(snapshot.writtenChars) {
        if (snapshot.phase == AutoWritePhase.RUNNING) {
            outputScroll.scrollTo(outputScroll.maxValue)
        }
    }

    val (phaseLabel, phaseDot, phaseBg, phaseFg) = when (snapshot.phase) {
        AutoWritePhase.IDLE -> LabStatusVisual(
            stringResource(R.string.status_idle),
            MaterialTheme.colorScheme.outlineVariant,
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
        AutoWritePhase.RUNNING -> LabStatusVisual(
            stringResource(R.string.status_running),
            ClarkMintShadow,
            ClarkMint,
            ClarkMintInk
        )
        AutoWritePhase.PAUSED -> LabStatusVisual(
            stringResource(R.string.status_paused),
            ClarkYellowShadow,
            ClarkYellow,
            ClarkYellowInk
        )
        AutoWritePhase.INTERVAL_WAIT -> LabStatusVisual(
            stringResource(R.string.status_waiting_interval),
            ClarkBlueShadow,
            ClarkBlue,
            ClarkBlueInk
        )
        AutoWritePhase.COMPLETED -> LabStatusVisual(
            stringResource(R.string.status_completed),
            ClarkMintShadow,
            ClarkMint,
            ClarkMintInk
        )
        AutoWritePhase.STOPPED -> LabStatusVisual(
            stringResource(R.string.status_stopped_user),
            ClarkCoralShadow,
            ClarkCoral,
            ClarkCoralInk
        )
    }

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
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PixelSectionHeader(title = stringResource(R.string.lab_title))
                Text(
                    text = stringResource(R.string.lab_subtitle),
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
                    val selected = btn.id == selectedButton.id
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(PixelNotchShape(3.dp))
                            .background(if (selected) ClarkCobaltShadow else MaterialTheme.colorScheme.outline)
                            .clickable(role = Role.Button) { onSelectButton(btn.id) }
                            .padding(start = 1.5.dp, end = 1.5.dp, top = 1.5.dp, bottom = 3.dp)
                            .testTag("lab_select_btn_${btn.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .height(43.dp)
                                .clip(PixelNotchShape(2.dp))
                                .background(if (selected) ClarkCobalt else MaterialTheme.colorScheme.surface)
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .background(if (selected) Color.White else accent)
                            )
                            Text(
                                text = "${btn.displayBadge()} • ${
                                    stringResource(
                                        if (btn.writeMode == ButtonWriteMode.SERIES) R.string.mode_series
                                        else R.string.mode_single
                                    )
                                }",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            // Speedometer Card
            ObsidianCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatusPill(
                        label = phaseLabel,
                        dotColor = phaseDot,
                        containerColor = phaseBg,
                        contentColor = phaseFg
                    )
                    Text(
                        text = "${snapshot.writtenChars} / ${if (snapshot.totalTargetChars > 0) snapshot.totalTargetChars else selectedButton.estimatedTotalChars()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    SpeedGauge(
                        measuredCps = snapshot.measuredCps,
                        targetCps = if (snapshot.isActive || snapshot.phase == AutoWritePhase.COMPLETED) snapshot.targetCps else selectedButton.speedCps,
                        actualLabel = stringResource(R.string.label_actual_speed),
                        targetLabel = stringResource(R.string.label_target_speed)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                LinearProgressIndicator(
                    progress = { snapshot.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp),
                    color = ClarkCobalt,
                    trackColor = MaterialTheme.colorScheme.outline
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = selectedButton.speedBadge(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = "Peak: ${formatCps(snapshot.peakCps)} • ${snapshot.elapsedMs} ms",
                        style = MaterialTheme.typography.labelMedium,
                        color = ClarkCobalt,
                        maxLines = 1
                    )
                }

                AnimatedVisibility(visible = snapshot.throttledToStableMax) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .clip(PixelNotchShape(2.dp))
                            .background(ClarkYellow)
                            .padding(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = ClarkYellowInk,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.speed_throttled_note),
                                style = MaterialTheme.typography.bodyMedium,
                                color = ClarkYellowInk
                            )
                        }
                    }
                }
            }

            // Playback Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (snapshot.phase) {
                    AutoWritePhase.RUNNING, AutoWritePhase.INTERVAL_WAIT -> {
                        BlockActionButton(
                            onClick = onPause,
                            baseColor = ClarkYellow,
                            topHighlight = Color(0xFFFDE07B),
                            bottomShadow = ClarkYellowShadow,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pause_writing_button")
                        ) {
                            Icon(Icons.Filled.Pause, contentDescription = null, tint = ClarkYellowInk)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                stringResource(R.string.btn_pause_writing),
                                color = ClarkYellowInk,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        BlockActionButton(
                            onClick = onStopImmediately,
                            baseColor = ClarkCoral,
                            topHighlight = Color(0xFFFB9292),
                            bottomShadow = ClarkCoralShadow,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("stop_writing_button")
                        ) {
                            Icon(Icons.Filled.Stop, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                stringResource(R.string.btn_stop_now),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }

                    AutoWritePhase.PAUSED -> {
                        BlockActionButton(
                            onClick = onResume,
                            baseColor = ClarkMint,
                            topHighlight = Color(0xFF86EBB9),
                            bottomShadow = ClarkMintShadow,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("resume_writing_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = ClarkMintInk)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                stringResource(R.string.btn_resume_writing),
                                color = ClarkMintInk,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        BlockActionButton(
                            onClick = onStopImmediately,
                            baseColor = ClarkCoral,
                            topHighlight = Color(0xFFFB9292),
                            bottomShadow = ClarkCoralShadow,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("stop_writing_button")
                        ) {
                            Icon(Icons.Filled.Stop, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                stringResource(R.string.btn_stop_now),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }

                    else -> {
                        BlockActionButton(
                            onClick = onStart,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("start_writing_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.btn_start_writing),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Live Output Card
            ObsidianCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${stringResource(R.string.selected_button_label)} ${selectedButton.displayBadge()}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(
                        onClick = onClearOutput,
                        modifier = Modifier.testTag("clear_output_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteSweep,
                            contentDescription = stringResource(R.string.cd_clear_output),
                            tint = ClarkCoralShadow
                        )
                    }
                }

                if (snapshot.writtenChars > AutoWriterEngine.MAX_DISPLAY_CHARS) {
                    Text(
                        text = stringResource(R.string.lab_tail_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = ClarkYellowShadow,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }

                val borderCol = if (snapshot.phase == AutoWritePhase.RUNNING) {
                    Color(selectedButton.colorHex)
                } else {
                    MaterialTheme.colorScheme.outline
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 260.dp)
                        .clip(PixelNotchShape(3.dp))
                        .background(borderCol)
                        .padding(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 156.dp, max = 256.dp)
                            .clip(PixelNotchShape(2.dp))
                            .background(MaterialTheme.colorScheme.background)
                            .verticalScroll(outputScroll)
                            .padding(14.dp)
                            .testTag("lab_output_field")
                    ) {
                        if (snapshot.outputText.isEmpty()) {
                            Text(
                                text = selectedButton.summaryPreview().ifEmpty {
                                    stringResource(R.string.hint_target_text)
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                            )
                        } else {
                            SelectionContainer {
                                Text(
                                    text = snapshot.outputText,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class LabStatusVisual(
    val label: String,
    val dot: Color,
    val bg: Color,
    val fg: Color
)
