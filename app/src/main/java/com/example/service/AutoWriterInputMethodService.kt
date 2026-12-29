package com.example.service

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.example.FloatingAutoWriterApp
import com.example.R
import com.example.data.ButtonWriteMode
import com.example.data.FloatingButtonProfile
import com.example.data.RepeatSeparator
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
 * Key Mapper-style lightweight companion InputMethodService (background keyboard & game key sender).
 *
 * Game-grade KeyEvent capabilities:
 * - Synthesizes genuine [android.view.InputDevice.SOURCE_KEYBOARD] KeyEvents with Linux evdev
 *   scanCodes and touch-safe flags ([GameKeyMapper]) so games and keybind screens recognize them.
 * - Uses a real non-zero ACTION_DOWN -> hold -> ACTION_UP pulse so 30-60 FPS game loops never
 *   drop zero-width presses.
 * - Always releases every held key on stop/cancel so no key ever gets stuck pressed down.
 * - Strips accidental SPACE separator between repeats in game key mode so spamming "1" does NOT
 *   trigger unwanted JUMP (Space) actions in Minecraft and similar games.
 * - Keeps fast commitText() injection for normal text fields and Arabic/Unicode input.
 */
class AutoWriterInputMethodService : InputMethodService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var activeJob: Job? = null
    private var finishGraceJob: Job? = null
    private var currentButtonId: String? = null
    private var currentRunIsSeries: Boolean = false
    private var statusTextView: TextView? = null
    private var lastBarActive: Boolean? = null
    private var readyLabel: String = ""
    private var writingLabel: String = ""
    private var isNullInputType: Boolean = true
    private var lastNoChannelToastMs: Long = 0L

    private val keyCharMap: KeyCharacterMap by lazy {
        KeyCharacterMap.load(KeyCharacterMap.VIRTUAL_KEYBOARD)
    }

    override fun onCreate() {
        super.onCreate()
        readyLabel = getString(R.string.ime_bar_ready)
        writingLabel = getString(R.string.ime_bar_writing)
        instance = this
        _isConnected.value = true
    }

    override fun onDestroy() {
        stopTypingNow()
        if (instance === this) {
            instance = null
        }
        _isConnected.value = false
        _hasActiveConnection.value = false
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onEvaluateInputViewShown(): Boolean {
        // Keep the slim keyboard bar hidden during fullscreen TYPE_NULL games so it never blocks controls.
        return !isNullInputType && super.onEvaluateInputViewShown()
    }

    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        finishGraceJob?.cancel()
        finishGraceJob = null
        isNullInputType = attribute == null || attribute.inputType == 0
        val hasIc = currentInputConnection != null
        _hasActiveConnection.value = hasIc
        updateBarStatus(active = currentButtonId != null && hasIc)
    }

    override fun onStartInputView(editorInfo: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(editorInfo, restarting)
        finishGraceJob?.cancel()
        finishGraceJob = null
        isNullInputType = editorInfo == null || editorInfo.inputType == 0
        val hasIc = currentInputConnection != null
        _hasActiveConnection.value = hasIc
        updateBarStatus(active = currentButtonId != null && hasIc)
    }

    override fun onFinishInput() {
        isNullInputType = true
        _hasActiveConnection.value = false
        if (currentButtonId != null && !currentRunIsSeries) {
            // Brief grace window prevents game frame/window refreshes from killing an active hold.
            finishGraceJob?.cancel()
            finishGraceJob = serviceScope.launch {
                delay(FINISH_INPUT_GRACE_MS)
                if (currentInputConnection == null && currentButtonId != null && !currentRunIsSeries) {
                    stopTypingNow()
                }
            }
        } else {
            updateBarStatus(active = false)
        }
        super.onFinishInput()
    }

    override fun onCreateInputView(): View {
        val barHeightPx = dp(40)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(4), dp(12), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                barHeightPx
            )
            background = GradientDrawable().apply {
                setColor(COLOR_BG_DARK)
                setStroke(dp(1), COLOR_BORDER_GREEN)
            }
        }

        val status = TextView(this).apply {
            text = readyLabel
            setTextColor(COLOR_READY_GREEN)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        statusTextView = status
        lastBarActive = false

        val switchBtn = TextView(this).apply {
            text = getString(R.string.ime_bar_switch_kb)
            setTextColor(COLOR_TEXT_PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(6), dp(12), dp(6))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(3).toFloat()
                setColor(COLOR_SURFACE)
                setStroke(dp(1), COLOR_BORDER_MUTED)
            }
            setOnClickListener {
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.showInputMethodPicker()
            }
        }

        val hideBtn = TextView(this).apply {
            text = getString(R.string.ime_bar_hide)
            setTextColor(COLOR_TEXT_MUTED)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(6), dp(10), dp(6))
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(8) }
            layoutParams = lp
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(3).toFloat()
                setColor(COLOR_SURFACE)
            }
            setOnClickListener { requestHideSelf(0) }
        }

        root.addView(status)
        root.addView(switchBtn)
        root.addView(hideBtn)
        return root
    }

    override fun onComputeInsets(outInsets: Insets?) {
        super.onComputeInsets(outInsets)
        if (outInsets != null) {
            outInsets.contentTopInsets = outInsets.visibleTopInsets
            outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_VISIBLE
        }
    }

    fun startContinuousHold(
        profile: FloatingButtonProfile,
        allowWaiting: Boolean = false
    ): Boolean {
        stopTypingNow()

        val sequence = profile.effectiveSequence()
        if (sequence.isEmpty()) {
            Toast.makeText(this, getString(R.string.empty_text_warning), Toast.LENGTH_SHORT).show()
            return true
        }

        val initialIc = currentInputConnection
        if (initialIc == null && !allowWaiting) {
            return false
        }

        val runOnce = profile.writeMode == ButtonWriteMode.SERIES
        val exactSpeed = profile.speedCps.coerceIn(1, FloatingButtonProfile.MAX_SPEED_VALUE)
        val speedUnit = profile.speedUnit
        val gameKeyMode = isNullInputType && sequence.all { GameKeyMapper.canEncodeAsKeyEvents(it) }

        // In game key mode (e.g. Minecraft attack bound to "1"), never send accidental SPACE (JUMP)
        // between repeats when the user kept the default SPACE separator.
        val effectiveSeparator = if (gameKeyMode && profile.separator == RepeatSeparator.SPACE) {
            ""
        } else {
            profile.separator.token
        }

        val cursor = SequenceCursor(
            sequence = sequence,
            separatorToken = effectiveSeparator,
            speedUnit = speedUnit,
            runOnce = runOnce
        )

        currentButtonId = profile.id
        currentRunIsSeries = runOnce
        _activeButtonId.value = profile.id
        _isHoldMode.value = !runOnce
        _liveMeasuredCps.value = 0.0
        updateBarStatus(active = initialIc != null)

        val stepIntervalMs = (1000L / exactSpeed).coerceAtLeast(1L)
        val stepIntervalNanos = (1_000_000_000.0 / exactSpeed.toDouble()).toLong().coerceAtLeast(500_000L)
        val holdMs = GameKeyMapper.recommendedHoldMs(stepIntervalMs)

        activeJob = serviceScope.launch {
            var totalInsertedChars = 0L
            var activeTypingNanos = 0L
            var peakCps = 0.0
            var carry = 0.0
            var lastTickNanos = System.nanoTime()
            var lastCpsEmitNanos = lastTickNanos
            var consecutiveNullIc = 0
            var consecutiveFailures = 0
            var nextStepDeadlineNanos = lastTickNanos

            // Track held keys so cancellation/release ALWAYS dispatches ACTION_UP (zero stuck keys).
            val heldKeys = ArrayList<Pair<Int, Long>>(4)

            try {
                if (gameKeyMode) {
                    // Genuine KeyEvent DOWN -> hold -> UP loop for games & keybind screens!
                    while (isActive && !cursor.isFinished()) {
                        val ic = currentInputConnection
                        if (ic == null) {
                            consecutiveNullIc += 1
                            updateBarStatus(active = false)
                            if (runOnce && consecutiveNullIc >= MAX_SERIES_WAIT_TICKS) {
                                break
                            }
                            if (!runOnce && consecutiveNullIc >= MAX_HOLD_NO_CHANNEL_TICKS) {
                                notifyNoGameChannelOnce()
                                break
                            }
                            delay(WAIT_FOR_IC_MS)
                            continue
                        }

                        consecutiveNullIc = 0
                        updateBarStatus(active = true)

                        val pending = cursor.peekNext(1, MAX_KEY_EVENT_CHARS) ?: break
                        val keySpecs = pending.text.mapNotNull { ch ->
                            GameKeyMapper.resolveKeySpec(ch, keyCharMap)
                        }
                        if (keySpecs.isEmpty()) {
                            cursor.commit(pending)
                            continue
                        }

                        val pulseOk = sendKeySpecsPulse(
                            ic = ic,
                            specs = keySpecs,
                            holdMs = holdMs,
                            heldKeys = heldKeys
                        )
                        if (!pulseOk) {
                            consecutiveFailures += 1
                            if (runOnce && consecutiveFailures >= MAX_SERIES_RETRIES) break
                            delay(16L)
                            continue
                        }

                        consecutiveFailures = 0
                        cursor.commit(pending)
                        totalInsertedChars += pending.text.length

                        val nowNanos = System.nanoTime()
                        activeTypingNanos += (nowNanos - lastTickNanos).coerceAtLeast(1_000_000L)
                        lastTickNanos = nowNanos
                        if (nowNanos - lastCpsEmitNanos >= CPS_EMIT_INTERVAL_NANOS) {
                            lastCpsEmitNanos = nowNanos
                            val seconds = activeTypingNanos / 1_000_000_000.0
                            if (seconds > 0.01) {
                                val measured = totalInsertedChars / seconds
                                _liveMeasuredCps.value = measured
                                if (measured > peakCps) peakCps = measured
                            }
                        }

                        if (!cursor.isFinished()) {
                            nextStepDeadlineNanos += stepIntervalNanos
                            val remainingMs = ((nextStepDeadlineNanos - System.nanoTime()) / 1_000_000L)
                            if (remainingMs > 0L) {
                                delay(remainingMs.coerceAtMost(1000L))
                            } else {
                                nextStepDeadlineNanos = System.nanoTime()
                                delay(MIN_GAME_GAP_MS)
                            }
                        }
                    }

                    if (profile.pressEnterAfter && currentInputConnection != null && totalInsertedChars > 0L) {
                        delay(ENTER_SETTLE_DELAY_MS)
                        currentInputConnection?.let { ic ->
                            sendKeySpecsPulse(
                                ic = ic,
                                specs = listOf(GameKeyMapper.KeySpec(KeyEvent.KEYCODE_ENTER)),
                                holdMs = 16L,
                                heldKeys = heldKeys
                            )
                        }
                    }
                    return@launch
                }

                // Standard text-field / Arabic / Unicode high-speed commitText path
                if (initialIc != null) {
                    val firstCount = when (speedUnit) {
                        SpeedUnit.WORDS_PER_SEC -> 1
                        SpeedUnit.CHARS_PER_SEC -> if (exactSpeed >= 60) (exactSpeed / 60).coerceAtLeast(1) else 1
                    }
                    val firstChunk = cursor.peekNext(firstCount, MAX_CHARS_PER_FRAME)
                    if (firstChunk != null) {
                        val ok = injectViaConnection(initialIc, firstChunk.text) ||
                            sendTextAsKeyEventsImmediate(initialIc, firstChunk.text)
                        if (ok) {
                            cursor.commit(firstChunk)
                            totalInsertedChars += firstChunk.text.length
                        }
                    }
                }

                nextStepDeadlineNanos = System.nanoTime() + stepIntervalNanos
                lastTickNanos = System.nanoTime()

                while (isActive && !cursor.isFinished()) {
                    val waitMs = if (runOnce && speedUnit == SpeedUnit.WORDS_PER_SEC) {
                        val remainingNanos = nextStepDeadlineNanos - System.nanoTime()
                        if (remainingNanos > 0L) (remainingNanos / 1_000_000L).coerceIn(1L, 1000L) else 1L
                    } else {
                        when {
                            speedUnit == SpeedUnit.WORDS_PER_SEC && exactSpeed <= 20 ->
                                max(16L, (1000L / exactSpeed).coerceAtMost(250L))
                            speedUnit == SpeedUnit.CHARS_PER_SEC && exactSpeed <= 25 ->
                                max(16L, (1000L / exactSpeed).coerceAtMost(250L))
                            else -> 16L
                        }
                    }

                    delay(waitMs)
                    if (!isActive || cursor.isFinished()) break

                    val ic = currentInputConnection
                    if (ic == null) {
                        consecutiveNullIc += 1
                        if (runOnce && consecutiveNullIc >= MAX_SERIES_WAIT_TICKS) break
                        lastTickNanos = System.nanoTime()
                        updateBarStatus(active = false)
                        continue
                    }

                    consecutiveNullIc = 0
                    updateBarStatus(active = true)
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

                    val cappedCount = when (speedUnit) {
                        SpeedUnit.WORDS_PER_SEC -> emitCount.coerceAtMost(MAX_WORDS_PER_FRAME)
                        SpeedUnit.CHARS_PER_SEC -> emitCount.coerceAtMost(MAX_CHARS_PER_FRAME)
                    }

                    val pending = cursor.peekNext(cappedCount, MAX_CHARS_PER_FRAME) ?: break
                    val ok = injectViaConnection(ic, pending.text) ||
                        sendTextAsKeyEventsImmediate(ic, pending.text)
                    if (!ok) {
                        consecutiveFailures += 1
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

                if (profile.pressEnterAfter && currentInputConnection != null && totalInsertedChars > 0L) {
                    delay(ENTER_SETTLE_DELAY_MS)
                    performSubmitAction(currentInputConnection)
                }
            } catch (_: CancellationException) {
                // Expected immediately on finger release or explicit stop.
            } finally {
                // Always release any key left in ACTION_DOWN state so games never see a stuck key.
                releaseHeldKeys(heldKeys)

                if (totalInsertedChars > 0L) {
                    val app = application as? FloatingAutoWriterApp
                    val finalChars = totalInsertedChars
                    val finalPeak = peakCps
                    serviceScope.launch(Dispatchers.IO) {
                        app?.container?.settingsRepository?.recordWriteSession(finalChars, finalPeak)
                    }
                } else if (consecutiveNullIc > 0 && gameKeyMode) {
                    notifyNoGameChannelOnce()
                }
                resetActiveState()
            }
        }
        return true
    }

    private suspend fun sendKeySpecsPulse(
        ic: InputConnection,
        specs: List<GameKeyMapper.KeySpec>,
        holdMs: Long,
        heldKeys: MutableList<Pair<Int, Long>>
    ): Boolean {
        if (specs.isEmpty()) return false
        val perKeyHoldMs = if (specs.size == 1) holdMs else (holdMs / specs.size).coerceAtLeast(6L)
        var anySent = false
        for (spec in specs) {
            val downTime = SystemClock.uptimeMillis()
            val downEvent = GameKeyMapper.buildKeyEvent(
                downTime = downTime,
                eventTime = downTime,
                action = KeyEvent.ACTION_DOWN,
                keyCode = spec.keyCode,
                metaState = spec.metaState
            )
            val sentDown = try {
                ic.sendKeyEvent(downEvent)
            } catch (_: Exception) {
                false
            }
            if (sentDown) {
                anySent = true
                heldKeys.add(spec.keyCode to downTime)
                delay(perKeyHoldMs)
                releaseHeldKeys(heldKeys)
            } else {
                // Fallback to InputMethodService's own sendDownUpKeyEvents helper
                val fallbackOk = runCatching {
                    sendDownUpKeyEvents(spec.keyCode)
                    true
                }.getOrDefault(false)
                if (fallbackOk) anySent = true
            }
        }
        return anySent
    }

    private fun performSubmitAction(ic: InputConnection?) {
        ic ?: return
        val editorAction = currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION)
            ?: EditorInfo.IME_ACTION_UNSPECIFIED
        val handledByAction = when (editorAction) {
            EditorInfo.IME_ACTION_SEND,
            EditorInfo.IME_ACTION_GO,
            EditorInfo.IME_ACTION_SEARCH,
            EditorInfo.IME_ACTION_DONE -> runCatching { ic.performEditorAction(editorAction) }.getOrDefault(false)
            else -> false
        }
        if (!handledByAction) {
            runCatching { sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER) }
        }
    }

    private fun releaseHeldKeys(heldKeys: MutableList<Pair<Int, Long>>) {
        if (heldKeys.isEmpty()) return
        val ic = currentInputConnection
        val copy = heldKeys.toList()
        heldKeys.clear()
        if (ic == null) return
        for ((keyCode, downTime) in copy) {
            val upTime = SystemClock.uptimeMillis().coerceAtLeast(downTime + 1L)
            val upEvent = GameKeyMapper.buildKeyEvent(
                downTime = downTime,
                eventTime = upTime,
                action = KeyEvent.ACTION_UP,
                keyCode = keyCode
            )
            runCatching { ic.sendKeyEvent(upEvent) }
        }
    }

    fun stopTypingNow(onlyButtonId: String? = null) {
        if (onlyButtonId != null && currentButtonId != onlyButtonId) return
        finishGraceJob?.cancel()
        finishGraceJob = null
        val job = activeJob
        activeJob = null
        if (job?.isActive == true) {
            job.cancel()
        }
        resetActiveState()
    }

    private fun resetActiveState() {
        currentButtonId = null
        currentRunIsSeries = false
        if (_activeButtonId.value != null) _activeButtonId.value = null
        if (_isHoldMode.value) _isHoldMode.value = false
        if (_liveMeasuredCps.value != 0.0) _liveMeasuredCps.value = 0.0
        updateBarStatus(active = false)
    }

    private fun injectViaConnection(ic: InputConnection, text: String): Boolean {
        return try {
            ic.commitText(text, 1)
        } catch (_: Exception) {
            false
        }
    }

    private fun sendTextAsKeyEventsImmediate(ic: InputConnection, text: String): Boolean {
        return try {
            var sent = false
            for (ch in text) {
                val spec = GameKeyMapper.resolveKeySpec(ch, keyCharMap) ?: continue
                val t = SystemClock.uptimeMillis()
                val down = GameKeyMapper.buildKeyEvent(t, t, KeyEvent.ACTION_DOWN, spec.keyCode, spec.metaState)
                val up = GameKeyMapper.buildKeyEvent(t, t + 1L, KeyEvent.ACTION_UP, spec.keyCode, spec.metaState)
                if (ic.sendKeyEvent(down)) {
                    ic.sendKeyEvent(up)
                    sent = true
                }
            }
            sent
        } catch (_: Exception) {
            false
        }
    }

    private fun notifyNoGameChannelOnce() {
        val now = SystemClock.uptimeMillis()
        if (now - lastNoChannelToastMs < NO_CHANNEL_TOAST_COOLDOWN_MS) return
        lastNoChannelToastMs = now
        Toast.makeText(this, getString(R.string.ime_no_game_channel_toast), Toast.LENGTH_SHORT).show()
    }

    private fun updateBarStatus(active: Boolean) {
        if (lastBarActive == active) return
        lastBarActive = active
        val tv = statusTextView ?: return
        tv.post {
            tv.text = if (active) writingLabel else readyLabel
            tv.setTextColor(if (active) COLOR_WRITING_GOLD else COLOR_READY_GREEN)
        }
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()

    companion object {
        private const val MAX_WORDS_PER_FRAME = 100
        private const val MAX_CHARS_PER_FRAME = 1000
        private const val MAX_KEY_EVENT_CHARS = 16
        private const val MAX_SERIES_RETRIES = 24
        private const val MAX_SERIES_WAIT_TICKS = 30
        private const val MAX_HOLD_NO_CHANNEL_TICKS = 30
        private const val WAIT_FOR_IC_MS = 20L
        private const val MIN_GAME_GAP_MS = 2L
        private const val ENTER_SETTLE_DELAY_MS = 22L
        private const val FINISH_INPUT_GRACE_MS = 220L
        private const val CPS_EMIT_INTERVAL_NANOS = 120_000_000L
        private const val NO_CHANNEL_TOAST_COOLDOWN_MS = 3500L

        private val COLOR_BG_DARK = Color.parseColor("#171615")
        private val COLOR_SURFACE = Color.parseColor("#262423")
        private val COLOR_BORDER_GREEN = Color.parseColor("#2A641C")
        private val COLOR_BORDER_MUTED = Color.parseColor("#5C5852")
        private val COLOR_READY_GREEN = Color.parseColor("#52A535")
        private val COLOR_WRITING_GOLD = Color.parseColor("#E6A71B")
        private val COLOR_TEXT_PRIMARY = Color.parseColor("#F5F3EE")
        private val COLOR_TEXT_MUTED = Color.parseColor("#B8B3AA")

        @Volatile
        private var instance: AutoWriterInputMethodService? = null

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _hasActiveConnection = MutableStateFlow(false)
        val hasActiveConnection: StateFlow<Boolean> = _hasActiveConnection.asStateFlow()

        private val _activeButtonId = MutableStateFlow<String?>(null)
        val activeButtonId: StateFlow<String?> = _activeButtonId.asStateFlow()

        private val _isHoldMode = MutableStateFlow(false)
        val isHoldMode: StateFlow<Boolean> = _isHoldMode.asStateFlow()

        private val _liveMeasuredCps = MutableStateFlow(0.0)
        val liveMeasuredCps: StateFlow<Double> = _liveMeasuredCps.asStateFlow()

        fun hasLiveInputConnection(): Boolean {
            val ime = instance ?: return false
            return ime.currentInputConnection != null
        }

        fun triggerContinuousHold(
            profile: FloatingButtonProfile,
            allowWaiting: Boolean = false
        ): Boolean {
            val ime = instance ?: return false
            return ime.startContinuousHold(profile, allowWaiting)
        }

        fun stopAll(onlyButtonId: String? = null) {
            instance?.stopTypingNow(onlyButtonId)
        }
    }
}
