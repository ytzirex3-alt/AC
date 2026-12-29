package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ActionTriggerRule
import com.example.data.ActionTriggerType
import com.example.data.ButtonWriteMode
import com.example.data.SpeedUnit
import com.example.ui.MainUiState
import com.example.ui.components.ActionRuleEditorDialog
import com.example.ui.components.BlockActionButton
import com.example.ui.components.ObsidianCard
import com.example.ui.components.PixelNotchShape
import com.example.ui.components.PixelQuickTile
import com.example.ui.components.PixelSectionHeader
import com.example.ui.components.PixelSquareButton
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
import com.example.ui.theme.ClarkPurple
import com.example.ui.theme.ClarkPurpleInk
import com.example.ui.theme.ClarkPurpleShadow
import com.example.ui.theme.ClarkYellow
import com.example.ui.theme.ClarkYellowInk
import com.example.ui.theme.ClarkYellowShadow
import java.util.UUID

@Composable
fun ActionsScreen(
    uiState: MainUiState,
    onStartDetect: () -> Unit,
    onCancelDetect: () -> Unit,
    onClearDetected: () -> Unit,
    onToggleMaster: (Boolean) -> Unit,
    onUpsertRule: (ActionTriggerRule) -> Unit,
    onDeleteRule: (String) -> Unit,
    onToggleRuleEnabled: (String, Boolean) -> Unit,
    onRequestAccessibility: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings = uiState.settings
    val perms = uiState.permissions
    var editingRule by remember { mutableStateOf<Pair<ActionTriggerRule, Boolean>?>(null) }

    // Confirmation Dialog right after capturing a hardware key ("هل أنت موافق؟")
    uiState.detectedKey?.let { detected ->
        AlertDialog(
            onDismissRequest = onClearDetected,
            shape = PixelNotchShape(4.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.FlashOn,
                        contentDescription = null,
                        tint = ClarkCobalt
                    )
                    Text(
                        text = stringResource(R.string.actions_confirm_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(PixelNotchShape(3.dp))
                            .background(ClarkYellow)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = detected.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = ClarkYellowInk
                        )
                    }
                    Text(
                        text = stringResource(R.string.actions_confirm_question, detected.displayName),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            },
            confirmButton = {
                BlockActionButton(
                    onClick = {
                        val draft = ActionTriggerRule(
                            id = UUID.randomUUID().toString(),
                            keyCode = detected.keyCode,
                            keyDisplayName = detected.displayName,
                            label = "",
                            text = "1",
                            triggerType = ActionTriggerType.HOLD_REPEAT,
                            speedCps = 25,
                            speedUnit = SpeedUnit.WORDS_PER_SEC,
                            blockOriginalKey = true
                        )
                        onClearDetected()
                        editingRule = draft to true
                    },
                    baseColor = ClarkMint,
                    topHighlight = Color(0xFF86EBB9),
                    bottomShadow = ClarkMintShadow,
                    modifier = Modifier.testTag("confirm_detected_action_button")
                ) {
                    Text(
                        text = stringResource(R.string.actions_confirm_yes),
                        color = ClarkMintInk,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            onClearDetected()
                            onStartDetect()
                        },
                        modifier = Modifier.testTag("retry_detect_action_button")
                    ) {
                        Text(stringResource(R.string.actions_confirm_retry))
                    }
                    TextButton(onClick = onClearDetected) {
                        Text(stringResource(R.string.btn_cancel))
                    }
                }
            }
        )
    }

    editingRule?.let { (rule, isNew) ->
        ActionRuleEditorDialog(
            initialRule = rule,
            isNew = isNew,
            onDismiss = { editingRule = null },
            onSave = { updated ->
                onUpsertRule(updated)
                editingRule = null
            }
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
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            PixelSectionHeader(title = stringResource(R.string.actions_title))
            Text(
                text = stringResource(R.string.actions_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Master enable / disable card
            ObsidianCard(
                borderColor = if (settings.actionsEnabled) ClarkMintShadow else MaterialTheme.colorScheme.outline
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.actions_master_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = stringResource(
                                R.string.actions_master_desc,
                                settings.enabledActionsCount(),
                                settings.actionRules.size
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = settings.actionsEnabled,
                        onCheckedChange = onToggleMaster,
                        modifier = Modifier.testTag("actions_master_switch")
                    )
                }
            }

            // Theme-safe warning if Accessibility isn't enabled for global key listening
            if (!perms.accessibilityEnabled) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(PixelNotchShape(3.dp))
                        .background(ClarkCoralShadow)
                        .padding(start = 2.dp, end = 2.dp, top = 2.dp, bottom = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(PixelNotchShape(2.dp))
                            .background(MaterialTheme.colorScheme.errorContainer)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = stringResource(R.string.actions_a11y_warning),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        BlockActionButton(
                            onClick = onRequestAccessibility,
                            baseColor = MaterialTheme.colorScheme.surface,
                            topHighlight = MaterialTheme.colorScheme.surface,
                            bottomShadow = ClarkCoralShadow,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.btn_grant_permission),
                                color = ClarkCoralShadow,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            // Prominent "Detect Action" Hero Card
            DetectActionHeroCard(
                isDetecting = uiState.isDetectingAction,
                onStartDetect = onStartDetect,
                onCancelDetect = onCancelDetect
            )

            // Quick Smart Presets
            PixelSectionHeader(title = stringResource(R.string.actions_presets_title))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PixelQuickTile(
                    label = stringResource(R.string.actions_preset_vol_up),
                    icon = Icons.Filled.VolumeUp,
                    containerColor = ClarkBlue,
                    shadowColor = ClarkBlueShadow,
                    inkColor = ClarkBlueInk,
                    onClick = { editingRule = ActionTriggerRule.presetVolumeUp().copy(id = UUID.randomUUID().toString()) to true },
                    modifier = Modifier.testTag("preset_action_vol_up")
                )
                PixelQuickTile(
                    label = stringResource(R.string.actions_preset_vol_down),
                    icon = Icons.Filled.VolumeDown,
                    containerColor = ClarkMint,
                    shadowColor = ClarkMintShadow,
                    inkColor = ClarkMintInk,
                    onClick = { editingRule = ActionTriggerRule.presetVolumeDown().copy(id = UUID.randomUUID().toString()) to true },
                    modifier = Modifier.testTag("preset_action_vol_down")
                )
                PixelQuickTile(
                    label = stringResource(R.string.actions_preset_media_pp),
                    icon = Icons.Filled.PlayArrow,
                    containerColor = ClarkYellow,
                    shadowColor = ClarkYellowShadow,
                    inkColor = ClarkYellowInk,
                    onClick = { editingRule = ActionTriggerRule.presetMediaPlayPause().copy(id = UUID.randomUUID().toString()) to true },
                    modifier = Modifier.testTag("preset_action_media_pp")
                )
                PixelQuickTile(
                    label = stringResource(R.string.actions_preset_media_next),
                    icon = Icons.Filled.SkipNext,
                    containerColor = ClarkPurple,
                    shadowColor = ClarkPurpleShadow,
                    inkColor = ClarkPurpleInk,
                    onClick = { editingRule = ActionTriggerRule.presetMediaNext().copy(id = UUID.randomUUID().toString()) to true },
                    modifier = Modifier.testTag("preset_action_media_next")
                )
            }

            // Action Rules List
            PixelSectionHeader(
                title = stringResource(R.string.actions_list_title),
                trailing = {
                    Box(
                        modifier = Modifier
                            .clip(PixelNotchShape(2.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "${settings.enabledActionsCount()}/${settings.actionRules.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                    }
                }
            )

            Text(
                text = stringResource(R.string.actions_safe_note),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (settings.actionRules.isEmpty()) {
                ObsidianCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.actions_empty_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = stringResource(R.string.actions_empty_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                settings.actionRules.forEach { rule ->
                    ActionRuleCard(
                        rule = rule,
                        isLastTriggered = uiState.lastTriggeredActionId == rule.id,
                        onToggleEnabled = { enabled -> onToggleRuleEnabled(rule.id, enabled) },
                        onEdit = { editingRule = rule to false },
                        onDelete = { onDeleteRule(rule.id) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun DetectActionHeroCard(
    isDetecting: Boolean,
    onStartDetect: () -> Unit,
    onCancelDetect: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (isDetecting) ClarkCoral else ClarkYellow,
        label = "detect_bg"
    )
    val shadow by animateColorAsState(
        targetValue = if (isDetecting) ClarkCoralShadow else ClarkYellowShadow,
        label = "detect_shadow"
    )
    val ink = if (isDetecting) ClarkCoralInk else ClarkYellowInk

    val pulseAlpha = if (isDetecting) {
        val transition = rememberInfiniteTransition(label = "detect_pulse")
        transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.45f,
            animationSpec = infiniteRepeatable(
                animation = tween(550),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse_alpha"
        ).value
    } else {
        1f
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(PixelNotchShape(4.dp))
            .background(shadow)
            .clickable(role = Role.Button) {
                if (isDetecting) onCancelDetect() else onStartDetect()
            }
            .padding(bottom = 5.dp)
            .testTag("detect_action_button")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(PixelNotchShape(3.dp))
                .background(bg)
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .alpha(pulseAlpha)
                    .clip(PixelNotchShape(3.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isDetecting) Icons.Filled.Hearing else Icons.Filled.FlashOn,
                    contentDescription = null,
                    tint = shadow,
                    modifier = Modifier.size(26.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stringResource(
                        if (isDetecting) R.string.actions_detect_listening_title
                        else R.string.actions_detect_title
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(
                        if (isDetecting) R.string.actions_detect_listening_desc
                        else R.string.actions_detect_desc
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ink.copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isDetecting) {
                Box(
                    modifier = Modifier
                        .clip(PixelNotchShape(2.dp))
                        .background(Color.White)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.btn_cancel),
                        style = MaterialTheme.typography.labelMedium,
                        color = ClarkCoralShadow,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionRuleCard(
    rule: ActionTriggerRule,
    isLastTriggered: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isSeries = rule.writeMode == ButtonWriteMode.SERIES
    val triggerLabel = stringResource(
        when (rule.triggerType) {
            ActionTriggerType.SINGLE_TAP -> R.string.action_trigger_single
            ActionTriggerType.HOLD_REPEAT -> R.string.action_trigger_hold
            ActionTriggerType.DOUBLE_TAP -> R.string.action_trigger_double
            ActionTriggerType.LONG_PRESS -> R.string.action_trigger_long
        }
    )

    ObsidianCard(
        borderColor = if (isLastTriggered) ClarkMintShadow else MaterialTheme.colorScheme.outline
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(PixelNotchShape(3.dp))
                    .background(if (rule.enabled) ClarkCobaltShadow else MaterialTheme.colorScheme.outline)
                    .padding(bottom = 3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(PixelNotchShape(2.dp))
                        .background(if (rule.enabled) ClarkCobalt else MaterialTheme.colorScheme.surfaceContainerLowest),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.FlashOn,
                        contentDescription = null,
                        tint = if (rule.enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = rule.displayTitle(),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = rule.summaryPreview().ifBlank { stringResource(R.string.hint_target_text) },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SmallPixelTag(
                        text = triggerLabel,
                        bg = if (isSeries) ClarkYellow else ClarkMint,
                        fg = if (isSeries) ClarkYellowInk else ClarkMintInk
                    )
                    SmallPixelTag(
                        text = stringResource(
                            if (rule.blockOriginalKey) R.string.actions_blocked_badge
                            else R.string.actions_passthrough_badge
                        ),
                        bg = if (rule.blockOriginalKey) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
                        fg = if (rule.blockOriginalKey) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isLastTriggered) {
                        SmallPixelTag(
                            text = stringResource(R.string.actions_last_triggered),
                            bg = ClarkMint,
                            fg = ClarkMintInk
                        )
                    }
                }
            }

            Switch(
                checked = rule.enabled,
                onCheckedChange = onToggleEnabled,
                modifier = Modifier.testTag("toggle_action_${rule.id}")
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(PixelNotchShape(3.dp))
                    .background(ClarkCobaltShadow)
                    .clickable(role = Role.Button, onClick = onEdit)
                    .padding(bottom = 3.dp)
                    .testTag("edit_action_${rule.id}"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(PixelNotchShape(2.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = null,
                        tint = ClarkCobalt,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.cd_edit_button),
                        style = MaterialTheme.typography.labelLarge,
                        color = ClarkCobalt,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            PixelSquareButton(
                onClick = onDelete,
                borderColor = ClarkCoral.copy(alpha = 0.7f),
                modifier = Modifier.testTag("delete_action_${rule.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete_action_rule),
                    tint = ClarkCoralShadow,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun SmallPixelTag(
    text: String,
    bg: Color,
    fg: Color
) {
    Box(
        modifier = Modifier
            .clip(PixelNotchShape(2.dp))
            .background(bg)
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            maxLines = 1,
            softWrap = false
        )
    }
}
