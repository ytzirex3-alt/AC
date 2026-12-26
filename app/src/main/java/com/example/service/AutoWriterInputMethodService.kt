package com.example.service

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Build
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
 * When selected as the active keyboard, it renders only a minimal dark bar with a 1-tap
 * keyboard switcher (never covers games or chats) and injects text directly through
 * [InputConnection.commitText] with [KeyEvent] fallback—working in apps, WebViews,
 * terminals, and games that block AccessibilityService ACTION_SET_TEXT.
 */
class AutoWriterInputMethodService : InputMethodService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var activeJob: Job? = null
    private var currentButtonId: String? = null
    private var statusTextView: TextView? = null
    private val keyCharMap: KeyCharacterMap by lazy {
        KeyCharacterMap.load(KeyCharacterMap.VIRTUAL_KEYBOARD)
    }

    override fun onCreate() {
        super.onCreate()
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

    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        _hasActiveConnection.value = currentInputConnection != null
        updateBarStatus(active = currentButtonId != null)
    }

    override fun onStartInputView(editorInfo: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(editorInfo, restarting)
        _hasActiveConnection.value = currentInputConnection != null
        updateBarStatus(active = currentButtonId != null)
    }

    override fun onFinishInput() {
        _hasActiveConnection.value = false
        super.onFinishInput()
    }

    override fun onCreateInputView(): View {
        val barHeightPx = dp(40)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#171615"))
            setPadding(dp(12), dp(4), dp(12), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                barHeightPx
            )
            // Top subtle grass-green accent border
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#171615"))
                setStroke(dp(1), Color.parseColor("#2A641C"))
            }
        }

        val status = TextView(this).apply {
            text = getString(R.string.ime_bar_ready)
            setTextColor(Color.parseColor("#52A535"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        statusTextView = status

        val switchBtn = TextView(this).apply {
            text = getString(R.string.ime_bar_switch_kb)
            setTextColor(Color.parseColor("#F5F3EE"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(6), dp(12), dp(6))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(3).toFloat()
                setColor(Color.parseColor("#262423"))
                setStroke(dp(1), Color.parseColor("#5C5852"))
            }
            setOnClickListener {
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.showInputMethodPicker()
            }
        }

        val hideBtn = TextView(this).apply {
            text = getString(R.string.ime_bar_hide)
            setTextColor(Color.parseColor("#B8B3AA"))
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
                setColor(Color.parseColor("#262423"))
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

    fun startContinuousHold(profile: FloatingButtonProfile): Boolean {
        stopTypingNow()

        val sequence = profile.effectiveSequence()
        if (sequence.isEmpty()) {
            Toast.makeText(this, getString(R.string.empty_text_warning), Toast.LENGTH_SHORT).show()
            return true
        }

        val initialIc = currentInputConnection
        currentButtonId = profile.id
        _activeButtonId.value = profile.id
        _isHoldMode.value = true
        _liveMeasuredCps.value = 0.0
        updateBarStatus(active = initialIc != null)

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

        var firstUnit = true
        var seqCursor = 0
        var charCursor = 0
        var totalInsertedChars = 0
        var finishedOnce = false

        // Fire the very first step/burst synchronously if an InputConnection is already open (zero latency).
        if (initialIc != null) {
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
            if (injectViaConnection(initialIc, immediateChunk) || sendTextAsKeyEvents(initialIc, immediateChunk)) {
                totalInsertedChars += immediateChunk.length
            }
            if (finishedOnce) {
                if (profile.pressEnterAfter) {
                    runCatching { sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER) }
                }
                resetActiveState()
                return true
            }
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

                    val ic = currentInputConnection
                    if (ic == null) {
                        // Keep armed while the finger stays down; fires immediately when an input channel opens.
                        lastTickNanos = System.nanoTime()
                        updateBarStatus(active = false)
                        continue
                    }
                    updateBarStatus(active = true)
                    val nowNanos = System.nanoTime()
                    val deltaNanos = (nowNanos - lastTickNanos).coerceAtLeast(1_000_000L)
                    lastTickNanos = nowNanos
                    activeTypingNanos += deltaNanos

                    carry += exactSpeed * (deltaNanos / 1_000_000_000.0)
                    val emitCount = carry.toInt()
                    if (emitCount <= 0) continue
                    carry -= emitCount

                    val batch = StringBuilder()
                    when (speedUnit) {
                        SpeedUnit.WORDS_PER_SEC -> {
                            val safeWords = emitCount.coerceAtMost(MAX_WORDS_PER_FRAME)
                            repeat(safeWords) {
                                if (runOnce && seqCursor >= sequence.size) return@repeat
                                if (!firstUnit && sepToken.isNotEmpty()) {
                                    batch.append(sepToken)
                                }
                                firstUnit = false
                                batch.append(sequence[seqCursor])
                                seqCursor += 1
                                if (!runOnce) {
                                    seqCursor %= sequence.size
                                }
                            }
                        }

                        SpeedUnit.CHARS_PER_SEC -> {
                            val maxCount = if (runOnce) {
                                (rotatingStream.length - charCursor).coerceAtLeast(0).coerceAtMost(MAX_CHARS_PER_FRAME)
                            } else {
                                MAX_CHARS_PER_FRAME
                            }
                            val safeChars = emitCount.coerceAtMost(maxCount)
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
                    val chunk = batch.toString()
                    val ok = injectViaConnection(ic, chunk) || sendTextAsKeyEvents(ic, chunk)
                    if (!ok) {
                        // Don't terminate the hold loop permanently; keep retrying if the app briefly rejects input.
                        continue
                    }

                    totalInsertedChars += chunk.length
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
                if (profile.pressEnterAfter && currentInputConnection != null) {
                    runCatching {
                        sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
                    }
                }
                if (totalInsertedChars > 0) {
                    val app = application as? FloatingAutoWriterApp
                    app?.container?.settingsRepository?.recordWriteSession(
                        totalInsertedChars.toLong(),
                        peakCps
                    )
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
        _activeButtonId.value = null
        _isHoldMode.value = false
        _liveMeasuredCps.value = 0.0
        updateBarStatus(active = false)
    }

    private fun injectViaConnection(ic: InputConnection, text: String): Boolean {
        return try {
            // Send commitText directly without beginBatchEdit(), which some WebView/game bridges mishandle.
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
        statusTextView?.post {
            statusTextView?.text = getString(
                if (active) R.string.ime_bar_writing else R.string.ime_bar_ready
            )
            statusTextView?.setTextColor(
                Color.parseColor(if (active) "#E6A71B" else "#52A535")
            )
        }
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()

    companion object {
        private const val MAX_WORDS_PER_FRAME = 150
        private const val MAX_CHARS_PER_FRAME = 1500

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

        fun hasLiveInputConnection(): Boolean = instance?.currentInputConnection != null

        fun triggerContinuousHold(profile: FloatingButtonProfile): Boolean {
            val ime = instance ?: return false
            return ime.startContinuousHold(profile)
        }

        fun stopAll(onlyButtonId: String? = null) {
            instance?.stopTypingNow(onlyButtonId)
        }
    }
}
