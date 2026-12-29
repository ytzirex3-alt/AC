package com.example.service

import android.os.SystemClock
import android.view.KeyEvent
import com.example.data.ActionTriggerRule
import com.example.data.ActionTriggerType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class DetectedKey(
    val keyCode: Int,
    val displayName: String,
    val timestampMs: Long
)

/**
 * Ultra-fast, zero-disk-I/O hardware key detector and Action rule dispatcher.
 *
 * - Keeps an in-memory `@Volatile` index `Map<Int, List<ActionTriggerRule>>` synced from
 *   SettingsRepository so `onKeyEvent` executes in sub-millisecond time.
 * - Supports global capture via [AutoWriterAccessibilityService.onKeyEvent] and in-app
 *   fallback via `MainActivity.dispatchKeyEvent` so "Detect Action" works immediately even
 *   before Accessibility permission is enabled.
 * - Never blocks critical system keys (POWER, HOME, MENU, APP_SWITCH).
 */
object ActionKeyManager {

    const val DOUBLE_TAP_WINDOW_MS = 320L
    const val LONG_PRESS_DURATION_MS = 350L
    private const val COOLDOWN_MS = 28L

    private val managerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _isDetecting = MutableStateFlow(false)
    val isDetecting: StateFlow<Boolean> = _isDetecting.asStateFlow()

    private val _detectedKey = MutableStateFlow<DetectedKey?>(null)
    val detectedKey: StateFlow<DetectedKey?> = _detectedKey.asStateFlow()

    private val _lastTriggeredRuleId = MutableStateFlow<String?>(null)
    val lastTriggeredRuleId: StateFlow<String?> = _lastTriggeredRuleId.asStateFlow()

    private val _lastTriggeredAtMs = MutableStateFlow(0L)
    val lastTriggeredAtMs: StateFlow<Long> = _lastTriggeredAtMs.asStateFlow()

    @Volatile
    private var actionsMasterEnabled: Boolean = true

    @Volatile
    private var rulesByKey: Map<Int, List<ActionTriggerRule>> = emptyMap()

    @Volatile
    private var swallowNextUpKeyCode: Int? = null

    private val activeHoldRuleIds = ConcurrentHashMap<Int, MutableSet<String>>()
    private val lastTapDownMsByRule = ConcurrentHashMap<String, Long>()
    private val lastFireMsByRule = ConcurrentHashMap<String, Long>()
    private val pendingLongPressJobs = ConcurrentHashMap<Int, Job>()
    private val longPressFiredKeys = ConcurrentHashMap.newKeySet<Int>()

    // Test hooks so Robolectric unit tests can verify exact dispatch calls cleanly.
    @Volatile
    internal var onStartDispatch: ((ActionTriggerRule, Boolean) -> Unit)? = null

    @Volatile
    internal var onStopDispatch: ((String) -> Unit)? = null

