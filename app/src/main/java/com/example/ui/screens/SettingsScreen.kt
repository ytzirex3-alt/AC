package com.example.ui.screens

import android.os.Build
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.MainUiState
import com.example.ui.components.BlockActionButton
import com.example.ui.components.ObsidianCard
import com.example.ui.components.PixelNotchShape
import com.example.ui.components.PixelSectionHeader
import com.example.ui.components.StatusPill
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
fun SettingsScreen(
    uiState: MainUiState,
    onRequestOverlayPermission: () -> Unit,
    onRequestAccessibilityPermission: () -> Unit,
    onOpenImeSettings: () -> Unit,
    onShowImePicker: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onToggleRestoreOnBoot: (Boolean) -> Unit,
    onToggleDarkMode: () -> Unit,
    onResetStats: () -> Unit,
    onResetAllDefaults: () -> Unit,
    modifier: Modifier = Modifier
) {
    val perms = uiState.permissions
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
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            PixelSectionHeader(title = stringResource(R.string.settings_title))

            Text(
                text = stringResource(R.string.settings_section_setup),
                style = MaterialTheme.typography.titleMedium,
                color = ClarkCobalt
            )

            // 1. Companion Keyboard (IME)
            ObsidianCard(
                borderColor = when {
                    perms.imeSelected -> ClarkMintShadow
                    perms.imeEnabled -> ClarkYellowShadow
                    else -> MaterialTheme.colorScheme.outline
                }
            ) {
                PermissionHeader(
                    icon = Icons.Filled.Keyboard,
                    title = stringResource(R.string.perm_ime_title),
                    iconBg = when {
                        perms.imeSelected -> ClarkMint
                        perms.imeEnabled -> ClarkYellow
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    },
                    iconTint = when {
                        perms.imeSelected -> ClarkMintInk
                        perms.imeEnabled -> ClarkYellowInk
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    statusLabel = stringResource(
                        when {
                            perms.imeSelected -> R.string.ime_status_active
                            perms.imeEnabled -> R.string.ime_status_enabled
                            else -> R.string.ime_status_disabled
                        }
                    ),
                    dotColor = when {
                        perms.imeSelected -> ClarkMintShadow
                        perms.imeEnabled -> ClarkYellowShadow
                        else -> ClarkCoralShadow
                    },
                    containerColor = when {
                        perms.imeSelected -> ClarkMint
                        perms.imeEnabled -> ClarkYellow
                        else -> ClarkCoral.copy(alpha = 0.35f)
                    },
                    contentColor = when {
                        perms.imeSelected -> ClarkMintInk
                        perms.imeEnabled -> ClarkYellowInk
                        else -> ClarkCoralInk
                    }
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.perm_ime_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PixelOutlinedActionButton(
                        label = stringResource(R.string.btn_enable_ime),
                        onClick = onOpenImeSettings,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("enable_ime_settings_button")
                    )
                    BlockActionButton(
                        onClick = onShowImePicker,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("select_ime_picker_button")
                    ) {
                        Text(
                            text = stringResource(
                                if (perms.imeSelected) R.string.btn_switch_back_ime
                                else R.string.btn_select_ime
                            ),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }

            // 2. Accessibility Service
            ObsidianCard(
                borderColor = if (perms.accessibilityEnabled) ClarkBlueShadow else MaterialTheme.colorScheme.outline
            ) {
                PermissionHeader(
                    icon = Icons.Filled.AccessibilityNew,
                    title = stringResource(R.string.perm_a11y_title),
                    iconBg = if (perms.accessibilityEnabled) ClarkBlue else ClarkCoral.copy(alpha = 0.35f),
                    iconTint = if (perms.accessibilityEnabled) Color.White else ClarkCoralShadow,
                    statusLabel = stringResource(if (perms.accessibilityEnabled) R.string.a11y_connected else R.string.a11y_disconnected),
                    dotColor = if (perms.accessibilityEnabled) ClarkBlueShadow else ClarkCoralShadow,
                    containerColor = if (perms.accessibilityEnabled) ClarkBlue.copy(alpha = 0.30f) else ClarkCoral.copy(alpha = 0.35f),
                    contentColor = if (perms.accessibilityEnabled) ClarkBlueInk else ClarkCoralInk
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.perm_a11y_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                BlockActionButton(
                    onClick = onRequestAccessibilityPermission,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("grant_accessibility_button")
                ) {
                    Text(
                        text = stringResource(
                            if (perms.accessibilityEnabled) R.string.btn_open_settings
                            else R.string.btn_grant_permission
                        ),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            // 3. Overlay Permission
            ObsidianCard(
                borderColor = if (perms.overlayGranted) ClarkMintShadow else ClarkCoralShadow
            ) {
                PermissionHeader(
                    icon = Icons.Filled.Layers,
                    title = stringResource(R.string.perm_overlay_title),
                    iconBg = if (perms.overlayGranted) ClarkMint else ClarkCoral.copy(alpha = 0.35f),
                    iconTint = if (perms.overlayGranted) ClarkMintInk else ClarkCoralShadow,
                    statusLabel = stringResource(if (perms.overlayGranted) R.string.perm_granted else R.string.perm_missing),
                    dotColor = if (perms.overlayGranted) ClarkMintShadow else ClarkCoralShadow,
                    containerColor = if (perms.overlayGranted) ClarkMint else ClarkCoral.copy(alpha = 0.35f),
                    contentColor = if (perms.overlayGranted) ClarkMintInk else ClarkCoralInk
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.perm_overlay_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                PixelOutlinedActionButton(
                    label = stringResource(
                        if (perms.overlayGranted) R.string.btn_open_settings
                        else R.string.btn_grant_permission
                    ),
                    onClick = onRequestOverlayPermission,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("grant_overlay_button")
                )
            }

            // Section: General Options
            PixelSectionHeader(title = stringResource(R.string.settings_section_general))

            ObsidianCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(PixelNotchShape(2.dp))
                                .background(ClarkYellow),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (settings.darkMode) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                                contentDescription = null,
                                tint = ClarkYellowInk,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = stringResource(if (settings.darkMode) R.string.theme_dark else R.string.theme_light),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                    Switch(
                        checked = settings.darkMode,
                        onCheckedChange = { onToggleDarkMode() },
                        modifier = Modifier.testTag("settings_dark_mode_switch")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(PixelNotchShape(2.dp))
                                .background(ClarkMint),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PowerSettingsNew,
                                contentDescription = null,
                                tint = ClarkMintInk,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.perm_boot_title),
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = stringResource(R.string.perm_boot_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = settings.restoreOnBoot,
                        onCheckedChange = onToggleRestoreOnBoot,
                        modifier = Modifier.testTag("restore_on_boot_switch")
                    )
                }

                if (!perms.notificationsGranted || Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(PixelNotchShape(2.dp))
                                    .background(ClarkBlue.copy(alpha = 0.25f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.NotificationsActive,
                                    contentDescription = null,
                                    tint = ClarkBlueShadow,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = stringResource(R.string.perm_notif_title),
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Text(
                                    text = stringResource(
                                        if (perms.notificationsGranted) R.string.perm_granted else R.string.perm_missing
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (perms.notificationsGranted) ClarkMintShadow else ClarkYellowShadow
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        PixelOutlinedActionButton(
                            label = stringResource(
                                if (perms.notificationsGranted) R.string.btn_open_settings
                                else R.string.btn_grant_permission
                            ),
                            onClick = onRequestNotificationPermission,
                            modifier = Modifier.testTag("grant_notification_button")
                        )
                    }
                }
            }

            // Note card
            ObsidianCard(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                borderColor = ClarkBlue.copy(alpha = 0.6f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = ClarkCobaltShadow,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.perm_accessibility_notice_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Maintenance Card
            ObsidianCard {
                Text(
                    text = stringResource(R.string.section_maintenance),
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PixelOutlinedActionButton(
                        label = stringResource(R.string.btn_reset_stats),
                        icon = Icons.Outlined.DeleteOutline,
                        onClick = onResetStats,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("reset_stats_button")
                    )
                    PixelOutlinedActionButton(
                        label = stringResource(R.string.btn_clear_all_data),
                        icon = Icons.Filled.RestartAlt,
                        onClick = onResetAllDefaults,
                        accent = ClarkCoralShadow,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("reset_defaults_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun PixelOutlinedActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accent: Color = ClarkCobalt
) {
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(PixelNotchShape(3.dp))
            .background(MaterialTheme.colorScheme.outline)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 1.5.dp, end = 1.5.dp, top = 1.5.dp, bottom = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(PixelNotchShape(2.dp))
                .background(MaterialTheme.colorScheme.surface)
        )
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = accent,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun PermissionHeader(
    icon: ImageVector,
    title: String,
    iconBg: Color,
    iconTint: Color,
    statusLabel: String,
    dotColor: Color,
    containerColor: Color,
    contentColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(PixelNotchShape(2.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            }
            Text(text = title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        }
        Spacer(modifier = Modifier.width(6.dp))
        StatusPill(
            label = statusLabel,
            dotColor = dotColor,
            containerColor = containerColor,
            contentColor = contentColor
        )
    }
}
