package com.example.service

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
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
 * Key Mapper-style lightweight companion InputMethodService (background keyboard).
 *
 * Improvements:
 * - Uses [SequenceCursor] so transient refusals NEVER drop the last Series step.
 * - Uses exact deadline scheduling for Series steps so every step executes on time.
 * - Tracks real input-session lifecycle to avoid routing presses into a dead connection
 *   after the user taps a text field by mistake and hits Back.
 * - Zero per-tick View posts/allocations (updates IME bar only on state transitions).
 */
class AutoWriterInputMethodService : InputMethodService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var activeJob: Job? = null
    private var currentButtonId: String? = null
    private var currentRunIsSeries: Boolean = false
    private var statusTextView: TextView? = null
    private var lastBarActive: Boolean? = null
    private var readyLabel: String = ""
    private var writingLabel: String = ""
    private var isInputSessionOpen: Boolean = false
    private var isNullInputType: Boolean = true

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
        isInputSessionOpen = false
        _isConnected.value = false
        _hasActiveConnection.value = false
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        isNullInputType = attribute == null || attribute.inputType == 0
        val hasIc = currentInputConnection != null
        isInputSessionOpen = hasIc
        _hasActiveConnection.value = hasIc
        updateBarStatus(active = currentButtonId != null && hasIc)
    }

    override fun onStartInputView(editorInfo: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(editorInfo, restarting)
        isNullInputType = editorInfo == null || editorInfo.inputType == 0
        val hasIc = currentInputConnection != null
        isInputSessionOpen = hasIc
        _hasActiveConnection.value = hasIc
        updateBarStatus(active = currentButtonId != null && hasIc)
    }

    override fun onFinishInput() {
        isInputSessionOpen = false
        isNullInputType = true
        _hasActiveConnection.value = false
        // Release any stuck hold-mode watcher when the user exits a text field via Back.
        if (currentButtonId != null && !currentRunIsSeries) {
            stopTypingNow()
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
        val runOnce = profile.writeMode == ButtonWriteMode.SERIES
        val exactSpeed = profile.speedCps.coerceIn(1, FloatingButtonProfile.MAX_SPEED_VALUE)
        val speedUnit = profile.speedUnit
        val cursor = SequenceCursor(
            sequence = sequence,
            separatorToken = profile.separator.token,
            speedUnit = speedUnit,
            runOnce = runOnce
        )

        var totalInsertedChars = 0L

        // Try immediate zero-latency first burst whenever an input connection exists,
        // INCLUDING TYPE_NULL / background apps / games (no standard EditText required!).
        if (initialIc != null) {
            val firstCount = when (speedUnit) {
                SpeedUnit.WORDS_PER_SEC -> 1
                SpeedUnit.CHARS_PER_SEC -> if (exactSpeed >= 60) (exactSpeed / 60).coerceAtLeast(1) else 1
            }
            val firstChunk = cursor.peekNext(firstCount, MAX_CHARS_PER_FRAME)
            if (firstChunk != null) {
                val ok = injectSmart(initialIc, firstChunk.text, preferKeyEvents = isNullInputType)
                if (!ok && !allowWaiting) {
                    isInputSessionOpen = false
                    _hasActiveConnection.value = false
                    return false
                }
                if (ok) {
                    cursor.commit(firstChunk)
                    totalInsertedChars += firstChunk.text.length
                }
            }
        } else if (!allowWaiting) {
            return false
        }

        currentButtonId = profile.id
        currentRunIsSeries = runOnce
        _activeButtonId.value = profile.id
        _isHoldMode.value = !runOnce
        _liveMeasuredCps.value = 0.0
        updateBarStatus(active = initialIc != null)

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
                // Single-step Series already fired synchronously above: just send Enter if requested and record stats.
                if (runOnce && cursor.isFinished()) {
                    if (profile.pressEnterAfter && currentInputConnection != null) {
                        delay(ENTER_SETTLE_DELAY_MS)
                        runCatching { sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER) }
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
                        consecutiveFailures += 1
                        if (runOnce && consecutiveFailures >= MAX_SERIES_WAIT_TICKS) {
                            break
                        }
                        lastTickNanos = System.nanoTime()
                        updateBarStatus(active = false)
                        continue
                    }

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
                    val ok = injectSmart(ic, pending.text, preferKeyEvents = isNullInputType)
                    if (!ok) {
                        consecutiveFailures += 1
                        // Do NOT commit cursor so the exact failed step (including the LAST step) is retried.
                        if (runOnce && consecutiveFailures >= MAX_SERIES_RETRIES) {
                            break
                        }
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
                    runCatching { sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER) }
                }
            } catch (_: CancellationException) {
                // Expected on release or explicit stop.
            } finally {
                if (totalInsertedChars > 0L) {
                    val app = application as? FloatingAutoWriterApp
                    val finalChars = totalInsertedChars
                    val finalPeak = peakCps
                    serviceScope.launch(Dispatchers.IO) {
                        app?.container?.settingsRepository?.recordWriteSession(finalChars, finalPeak)
                    }
                }
                resetActiveState()
            }
        }
        return true
    }

    fun stopTypingNow(onlyButtonId: String? = null) {
        if (onlyButtonId != null && currentButtonId != onlyButtonId) return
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

    private fun injectSmart(
        ic: InputConnection,
        text: String,
        preferKeyEvents: Boolean
    ): Boolean {
        if (preferKeyEvents && text.length <= MAX_KEY_EVENT_CHARS && canEncodeAsKeyEvents(text)) {
            if (sendTextAsKeyEvents(ic, text)) return true
            return injectViaConnection(ic, text)
        }
        return injectViaConnection(ic, text) || sendTextAsKeyEvents(ic, text)
    }

    private fun canEncodeAsKeyEvents(text: String): Boolean {
        for (ch in text) {
            if (ch != '\n' && ch.code !in 0x20..0x7E) return false
        }
        return text.isNotEmpty()
    }

    private fun injectViaConnection(ic: InputConnection, text: String): Boolean {
        return try {
            ic.commitText(text, 1)
        } catch (_: Exception) {
            false
        }
    }

    private fun sendTextAsKeyEvents(ic: InputConnection, text: String): Boolean {
        return try {
            var sent = false
            val parts = text.split('\n')
            parts.forEachIndexed { index, part ->
                if (part.isNotEmpty()) {
                    val events = keyCharMap.getEvents(part.toCharArray())
                    if (!events.isNullOrEmpty()) {
                        for (event in events) {
                            if (ic.sendKeyEvent(event)) sent = true
                        }
                    }
                }
                if (index < parts.lastIndex) {
                    val down = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER)
                    val up = KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER)
                    if (ic.sendKeyEvent(down) && ic.sendKeyEvent(up)) sent = true
                }
            }
            sent
        } catch (_: Exception) {
            false
        }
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
        private const val MAX_SERIES_WAIT_TICKS = 35
        private const val ENTER_SETTLE_DELAY_MS = 22L
        private const val CPS_EMIT_INTERVAL_NANOS = 120_000_000L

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
