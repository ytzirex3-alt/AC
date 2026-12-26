package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
 * Ultra-responsive floating-keyboard AccessibilityService.
 *
 * Fires synchronously on ACTION_DOWN and blasts text continuously until finger release.
 * Targets ANY active/focused/text-capable node (does not strictly require isEditable),
 * automatically falling back from direct ACTION_SET_TEXT to ACTION_PASTE so it works
 * across standard EditTexts, WebViews, custom game chats, and cross-platform inputs.
 */
class AutoWriterAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var lastTargetNode: AccessibilityNodeInfo? = null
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
            AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED,
            AccessibilityEvent.TYPE_VIEW_CLICKED -> {
                val source = event.source
                if (source != null && isTextTargetCandidate(source)) {
                    lastTargetNode = source
                }
            }
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> {
                resolveTargetNode(allowFallbackUnfocused = false)?.let { node ->
                    lastTargetNode = node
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
        lastTargetNode = null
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
        val targetNode = resolveTargetNode(allowFallbackUnfocused = true)
        val exactSpeed = profile.speedCps.coerceIn(1, FloatingButtonProfile.MAX_SPEED_VALUE)
        val sepToken = profile.separator.token
        val speedUnit = profile.speedUnit
        val runOnce = profile.writeMode == com.example.data.ButtonWriteMode.SERIES
        val rotatingStream = buildString {
            sequence.forEachIndexed { idx, item ->
                if (idx > 0 && sepToken.isNotEmpty()) append(sepToken)
                append(item)
            }
            if (!runOnce && sepToken.isNotEmpty()) append(sepToken)
        }.ifEmpty { sequence.first() }

        _activeButtonId.value = profile.id
        _isHoldMode.value = true
        _lastError.value = null
        _liveMeasuredCps.value = 0.0

        // Fire the very first burst immediately without waiting for any delay or coroutine tick.
        val baseExisting = if (targetNode != null && profile.appendMode) {
            val isHint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching { targetNode.isShowingHintText }.getOrDefault(false)
            } else {
                false
            }
            if (isHint) "" else runCatching { targetNode.text?.toString().orEmpty() }.getOrDefault("")
        } else {
            ""
        }

        val buffer = StringBuilder(baseExisting)
        var firstUnit = true
        var seqCursor = 0
        var charCursor = 0
        var finishedOnce = false
        val immediateChunk = when (speedUnit) {
            SpeedUnit.WORDS_PER_SEC -> {
                val step = sequence[seqCursor]
                seqCursor += 1
                if (!runOnce) seqCursor %= sequence.size
                firstUnit = false
                if (runOnce && seqCursor >= sequence.size) finishedOnce = true
                step
            }
            SpeedUnit.CHARS_PER_SEC -> {
                val firstLen = if (exactSpeed >= 60) {
                    (exactSpeed / 60).coerceAtLeast(1).coerceAtMost(rotatingStream.length)
                } else {
                    1
                }
                charCursor = if (runOnce) firstLen else firstLen % rotatingStream.length
                if (runOnce && charCursor >= rotatingStream.length) finishedOnce = true
                rotatingStream.substring(0, firstLen)
            }
        }

        var usePasteFallback = false
        var totalInsertedChars = 0
        var activeNode: AccessibilityNodeInfo? = targetNode
        var copiedFallbackOnce = false

        if (targetNode != null) {
            buffer.append(immediateChunk)
            val setOk = applySetText(targetNode, buffer.toString())
            if (setOk) {
                totalInsertedChars += immediateChunk.length
            } else {
                // Automatic floating-keyboard fallback via ACTION_PASTE for custom/non-editable fields.
                usePasteFallback = true
                if (applyPaste(clipboard, targetNode, immediateChunk)) {
                    totalInsertedChars += immediateChunk.length
                } else {
                    copySilent(clipboard, profile.buildRepeatedPayload())
                    copiedFallbackOnce = true
                }
            }
            if (finishedOnce) {
                _activeButtonId.value = null
                _isHoldMode.value = false
                _liveMeasuredCps.value = 0.0
                return
            }
        } else {
            // Prepare clipboard silently, then keep the hold loop armed until a target appears or finger lifts.
            copySilent(clipboard, profile.buildRepeatedPayload())
            copiedFallbackOnce = true
        }

        activeJob = serviceScope.launch {
            var activeTypingNanos = 0L
            var peakCps = 0.0
            var carry = 0.0
            var lastTickNanos = System.nanoTime()

            try {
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

                    if (!usePasteFallback && buffer.length >= MAX_BUFFER_CHARS) {
                        showToast(getString(R.string.a11y_buffer_limit_toast))
                        break
                    }

                    val batch = StringBuilder()
                    when (speedUnit) {
                        SpeedUnit.WORDS_PER_SEC -> {
                            val safeWords = emitCount.coerceAtMost(MAX_WORDS_PER_FRAME)
                            repeat(safeWords) {
                                if (runOnce && seqCursor >= sequence.size) return@repeat
                                val nextStep = sequence[seqCursor]
                                if (!usePasteFallback && buffer.length + batch.length + sepToken.length + nextStep.length > MAX_BUFFER_CHARS) {
                                    return@repeat
                                }
                                if (!firstUnit && sepToken.isNotEmpty()) {
                                    batch.append(sepToken)
                                }
                                firstUnit = false
                                batch.append(nextStep)
                                seqCursor += 1
                                if (!runOnce) {
                                    seqCursor %= sequence.size
                                }
                            }
                        }

                        SpeedUnit.CHARS_PER_SEC -> {
                            val maxRoom = if (usePasteFallback) 500 else (MAX_BUFFER_CHARS - buffer.length)
                            val rem = if (runOnce) (rotatingStream.length - charCursor).coerceAtLeast(0) else maxRoom
                            val safeChars = emitCount.coerceAtMost(minOf(maxRoom, rem).coerceAtLeast(0))
                            repeat(safeChars) {
                                batch.append(rotatingStream[charCursor])
                                charCursor += 1
                                if (!runOnce) {
                                    charCursor %= rotatingStream.length
                                }
                            }
                        }
                    }

                    if (batch.isEmpty()) {
                        if (runOnce && ((speedUnit == SpeedUnit.WORDS_PER_SEC && seqCursor >= sequence.size) ||
                                (speedUnit == SpeedUnit.CHARS_PER_SEC && charCursor >= rotatingStream.length))
                        ) {
                            break
                        }
                        continue
                    }
                    val liveNode = resolveTargetNode(allowFallbackUnfocused = true) ?: activeNode
                    if (liveNode == null) {
                        if (!copiedFallbackOnce) {
                            copySilent(clipboard, profile.buildRepeatedPayload())
                            copiedFallbackOnce = true
                        }
                        continue
                    }
                    activeNode = liveNode

                    val injected = if (usePasteFallback) {
                        applyPaste(clipboard, liveNode, batch.toString())
                    } else {
                        buffer.append(batch)
                        if (applySetText(liveNode, buffer.toString())) {
                            true
                        } else {
                            usePasteFallback = true
                            applyPaste(clipboard, liveNode, batch.toString())
                        }
                    }

                    if (!injected) continue
                    totalInsertedChars += batch.length

                    val seconds = activeTypingNanos / 1_000_000_000.0
                    if (seconds > 0.01) {
                        val measured = totalInsertedChars / seconds
                        _liveMeasuredCps.value = measured
                        if (measured > peakCps) peakCps = measured
                    }

                    if (runOnce && ((speedUnit == SpeedUnit.WORDS_PER_SEC && seqCursor >= sequence.size) ||
                            (speedUnit == SpeedUnit.CHARS_PER_SEC && charCursor >= rotatingStream.length))
                    ) {
                        break
                    }
                }
            } catch (_: CancellationException) {
                // Expected immediately on finger release.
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
        // 1. Direct input focus in active window
        runCatching {
            rootInActiveWindow?.let { root ->
                if (root.packageName?.toString() != packageName) {
                    root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.let {
                        if (isTextTargetCandidate(it) || allowFallbackUnfocused) return it
                    }
                    root.findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY)?.let {
                        if (isTextTargetCandidate(it)) return it
                    }
                    findCandidateNode(root, requireFocused = true)?.let { return it }
                }
            }
        }

        // 2. Scan all interactive windows (split-screen, game chat overlays, dialogs)
        runCatching {
            windows?.forEach { window ->
                val root = window.root ?: return@forEach
                if (root.packageName?.toString() == packageName) return@forEach
                root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.let {
                    if (isTextTargetCandidate(it) || allowFallbackUnfocused) return it
                }
                findCandidateNode(root, requireFocused = true)?.let { return it }
            }
        }

        // 3. Cached last focused target
        lastTargetNode?.let { cached ->
            val alive = runCatching { cached.refresh() }.getOrDefault(false)
            if (alive) return cached
        }

        // 4. Unfocused text-capable candidate fallback (feels like a floating keyboard!)
        if (allowFallbackUnfocused) {
            runCatching {
                rootInActiveWindow?.let { root ->
                    if (root.packageName?.toString() != packageName) {
                        findCandidateNode(root, requireFocused = false)?.let { return it }
                    }
                }
            }
        }
        return null
    }

    private fun findCandidateNode(
        node: AccessibilityNodeInfo?,
        requireFocused: Boolean
    ): AccessibilityNodeInfo? {
        if (node == null) return null
        val candidate = isTextTargetCandidate(node)
        if (candidate && (!requireFocused || node.isFocused)) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            findCandidateNode(child, requireFocused)?.let { return it }
        }
        return null
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    companion object {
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

        fun stopAll(onlyButtonId: String? = null) {
            instance?.stopTypingNow(onlyButtonId)
        }
    }
}
