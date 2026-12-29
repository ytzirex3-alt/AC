package com.example

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ButtonIcon
import com.example.data.ButtonPalette
import com.example.data.FloatingButtonProfile
import com.example.service.ActionKeyManager
import com.example.ui.MainViewModel
import com.example.ui.components.BlockActionButton
import com.example.ui.components.ButtonEditorDialog
import com.example.ui.components.PixelNotchShape
import com.example.ui.screens.ActionsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LabScreen
import com.example.ui.screens.PositionScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.FloatingAutoWriterTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private var pendingTab = mutableIntStateOf(TAB_HOME)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingTab.intValue = intent?.getIntExtra(EXTRA_OPEN_TAB, TAB_HOME) ?: TAB_HOME

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            FloatingAutoWriterTheme(darkTheme = uiState.settings.darkMode) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    FloatingAutoWriterRoot(
                        viewModel = viewModel,
                        initialTab = pendingTab.intValue,
                        onOpenOverlaySettings = { openOverlayPermissionSettings() },
                        onOpenAccessibilitySettings = { openAccessibilitySettings() },
                        onOpenImeSettings = { openImeSettings() },
                        onShowImePicker = { showImePicker() },
                        onOpenAppNotificationSettings = { openNotificationSettings() }
                    )
                }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // In-app fallback so "Detect Action" captures hardware keys even before Accessibility is enabled.
        if (ActionKeyManager.handleKeyEvent(event, detectOnly = true)) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val requestedTab = intent.getIntExtra(EXTRA_OPEN_TAB, -1)
        if (requestedTab in TAB_HOME..TAB_SETTINGS) {
            pendingTab.intValue = requestedTab
        }
    }

    private fun openOverlayPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        runCatching { startActivity(intent) }.onFailure {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        }
    }

    private fun openAccessibilitySettings() {
        runCatching {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
    }

    private fun openImeSettings() {
        runCatching {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }
    }

    private fun showImePicker() {
        runCatching {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showInputMethodPicker()
        }
    }

    private fun openNotificationSettings() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
        }
        runCatching { startActivity(intent) }
    }

    companion object {
        const val EXTRA_OPEN_TAB = "extra_open_tab"
        const val TAB_HOME = 0
        const val TAB_ACTIONS = 1
        const val TAB_LAB = 2
        const val TAB_POSITION = 3
        const val TAB_SETTINGS = 4
    }
}

