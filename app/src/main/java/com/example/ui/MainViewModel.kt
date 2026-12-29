package com.example.ui

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import android.view.inputmethod.InputMethodManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.FloatingAutoWriterApp
import com.example.R
import com.example.data.ActionTriggerRule
import com.example.data.AutoWriteSnapshot
import com.example.data.FloatingButtonProfile
import com.example.data.FloatingPosition
import com.example.data.ServiceStatus
import com.example.data.WriterSettings
import com.example.service.ActionKeyManager
import com.example.service.AutoWriterAccessibilityService
import com.example.service.AutoWriterDispatcher
import com.example.service.AutoWriterInputMethodService
import com.example.service.DetectedKey
import com.example.service.FloatingOverlayService
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PermissionsSnapshot(
    val overlayGranted: Boolean = false,
    val accessibilityEnabled: Boolean = false,
    val imeEnabled: Boolean = false,
    val imeSelected: Boolean = false,
    val notificationsGranted: Boolean = true
)

data class MainUiState(
    val settings: WriterSettings = WriterSettings(),
    val writerSnapshot: AutoWriteSnapshot = AutoWriteSnapshot(),
    val permissions: PermissionsSnapshot = PermissionsSnapshot(),
    val serviceStatus: ServiceStatus = ServiceStatus.STOPPED,
    val activeTypingButtonId: String? = null,
    val showOverlayRationaleDialog: Boolean = false,
    val showA11yRationaleDialog: Boolean = false,
    val isDetectingAction: Boolean = false,
    val detectedKey: DetectedKey? = null,
    val lastTriggeredActionId: String? = null,
    val lastTriggeredActionAtMs: Long = 0L
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as FloatingAutoWriterApp
    private val repository = app.container.settingsRepository
    private val engine = app.container.autoWriterEngine

    private val _permissions = MutableStateFlow(readPermissions(application))
    private val _showOverlayRationale = MutableStateFlow(false)
    private val _showA11yRationale = MutableStateFlow(false)

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val uiState: StateFlow<MainUiState> = combine(
        combine(
            repository.settingsFlow,
            engine.snapshot,
            _permissions
        ) { settings, snapshot, perms -> Triple(settings, snapshot, perms) },
        combine(
            FloatingOverlayService.isServiceRunning,
            AutoWriterAccessibilityService.isConnected,
            AutoWriterDispatcher.activeButtonId,
            AutoWriterInputMethodService.isConnected
        ) { running, a11yConnected, typingId, imeConnected ->
            Quad(running, a11yConnected, typingId, imeConnected)
        },
        combine(
            combine(_showOverlayRationale, _showA11yRationale) { o, a -> o to a },
            combine(
                ActionKeyManager.isDetecting,
                ActionKeyManager.detectedKey,
                ActionKeyManager.lastTriggeredRuleId,
                ActionKeyManager.lastTriggeredAtMs
            ) { detecting, detected, lastId, lastAt ->
                Quad(detecting, detected, lastId, lastAt)
            }
        ) { dialogs, actionState -> dialogs to actionState }
    ) { (settings, snapshot, perms), (running, a11yConnected, typingId, imeConnected), (dialogs, actionState) ->
        val (oRat, aRat) = dialogs
        val (detecting, detected, lastId, lastAt) = actionState
        val status = when {
            running && settings.overlayVisible -> ServiceStatus.ACTIVE_VISIBLE
            running && !settings.overlayVisible -> ServiceStatus.ACTIVE_HIDDEN
            else -> ServiceStatus.STOPPED
        }
        MainUiState(
            settings = settings,
            writerSnapshot = snapshot,
            permissions = perms.copy(
                accessibilityEnabled = perms.accessibilityEnabled || a11yConnected,
                imeSelected = perms.imeSelected || imeConnected,
                imeEnabled = perms.imeEnabled || imeConnected
            ),
            serviceStatus = status,
            activeTypingButtonId = typingId,
            showOverlayRationaleDialog = oRat,
            showA11yRationaleDialog = aRat,
            isDetectingAction = detecting,
            detectedKey = detected,
            lastTriggeredActionId = lastId,
            lastTriggeredActionAtMs = lastAt
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MainUiState(permissions = readPermissions(application))
    )

    fun refreshPermissions() {
        val snapshot = readPermissions(app)
        _permissions.value = snapshot
        if (snapshot.overlayGranted && !FloatingOverlayService.isServiceRunning.value) {
            viewModelScope.launch {
                val persisted = repository.getSnapshot()
                if (persisted.overlayServiceEnabled) {
                    FloatingOverlayService.sendAction(
                        app,
                        if (persisted.overlayVisible) FloatingOverlayService.ACTION_START
                        else FloatingOverlayService.ACTION_HIDE
                    )
                }
            }
        }
    }

    fun selectButton(buttonId: String) {
        viewModelScope.launch { repository.selectButton(buttonId) }
    }

    fun upsertButton(profile: FloatingButtonProfile) {
        viewModelScope.launch { repository.upsertButton(profile) }
    }

    fun deleteButton(buttonId: String) {
        viewModelScope.launch { repository.deleteButton(buttonId) }
    }

    fun toggleButtonEnabled(buttonId: String, enabled: Boolean) {
        viewModelScope.launch { repository.toggleButtonEnabled(buttonId, enabled) }
    }

    fun updateButtonPosition(buttonId: String, position: FloatingPosition) {
        viewModelScope.launch { repository.updateButtonPosition(buttonId, position) }
    }

    fun resetSelectedButtonPosition() {
        val current = uiState.value.settings
        val idx = current.buttons.indexOfFirst { it.id == current.selectedButtonId }.coerceAtLeast(0)
        val suggested = FloatingButtonProfile.suggestedPositionForIndex(idx)
        viewModelScope.launch { repository.updateButtonPosition(current.selectedButton().id, suggested) }
    }

    fun updateRestoreOnBoot(enabled: Boolean) {
        viewModelScope.launch { repository.updateRestoreOnBoot(enabled) }
    }

    fun startActionDetection() {
        ActionKeyManager.startDetecting()
    }

    fun cancelActionDetection() {
        ActionKeyManager.stopDetecting()
    }

    fun clearDetectedAction() {
        ActionKeyManager.clearDetectedKey()
    }

    fun toggleActionsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.toggleActionsEnabled(enabled) }
    }

    fun upsertActionRule(rule: ActionTriggerRule) {
        viewModelScope.launch { repository.upsertActionRule(rule) }
    }

    fun deleteActionRule(ruleId: String) {
        viewModelScope.launch { repository.deleteActionRule(ruleId) }
    }

    fun toggleActionRuleEnabled(ruleId: String, enabled: Boolean) {
        viewModelScope.launch { repository.toggleActionRuleEnabled(ruleId, enabled) }
    }

    fun toggleDarkMode() {
        viewModelScope.launch {
            repository.updateDarkMode(!uiState.value.settings.darkMode)
        }
    }

    fun requestEnableFloatingButtons() {
        refreshPermissions()
        if (!_permissions.value.overlayGranted) {
            _showOverlayRationale.value = true
            return
        }
        FloatingOverlayService.sendAction(app, FloatingOverlayService.ACTION_START)
        if (!uiState.value.permissions.accessibilityEnabled) {
            _showA11yRationale.value = true
        }
    }

    fun requestAccessibilityExplanation() {
        _showA11yRationale.value = true
    }

    fun dismissOverlayRationale() {
        _showOverlayRationale.value = false
    }

    fun dismissA11yRationale() {
        _showA11yRationale.value = false
    }

    fun showFloatingButtons() {
        refreshPermissions()
        if (!_permissions.value.overlayGranted) {
            _showOverlayRationale.value = true
            return
        }
        FloatingOverlayService.sendAction(app, FloatingOverlayService.ACTION_SHOW)
    }

    fun hideFloatingButtons() {
        FloatingOverlayService.sendAction(app, FloatingOverlayService.ACTION_HIDE)
    }

    fun stopFloatingService() {
        AutoWriterDispatcher.stopAll()
        FloatingOverlayService.sendAction(app, FloatingOverlayService.ACTION_STOP)
        viewModelScope.launch { repository.updateOverlayState(enabled = false, visible = true) }
    }

    fun startAutoWritingForSelected() {
        val button = uiState.value.settings.selectedButton()
        val sequence = button.effectiveSequence()
        if (sequence.isEmpty()) {
            _events.tryEmit(app.getString(R.string.empty_text_warning))
            return
        }
        val cycleText = sequence.joinToString(button.separator.token)
        val effectiveRepeats = if (button.writeMode == com.example.data.ButtonWriteMode.SERIES) {
            1
        } else {
            button.repeatCount.coerceAtLeast(1)
        }
        engine.start(
            text = cycleText,
            repeatCount = effectiveRepeats,
            speedCps = button.effectiveCharsPerSecond().coerceIn(1, 1000),
            intervalDelayMs = button.intervalDelayMs,
            separator = button.separator
        )
    }

    fun pauseAutoWriting() = engine.pause()

    fun resumeAutoWriting() = engine.resume()

    fun stopAutoWritingImmediately() {
        engine.stopImmediately(recordPartial = true)
        AutoWriterDispatcher.stopAll()
    }

    fun clearLabOutput() = engine.clearOutput()

    fun resetStats() {
        viewModelScope.launch { repository.resetStats() }
    }

    fun resetAllDefaults() {
        stopFloatingService()
        engine.clearOutput()
        viewModelScope.launch { repository.resetAllDefaults() }
    }

    private fun readPermissions(context: Context): PermissionsSnapshot {
        val overlay = Settings.canDrawOverlays(context)
        val a11y = isAccessibilityServiceEnabled(context, AutoWriterAccessibilityService::class.java)
        val (imeEnabled, imeSelected) = readImeStatus(context)
        val notifications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
        return PermissionsSnapshot(
            overlayGranted = overlay,
            accessibilityEnabled = a11y,
            imeEnabled = imeEnabled,
            imeSelected = imeSelected,
            notificationsGranted = notifications
        )
    }

    private fun readImeStatus(context: Context): Pair<Boolean, Boolean> {
        val expectedId = ComponentName(context, AutoWriterInputMethodService::class.java).flattenToShortString()
        val expectedLong = ComponentName(context, AutoWriterInputMethodService::class.java).flattenToString()
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        val enabledList = runCatching { imm?.enabledInputMethodList.orEmpty() }.getOrDefault(emptyList())
        val isEnabled = enabledList.any {
            it.id.equals(expectedId, ignoreCase = true) ||
                it.id.equals(expectedLong, ignoreCase = true) ||
                it.packageName == context.packageName
        }
        val defaultIme = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        }.getOrNull().orEmpty()
        val isSelected = defaultIme.equals(expectedId, ignoreCase = true) ||
            defaultIme.equals(expectedLong, ignoreCase = true) ||
            defaultIme.startsWith("${context.packageName}/")
        return isEnabled to isSelected
    }

    private fun isAccessibilityServiceEnabled(context: Context, serviceClass: Class<*>): Boolean {
        val expected = ComponentName(context, serviceClass).flattenToString()
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabledServices)
        while (splitter.hasNext()) {
            if (splitter.next().equals(expected, ignoreCase = true)) {
                return true
            }
        }
        return false
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
}
