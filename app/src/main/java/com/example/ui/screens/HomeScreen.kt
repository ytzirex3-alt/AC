package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Keyboard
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ButtonWriteMode
import com.example.data.FloatingButtonProfile
import com.example.data.ServiceStatus
import com.example.ui.MainUiState
import com.example.ui.components.BlockActionButton
import com.example.ui.components.ButtonGlyph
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
    onConfigureIme: () -> Unit,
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
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Minecraft.net-Style Featured News Hero Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.hero_voxel_banner_1798298802396),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color(0x33171615),
                                0.55f to Color(0x99171615),
                                1.0f to MaterialTheme.colorScheme.background
                            )
                        )
                )

                // Top-end theme toggle over banner
                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .testTag("theme_toggle_button")
                ) {
                    Surface(
                        shape = RoundedCornerShape(3.dp),
                        color = Color(0xAA171615),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
                    ) {
                        Icon(
                            imageVector = if (settings.darkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = stringResource(R.string.cd_theme_toggle),
                            tint = Color.White,
                            modifier = Modifier.padding(6.dp)
                        )
                    }
                }

                // Editorial headline & badge bottom-aligned
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(2.dp),
                        color = MaterialTheme.colorScheme.tertiary
                    ) {
                        Text(
                            text = stringResource(R.string.hero_badge_release),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1A1200),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White
                    )
                    Text(
                        text = stringResource(R.string.app_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFDAD6CE),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Service Control Deck
                ObsidianCard(
                    borderColor = if (uiState.serviceStatus == ServiceStatus.ACTIVE_VISIBLE && uiState.permissions.accessibilityEnabled) {
                        MaterialTheme.colorScheme.primary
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
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.onPrimaryContainer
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
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Key Mapper-style Companion Keyboard (IME) status block
                    val imeReady = uiState.permissions.imeSelected
                    val imeEnabled = uiState.permissions.imeEnabled
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onConfigureIme() }
                            .testTag("ime_status_banner"),
                        shape = RoundedCornerShape(3.dp),
                        color = when {
                            imeReady -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
                            imeEnabled -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.78f)
                            else -> MaterialTheme.colorScheme.surfaceContainerLowest
                        },
                        border = BorderStroke(
                            1.dp,
                            when {
                                imeReady -> MaterialTheme.colorScheme.primary
                                imeEnabled -> MaterialTheme.colorScheme.tertiary
                                else -> MaterialTheme.colorScheme.outlineVariant
                            }
                        )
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
                                    imageVector = Icons.Filled.Keyboard,
                                    contentDescription = null,
                                    tint = when {
                                        imeReady -> MaterialTheme.colorScheme.primary
                                        imeEnabled -> MaterialTheme.colorScheme.tertiary
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = stringResource(R.string.perm_ime_title),
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = stringResource(
                                    when {
                                        imeReady -> R.string.ime_status_active
                                        imeEnabled -> R.string.btn_select_ime
                                        else -> R.string.btn_enable_ime
                                    }
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    imeReady -> MaterialTheme.colorScheme.onPrimaryContainer
                                    imeEnabled -> MaterialTheme.colorScheme.onTertiaryContainer
                                    else -> MaterialTheme.colorScheme.primary
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Accessibility status block
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !uiState.permissions.accessibilityEnabled) {
                                onRequestAccessibility()
                            }
                            .testTag("a11y_status_banner"),
                        shape = RoundedCornerShape(3.dp),
                        color = if (uiState.permissions.accessibilityEnabled) {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                        } else {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (uiState.permissions.accessibilityEnabled) {
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
                            }
                        )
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

                    // Chunky 3D-Bevel Primary Controls
                    if (uiState.serviceStatus == ServiceStatus.STOPPED) {
                        BlockActionButton(
                            onClick = onEnableFloating,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("enable_floating_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.btn_enable_floating),
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (uiState.serviceStatus == ServiceStatus.ACTIVE_VISIBLE) {
                                BlockActionButton(
                                    onClick = onHideFloating,
                                    baseColor = Color(0xFF474340),
                                    topHighlight = Color(0xFF66605C),
                                    bottomShadow = Color(0xFF2B2826),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("hide_floating_button")
                                ) {
                                    Icon(Icons.Filled.VisibilityOff, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.btn_hide_floating), color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                BlockActionButton(
                                    onClick = onShowFloating,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("show_floating_button")
                                ) {
                                    Icon(Icons.Filled.Visibility, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.btn_show_floating), color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }

                            BlockActionButton(
                                onClick = onStopFloating,
                                baseColor = Color(0xFFB82E2E),
                                topHighlight = Color(0xFFE05252),
                                bottomShadow = Color(0xFF7A1A1A),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("stop_floating_button")
                            ) {
                                Icon(Icons.Filled.Stop, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.btn_stop_floating), color = Color.White, fontWeight = FontWeight.Bold)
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

                // Editorial Stats Row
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
                        accent = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Multi-Button Key-Mapper Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.section_buttons_list),
                        style = MaterialTheme.typography.titleLarge
                    )
                    BlockActionButton(
                        onClick = onAddButton,
                        modifier = Modifier.testTag("add_floating_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.btn_add_button), color = Color.White, fontWeight = FontWeight.Bold)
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
            }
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
            // Blocky floating key icon preview
            Surface(
                modifier = Modifier.size(46.dp),
                shape = RoundedCornerShape(4.dp),
                color = if (isTyping) accent else MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(2.dp, accent)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    ButtonGlyph(
                        icon = profile.icon,
                        fallbackLabel = profile.displayBadge(),
                        tint = if (isTyping) Color(0xFF171615) else accent,
                        iconModifier = Modifier.size(24.dp),
                        textSize = if (profile.displayBadge().length >= 3) 12.sp else 15.sp,
                        isActiveTyping = isTyping
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                val previewText = profile.summaryPreview()
                Text(
                    text = previewText.ifBlank { stringResource(R.string.hint_target_text) },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (previewText.isBlank()) {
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
                    if (profile.writeMode == ButtonWriteMode.SERIES) {
                        Surface(
                            shape = RoundedCornerShape(2.dp),
                            color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = stringResource(R.string.series_badge),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        text = "${profile.speedBadge()} • ${profile.sizeDp}dp",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = accent
                    )
                    if (isTyping) {
                        Text(
                            text = stringResource(R.string.active_typing_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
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
                shape = RoundedCornerShape(3.dp)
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
                    tint = MaterialTheme.colorScheme.secondary
                )
            }
            IconButton(
                onClick = onTest,
                modifier = Modifier.testTag("test_button_${profile.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Speed,
                    contentDescription = stringResource(R.string.cd_test_button),
                    tint = MaterialTheme.colorScheme.primary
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
