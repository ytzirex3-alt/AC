package com.example.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.provider.Settings
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.FloatingAutoWriterApp
import com.example.MainActivity
import com.example.R
import com.example.data.ButtonIcon
import com.example.data.FloatingButtonProfile
import com.example.data.FloatingPosition
import com.example.data.WriterSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Lightweight Foreground Service hosting MULTIPLE locked-position floating buttons
 * over all apps (Key Mapper style).
 *
 * Key capabilities:
 * - True multi-touch via FLAG_SPLIT_TOUCH | FLAG_NOT_TOUCH_MODAL | FLAG_NOT_FOCUSABLE.
 * - Zero-delay ACTION_DOWN dispatch through [AutoWriterDispatcher].
 * - Rapid triple-tap on any floating button unlocks it into Move Mode with a floating
 *   "Save" button attached right underneath; tapping Save persists the new position
 *   and re-locks the button.
 */
class FloatingOverlayService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var container: com.example.AppContainer

    private data class OverlayEntry(
        val root: FrameLayout,
        val iconView: ImageView,
        val labelView: TextView,
        val params: WindowManager.LayoutParams,
        var profile: FloatingButtonProfile,
        var activePointerId: Int = MotionEvent.INVALID_POINTER_ID,
        var pointerDownTimeMs: Long = 0L,
        val recentTapTimesMs: ArrayDeque<Long> = ArrayDeque(),
        var isMoveMode: Boolean = false,
        var dragStartRawX: Float = 0f,
        var dragStartRawY: Float = 0f,
        var dragStartParamX: Int = 0,
        var dragStartParamY: Int = 0,
        var saveView: TextView? = null,
        var saveParams: WindowManager.LayoutParams? = null,
        var lastStyleKey: String = "",
        var attachUptimeMs: Long = 0L
    )

    private val overlays = linkedMapOf<String, OverlayEntry>()
    private var latestSettings: WriterSettings = WriterSettings()
    private var isButtonsVisible: Boolean = true
    private var activeTypingId: String? = null
    private var isHoldTyping: Boolean = false
    private var lastNotifState: Pair<Boolean, Int>? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        container = (application as FloatingAutoWriterApp).container
        _isServiceRunning.value = true

        serviceScope.launch {
            latestSettings = container.settingsRepository.getSnapshot()
            isButtonsVisible = latestSettings.overlayVisible
            observeState()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                AutoWriterDispatcher.stopAll()
                serviceScope.launch {
                    container.settingsRepository.updateOverlayState(enabled = false, visible = true)
                    stopSelfSafely()
                }
                return START_NOT_STICKY
            }

            ACTION_HIDE -> {
                isButtonsVisible = false
                overlays.values.forEach { detachSavePill(it); it.isMoveMode = false }
                setAllVisibility(View.GONE)
                serviceScope.launch {
                    container.settingsRepository.updateOverlayState(enabled = true, visible = false)
                }
                startForegroundWithNotification()
                return START_STICKY
            }

            ACTION_SHOW -> {
                isButtonsVisible = true
                if (canDrawOverlay()) {
                    syncOverlays(latestSettings.buttons, activeTypingId)
                    setAllVisibility(View.VISIBLE)
                }
                serviceScope.launch {
                    container.settingsRepository.updateOverlayState(enabled = true, visible = true)
                }
                startForegroundWithNotification()
                return START_STICKY
            }

            else -> {
                if (!canDrawOverlay()) {
                    stopSelfSafely()
                    return START_NOT_STICKY
                }
                isButtonsVisible = true
                startForegroundWithNotification()
                syncOverlays(latestSettings.buttons, activeTypingId)
                serviceScope.launch {
                    container.settingsRepository.updateOverlayState(enabled = true, visible = true)
                }
                return START_STICKY
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        overlays.values.forEach { entry ->
            applyPosition(entry)
            if (entry.isMoveMode) {
                positionSavePill(entry)
            }
        }
    }

    override fun onDestroy() {
        removeAllOverlays()
        _isServiceRunning.value = false
        _activeOverlayCount.value = 0
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun observeState() {
        serviceScope.launch {
            combine(
                container.settingsRepository.settingsFlow,
                AutoWriterDispatcher.activeButtonId,
                AutoWriterDispatcher.isHoldMode
            ) { settings, typingId, holdMode ->
                Triple(settings, typingId, holdMode)
            }.collect { (settings, typingId, holdMode) ->
                latestSettings = settings
                activeTypingId = typingId
                isHoldTyping = holdMode
                isButtonsVisible = settings.overlayVisible

                if (!canDrawOverlay()) {
                    stopSelfSafely()
                    return@collect
                }

                syncOverlays(settings.buttons, typingId)
                updateNotificationIfNeeded()
            }
        }
    }

    private fun syncOverlays(buttons: List<FloatingButtonProfile>, typingId: String?) {
        val enabledButtons = if (isButtonsVisible) {
            buttons.filter { it.enabled }
        } else {
            emptyList()
        }
        val activeIds = enabledButtons.map { it.id }.toSet()

        val iterator = overlays.entries.iterator()
        while (iterator.hasNext()) {
            val (id, entry) = iterator.next()
            if (id !in activeIds) {
                detachSavePill(entry)
                runCatching { windowManager.removeView(entry.root) }
                iterator.remove()
            }
        }

        enabledButtons.forEach { profile ->
            val existing = overlays[profile.id]
            val isTyping = typingId == profile.id && existing?.isMoveMode != true
            val isLikelyDetached = existing != null &&
                !existing.root.isAttachedToWindow &&
                (SystemClock.uptimeMillis() - existing.attachUptimeMs) > 500L
            if (existing == null || isLikelyDetached) {
                if (existing != null) {
                    detachSavePill(existing)
                    runCatching { windowManager.removeView(existing.root) }
                    overlays.remove(profile.id)
                }
                attachButtonView(profile, isTyping)
            } else {
                val positionChanged = existing.profile.position != profile.position
                val sizeChanged = existing.profile.sizeDp != profile.sizeDp
                existing.profile = profile
                styleButtonView(existing, profile, isTyping)
                if (existing.root.visibility != View.VISIBLE) {
                    existing.root.visibility = View.VISIBLE
                }
                if (sizeChanged) {
                    val newPx = dp(profile.sizeDp.coerceIn(FloatingButtonProfile.MIN_SIZE_DP, FloatingButtonProfile.MAX_SIZE_DP))
                    existing.params.width = newPx
                    existing.params.height = newPx
                    if (existing.isMoveMode) {
                        clampCurrentParams(existing)
                        runCatching { windowManager.updateViewLayout(existing.root, existing.params) }
                        positionSavePill(existing)
                    } else {
                        applyPosition(existing)
                    }
                } else if (positionChanged && !existing.isMoveMode) {
                    applyPosition(existing)
                }
            }
        }

        _activeOverlayCount.value = overlays.size
    }

    private fun attachButtonView(profile: FloatingButtonProfile, isTyping: Boolean) {
        if (!canDrawOverlay()) return

        val sizePx = dp(profile.sizeDp.coerceIn(FloatingButtonProfile.MIN_SIZE_DP, FloatingButtonProfile.MAX_SIZE_DP))
        val root = FrameLayout(this).apply {
            contentDescription = "${getString(R.string.cd_floating_button)} ${profile.displayBadge()}"
            elevation = dp(6).toFloat()
            isClickable = true
            isFocusable = false
        }

        val iconView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
                Gravity.CENTER
            )
        }

        val labelView = TextView(this).apply {
            gravity = Gravity.CENTER
            includeFontPadding = false
            setTypeface(typeface, Typeface.BOLD)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
                Gravity.CENTER
            )
        }

        root.addView(iconView)
        root.addView(labelView)

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            overlayWindowType(),
            OVERLAY_WINDOW_FLAGS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

        val entry = OverlayEntry(
            root = root,
            iconView = iconView,
            labelView = labelView,
            params = params,
            profile = profile
        )

        root.setOnTouchListener { v, event ->
            if (entry.isMoveMode) {
                handleDragTouchEvent(entry, event)
            } else {
                handleMultiTouchEvent(entry, v, event)
            }
        }

        styleButtonView(entry, profile, isTyping)

        try {
            windowManager.addView(root, params)
            entry.attachUptimeMs = SystemClock.uptimeMillis()
            overlays[profile.id] = entry
            applyPosition(entry)
        } catch (_: Exception) {
            // Safely ignore if window token or permission revoked concurrently.
        }
    }

    /**
     * Normal locked mode touch handler:
     * - Tracks a specific pointer ID for true simultaneous multi-touch over games/apps.
     * - Fires zero-latency typing immediately on ACTION_DOWN.
     * - Detects a rapid triple-tap on release to unlock the button into Move Mode.
     */
    private fun handleMultiTouchEvent(
        entry: OverlayEntry,
        view: View,
        event: MotionEvent
    ): Boolean {
        return when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                // Always recover cleanly if an earlier gesture lost ACTION_UP during a keyboard/Back transition.
                if (event.actionMasked == MotionEvent.ACTION_DOWN && event.pointerCount == 1) {
                    entry.activePointerId = MotionEvent.INVALID_POINTER_ID
                }
                if (entry.activePointerId == MotionEvent.INVALID_POINTER_ID) {
                    val idx = event.actionIndex
                    entry.activePointerId = event.getPointerId(idx)
                    entry.pointerDownTimeMs = SystemClock.uptimeMillis()
                    view.animate().scaleX(0.88f).scaleY(0.88f).setDuration(55L).start()
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    handleButtonHoldStart(entry.profile)
                }
                true
            }

            MotionEvent.ACTION_POINTER_UP -> {
                val idx = event.actionIndex
                val pointerId = event.getPointerId(idx)
                if (pointerId == entry.activePointerId) {
                    handleNormalRelease(entry, view)
                }
                true
            }

            MotionEvent.ACTION_UP -> {
                handleNormalRelease(entry, view)
                view.performClick()
                true
            }

            MotionEvent.ACTION_CANCEL -> {
                entry.activePointerId = MotionEvent.INVALID_POINTER_ID
                view.animate().scaleX(1f).scaleY(1f).setDuration(65L).start()
                // Only stop hold-mode (SINGLE) on system cancel; let one-shot SERIES finish its final step cleanly.
                if (entry.profile.writeMode == com.example.data.ButtonWriteMode.SINGLE) {
                    AutoWriterDispatcher.stopForButton(entry.profile.id)
                }
                true
            }

            else -> true
        }
    }

    private fun handleNormalRelease(entry: OverlayEntry, view: View) {
        val now = SystemClock.uptimeMillis()
        val pressDuration = (now - entry.pointerDownTimeMs).coerceAtLeast(0L)
        entry.activePointerId = MotionEvent.INVALID_POINTER_ID
        view.animate().scaleX(1f).scaleY(1f).setDuration(65L).start()

        // Single mode stops immediately on release; Series mode completes its single pass automatically.
        if (entry.profile.writeMode == com.example.data.ButtonWriteMode.SINGLE) {
            AutoWriterDispatcher.stopForButton(entry.profile.id)
        }

        val unlocked = registerTapAndCheckTripleTap(
            recentTapTimesMs = entry.recentTapTimesMs,
            nowMs = now,
            pressDurationMs = pressDuration
        )
        if (unlocked) {
            enterMoveMode(entry)
        }
    }

    /**
     * Drag mode touch handler: moves the button freely and keeps the "Save" pill anchored
     * directly beneath (or above if near the bottom edge).
     */
    private fun handleDragTouchEvent(entry: OverlayEntry, event: MotionEvent): Boolean {
        return when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                entry.dragStartRawX = event.rawX
                entry.dragStartRawY = event.rawY
                entry.dragStartParamX = entry.params.x
                entry.dragStartParamY = entry.params.y
                entry.root.animate().scaleX(1.06f).scaleY(1.06f).setDuration(60L).start()
                true
            }

            MotionEvent.ACTION_MOVE -> {
                val dx = (event.rawX - entry.dragStartRawX).toInt()
                val dy = (event.rawY - entry.dragStartRawY).toInt()
                entry.params.x = entry.dragStartParamX + dx
                entry.params.y = entry.dragStartParamY + dy
                clampCurrentParams(entry)
                runCatching { windowManager.updateViewLayout(entry.root, entry.params) }
                positionSavePill(entry)
                true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                entry.root.animate().scaleX(1f).scaleY(1f).setDuration(60L).start()
                true
            }

            else -> true
        }
    }

    private fun enterMoveMode(entry: OverlayEntry) {
        if (entry.isMoveMode) return
        entry.isMoveMode = true
        entry.recentTapTimesMs.clear()
        AutoWriterDispatcher.stopForButton(entry.profile.id)
        entry.root.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        styleButtonView(entry, entry.profile, isTyping = false)
        attachSavePill(entry)
    }

    private fun saveAndLockPosition(entry: OverlayEntry) {
        val (screenW, screenH) = screenSizePx()
        val sizePx = entry.params.width.coerceAtLeast(1)
        val maxX = (screenW - sizePx).coerceAtLeast(1)
        val maxY = (screenH - sizePx).coerceAtLeast(1)
        val newPos = FloatingPosition(
            xFraction = (entry.params.x.toFloat() / maxX.toFloat()),
            yFraction = (entry.params.y.toFloat() / maxY.toFloat())
        ).clamped()

        entry.profile = entry.profile.copy(position = newPos)
        entry.isMoveMode = false
        entry.recentTapTimesMs.clear()
        detachSavePill(entry)
        entry.root.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        styleButtonView(entry, entry.profile, isTyping = false)
        applyPosition(entry)

        serviceScope.launch {
            container.settingsRepository.updateButtonPosition(entry.profile.id, newPos)
        }
    }

    private fun attachSavePill(entry: OverlayEntry) {
        detachSavePill(entry)
        val pillWidth = dp(SAVE_PILL_WIDTH_DP)
        val pillHeight = dp(SAVE_PILL_HEIGHT_DP)

        val saveBtn = TextView(this).apply {
            text = getString(R.string.overlay_save_position)
            contentDescription = getString(R.string.cd_save_position)
            gravity = Gravity.CENTER
            includeFontPadding = false
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTypeface(typeface, Typeface.BOLD)
            elevation = dp(8).toFloat()
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(4).toFloat()
                setColor(Color.parseColor("#52A535"))
                setStroke(dp(2), Color.parseColor("#72C94E"))
            }
            setOnClickListener {
                saveAndLockPosition(entry)
            }
        }

        val saveParams = WindowManager.LayoutParams(
            pillWidth,
            pillHeight,
            overlayWindowType(),
            OVERLAY_WINDOW_FLAGS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

        entry.saveView = saveBtn
        entry.saveParams = saveParams

        try {
            windowManager.addView(saveBtn, saveParams)
            positionSavePill(entry)
        } catch (_: Exception) {
            entry.saveView = null
            entry.saveParams = null
        }
    }

    private fun positionSavePill(entry: OverlayEntry) {
        val view = entry.saveView ?: return
        val params = entry.saveParams ?: return
        val (screenW, screenH) = screenSizePx()
        val gap = dp(6)
        val btnSize = entry.params.width
        val pillW = params.width
        val pillH = params.height

        val centeredX = entry.params.x + (btnSize - pillW) / 2
        params.x = centeredX.coerceIn(dp(4), (screenW - pillW - dp(4)).coerceAtLeast(dp(4)))

        val belowY = entry.params.y + btnSize + gap
        params.y = if (belowY + pillH <= screenH - dp(8)) {
            belowY
        } else {
            (entry.params.y - pillH - gap).coerceAtLeast(dp(4))
        }

        runCatching { windowManager.updateViewLayout(view, params) }
    }

    private fun detachSavePill(entry: OverlayEntry) {
        entry.saveView?.let { pill ->
            runCatching { windowManager.removeView(pill) }
        }
        entry.saveView = null
        entry.saveParams = null
    }

    private fun clampCurrentParams(entry: OverlayEntry) {
        val (screenW, screenH) = screenSizePx()
        val sizePx = entry.params.width
        entry.params.x = entry.params.x.coerceIn(0, (screenW - sizePx).coerceAtLeast(0))
        entry.params.y = entry.params.y.coerceIn(0, (screenH - sizePx).coerceAtLeast(0))
    }

    private fun styleButtonView(
        entry: OverlayEntry,
        profile: FloatingButtonProfile,
        isTyping: Boolean
    ) {
        val isMoving = entry.isMoveMode
        val showHoldBolt = isTyping && isHoldTyping
        val styleKey = "${profile.colorHex}|${profile.icon.name}|${profile.displayBadge()}|${profile.sizeDp}|$isTyping|$showHoldBolt|$isMoving"
        if (entry.lastStyleKey == styleKey) return
        entry.lastStyleKey = styleKey

        val accentColor = profile.colorHex.toInt()
        val fillColor = when {
            isMoving -> Color.parseColor("#F5202336")
            isTyping -> accentColor
            else -> Color.parseColor("#EE1B2238")
        }
        val contentColor = when {
            isMoving -> Color.parseColor("#FACC43")
            isTyping -> Color.WHITE
            else -> accentColor
        }
        val strokeColor = when {
            isMoving -> Color.parseColor("#FACC43")
            isTyping -> Color.WHITE
            else -> accentColor
        }
        val depthColor = when {
            isMoving -> Color.parseColor("#C99714")
            isTyping -> darkenColor(accentColor, 0.72f)
            else -> darkenColor(accentColor, 0.65f)
        }
        val safeSize = profile.sizeDp.coerceIn(FloatingButtonProfile.MIN_SIZE_DP, FloatingButtonProfile.MAX_SIZE_DP)
        val iconPadPx = dp((safeSize * 0.21f).toInt().coerceIn(7, 21))
        val scaledTextSp = (safeSize * 0.27f).coerceAtLeast(11f).coerceAtMost(24f)
        val cornerPx = dp(6).toFloat()
        val lipPx = dp(if (isTyping) 2 else 4)

        val shadowLayer = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = cornerPx
            setColor(depthColor)
        }
        val faceLayer = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = cornerPx
            setColor(fillColor)
            setStroke(dp(2), strokeColor)
        }
        val sheenLayer = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadii = floatArrayOf(cornerPx, cornerPx, cornerPx, cornerPx, 0f, 0f, 0f, 0f)
            setColor(if (isTyping) Color.argb(72, 255, 255, 255) else Color.argb(38, 255, 255, 255))
        }
        entry.root.background = LayerDrawable(arrayOf(shadowLayer, faceLayer, sheenLayer)).apply {
            setLayerInset(1, 0, 0, 0, lipPx)
            setLayerInset(2, dp(3), dp(3), dp(3), dp((safeSize * 0.62f).toInt().coerceAtLeast(12)))
        }
        entry.root.setPadding(0, 0, 0, lipPx)

        val iconRes = iconDrawableRes(profile.icon)
        if (isMoving) {
            entry.iconView.visibility = View.GONE
            entry.labelView.visibility = View.VISIBLE
            entry.labelView.text = "✥"
            entry.labelView.setTextColor(contentColor)
            entry.labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, (scaledTextSp + 4f).coerceAtMost(28f))
        } else if (isTyping && isHoldTyping) {
            entry.iconView.visibility = View.GONE
            entry.labelView.visibility = View.VISIBLE
            entry.labelView.text = "⚡"
            entry.labelView.setTextColor(contentColor)
            entry.labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, (scaledTextSp + 2f).coerceAtMost(26f))
        } else if (iconRes != null) {
            entry.labelView.visibility = View.GONE
            entry.iconView.visibility = View.VISIBLE
            entry.iconView.setPadding(iconPadPx, iconPadPx, iconPadPx, iconPadPx)
            entry.iconView.setImageResource(iconRes)
            entry.iconView.setColorFilter(contentColor, PorterDuff.Mode.SRC_IN)
        } else {
            entry.iconView.visibility = View.GONE
            entry.labelView.visibility = View.VISIBLE
            entry.labelView.text = if (isTyping) "■" else profile.displayBadge()
            entry.labelView.setTextColor(contentColor)
            entry.labelView.setTextSize(
                TypedValue.COMPLEX_UNIT_SP,
                when {
                    isTyping -> (scaledTextSp + 2f).coerceAtMost(26f)
                    profile.displayBadge().length >= 3 -> (scaledTextSp * 0.78f).coerceAtLeast(9.5f)
                    else -> scaledTextSp
                }
            )
        }
    }

    private fun darkenColor(color: Int, factor: Float): Int {
        val a = Color.alpha(color)
        val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        return Color.argb(a, r, g, b)
    }

    private fun iconDrawableRes(icon: ButtonIcon): Int? = when (icon) {
        ButtonIcon.SWORD -> R.drawable.ic_btn_sword
        ButtonIcon.PLUS -> R.drawable.ic_btn_plus
        ButtonIcon.BOLT -> R.drawable.ic_btn_bolt
        ButtonIcon.SHIELD -> R.drawable.ic_btn_shield
        ButtonIcon.PICKAXE -> R.drawable.ic_btn_pickaxe
        ButtonIcon.TARGET -> R.drawable.ic_btn_target
        ButtonIcon.STAR -> R.drawable.ic_btn_star
        ButtonIcon.HEART -> R.drawable.ic_btn_heart
        ButtonIcon.FLAME -> R.drawable.ic_btn_flame
        ButtonIcon.CROWN -> R.drawable.ic_btn_crown
        ButtonIcon.DIAMOND -> R.drawable.ic_btn_diamond
        ButtonIcon.SKULL -> R.drawable.ic_btn_skull
        ButtonIcon.NONE -> null
    }

    private fun handleButtonHoldStart(profile: FloatingButtonProfile) {
        when (AutoWriterDispatcher.startContinuousHold(profile)) {
            AutoWriterDispatcher.DispatchResult.STARTED_IME,
            AutoWriterDispatcher.DispatchResult.STARTED_ACCESSIBILITY -> Unit

            AutoWriterDispatcher.DispatchResult.NO_ENGINE_AVAILABLE -> {
                Toast.makeText(
                    this,
                    getString(R.string.engine_required_toast),
                    Toast.LENGTH_LONG
                ).show()
                runCatching {
                    startActivity(
                        Intent(this, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_SETTINGS)
                        }
                    )
                }
            }
        }
    }

    private fun applyPosition(entry: OverlayEntry) {
        val (screenW, screenH) = screenSizePx()
        val clamped = entry.profile.position.clamped()
        val sizePx = dp(entry.profile.sizeDp.coerceIn(FloatingButtonProfile.MIN_SIZE_DP, FloatingButtonProfile.MAX_SIZE_DP))
        entry.params.x = ((screenW - sizePx) * clamped.xFraction)
            .toInt()
            .coerceIn(0, (screenW - sizePx).coerceAtLeast(0))
        entry.params.y = ((screenH - sizePx) * clamped.yFraction)
            .toInt()
            .coerceIn(0, (screenH - sizePx).coerceAtLeast(0))
        runCatching {
            windowManager.updateViewLayout(entry.root, entry.params)
        }
    }

    private fun setAllVisibility(visibility: Int) {
        overlays.values.forEach { it.root.visibility = visibility }
    }

    private fun removeAllOverlays() {
        overlays.values.forEach { entry ->
            detachSavePill(entry)
            runCatching { windowManager.removeView(entry.root) }
        }
        overlays.clear()
    }

    private fun startForegroundWithNotification() {
        val notification = buildNotification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (_: Exception) {
        }
    }

    private fun updateNotificationIfNeeded() {
        val stateKey = isButtonsVisible to latestSettings.enabledButtonsCount()
        if (lastNotifState == stateKey) return
        lastNotifState = stateKey
        val manager = getSystemService(android.app.NotificationManager::class.java) ?: return
        runCatching { manager.notify(NOTIFICATION_ID, buildNotification()) }
    }

    private fun buildNotification(): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPending = PendingIntent.getActivity(
            this,
            100,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleActionIntent = Intent(this, FloatingOverlayService::class.java).apply {
            action = if (isButtonsVisible) ACTION_HIDE else ACTION_SHOW
        }
        val togglePending = PendingIntent.getService(
            this,
            101,
            toggleActionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, FloatingOverlayService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            102,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val visibleCount = latestSettings.enabledButtonsCount()

        return NotificationCompat.Builder(this, FloatingAutoWriterApp.CHANNEL_OVERLAY_SERVICE)
            .setSmallIcon(android.R.drawable.ic_menu_edit)
            .setContentTitle(getString(R.string.notif_running_title))
            .setContentText(
                if (isButtonsVisible) getString(R.string.notif_running_visible, visibleCount)
                else getString(R.string.notif_running_hidden)
            )
            .setContentIntent(openAppPending)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(
                0,
                getString(if (isButtonsVisible) R.string.notif_action_hide else R.string.notif_action_show),
                togglePending
            )
            .addAction(0, getString(R.string.notif_action_stop), stopPending)
            .build()
    }

    private fun stopSelfSafely() {
        removeAllOverlays()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun screenSizePx(): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getMetrics(metrics)
            metrics.widthPixels to metrics.heightPixels
        }
    }

    private fun canDrawOverlay(): Boolean = Settings.canDrawOverlays(this)

    private fun overlayWindowType(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
    } else {
        @Suppress("DEPRECATION")
        WindowManager.LayoutParams.TYPE_PHONE
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()

    companion object {
        const val NOTIFICATION_ID = 4201
        const val ACTION_START = "com.example.floatingwriter.ACTION_START"
        const val ACTION_SHOW = "com.example.floatingwriter.ACTION_SHOW"
        const val ACTION_HIDE = "com.example.floatingwriter.ACTION_HIDE"
        const val ACTION_STOP = "com.example.floatingwriter.ACTION_STOP"

        // Rapid triple-tap timing thresholds for unlocking Move Mode
        const val TRIPLE_TAP_WINDOW_MS = 520L
        const val MAX_QUICK_TAP_DURATION_MS = 220L
        private const val SAVE_PILL_WIDTH_DP = 68
        private const val SAVE_PILL_HEIGHT_DP = 36

        // Simultaneous multi-touch flags
        const val OVERLAY_WINDOW_FLAGS: Int =
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_SPLIT_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN

        /**
         * Pure helper for detecting 3 very rapid consecutive quick taps.
         * Ignores long presses so normal press-and-hold auto-writing never unlocks movement.
         */
        internal fun registerTapAndCheckTripleTap(
            recentTapTimesMs: ArrayDeque<Long>,
            nowMs: Long,
            pressDurationMs: Long
        ): Boolean {
            if (pressDurationMs > MAX_QUICK_TAP_DURATION_MS) {
                recentTapTimesMs.clear()
                return false
            }
            while (recentTapTimesMs.isNotEmpty() && nowMs - recentTapTimesMs.first() > TRIPLE_TAP_WINDOW_MS) {
                recentTapTimesMs.removeFirst()
            }
            recentTapTimesMs.addLast(nowMs)
            return if (recentTapTimesMs.size >= 3) {
                recentTapTimesMs.clear()
                true
            } else {
                false
            }
        }

        private val _isServiceRunning = MutableStateFlow(false)
        val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

        private val _activeOverlayCount = MutableStateFlow(0)
        val activeOverlayCount: StateFlow<Int> = _activeOverlayCount.asStateFlow()

        fun sendAction(context: Context, action: String): Boolean {
            val intent = Intent(context, FloatingOverlayService::class.java).apply {
                this.action = action
            }
            return try {
                if (action == ACTION_START || action == ACTION_SHOW) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.startForegroundService(intent)
                    } else {
                        context.startService(intent)
                    }
                } else {
                    context.startService(intent)
                }
                true
            } catch (_: Exception) {
                false
            }
        }
    }
}
