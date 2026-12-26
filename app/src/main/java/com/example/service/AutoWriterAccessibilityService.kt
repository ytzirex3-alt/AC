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
import com.example.data.SpeedUnit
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

/**
 * Real Android AccessibilityService for instant press-and-hold continuous writing.
 *
 * The moment the user presses down on a floating button, text streams continuously
 * into the focused input field at the EXACT user-configured speed (either words/sec
 * or chars/sec — e.g. 30, 500, 600, or any custom value up to 2000).
 * The moment the user lifts their finger, writing stops instantaneously.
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
        if (event.packageName?.toString() == packageName) return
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

    fun startContinuousHold(profile: FloatingButtonProfile) {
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

        val exactSpeed = profile.speedCps.coerceIn(1, FloatingButtonProfile.MAX_SPEED_VALUE)
        val sepToken = profile.separator.token
        val textUnit = profile.text
        val speedUnit = profile.speedUnit

        _activeButtonId.value = profile.id
        _isHoldMode.value = true
        _lastError.value = null
        _liveMeasuredCps.value = 0.0

        activeJob = serviceScope.launch {
            val buffer = StringBuilder(baseExisting)
            var totalInsertedChars = 0
            var activeTypingNanos = 0L
            var peakCps = 0.0
            var firstUnit = true
            var charCursor = 0
            var carry = 0.0
            var lastTickNanos = System.nanoTime()

            // Emit immediately on the very first press so there is zero perceived delay.
            try {
                if (buffer.length < MAX_BUFFER_CHARS) {
                    val immediateChunk = when (speedUnit) {
                        SpeedUnit.WORDS_PER_SEC -> {
                            firstUnit = false
                            textUnit
                        }
                        SpeedUnit.CHARS_PER_SEC -> {
                            val firstLen = if (exactSpeed >= 60) {
                                (exactSpeed / 60).coerceAtLeast(1).coerceAtMost(textUnit.length)
                            } else {
                                1
                            }
                            charCursor = firstLen % textUnit.length
                            textUnit.substring(0, firstLen)
                        }
                    }
                    buffer.append(immediateChunk)
                    totalInsertedChars += immediateChunk.length
                    val ok = applyTextToNode(targetNode, buffer.toString())
                    if (!ok) {
                        val err = getString(R.string.a11y_blocked_toast)
                        _lastError.value = err
                        showToast(err)
                        return@launch
                    }
                }

                // ~16ms frame tick (60 Hz) batches updates cleanly so even 500–600 words/sec
                // runs smoothly with one IPC call per frame instead of blocking the UI thread.
                val frameTickMs = when {
                    speedUnit == SpeedUnit.WORDS_PER_SEC && exactSpeed <= 20 ->
                        max(16L, (1000L / exactSpeed).coerceAtMost(1000L))
                    speedUnit == SpeedUnit.CHARS_PER_SEC && exactSpeed <= 25 ->
                        max(16L, (1000L / exactSpeed).coerceAtMost(1000L))
                    else -> 16L
                }

                while (isActive) {
                    delay(frameTickMs)
                    if (!isActive) break

                    val nowNanos = System.nanoTime()
                    val deltaNanos = (nowNanos - lastTickNanos).coerceAtLeast(1_000_000L)
                    lastTickNanos = nowNanos
                    activeTypingNanos += deltaNanos

                    carry += exactSpeed * (deltaNanos / 1_000_000_000.0)
                    val emitCount = carry.toInt()
                    if (emitCount <= 0) continue
                    carry -= emitCount

                    if (buffer.length >= MAX_BUFFER_CHARS) {
                        showToast(getString(R.string.a11y_buffer_limit_toast))
                        break
                    }

                    val batch = StringBuilder()
                    when (speedUnit) {
                        SpeedUnit.WORDS_PER_SEC -> {
                            val safeWords = emitCount.coerceAtMost(MAX_WORDS_PER_FRAME)
                            repeat(safeWords) {
                                if (buffer.length + batch.length + sepToken.length + textUnit.length > MAX_BUFFER_CHARS) {
                                    return@repeat
                                }
                                if (!firstUnit && sepToken.isNotEmpty()) {
                                    batch.append(sepToken)
                                }
                                firstUnit = false
                                batch.append(textUnit)
                            }
                        }

                        SpeedUnit.CHARS_PER_SEC -> {
                            val stream = if (sepToken.isNotEmpty()) textUnit + sepToken else textUnit
                            val safeChars = emitCount.coerceAtMost(MAX_BUFFER_CHARS - buffer.length)
                            repeat(safeChars) {
                                batch.append(stream[charCursor])
                                charCursor = (charCursor + 1) % stream.length
                            }
                        }
                    }

                    if (batch.isEmpty()) continue
                    buffer.append(batch)
                    totalInsertedChars += batch.length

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
                        val measured = totalInsertedChars / seconds
                        _liveMeasuredCps.value = measured
                        if (measured > peakCps) peakCps = measured
                    }
                }
            } catch (_: CancellationException) {
                // Expected immediately on finger release (ACTION_UP / ACTION_CANCEL).
            } finally {
                if (totalInsertedChars > 0) {
                    val app = application as? FloatingAutoWriterApp
                    app?.container?.settingsRepository?.recordWriteSession(
                        totalInsertedChars.toLong(),
                        peakCps
                    )
                }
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
        runCatching {
            rootInActiveWindow?.let { root ->
                if (root.packageName?.toString() != packageName) {
                    val inputFocus = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                    if (inputFocus != null && inputFocus.isEditable) return inputFocus
                    findFirstFocusedEditable(root)?.let { return it }
                }
            }
        }
        runCatching {
            windows?.forEach { window ->
                val root = window.root ?: return@forEach
                if (root.packageName?.toString() == packageName) return@forEach
                val inputFocus = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                if (inputFocus != null && inputFocus.isEditable) return inputFocus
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
        // Guard against Android Binder ~1MB TransactionTooLargeException during long high-speed holds.
        private const val MAX_BUFFER_CHARS = 180_000
        private const val MAX_WORDS_PER_FRAME = 120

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
