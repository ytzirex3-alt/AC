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
import android.os.Build
import android.os.IBinder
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
 * - True multi-touch via FLAG_SPLIT_TOUCH | FLAG_NOT_TOUCH_MODAL | FLAG_NOT_FOCUSABLE:
 *   users can hold a finger anywhere else on the screen (e.g. a game joystick) while
 *   simultaneously pressing and holding any floating button.
 * - Zero-delay ACTION_DOWN dispatch through [AutoWriterDispatcher], prioritizing the
 *   companion [AutoWriterInputMethodService] (background keyboard) with seamless
 *   fallback to [AutoWriterAccessibilityService].
 * - Renders crisp custom Minecraft-style vector icons (sword, plus, bolt) or short labels.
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
        var activePointerId: Int = MotionEvent.INVALID_POINTER_ID
    )

    private val overlays = linkedMapOf<String, OverlayEntry>()
    private var latestSettings: WriterSettings = WriterSettings()
    private var isButtonsVisible: Boolean = true
    private var activeTypingId: String? = null
    private var isHoldTyping: Boolean = false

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
            }.collectLatest { (settings, typingId, holdMode) ->
                latestSettings = settings
                activeTypingId = typingId
                isHoldTyping = holdMode
                isButtonsVisible = settings.overlayVisible

                if (!canDrawOverlay()) {
                    stopSelfSafely()
                    return@collectLatest
                }

                syncOverlays(settings.buttons, typingId)
                updateNotification()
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
                runCatching { windowManager.removeView(entry.root) }
                iterator.remove()
            }
        }

        enabledButtons.forEach { profile ->
            val existing = overlays[profile.id]
            val isTyping = typingId == profile.id
            if (existing == null) {
                attachButtonView(profile, isTyping)
            } else {
                val positionChanged = existing.profile.position != profile.position
                val sizeChanged = existing.profile.sizeDp != profile.sizeDp
                existing.profile = profile
                styleButtonView(existing, profile, isTyping)
                existing.root.visibility = View.VISIBLE
                if (sizeChanged) {
                    val newPx = dp(profile.sizeDp.coerceIn(FloatingButtonProfile.MIN_SIZE_DP, FloatingButtonProfile.MAX_SIZE_DP))
                    existing.params.width = newPx
                    existing.params.height = newPx
                    applyPosition(existing)
                } else if (positionChanged) {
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
            handleMultiTouchEvent(entry, v, event)
        }

        styleButtonView(entry, profile, isTyping)

        try {
            windowManager.addView(root, params)
            overlays[profile.id] = entry
            applyPosition(entry)
        } catch (_: Exception) {
            // Safely ignore if window token or permission revoked concurrently.
        }
    }

    /**
     * Multi-touch aware touch listener: tracks a specific pointer ID so pressing or lifting
     * another finger elsewhere on the screen (e.g. a joystick in a game) never blocks or
     * prematurely cancels this floating button.
     */
    private fun handleMultiTouchEvent(
        entry: OverlayEntry,
        view: View,
        event: MotionEvent
    ): Boolean {
        return when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (entry.activePointerId == MotionEvent.INVALID_POINTER_ID) {
                    val idx = event.actionIndex
                    entry.activePointerId = event.getPointerId(idx)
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
                    releaseButton(entry, view)
                }
                true
            }

            MotionEvent.ACTION_UP -> {
                releaseButton(entry, view)
                view.performClick()
                true
            }

            MotionEvent.ACTION_CANCEL -> {
                releaseButton(entry, view)
                true
            }

            else -> true
        }
    }

    private fun releaseButton(entry: OverlayEntry, view: View) {
        entry.activePointerId = MotionEvent.INVALID_POINTER_ID
        view.animate().scaleX(1f).scaleY(1f).setDuration(65L).start()
        AutoWriterDispatcher.stopForButton(entry.profile.id)
    }

    private fun styleButtonView(
        entry: OverlayEntry,
        profile: FloatingButtonProfile,
        isTyping: Boolean
    ) {
        val accentColor = profile.colorHex.toInt()
        val fillColor = if (isTyping) accentColor else Color.parseColor("#EB262423")
        val contentColor = if (isTyping) Color.parseColor("#171615") else accentColor
        val strokeColor = if (isTyping) Color.WHITE else accentColor
        val safeSize = profile.sizeDp.coerceIn(FloatingButtonProfile.MIN_SIZE_DP, FloatingButtonProfile.MAX_SIZE_DP)
        val iconPadPx = dp((safeSize * 0.22f).toInt().coerceIn(7, 22))
        val scaledTextSp = (safeSize * 0.27f).coerceIn(11f, 24f)

        entry.root.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(4).toFloat()
            setColor(fillColor)
            setStroke(dp(if (isTyping) 3 else 2), strokeColor)
        }

        val iconRes = iconDrawableRes(profile.icon)
        if (isTyping && isHoldTyping) {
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

    private fun iconDrawableRes(icon: ButtonIcon): Int? = when (icon) {
        ButtonIcon.SWORD -> R.drawable.ic_btn_sword
        ButtonIcon.PLUS -> R.drawable.ic_btn_plus
        ButtonIcon.BOLT -> R.drawable.ic_btn_bolt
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

    private fun updateNotification() {
        val manager = getSystemService(android.app.NotificationManager::class.java) ?: return
        manager.notify(NOTIFICATION_ID, buildNotification())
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

        // Simultaneous multi-touch flags: never steal focus, pass outside touches through,
        // and split touch events independently across the overlay and underlying app/game.
        const val OVERLAY_WINDOW_FLAGS: Int =
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_SPLIT_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN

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
