package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import com.example.FloatingAutoWriterApp
import com.example.R
import com.example.data.ButtonWriteMode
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
 * Ultra-responsive floating-keyboard AccessibilityService.
 *
 * Key fixes:
 * - Uses [SequenceCursor] so transient injection failures or null targets NEVER skip
 *   the first or last Series step.
 * - Eliminates heavy Binder IPC lag on large writes by automatically switching from
 *   full-text ACTION_SET_TEXT to delta-only ACTION_PASTE once buffer exceeds 4,000 chars.
 * - Caches active target node for 250ms instead of traversing all windows every 16ms.
 * - Invalidates stale cached nodes cleanly when the user switches windows or presses Back.
 */
class AutoWriterAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var lastTargetNode: AccessibilityNodeInfo? = null
    private var lastTargetPackage: String? = null
    private var activeJob: Job? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val pkg = event.packageName?.toString()
        if (pkg == packageName) return
        when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_FOCUSED,
            AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED,
            AccessibilityEvent.TYPE_VIEW_CLICKED -> {
                val source = event.source
                if (source != null && isTextTargetCandidate(source)) {
                    lastTargetNode = source
                    lastTargetPackage = pkg
                }
            }
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                if (pkg != null && lastTargetPackage != null && pkg != lastTargetPackage) {
                    lastTargetNode = null
                    lastTargetPackage = pkg
                }
                resolveTargetNode(allowFallbackUnfocused = false)?.let { node ->
                    lastTargetNode = node
                    lastTargetPackage = node.packageName?.toString()
                }
            }
            else -> Unit
        }
    }

    override fun onKeyEvent(event: KeyEvent?): Boolean {
        event ?: return false
        return ActionKeyManager.handleKeyEvent(event, detectOnly = false)
    }

    override fun onInterrupt() {
        ActionKeyManager.cancelAllPendingTimers()
        ActionKeyManager.stopAllActiveHolds()
        stopTypingNow()
    }

    override fun onDestroy() {
        ActionKeyManager.cancelAllPendingTimers()
        ActionKeyManager.stopAllActiveHolds()
        stopTypingNow()
        lastTargetNode = null
        lastTargetPackage = null
        if (instance === this) {
            instance = null
        }
        _isConnected.value = false
        serviceScope.cancel()
        super.onDestroy()
    }

    fun startContinuousHold(profile: FloatingButtonProfile) {
        stopTypingNow()

        val sequence = profile.effectiveSequence()
        if (sequence.isEmpty()) {
            showToast(getString(R.string.empty_text_warning))
            return
        }

        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val initialNode = resolveTargetNode(allowFallbackUnfocused = true)
        val exactSpeed = profile.speedCps.coerceIn(1, FloatingButtonProfile.MAX_SPEED_VALUE)
        val speedUnit = profile.speedUnit
        val runOnce = profile.writeMode == ButtonWriteMode.SERIES
        val cursor = SequenceCursor(
            sequence = sequence,
            separatorToken = profile.separator.token,
            speedUnit = speedUnit,
            runOnce = runOnce
        )

        _activeButtonId.value = profile.id
        _isHoldMode.value = !runOnce
        _lastError.value = null
        _liveMeasuredCps.value = 0.0

        val baseExisting = if (initialNode != null && profile.appendMode) {
            val isHint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching { initialNode.isShowingHintText }.getOrDefault(false)
            } else {
                false
            }
            if (isHint) "" else runCatching { initialNode.text?.toString().orEmpty() }.getOrDefault("")
        } else {
            ""
        }

        val buffer = StringBuilder(baseExisting.coerceAtMostLength(MAX_SET_TEXT_CHARS))
        var usePasteFallback = baseExisting.length >= MAX_SET_TEXT_CHARS
        var totalInsertedChars = 0L
        var activeNode: AccessibilityNodeInfo? = initialNode
        var lastNodeLookupNanos = System.nanoTime()
        var copiedFallbackOnce = false

        // Immediate zero-latency first write only if a live node is already present.
        if (initialNode != null) {
            val firstCount = when (speedUnit) {
                SpeedUnit.WORDS_PER_SEC -> 1
                SpeedUnit.CHARS_PER_SEC -> if (exactSpeed >= 60) (exactSpeed / 60).coerceAtLeast(1) else 1
            }
            val firstChunk = cursor.peekNext(firstCount, MAX_PASTE_BATCH_CHARS)
            if (firstChunk != null) {
                val ok = injectChunk(
                    clipboard = clipboard,
                    node = initialNode,
                    chunk = firstChunk.text,
                    buffer = buffer,
                    usePaste = usePasteFallback
                )
                if (ok.success) {
                    usePasteFallback = ok.usePasteNow
                    cursor.commit(firstChunk)
                    totalInsertedChars += firstChunk.text.length
                } else {
                    usePasteFallback = true
                }
            }
        } else {
            copySilent(clipboard, profile.buildRepeatedPayload())
            copiedFallbackOnce = true
        }

        val stepIntervalNanos = (1_000_000_000.0 / exactSpeed.toDouble()).toLong().coerceAtLeast(500_000L)

        activeJob = serviceScope.launch {
            var activeTypingNanos = 0L
            var peakCps = 0.0
            var carry = 0.0
            var lastTickNanos = System.nanoTime()
            var lastCpsEmitNanos = lastTickNanos
            var consecutiveFailures = 0
            var nextStepDeadlineNanos = lastTickNanos + stepIntervalNanos

            try {
                if (runOnce && cursor.isFinished()) {
                    if (profile.pressEnterAfter && totalInsertedChars > 0L && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        val target = activeNode ?: resolveTargetNode(allowFallbackUnfocused = false)
                        target?.let { node ->
                            runCatching {
                                node.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
                            }
                        }
                    }
                    return@launch
                }

                while (isActive && !cursor.isFinished()) {
                    val waitMs = if (runOnce && speedUnit == SpeedUnit.WORDS_PER_SEC) {
                        val remainingNanos = nextStepDeadlineNanos - System.nanoTime()
                        if (remainingNanos > 0L) (remainingNanos / 1_000_000L).coerceIn(1L, 1000L) else 1L
                    } else {
                        when {
                            speedUnit == SpeedUnit.WORDS_PER_SEC && exactSpeed <= 20 ->
                                max(20L, (1000L / exactSpeed).coerceAtMost(250L))
                            speedUnit == SpeedUnit.CHARS_PER_SEC && exactSpeed <= 25 ->
                                max(20L, (1000L / exactSpeed).coerceAtMost(250L))
                            // Slightly calmer frame rate for Accessibility IPC prevents Binder freeze
                            else -> 28L
                        }
                    }

                    delay(waitMs)
                    if (!isActive || cursor.isFinished()) break

                    val nowNanos = System.nanoTime()
                    val emitCount = if (runOnce && speedUnit == SpeedUnit.WORDS_PER_SEC) {
                        if (nowNanos < nextStepDeadlineNanos) continue
                        1
                    } else {
                        val deltaNanos = (nowNanos - lastTickNanos).coerceAtLeast(1_000_000L)
                        lastTickNanos = nowNanos
                        activeTypingNanos += deltaNanos
                        carry += exactSpeed * (deltaNanos / 1_000_000_000.0)
                        val ready = carry.toInt()
                        if (ready <= 0) continue
                        ready
                    }

                    // Cache activeNode for 250ms to eliminate expensive recursive tree scans every frame.
                    val needsRefresh = activeNode == null ||
                        (nowNanos - lastNodeLookupNanos >= NODE_REFRESH_INTERVAL_NANOS)
                    if (needsRefresh) {
                        lastNodeLookupNanos = nowNanos
                        val refreshedAlive = activeNode?.let {
                            runCatching { it.refresh() }.getOrDefault(false)
                        } ?: false
                        val resolved = resolveTargetNode(allowFallbackUnfocused = true)
                        activeNode = resolved ?: if (refreshedAlive) activeNode else null
                    }

                    val liveNode = activeNode
                    if (liveNode == null) {
                        consecutiveFailures += 1
                        if (!copiedFallbackOnce) {
                            copySilent(clipboard, profile.buildRepeatedPayload())
                            copiedFallbackOnce = true
                        }
                        if (runOnce && consecutiveFailures >= MAX_SERIES_WAIT_TICKS) break
                        continue
                    }

                    val maxChunkChars = if (usePasteFallback) MAX_PASTE_BATCH_CHARS else {
                        (MAX_SET_TEXT_CHARS - buffer.length).coerceAtLeast(MAX_PASTE_BATCH_CHARS)
                    }
                    val cappedCount = when (speedUnit) {
                        SpeedUnit.WORDS_PER_SEC -> emitCount.coerceAtMost(MAX_WORDS_PER_FRAME)
                        SpeedUnit.CHARS_PER_SEC -> emitCount.coerceAtMost(maxChunkChars)
                    }

                    val pending = cursor.peekNext(cappedCount, maxChunkChars) ?: break
                    val result = injectChunk(
                        clipboard = clipboard,
                        node = liveNode,
                        chunk = pending.text,
                        buffer = buffer,
                        usePaste = usePasteFallback
                    )
                    usePasteFallback = result.usePasteNow

                    if (!result.success) {
                        consecutiveFailures += 1
                        // Invalidate cached node immediately so next retry locates the fresh target.
                        activeNode = null
                        lastNodeLookupNanos = 0L
                        // Cursor is NOT committed, so the exact failed step (including the LAST step) is retried!
                        if (runOnce && consecutiveFailures >= MAX_SERIES_RETRIES) break
                        continue
                    }

                    consecutiveFailures = 0
                    cursor.commit(pending)
                    totalInsertedChars += pending.text.length

                    if (runOnce && speedUnit == SpeedUnit.WORDS_PER_SEC) {
                        activeTypingNanos += stepIntervalNanos
                        nextStepDeadlineNanos = System.nanoTime() + stepIntervalNanos
                    } else {
                        carry = (carry - emitCount).coerceAtLeast(0.0)
                    }

                    if (nowNanos - lastCpsEmitNanos >= CPS_EMIT_INTERVAL_NANOS) {
                        lastCpsEmitNanos = nowNanos
                        val seconds = activeTypingNanos / 1_000_000_000.0
                        if (seconds > 0.01) {
                            val measured = totalInsertedChars / seconds
                            _liveMeasuredCps.value = measured
                            if (measured > peakCps) peakCps = measured
                        }
                    }
                }

                if (profile.pressEnterAfter && totalInsertedChars > 0L && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val target = activeNode ?: resolveTargetNode(allowFallbackUnfocused = false)
                    target?.let { node ->
                        runCatching {
                            node.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
                        }
                    }
                }
            } catch (_: CancellationException) {
                // Expected immediately on finger release or explicit stop.
            } finally {
                if (totalInsertedChars > 0L) {
                    val app = application as? FloatingAutoWriterApp
                    val finalChars = totalInsertedChars
                    val finalPeak = peakCps
                    serviceScope.launch(Dispatchers.IO) {
                        app?.container?.settingsRepository?.recordWriteSession(finalChars, finalPeak)
                    }
                }
                _activeButtonId.value = null
                _isHoldMode.value = false
                _liveMeasuredCps.value = 0.0
            }
        }
    }

    private data class InjectOutcome(val success: Boolean, val usePasteNow: Boolean)

    private fun injectChunk(
        clipboard: ClipboardManager,
        node: AccessibilityNodeInfo,
        chunk: String,
        buffer: StringBuilder,
        usePaste: Boolean
    ): InjectOutcome {
        // Switch automatically to delta-only ACTION_PASTE once text gets large to eliminate Binder lag!
        if (usePaste || buffer.length + chunk.length > MAX_SET_TEXT_CHARS) {
            val pasted = applyPaste(clipboard, node, chunk)
            return InjectOutcome(success = pasted, usePasteNow = true)
        }
        val candidate = buffer.toString() + chunk
        val setOk = applySetText(node, candidate)
        return if (setOk) {
            buffer.append(chunk)
            InjectOutcome(success = true, usePasteNow = false)
        } else {
            // Do NOT append to buffer on failure — try delta paste cleanly.
            val pasted = applyPaste(clipboard, node, chunk)
            InjectOutcome(success = pasted, usePasteNow = true)
        }
    }

    fun stopTypingNow(onlyButtonId: String? = null) {
        if (onlyButtonId != null && _activeButtonId.value != onlyButtonId) return
        val job = activeJob
        activeJob = null
        if (job?.isActive == true) {
            job.cancel()
        }
        _activeButtonId.value = null
        _isHoldMode.value = false
        _liveMeasuredCps.value = 0.0
    }

    private fun applySetText(node: AccessibilityNodeInfo, fullText: String): Boolean {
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

    private fun applyPaste(
        clipboard: ClipboardManager,
        node: AccessibilityNodeInfo,
        chunk: String
    ): Boolean {
        return try {
            clipboard.setPrimaryClip(ClipData.newPlainText("FAW", chunk))
            node.performAction(AccessibilityNodeInfo.ACTION_PASTE)
        } catch (_: Exception) {
            false
        }
    }

    private fun copySilent(clipboard: ClipboardManager, text: String) {
        if (text.isNotEmpty()) {
            runCatching { clipboard.setPrimaryClip(ClipData.newPlainText("FAW", text)) }
        }
    }

    private fun isTextTargetCandidate(node: AccessibilityNodeInfo): Boolean {
        if (node.isEditable) return true
        val actions = runCatching { node.actionList }.getOrDefault(emptyList())
        return actions.any {
            it.id == AccessibilityNodeInfo.ACTION_SET_TEXT ||
                it.id == AccessibilityNodeInfo.ACTION_PASTE
        }
    }

    private fun resolveTargetNode(allowFallbackUnfocused: Boolean): AccessibilityNodeInfo? {
        runCatching {
            rootInActiveWindow?.let { root ->
                if (root.packageName?.toString() != packageName) {
                    root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.let {
                        if (isTextTargetCandidate(it) || allowFallbackUnfocused) return it
                    }
                    root.findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY)?.let {
                        if (isTextTargetCandidate(it)) return it
                    }
                    findCandidateNode(root, requireFocused = true, depth = 0)?.let { return it }
                }
            }
        }

        runCatching {
            windows?.forEach { window ->
                val root = window.root ?: return@forEach
                if (root.packageName?.toString() == packageName) return@forEach
                root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.let {
                    if (isTextTargetCandidate(it) || allowFallbackUnfocused) return it
                }
                findCandidateNode(root, requireFocused = true, depth = 0)?.let { return it }
            }
        }

        lastTargetNode?.let { cached ->
            val alive = runCatching { cached.refresh() && cached.isVisibleToUser }.getOrDefault(false)
            if (alive) return cached else lastTargetNode = null
        }

        if (allowFallbackUnfocused) {
            runCatching {
                rootInActiveWindow?.let { root ->
                    if (root.packageName?.toString() != packageName) {
                        findCandidateNode(root, requireFocused = false, depth = 0)?.let { return it }
                    }
                }
            }
        }
        return null
    }

    private fun findCandidateNode(
        node: AccessibilityNodeInfo?,
        requireFocused: Boolean,
        depth: Int
    ): AccessibilityNodeInfo? {
        if (node == null || depth > MAX_TREE_DEPTH) return null
        val candidate = isTextTargetCandidate(node)
        if (candidate && (!requireFocused || node.isFocused)) return node
        val count = node.childCount.coerceAtMost(MAX_CHILDREN_SCAN)
        for (i in 0 until count) {
            val child = node.getChild(i) ?: continue
            findCandidateNode(child, requireFocused, depth + 1)?.let { return it }
        }
        return null
    }

    private fun String.coerceAtMostLength(maxLen: Int): String =
        if (length <= maxLen) this else substring(length - maxLen)

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    companion object {
        // Keep full ACTION_SET_TEXT payloads compact; switch automatically to delta ACTION_PASTE above this!
        private const val MAX_SET_TEXT_CHARS = 4_000
        private const val MAX_PASTE_BATCH_CHARS = 600
        private const val MAX_WORDS_PER_FRAME = 60
        private const val MAX_SERIES_RETRIES = 24
        private const val MAX_SERIES_WAIT_TICKS = 35
        private const val NODE_REFRESH_INTERVAL_NANOS = 250_000_000L
        private const val CPS_EMIT_INTERVAL_NANOS = 120_000_000L
        private const val MAX_TREE_DEPTH = 14
        private const val MAX_CHILDREN_SCAN = 48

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

        fun hasEditableTarget(): Boolean {
            val service = instance ?: return false
            return service.resolveTargetNode(allowFallbackUnfocused = false) != null
        }

        fun triggerContinuousHold(profile: FloatingButtonProfile): Boolean {
            val service = instance ?: return false
            service.startContinuousHold(profile)
            return true
        }

        fun stopAll(onlyButtonId: String? = null) {
            instance?.stopTypingNow(onlyButtonId)
        }
    }
}
