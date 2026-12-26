package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.FloatingButtonProfile
import com.example.data.ServiceStatus
import com.example.ui.MainUiState
import com.example.ui.components.MetricTile
import com.example.ui.components.ObsidianCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatCompactNumber
import com.example.ui.components.formatCps
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun HomeScreen(
    uiState: MainUiState,
    onEnableFloating: () -> Unit,
    onShowFloating: () -> Unit,
    onHideFloating: () -> Unit,
    onStopFloating: () -> Unit,
    onRequestAccessibility: () -> Unit,
    onOpenPositionPicker: (String?) -> Unit,
    onOpenLabForButton: (String) -> Unit,
    onAddButton: () -> Unit,
    onEditButton: (FloatingButtonProfile) -> Unit,
    onDeleteButton: (String) -> Unit,
    onToggleButtonEnabled: (String, Boolean) -> Unit,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings = uiState.settings
    val glowColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    val bgColor = MaterialTheme.colorScheme.background

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glowColor, bgColor.copy(alpha = 0f)),
                        center = Offset(size.width * 0.25f, size.height * 0.04f),
                        radius = size.width * 0.85f
                    ),
                    center = Offset(size.width * 0.25f, size.height * 0.04f),
                    radius = size.width * 0.85f
                )
            },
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
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.app_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier.testTag("theme_toggle_button")
                ) {
                    Icon(
                        imageVector = if (settings.darkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        contentDescription = stringResource(R.string.cd_theme_toggle),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Dual Service Status Deck (Overlay + Direct Accessibility Typing)
            ObsidianCard(
                borderColor = if (uiState.serviceStatus == ServiceStatus.ACTIVE_VISIBLE && uiState.permissions.accessibilityEnabled) {
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.outline
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val (overlayLabel, overlayDot, overlayBg, overlayFg) = when {
                        !uiState.permissions.overlayGranted -> StatusStyle(
                            stringResource(R.string.service_status_needs_permission),
                            MaterialTheme.colorScheme.tertiary,
                            MaterialTheme.colorScheme.tertiaryContainer,
                            MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        uiState.serviceStatus == ServiceStatus.ACTIVE_VISIBLE -> StatusStyle(
                            stringResource(R.string.service_status_active),
                            MaterialTheme.colorScheme.secondary,
                            MaterialTheme.colorScheme.secondaryContainer,
                            MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        uiState.serviceStatus == ServiceStatus.ACTIVE_HIDDEN -> StatusStyle(
                            stringResource(R.string.service_status_hidden),
                            MaterialTheme.colorScheme.tertiary,
                            MaterialTheme.colorScheme.tertiaryContainer,
                            MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        else -> StatusStyle(
                            stringResource(R.string.service_status_stopped),
                            MaterialTheme.colorScheme.outlineVariant,
                            MaterialTheme.colorScheme.surfaceVariant,
                            MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(overlayLabel, overlayDot, overlayBg, overlayFg)
                    Text(
                        text = "${settings.enabledButtonsCount()}/${settings.buttons.size}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Accessibility Direct-Typing Status Row
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !uiState.permissions.accessibilityEnabled) {
                            onRequestAccessibility()
                        }
                        .testTag("a11y_status_banner"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (uiState.permissions.accessibilityEnabled) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AccessibilityNew,
                                contentDescription = null,
                                tint = if (uiState.permissions.accessibilityEnabled) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.error
                                },
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.perm_a11y_title),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = stringResource(
                                if (uiState.permissions.accessibilityEnabled) R.string.a11y_connected
                                else R.string.btn_grant_permission
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (uiState.permissions.accessibilityEnabled) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onErrorContainer
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Start / Hide / Show / Stop controls
                if (uiState.serviceStatus == ServiceStatus.STOPPED) {
                    Button(
                        onClick = onEnableFloating,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("enable_floating_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.btn_enable_floating))
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (uiState.serviceStatus == ServiceStatus.ACTIVE_VISIBLE) {
                            FilledTonalButton(
                                onClick = onHideFloating,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("hide_floating_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Filled.VisibilityOff, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.btn_hide_floating))
                            }
                        } else {
                            Button(
                                onClick = onShowFloating,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("show_floating_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.btn_show_floating))
                            }
                        }

                        Button(
                            onClick = onStopFloating,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("stop_floating_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.btn_stop_floating))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.a11y_tap_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Stats Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    label = stringResource(R.string.stats_total_chars),
                    value = formatCompactNumber(settings.totalCharsWritten),
                    icon = Icons.Outlined.TextFields,
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = stringResource(R.string.stats_peak_speed),
                    value = formatCps(settings.peakMeasuredCps),
                    icon = Icons.Outlined.Analytics,
                    accent = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }

            // Section Header: Multi-Button Key Mapper List
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.section_buttons_list),
                    style = MaterialTheme.typography.titleLarge
                )
                FilledTonalButton(
                    onClick = onAddButton,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("add_floating_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_add_button))
                }
            }

            if (settings.buttons.isEmpty()) {
                ObsidianCard {
                    Text(stringResource(R.string.empty_buttons_title), style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.empty_buttons_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                settings.buttons.forEach { button ->
                    FloatingButtonProfileCard(
                        profile = button,
                        isTyping = uiState.activeTypingButtonId == button.id,
                        onToggleEnabled = { enabled -> onToggleButtonEnabled(button.id, enabled) },
                        onEdit = { onEditButton(button) },
                        onPlace = { onOpenPositionPicker(button.id) },
                        onTest = { onOpenLabForButton(button.id) },
                        onDelete = { onDeleteButton(button.id) },
                        canDelete = settings.buttons.size > 1
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun FloatingButtonProfileCard(
    profile: FloatingButtonProfile,
    isTyping: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onPlace: () -> Unit,
    onTest: () -> Unit,
    onDelete: () -> Unit,
    canDelete: Boolean
) {
    val accent = Color(profile.colorHex)

    ObsidianCard(
        borderColor = if (isTyping) accent else MaterialTheme.colorScheme.outline
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Color orb badge
            Surface(
                modifier = Modifier.size(46.dp),
                shape = CircleShape,
                color = if (isTyping) accent else MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(2.dp, accent)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = if (isTyping) "■" else profile.displayBadge(),
                        color = if (isTyping) Color(0xFF041A24) else accent,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (profile.displayBadge().length >= 3) 12.sp else 15.sp
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = profile.text.ifBlank { stringResource(R.string.hint_target_text) }.replace("\n", " ↵ "),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (profile.text.isBlank()) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "×${profile.repeatCount} • ${profile.speedCps} c/s",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = accent
                    )
                    if (isTyping) {
                        Text(
                            text = stringResource(R.string.active_typing_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            Switch(
                checked = profile.enabled,
                onCheckedChange = onToggleEnabled,
                modifier = Modifier.testTag("toggle_button_${profile.id}")
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onEdit,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("edit_button_${profile.id}"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.cd_edit_button), maxLines = 1)
            }
            IconButton(
                onClick = onPlace,
                modifier = Modifier.testTag("place_button_${profile.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.OpenWith,
                    contentDescription = stringResource(R.string.cd_place_button),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(
                onClick = onTest,
                modifier = Modifier.testTag("test_button_${profile.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Speed,
                    contentDescription = stringResource(R.string.cd_test_button),
                    tint = MaterialTheme.colorScheme.secondary
                )
            }
            if (canDelete) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_button_${profile.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.cd_delete_button),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

private data class StatusStyle(
    val label: String,
    val dot: Color,
    val bg: Color,
    val fg: Color
)