    fun isCapturableKeyCode(keyCode: Int): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_UNKNOWN,
            KeyEvent.KEYCODE_POWER,
            KeyEvent.KEYCODE_HOME,
            KeyEvent.KEYCODE_MENU,
            KeyEvent.KEYCODE_APP_SWITCH,
            KeyEvent.KEYCODE_SLEEP,
            KeyEvent.KEYCODE_WAKEUP -> false
            else -> keyCode > 0
        }
    }

    fun formatKeyDisplayName(keyCode: Int): String {
        return when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> "رفع الصوت (Volume Up)"
            KeyEvent.KEYCODE_VOLUME_DOWN -> "خفض الصوت (Volume Down)"
            KeyEvent.KEYCODE_VOLUME_MUTE -> "كتم الصوت (Volume Mute)"
            KeyEvent.KEYCODE_HEADSETHOOK -> "زر السماعة (Headset)"
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> "تشغيل/إيقاف (Play/Pause)"
            KeyEvent.KEYCODE_MEDIA_PLAY -> "تشغيل (Media Play)"
            KeyEvent.KEYCODE_MEDIA_PAUSE -> "إيقاف مؤقت (Media Pause)"
            KeyEvent.KEYCODE_MEDIA_NEXT -> "التالي (Media Next)"
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> "السابق (Media Prev)"
            KeyEvent.KEYCODE_MEDIA_STOP -> "إيقاف الميديا (Media Stop)"
            KeyEvent.KEYCODE_CAMERA -> "زر الكاميرا (Camera)"
            KeyEvent.KEYCODE_FOCUS -> "تركيز الكاميرا (Focus)"
            KeyEvent.KEYCODE_BACK -> "زر الرجوع (Back)"
            KeyEvent.KEYCODE_SPACE -> "مسافة (Space)"
            KeyEvent.KEYCODE_ENTER -> "إدخال (Enter)"
            KeyEvent.KEYCODE_DPAD_UP -> "سهم أعلى (Up)"
            KeyEvent.KEYCODE_DPAD_DOWN -> "سهم أسفل (Down)"
            KeyEvent.KEYCODE_DPAD_LEFT -> "سهم يسار (Left)"
            KeyEvent.KEYCODE_DPAD_RIGHT -> "سهم يمين (Right)"
            KeyEvent.KEYCODE_DPAD_CENTER -> "وسط الأسهم (OK)"
            KeyEvent.KEYCODE_BUTTON_A -> "زر A (Gamepad)"
            KeyEvent.KEYCODE_BUTTON_B -> "زر B (Gamepad)"
            KeyEvent.KEYCODE_BUTTON_X -> "زر X (Gamepad)"
            KeyEvent.KEYCODE_BUTTON_Y -> "زر Y (Gamepad)"
            KeyEvent.KEYCODE_BUTTON_L1 -> "زر L1 (Gamepad)"
            KeyEvent.KEYCODE_BUTTON_R1 -> "زر R1 (Gamepad)"
            KeyEvent.KEYCODE_BUTTON_L2 -> "زر L2 (Gamepad)"
            KeyEvent.KEYCODE_BUTTON_R2 -> "زر R2 (Gamepad)"
            KeyEvent.KEYCODE_BUTTON_THUMBL -> "عصا L3 (Gamepad)"
            KeyEvent.KEYCODE_BUTTON_THUMBR -> "عصا R3 (Gamepad)"
            KeyEvent.KEYCODE_ESCAPE -> "هروب (Esc)"
            KeyEvent.KEYCODE_TAB -> "تاب (Tab)"
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> {
                val digit = keyCode - KeyEvent.KEYCODE_0
                "زر $digit (Key $digit)"
            }
            in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> {
                val letter = ('A' + (keyCode - KeyEvent.KEYCODE_A))
                "زر $letter (Key $letter)"
            }
            else -> {
                val raw = runCatching { KeyEvent.keyCodeToString(keyCode) }
                    .getOrDefault("KEY_$keyCode")
                    .removePrefix("KEYCODE_")
                    .replace('_', ' ')
                    .lowercase(Locale.US)
                    .split(' ')
                    .filter { it.isNotEmpty() }
                    .joinToString(" ") { part ->
                        part.replaceFirstChar { ch -> ch.uppercaseChar() }
                    }
                if (raw.isBlank()) "زر #$keyCode" else raw
            }
        }
    }

    fun startDetecting() {
        cancelAllPendingTimers()
        _detectedKey.value = null
        swallowNextUpKeyCode = null
        _isDetecting.value = true
    }

    fun stopDetecting() {
        _isDetecting.value = false
    }

    fun clearDetectedKey() {
        _detectedKey.value = null
    }

    fun updateRules(enabled: Boolean, rules: List<ActionTriggerRule>) {
        actionsMasterEnabled = enabled
        val grouped = rules
            .filter { it.enabled && isCapturableKeyCode(it.keyCode) }
            .groupBy { it.keyCode }
        rulesByKey = grouped
        if (!enabled) {
            cancelAllPendingTimers()
            stopAllActiveHolds()
        }
    }

    /**
     * Entry point from AccessibilityService.onKeyEvent and MainActivity.dispatchKeyEvent.
     * Returns `true` when the original hardware key event should be consumed/blocked.
     */
    fun handleKeyEvent(event: KeyEvent, detectOnly: Boolean = false): Boolean {
        return handleKeyAction(
            keyCode = event.keyCode,
            action = event.action,
            repeatCount = event.repeatCount,
            eventTimeMs = event.eventTime.takeIf { it > 0L } ?: SystemClock.uptimeMillis(),
            detectOnly = detectOnly
        )
    }

    internal fun handleKeyAction(
        keyCode: Int,
        action: Int,
        repeatCount: Int,
        eventTimeMs: Long,
        detectOnly: Boolean = false
    ): Boolean {
        // 1. Swallow matching ACTION_UP right after a key was captured in Detect Mode.
        if (action == KeyEvent.ACTION_UP && swallowNextUpKeyCode == keyCode) {
            swallowNextUpKeyCode = null
            return true
        }

        // 2. Detect Action listening mode — captures the very next hardware key press.
        if (_isDetecting.value) {
            if (!isCapturableKeyCode(keyCode)) return false
            if (action == KeyEvent.ACTION_DOWN && repeatCount == 0) {
                swallowNextUpKeyCode = keyCode
                _detectedKey.value = DetectedKey(
                    keyCode = keyCode,
                    displayName = formatKeyDisplayName(keyCode),
                    timestampMs = System.currentTimeMillis()
                )
                _isDetecting.value = false
                return true
            }
            return action == KeyEvent.ACTION_DOWN
        }

        if (detectOnly || !actionsMasterEnabled || !isCapturableKeyCode(keyCode)) {
            return false
        }

        // 3. O(1) in-memory rule lookup.
        val matchingRules = rulesByKey[keyCode] ?: return false
        if (matchingRules.isEmpty()) return false

        return when (action) {
            KeyEvent.ACTION_DOWN -> handleKeyDown(keyCode, matchingRules, repeatCount, eventTimeMs)
            KeyEvent.ACTION_UP -> handleKeyUp(keyCode, matchingRules)
            else -> false
        }
    }

    private fun handleKeyDown(
        keyCode: Int,
        rules: List<ActionTriggerRule>,
        repeatCount: Int,
        eventTimeMs: Long
    ): Boolean {
        var shouldBlock = false
        for (rule in rules) {
            if (!rule.hasWritableContent()) continue
            when (rule.triggerType) {
                ActionTriggerType.HOLD_REPEAT -> {
                    if (rule.blockOriginalKey) shouldBlock = true
                    if (repeatCount == 0) {
                        activeHoldRuleIds.getOrPut(keyCode) { ConcurrentHashMap.newKeySet() }
                            .add(rule.dispatchedButtonId())
                        fireRule(rule, forceSingleShot = false, nowMs = eventTimeMs)
                    }
                }

                ActionTriggerType.SINGLE_TAP -> {
                    if (rule.blockOriginalKey) shouldBlock = true
                    if (repeatCount == 0) {
                        fireRule(rule, forceSingleShot = true, nowMs = eventTimeMs)
                    }
                }

                ActionTriggerType.DOUBLE_TAP -> {
                    if (repeatCount == 0) {
                        val prevDown = lastTapDownMsByRule[rule.id] ?: 0L
                        val delta = eventTimeMs - prevDown
                        if (prevDown > 0L && delta in 1L..DOUBLE_TAP_WINDOW_MS) {
                            lastTapDownMsByRule.remove(rule.id)
                            if (rule.blockOriginalKey) shouldBlock = true
                            fireRule(rule, forceSingleShot = true, nowMs = eventTimeMs)
                        } else {
                            lastTapDownMsByRule[rule.id] = eventTimeMs
                            // Let the first tap pass through normally so Volume stays usable.
                        }
                    }
                }

                ActionTriggerType.LONG_PRESS -> {
                    if (rule.blockOriginalKey) shouldBlock = true
                    if (repeatCount == 0) {
                        longPressFiredKeys.remove(keyCode)
                        pendingLongPressJobs.remove(keyCode)?.cancel()
                        pendingLongPressJobs[keyCode] = managerScope.launch {
                            delay(LONG_PRESS_DURATION_MS)
                            longPressFiredKeys.add(keyCode)
                            fireRule(rule, forceSingleShot = true, nowMs = SystemClock.uptimeMillis())
                        }
                    }
                }
            }
        }
        return shouldBlock
    }

    private fun handleKeyUp(keyCode: Int, rules: List<ActionTriggerRule>): Boolean {
        var shouldBlock = false
        pendingLongPressJobs.remove(keyCode)?.cancel()
        val wasLongPressFired = longPressFiredKeys.remove(keyCode)

        val holds = activeHoldRuleIds.remove(keyCode)
        holds?.forEach { dispatchedId ->
            stopRule(dispatchedId)
        }

        for (rule in rules) {
            if (!rule.hasWritableContent()) continue
            when (rule.triggerType) {
                ActionTriggerType.HOLD_REPEAT,
                ActionTriggerType.SINGLE_TAP -> {
                    if (rule.blockOriginalKey) shouldBlock = true
                }
                ActionTriggerType.LONG_PRESS -> {
                    if (rule.blockOriginalKey || wasLongPressFired) shouldBlock = true
                }
                ActionTriggerType.DOUBLE_TAP -> {
                    if (rule.blockOriginalKey && lastTapDownMsByRule[rule.id] == null) {
                        shouldBlock = true
                    }
                }
            }
        }
        return shouldBlock
    }

    private fun fireRule(rule: ActionTriggerRule, forceSingleShot: Boolean, nowMs: Long) {
        val lastFire = lastFireMsByRule[rule.id] ?: 0L
        if (nowMs - lastFire in 0L until COOLDOWN_MS) return
        lastFireMsByRule[rule.id] = nowMs
        _lastTriggeredRuleId.value = rule.id
        _lastTriggeredAtMs.value = nowMs

        val hook = onStartDispatch
        if (hook != null) {
            hook(rule, forceSingleShot)
        } else {
            AutoWriterDispatcher.startContinuousHold(rule.toButtonProfile(forceSingleShot = forceSingleShot))
        }
    }

    private fun stopRule(dispatchedButtonId: String) {
        val hook = onStopDispatch
        if (hook != null) {
            hook(dispatchedButtonId)
        } else {
            AutoWriterDispatcher.stopForButton(dispatchedButtonId)
        }
    }

    fun cancelAllPendingTimers() {
        pendingLongPressJobs.values.forEach { it.cancel() }
        pendingLongPressJobs.clear()
        longPressFiredKeys.clear()
    }

    fun stopAllActiveHolds() {
        val ids = activeHoldRuleIds.values.flatten().toSet()
        activeHoldRuleIds.clear()
        ids.forEach { stopRule(it) }
    }

    internal fun resetForTest() {
        _isDetecting.value = false
        _detectedKey.value = null
        _lastTriggeredRuleId.value = null
        _lastTriggeredAtMs.value = 0L
        swallowNextUpKeyCode = null
        actionsMasterEnabled = true
        rulesByKey = emptyMap()
        activeHoldRuleIds.clear()
        lastTapDownMsByRule.clear()
        lastFireMsByRule.clear()
        cancelAllPendingTimers()
        onStartDispatch = null
        onStopDispatch = null
    }
}
