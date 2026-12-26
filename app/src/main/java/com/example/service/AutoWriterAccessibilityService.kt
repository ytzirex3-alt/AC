package com.example.service

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import com.example.FloatingAutoWriterApp
import com.example.R
import com.example.data.FloatingButtonProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Real Android AccessibilityService that injects text directly into the currently
 * focused editable text field in ANY app without opening Gboard or any soft keyboard.
 *
 * Uses high-precision adaptive batching (ACTION_SET_TEXT) to reach up to 1,000 chars/sec
 * when supported by the device and target app.
 */
class AutoWriterAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var lastFocusedEditable: AccessibilityNodeInfo? = null
    private var activeJob: Job? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        if (event.packageName?.toString() == packageName) {
            return
        }
        when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_FOCUSED,
            AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED -> {
                val source = event.source
                if (source != null && source.isEditable) {
                    lastFocusedEditable = source
                }
            }
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> {
                findEditableNodeInActiveWindows()?.let { node ->
                    lastFocusedEditable = node
                }
            }
            else -> Unit
        }
    }

    override fun onInterrupt() {
        stopTypingNow()
    }

    override fun onDestroy() {
        stopTypingNow()
        lastFocusedEditable = null
        if (instance === this) {
            instance = null
        }
        _isConnected.value = false
        serviceScope.cancel()
        super.onDestroy()
    }

    fun triggerButton(profile: FloatingButtonProfile) {
        // Toggle behavior: tapping the active button immediately stops it.
        if (_activeButtonId.value == profile.id && activeJob?.isActive == true) {
            stopTypingNow()
            return
        }
        startTypingSession(profile = profile, continuousHold = false)
    }

    fun startContinuousHold(profile: FloatingButtonProfile) {
        startTypingSession(profile = profile, continuousHold = true)
    }

    private fun startTypingSession(profile: FloatingButtonProfile, continuousHold: Boolean) {
        stopTypingNow()

        if (profile.text.isEmpty()) {
            showToast(getString(R.string.empty_text_warning))
            return
        }

        val targetNode = resolveTargetEditableNode()
        if (targetNode == null) {
            _lastError.value = getString(R.string.a11y_no_target_toast)
            showToast(getString(R.string.a11y_no_target_toast))
            return
        }

        // Preserve existing real text (never copy hint/placeholder text).
        val baseExisting = if (profile.appendMode) {
            val isHint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                targetNode.isShowingHintText
            } else {
                false
            }
            if (isHint) "" else targetNode.text?.toString().orEmpty()
        } else {
            ""
        }

        _activeButtonId.value = profile.id
        _isHoldMode.value = continuousHold
        _lastError.value = null
        _liveMeasuredCps.value = 0.0

        val clampedRepeat = profile.repeatCount.coerceIn(1, 1000)
        // Hold-to-write uses turbo speed (at least 850 c/s, up to 1000 c/s) for blazing output.
        val clampedSpeed = if (continuousHold) {
            max(profile.speedCps, 850).coerceIn(1, 1000)
        } else {
            profile.speedCps.coerceIn(1, 1000)
        }
        val clampedInterval = if (continuousHold) {
            profile.intervalDelayMs.coerceIn(0L, 400L)
        } else {
            profile.intervalDelayMs.coerceIn(0L, 10000L)
        }
        val sepToken = profile.separator.token

        activeJob = serviceScope.launch {
            val buffer = StringBuilder(baseExisting)
            var totalInserted = 0
            var activeTypingNanos = 0L
            var peakCps = 0.0

            try {
                val frameTickMs = when {
                    clampedSpeed <= 25 -> max(16L, (1000L / clampedSpeed).coerceAtMost(1000L))
                    else -> 16L
                }

                var repeatIndex = 0
                while (isActive && (continuousHold || repeatIndex < clampedRepeat)) {
                    if (repeatIndex > 0 && clampedInterval > 0L) {
                        delay(clampedInterval)
                    }

                    val chunk = if (repeatIndex > 0 && sepToken.isNotEmpty()) {
                        sepToken + profile.text
                    } else {
                        profile.text
                    }

                    var cursor = 0
                    var carryChars = 0.0
                    var lastTickNanos = System.nanoTime()

                    while (cursor < chunk.length && isActive) {
                        delay(frameTickMs)
                        val nowNanos = System.nanoTime()
                        val deltaNanos = (nowNanos - lastTickNanos).coerceAtLeast(1_000_000L)
                        lastTickNanos = nowNanos
                        activeTypingNanos += deltaNanos

                        carryChars += clampedSpeed * (deltaNanos / 1_000_000_000.0)
                        val maxBurst = max(1, (clampedSpeed * 0.15).roundToInt())
                        if (carryChars > maxBurst * 1.5) {
                            carryChars = maxBurst.toDouble()
                        }

                        val emitCount = carryChars.toInt()
                            .coerceAtLeast(1)
                            .coerceAtMost(chunk.length - cursor)

                        carryChars = (carryChars - emitCount).coerceAtLeast(0.0)
                        val slice = chunk.substring(cursor, cursor + emitCount)
                        buffer.append(slice)
                        cursor += emitCount
                        totalInserted += emitCount

                        val liveNode = resolveTargetEditableNode() ?: targetNode
                        val applied = applyTextToNode(liveNode, buffer.toString())
                        if (!applied) {
                            val err = getString(R.string.a11y_blocked_toast)
                            _lastError.value = err
                            showToast(err)
                            return@launch
                        }

                        val seconds = activeTypingNanos / 1_000_000_000.0
                        if (seconds > 0.01) {
                            val measured = (totalInserted / seconds).coerceAtMost(clampedSpeed * 1.35)
                            _liveMeasuredCps.value = measured
                            if (measured > peakCps) peakCps = measured
                        }
                    }
                    repeatIndex++
                }

                if (!continuousHold && profile.pressEnterAfter && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val liveNode = resolveTargetEditableNode() ?: targetNode
                    runCatching {
                        liveNode.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
                    }
                }

                val app = application as? FloatingAutoWriterApp
                app?.container?.settingsRepository?.recordWriteSession(
                    totalInserted.toLong(),
                    peakCps
                )
            } catch (_: CancellationException) {
                if (totalInserted > 0) {
                    val app = application as? FloatingAutoWriterApp
                    app?.container?.settingsRepository?.recordWriteSession(
                        totalInserted.toLong(),
                        peakCps
                    )
                }
            } finally {
                _activeButtonId.value = null
                _isHoldMode.value = false
                _liveMeasuredCps.value = 0.0
            }
        }
    }

    fun stopTypingNow() {
        val job = activeJob
        activeJob = null
        if (job?.isActive == true) {
            job.cancel()
        }
        _activeButtonId.value = null
        _isHoldMode.value = false
        _liveMeasuredCps.value = 0.0
    }

    private fun applyTextToNode(node: AccessibilityNodeInfo, fullText: String): Boolean {
        return try {
            val args = Bundle().apply {
                putCharSequence(
                    AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                    fullText
                )
            }
            val ok = node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
            if (ok) {
                val selArgs = Bundle().apply {
                    putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, fullText.length)
                    putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, fullText.length)
                }
                node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, selArgs)
            }
            ok
        } catch (_: Exception) {
            false
        }
    }

    private fun resolveTargetEditableNode(): AccessibilityNodeInfo? {
        findEditableNodeInActiveWindows()?.let {
            lastFocusedEditable = it
            return it
        }
        val cached = lastFocusedEditable ?: return null
        return try {
            if (cached.refresh() && cached.isEditable) cached else null
        } catch (_: Exception) {
            lastFocusedEditable = null
            null
        }
    }

    private fun findEditableNodeInActiveWindows(): AccessibilityNodeInfo? {
        // 1. Check rootInActiveWindow focused input
        runCatching {
            rootInActiveWindow?.let { root ->
                if (root.packageName?.toString() != packageName) {
                    val inputFocus = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                    if (inputFocus != null && inputFocus.isEditable) {
                        return inputFocus
                    }
                    findFirstFocusedEditable(root)?.let { return it }
                }
            }
        }

        // 2. Scan all interactive windows (helps split-screen, chat bubbles, dialogs)
        runCatching {
            windows?.forEach { window ->
                val root = window.root ?: return@forEach
                if (root.packageName?.toString() == packageName) return@forEach
                val inputFocus = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                if (inputFocus != null && inputFocus.isEditable) {
                    return inputFocus
                }
                findFirstFocusedEditable(root)?.let { return it }
            }
        }
        return null
    }

    private fun findFirstFocusedEditable(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isEditable && node.isFocused) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val match = findFirstFocusedEditable(child)
            if (match != null) return match
        }
        return null
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    companion object {
        @Volatile
        private var instance: AutoWriterAccessibilityService? = null

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _activeButtonId = MutableStateFlow<String?>(null)
        val activeButtonId: StateFlow<String?> = _activeButtonId.asStateFlow()

        private val _isHoldMode = MutableStateFlow(false)
        val isHoldMode: StateFlow<Boolean> = _isHoldMode.asStateFlow()

        private val _liveMeasuredCps = MutableStateFlow(0.0)
        val liveMeasuredCps: StateFlow<Double> = _liveMeasuredCps.asStateFlow()

        private val _lastError = MutableStateFlow<String?>(null)
        val lastError: StateFlow<String?> = _lastError.asStateFlow()

        fun triggerButton(profile: FloatingButtonProfile): Boolean {
            val service = instance ?: return false
            service.triggerButton(profile)
            return true
        }

        fun triggerContinuousHold(profile: FloatingButtonProfile): Boolean {
            val service = instance ?: return false
            service.startContinuousHold(profile)
            return true
        }

        fun stopAll() {
            instance?.stopTypingNow()
        }
    }
}
