package com.example.ui.screens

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
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ButtonWriteMode
import com.example.data.FloatingButtonProfile
import com.example.data.ServiceStatus
import com.example.data.SpeedUnit
import com.example.ui.MainUiState
import com.example.ui.components.BlockActionButton
import com.example.ui.components.ButtonGlyph
import com.example.ui.components.ObsidianCard
import com.example.ui.components.PixelHeroBanner
import com.example.ui.components.PixelKpiCard
import com.example.ui.components.PixelNotchShape
import com.example.ui.components.PixelQuickTile
import com.example.ui.components.PixelSectionHeader
import com.example.ui.components.PixelSquareButton
import com.example.ui.components.formatCompactNumber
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
import com.example.ui.theme.ClarkOrange
import com.example.ui.theme.ClarkOrangeInk
import com.example.ui.theme.ClarkOrangeShadow
import com.example.ui.theme.ClarkPurple
import com.example.ui.theme.ClarkPurpleInk
import com.example.ui.theme.ClarkPurpleShadow
import com.example.ui.theme.ClarkYellow
import com.example.ui.theme.ClarkYellowInk
import com.example.ui.theme.ClarkYellowShadow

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
    onOpenLabForButton: (String?) -> Unit,
    onOpenActions: () -> Unit,
    onOpenSettings: () -> Unit,
    onRefreshStatus: () -> Unit,
    onAddButton: () -> Unit,
    onEditButton: (FloatingButtonProfile) -> Unit,
    onDeleteButton: (String) -> Unit,
    onToggleButtonEnabled: (String, Boolean) -> Unit,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings = uiState.settings
    val perms = uiState.permissions
    val isActive = uiState.serviceStatus == ServiceStatus.ACTIVE_VISIBLE
    val isHidden = uiState.serviceStatus == ServiceStatus.ACTIVE_HIDDEN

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
            // 1. Clark-style Header (right/start: pixel cobalt badge + bold title, left/end: crisp white square buttons)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(PixelNotchShape(3.dp))
                            .background(ClarkCobaltShadow)
                            .padding(bottom = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(PixelNotchShape(2.dp))
                                .background(ClarkCobalt),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.app_subtitle),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelSquareButton(
                        onClick = onRefreshStatus,
                        borderColor = ClarkBlue.copy(alpha = 0.5f),
                        modifier = Modifier.testTag("refresh_status_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.cd_refresh_status),
                            tint = ClarkCobalt,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    PixelSquareButton(
                        onClick = onToggleTheme,
                        borderColor = ClarkCoral.copy(alpha = 0.55f),
                        modifier = Modifier.testTag("theme_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (settings.darkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = stringResource(R.string.cd_theme_toggle),
                            tint = if (settings.darkMode) ClarkYellowShadow else ClarkCoralShadow,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // 2. Soft Coral Alert Strip (matches Clark error bar, shown only when overlay permission missing)
            if (!perms.overlayGranted) {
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
                            text = stringResource(R.string.overlay_warning_banner),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        BlockActionButton(
                            onClick = onEnableFloating,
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

            // 3. Clark Quick Create Action Bar (white pixel box + icon + hint + solid cobalt button)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(PixelNotchShape(3.dp))
                    .background(MaterialTheme.colorScheme.outline)
                    .padding(start = 2.dp, end = 2.dp, top = 2.dp, bottom = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(PixelNotchShape(2.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        tint = ClarkCobalt,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = stringResource(R.string.home_quick_create_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    BlockActionButton(
                        onClick = onAddButton,
                        modifier = Modifier.testTag("add_floating_button")
                    ) {
                        Text(
                            text = stringResource(R.string.btn_add_button),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }

            // 4. Sunny Yellow Clark Hero Studio Banner (service state + main start/stop action)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val heroTitle = when {
                    isActive -> stringResource(R.string.hero_title_running)
                    isHidden -> stringResource(R.string.hero_title_hidden)
                    else -> stringResource(R.string.hero_title_stopped)
                }
                val heroSubtitle = if (isActive) {
                    stringResource(R.string.hero_subtitle_counts, settings.enabledButtonsCount(), settings.buttons.size)
                } else {
                    stringResource(R.string.hero_subtitle_stopped, settings.enabledButtonsCount(), settings.buttons.size)
                }
                val heroBadge = when {
                    isActive -> stringResource(R.string.hero_btn_stop)
                    isHidden -> stringResource(R.string.hero_btn_show)
                    else -> stringResource(R.string.hero_btn_start)
                }
                val heroIcon = when {
                    isActive -> Icons.Filled.Stop
                    isHidden -> Icons.Filled.Visibility
                    else -> Icons.Filled.PlayArrow
                }

                PixelHeroBanner(
                    title = heroTitle,
                    subtitle = heroSubtitle,
                    badgeLabel = heroBadge,
                    icon = heroIcon,
                    onActionClick = {
                        when {
                            isActive -> onStopFloating()
                            isHidden -> onShowFloating()
                            else -> onEnableFloating()
                        }
                    },
                    containerColor = if (isActive) ClarkMint else ClarkYellow,
                    shadowColor = if (isActive) ClarkMintShadow else ClarkYellowShadow,
                    inkColor = if (isActive) ClarkMintInk else ClarkYellowInk,
                    modifier = Modifier.testTag(
                        when {
                            isActive -> "stop_floating_button"
                            isHidden -> "show_floating_button"
                            else -> "enable_floating_button"
                        }
                    )
                )

                // Quick Hide / Show / Stop controls when service is running
                if (uiState.serviceStatus != ServiceStatus.STOPPED) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isActive) {
                            BlockActionButton(
                                onClick = onHideFloating,
                                baseColor = ClarkBlue,
                                topHighlight = Color(0xFF839CFB),
                                bottomShadow = ClarkBlueShadow,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("hide_floating_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VisibilityOff,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.btn_hide_floating),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        } else {
                            BlockActionButton(
                                onClick = onShowFloating,
                                baseColor = ClarkMint,
                                topHighlight = Color(0xFF86EBB9),
                                bottomShadow = ClarkMintShadow,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("show_floating_secondary_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Visibility,
                                    contentDescription = null,
                                    tint = ClarkMintInk,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.btn_show_floating),
                                    color = ClarkMintInk,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }

                        BlockActionButton(
                            onClick = onStopFloating,
                            baseColor = ClarkCoral,
                            topHighlight = Color(0xFFFB9292),
                            bottomShadow = ClarkCoralShadow,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("stop_floating_secondary_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Stop,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.btn_stop_floating),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // 5. Quick Access Horizontal Pixel Tiles (exact match to Clark screenshot!)
            PixelSectionHeader(title = stringResource(R.string.section_quick_access))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PixelQuickTile(
                    label = stringResource(R.string.btn_add_button),
                    icon = Icons.Filled.Add,
                    containerColor = ClarkBlue,
                    shadowColor = ClarkBlueShadow,
                    inkColor = ClarkBlueInk,
                    onClick = onAddButton
                )
                PixelQuickTile(
                    label = stringResource(R.string.nav_actions),
                    icon = Icons.Filled.FlashOn,
                    containerColor = ClarkMint,
                    shadowColor = ClarkMintShadow,
                    inkColor = ClarkMintInk,
                    onClick = onOpenActions,
                    modifier = Modifier.testTag("quick_tile_actions")
                )
                PixelQuickTile(
                    label = stringResource(R.string.nav_lab),
                    icon = Icons.Filled.Speed,
                    containerColor = ClarkYellow,
                    shadowColor = ClarkYellowShadow,
                    inkColor = ClarkYellowInk,
                    onClick = { onOpenLabForButton(null) }
                )
                PixelQuickTile(
                    label = stringResource(R.string.nav_position),
                    icon = Icons.Filled.OpenWith,
                    containerColor = ClarkCoral,
                    shadowColor = ClarkCoralShadow,
                    inkColor = ClarkCoralInk,
                    onClick = { onOpenPositionPicker(null) }
                )
                PixelQuickTile(
                    label = stringResource(R.string.nav_settings),
                    icon = Icons.Filled.Settings,
                    containerColor = ClarkPurple,
                    shadowColor = ClarkPurpleShadow,
                    inkColor = ClarkPurpleInk,
                    onClick = onOpenSettings
                )
            }

            // 6. Control Center & Vibrant 2-Column KPI Cards (exact twin of Clark screenshot!)
            PixelSectionHeader(title = stringResource(R.string.section_control_center))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val imeReady = perms.imeSelected
                val imeSubtitle = stringResource(
                    when {
                        perms.imeSelected -> R.string.ime_status_active
                        perms.imeEnabled -> R.string.ime_status_enabled
                        else -> R.string.ime_status_disabled
                    }
                )
                PixelKpiCard(
                    title = stringResource(R.string.perm_ime_title),
                    subtitle = imeSubtitle,
                    value = stringResource(if (imeReady) R.string.kpi_ready_short else R.string.kpi_pending_short),
                    icon = Icons.Filled.Keyboard,
                    containerColor = if (imeReady) ClarkMint else ClarkCoral,
                    shadowColor = if (imeReady) ClarkMintShadow else ClarkCoralShadow,
                    inkColor = if (imeReady) ClarkMintInk else ClarkCoralInk,
                    onClick = onConfigureIme,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ime_status_banner")
                )

                val a11yReady = perms.accessibilityEnabled
                PixelKpiCard(
                    title = stringResource(R.string.perm_a11y_title),
                    subtitle = stringResource(if (a11yReady) R.string.a11y_connected else R.string.a11y_disconnected),
                    value = stringResource(if (a11yReady) R.string.kpi_ready_short else R.string.kpi_pending_short),
                    icon = Icons.Filled.AccessibilityNew,
                    containerColor = if (a11yReady) ClarkBlue else ClarkCoral,
                    shadowColor = if (a11yReady) ClarkBlueShadow else ClarkCoralShadow,
                    inkColor = if (a11yReady) ClarkBlueInk else ClarkCoralInk,
                    onClick = { if (!a11yReady) onRequestAccessibility() },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("a11y_status_banner")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PixelKpiCard(
                    title = stringResource(R.string.stats_total_chars),
                    subtitle = "${settings.buttons.size} زر محفوظ",
                    value = formatCompactNumber(settings.totalCharsWritten),
                    icon = Icons.Outlined.TextFields,
                    containerColor = ClarkYellow,
                    shadowColor = ClarkYellowShadow,
                    inkColor = ClarkYellowInk,
                    modifier = Modifier.weight(1f)
                )

                PixelKpiCard(
                    title = stringResource(R.string.stats_peak_speed),
                    subtitle = stringResource(R.string.kpi_cps_unit),
                    value = formatCps(settings.peakMeasuredCps),
                    icon = Icons.Outlined.Analytics,
                    containerColor = ClarkOrange,
                    shadowColor = ClarkOrangeShadow,
                    inkColor = ClarkOrangeInk,
                    modifier = Modifier.weight(1f)
                )
            }

            // 7. Your Floating Buttons List
            PixelSectionHeader(
                title = stringResource(R.string.section_buttons_list),
                trailing = {
                    Box(
                        modifier = Modifier
                            .clip(PixelNotchShape(2.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "${settings.enabledButtonsCount()}/${settings.buttons.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                    }
                }
            )

            Text(
                text = stringResource(R.string.a11y_tap_hint),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (settings.buttons.isEmpty()) {
                ObsidianCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.empty_buttons_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = stringResource(R.string.empty_buttons_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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

            Spacer(modifier = Modifier.height(8.dp))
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
    val isSeries = profile.writeMode == ButtonWriteMode.SERIES
    val speedLabel = when {
        isSeries && profile.speedUnit == SpeedUnit.WORDS_PER_SEC -> "${profile.speedCps} خطوة/ث"
        profile.speedUnit == SpeedUnit.WORDS_PER_SEC -> "${profile.speedCps} كلمة/ث"
        else -> "${profile.speedCps} حرف/ث"
    }

    ObsidianCard(
        borderColor = if (isTyping) accent else MaterialTheme.colorScheme.outline
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Pixel 3D keycap button preview badge
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(PixelNotchShape(4.dp))
                    .background(accent)
                    .padding(start = 2.dp, end = 2.dp, top = 2.dp, bottom = 5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(PixelNotchShape(2.dp))
                        .background(if (isTyping) accent else accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    ButtonGlyph(
                        icon = profile.icon,
                        fallbackLabel = profile.displayBadge(),
                        tint = if (isTyping) Color.White else accent,
                        iconModifier = Modifier.size(26.dp),
                        textSize = if (profile.displayBadge().length >= 3) 12.sp else 16.sp,
                        isActiveTyping = isTyping
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                val previewText = profile.summaryPreview()
                Text(
                    text = previewText.ifBlank { stringResource(R.string.hint_target_text) },
                    style = MaterialTheme.typography.titleMedium,
                    color = if (previewText.isBlank()) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(PixelNotchShape(2.dp))
                            .background(if (isSeries) ClarkYellow else ClarkMint)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = stringResource(if (isSeries) R.string.series_badge else R.string.single_badge),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isSeries) ClarkYellowInk else ClarkMintInk,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Text(
                        text = speedLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )

                    if (isTyping) {
                        Text(
                            text = stringResource(R.string.active_typing_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            maxLines = 1,
                            softWrap = false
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

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                    .testTag("edit_button_${profile.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(PixelNotchShape(2.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = null,
                        tint = ClarkCobalt,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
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
                onClick = onPlace,
                borderColor = ClarkBlue.copy(alpha = 0.55f),
                modifier = Modifier.testTag("place_button_${profile.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.OpenWith,
                    contentDescription = stringResource(R.string.cd_place_button),
                    tint = ClarkBlueShadow,
                    modifier = Modifier.size(20.dp)
                )
            }

            PixelSquareButton(
                onClick = onTest,
                borderColor = ClarkMint.copy(alpha = 0.8f),
                modifier = Modifier.testTag("test_button_${profile.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Speed,
                    contentDescription = stringResource(R.string.cd_test_button),
                    tint = ClarkMintShadow,
                    modifier = Modifier.size(20.dp)
                )
            }

            if (canDelete) {
                PixelSquareButton(
                    onClick = onDelete,
                    borderColor = ClarkCoral.copy(alpha = 0.7f),
                    modifier = Modifier.testTag("delete_button_${profile.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_button),
                        tint = ClarkCoralShadow,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