private data class NavDestination(
    val index: Int,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
private fun FloatingAutoWriterRoot(
    viewModel: MainViewModel,
    initialTab: Int,
    onOpenOverlaySettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenImeSettings: () -> Unit,
    onShowImePicker: () -> Unit,
    onOpenAppNotificationSettings: () -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by rememberSaveable { mutableIntStateOf(initialTab) }
    var editingProfile by remember { mutableStateOf<Pair<FloatingButtonProfile, Boolean>?>(null) }

    LaunchedEffect(initialTab) {
        if (initialTab in MainActivity.TAB_HOME..MainActivity.TAB_SETTINGS) {
            selectedTab = initialTab
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissions()
    }

    BackHandler(enabled = selectedTab != MainActivity.TAB_HOME) {
        selectedTab = MainActivity.TAB_HOME
    }

    val destinations = remember {
        listOf(
            NavDestination(
                index = MainActivity.TAB_HOME,
                labelRes = R.string.nav_home,
                selectedIcon = Icons.Filled.GridView,
                unselectedIcon = Icons.Outlined.GridView,
                testTag = "nav_home"
            ),
            NavDestination(
                index = MainActivity.TAB_ACTIONS,
                labelRes = R.string.nav_actions,
                selectedIcon = Icons.Filled.FlashOn,
                unselectedIcon = Icons.Outlined.FlashOn,
                testTag = "nav_actions"
            ),
            NavDestination(
                index = MainActivity.TAB_LAB,
                labelRes = R.string.nav_lab,
                selectedIcon = Icons.Filled.Speed,
                unselectedIcon = Icons.Outlined.Speed,
                testTag = "nav_lab"
            ),
            NavDestination(
                index = MainActivity.TAB_POSITION,
                labelRes = R.string.nav_position,
                selectedIcon = Icons.Filled.OpenWith,
                unselectedIcon = Icons.Outlined.OpenWith,
                testTag = "nav_position"
            ),
            NavDestination(
                index = MainActivity.TAB_SETTINGS,
                labelRes = R.string.nav_settings,
                selectedIcon = Icons.Filled.Settings,
                unselectedIcon = Icons.Outlined.Settings,
                testTag = "nav_settings"
            )
        )
    }

    editingProfile?.let { (profile, isNew) ->
        ButtonEditorDialog(
            initialProfile = profile,
            isNew = isNew,
            onDismiss = { editingProfile = null },
            onSave = { updated ->
                viewModel.upsertButton(updated)
                editingProfile = null
            }
        )
    }

    if (uiState.showOverlayRationaleDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissOverlayRationale() },
            shape = PixelNotchShape(4.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.perm_overlay_title), style = MaterialTheme.typography.titleLarge) },
            text = { Text(stringResource(R.string.perm_overlay_desc), style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                BlockActionButton(
                    onClick = {
                        viewModel.dismissOverlayRationale()
                        onOpenOverlaySettings()
                    },
                    modifier = Modifier.testTag("confirm_overlay_rationale_button")
                ) {
                    Text(stringResource(R.string.btn_grant_permission), color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissOverlayRationale() }) {
                    Text(stringResource(R.string.overlay_pill_close))
                }
            }
        )
    }

    if (uiState.showA11yRationaleDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissA11yRationale() },
            shape = PixelNotchShape(4.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.perm_a11y_title), style = MaterialTheme.typography.titleLarge) },
            text = { Text(stringResource(R.string.perm_a11y_desc), style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                BlockActionButton(
                    onClick = {
                        viewModel.dismissA11yRationale()
                        onOpenAccessibilitySettings()
                    },
                    modifier = Modifier.testTag("confirm_a11y_rationale_button")
                ) {
                    Text(stringResource(R.string.btn_open_settings), color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissA11yRationale() }) {
                    Text(stringResource(R.string.overlay_pill_close))
                }
            }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    ClarkBottomBar(
                        destinations = destinations,
                        selectedTab = selectedTab,
                        onSelect = { selectedTab = it }
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    ClarkNavigationRail(
                        destinations = destinations,
                        selectedTab = selectedTab,
                        onSelect = { selectedTab = it }
                    )
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (selectedTab) {
                        MainActivity.TAB_HOME -> HomeScreen(
                            uiState = uiState,
                            onEnableFloating = { viewModel.requestEnableFloatingButtons() },
                            onShowFloating = { viewModel.showFloatingButtons() },
                            onHideFloating = { viewModel.hideFloatingButtons() },
                            onStopFloating = { viewModel.stopFloatingService() },
                            onRequestAccessibility = { viewModel.requestAccessibilityExplanation() },
                            onConfigureIme = {
                                if (uiState.permissions.imeEnabled) onShowImePicker()
                                else onOpenImeSettings()
                            },
                            onOpenPositionPicker = { btnId ->
                                if (btnId != null) viewModel.selectButton(btnId)
                                selectedTab = MainActivity.TAB_POSITION
                            },
                            onOpenLabForButton = { btnId ->
                                if (btnId != null) viewModel.selectButton(btnId)
                                selectedTab = MainActivity.TAB_LAB
                            },
                            onOpenActions = { selectedTab = MainActivity.TAB_ACTIONS },
                            onOpenSettings = { selectedTab = MainActivity.TAB_SETTINGS },
                            onRefreshStatus = { viewModel.refreshPermissions() },
                            onAddButton = {
                                val nextIndex = uiState.settings.buttons.size
                                val newProfile = FloatingButtonProfile(
                                    label = "${nextIndex + 1}",
                                    text = "",
                                    repeatCount = 1,
                                    speedCps = 30,
                                    colorHex = ButtonPalette.all[nextIndex % ButtonPalette.all.size],
                                    icon = ButtonIcon.forIndex(nextIndex),
                                    position = FloatingButtonProfile.suggestedPositionForIndex(nextIndex)
                                )
                                editingProfile = newProfile to true
                            },
                            onEditButton = { profile -> editingProfile = profile to false },
                            onDeleteButton = { id -> viewModel.deleteButton(id) },
                            onToggleButtonEnabled = { id, enabled -> viewModel.toggleButtonEnabled(id, enabled) },
                            onToggleTheme = { viewModel.toggleDarkMode() }
                        )

                        MainActivity.TAB_ACTIONS -> ActionsScreen(
                            uiState = uiState,
                            onStartDetect = { viewModel.startActionDetection() },
                            onCancelDetect = { viewModel.cancelActionDetection() },
                            onClearDetected = { viewModel.clearDetectedAction() },
                            onToggleMaster = { viewModel.toggleActionsEnabled(it) },
                            onUpsertRule = { viewModel.upsertActionRule(it) },
                            onDeleteRule = { viewModel.deleteActionRule(it) },
                            onToggleRuleEnabled = { id, enabled -> viewModel.toggleActionRuleEnabled(id, enabled) },
                            onRequestAccessibility = { viewModel.requestAccessibilityExplanation() }
                        )

                        MainActivity.TAB_LAB -> LabScreen(
                            uiState = uiState,
                            onSelectButton = { viewModel.selectButton(it) },
                            onStart = { viewModel.startAutoWritingForSelected() },
                            onPause = { viewModel.pauseAutoWriting() },
                            onResume = { viewModel.resumeAutoWriting() },
                            onStopImmediately = { viewModel.stopAutoWritingImmediately() },
                            onClearOutput = { viewModel.clearLabOutput() }
                        )

                        MainActivity.TAB_POSITION -> PositionScreen(
                            uiState = uiState,
                            onSelectButton = { viewModel.selectButton(it) },
                            onPositionChanged = { id, pos -> viewModel.updateButtonPosition(id, pos) },
                            onResetPosition = { viewModel.resetSelectedButtonPosition() }
                        )

                        MainActivity.TAB_SETTINGS -> SettingsScreen(
                            uiState = uiState,
                            onRequestOverlayPermission = { onOpenOverlaySettings() },
                            onRequestAccessibilityPermission = { viewModel.requestAccessibilityExplanation() },
                            onOpenImeSettings = { onOpenImeSettings() },
                            onShowImePicker = { onShowImePicker() },
                            onRequestNotificationPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !uiState.permissions.notificationsGranted) {
                                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onOpenAppNotificationSettings()
                                }
                            },
                            onToggleRestoreOnBoot = { viewModel.updateRestoreOnBoot(it) },
                            onToggleDarkMode = { viewModel.toggleDarkMode() },
                            onResetStats = { viewModel.resetStats() },
                            onResetAllDefaults = { viewModel.resetAllDefaults() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClarkBottomBar(
    destinations: List<NavDestination>,
    selectedTab: Int,
    onSelect: (Int) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.outline)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                destinations.forEach { dest ->
                    val selected = selectedTab == dest.index
                    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                    val fg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    val label = stringResource(dest.labelRes)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .clip(PixelNotchShape(3.dp))
                            .background(bg)
                            .clickable(role = Role.Tab) { onSelect(dest.index) }
                            .testTag(dest.testTag),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                contentDescription = label,
                                tint = fg,
                                modifier = Modifier.size(21.dp)
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = fg,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClarkNavigationRail(
    destinations: List<NavDestination>,
    selectedTab: Int,
    onSelect: (Int) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.width(84.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 6.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            destinations.forEach { dest ->
                val selected = selectedTab == dest.index
                val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                val fg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                val label = stringResource(dest.labelRes)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .clip(PixelNotchShape(3.dp))
                        .background(bg)
                        .clickable(role = Role.Tab) { onSelect(dest.index) }
                        .testTag(dest.testTag),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                            contentDescription = label,
                            tint = fg,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = fg,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
