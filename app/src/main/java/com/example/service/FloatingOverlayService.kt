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
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.FloatingAutoWriterApp
import com.example.MainActivity
import com.example.R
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
 * Lightweight Foreground Service hosting MULTIPLE locked-position circular floating buttons
 * over all apps (Key-Mapper style).
 *
 * ZERO copy/share popups: tapping any floating button immediately blasts its configured text
 * directly into the currently focused field via [AutoWriterAccessibilityService].
 * Tapping an active (pulsing) button immediately stops writing.
 */
class FloatingOverlayService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var container: com.example.AppContainer

    private data class OverlayEntry(
        val view: TextView,
        val params: WindowManager.LayoutParams,
        var profile: FloatingButtonProfile
    )

    private val overlays = linkedMapOf<String, OverlayEntry>()
    private val holdHandler = Handler(Looper.getMainLooper())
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
                AutoWriterAccessibilityService.stopAll()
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
                AutoWriterAccessibilityService.activeButtonId,
                AutoWriterAccessibilityService.isHoldMode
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

        // Remove views for deleted or disabled buttons.
        val iterator = overlays.entries.iterator()
        while (iterator.hasNext()) {
            val (id, entry) = iterator.next()
            if (id !in activeIds) {
                runCatching { windowManager.removeView(entry.view) }
                iterator.remove()
            }
        }

        // Add or update views for active buttons.
        enabledButtons.forEach { profile ->
            val existing = overlays[profile.id]
            val isTyping = typingId == profile.id
            if (existing == null) {
                attachButtonView(profile, isTyping)
            } else {
                val positionChanged = existing.profile.position != profile.position
                existing.profile = profile
                styleButtonView(existing.view, profile, isTyping)
                existing.view.visibility = View.VISIBLE
                if (positionChanged) {
                    applyPosition(existing)
                }
            }
        }

        _activeOverlayCount.value = overlays.size
    }

    private fun attachButtonView(profile: FloatingButtonProfile, isTyping: Boolean) {
        if (!canDrawOverlay()) return

        val sizePx = dp(BUTTON_SIZE_DP)
        val view = TextView(this).apply {
            gravity = Gravity.CENTER
            includeFontPadding = false
            setTypeface(typeface, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            contentDescription = "${getString(R.string.cd_floating_button)} ${profile.displayBadge()}"
            elevation = dp(6).toFloat()

            var holdTriggered = false
            val holdRunnable = Runnable {
                holdTriggered = true
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                val currentProfile = overlays[profile.id]?.profile ?: profile
                handleButtonHoldStart(currentProfile)
            }

            setOnTouchListener { v, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        holdTriggered = false
                        holdHandler.removeCallbacks(holdRunnable)
                        holdHandler.postDelayed(holdRunnable, HOLD_THRESHOLD_MS)
                        v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(80L).start()
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        holdHandler.removeCallbacks(holdRunnable)
                        v.animate().scaleX(1f).scaleY(1f).setDuration(90L).start()
                        if (holdTriggered) {
                            holdTriggered = false
                            AutoWriterAccessibilityService.stopAll()
                        } else {
                            v.performClick()
                            val currentProfile = overlays[profile.id]?.profile ?: profile
                            handleButtonTap(currentProfile)
                        }
                        true
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        holdHandler.removeCallbacks(holdRunnable)
                        v.animate().scaleX(1f).scaleY(1f).setDuration(90L).start()
                        if (holdTriggered) {
                            holdTriggered = false
                            AutoWriterAccessibilityService.stopAll()
                        }
                        true
                    }
                    else -> false
                }
            }
        }
        styleButtonView(view, profile, isTyping)

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

        try {
            windowManager.addView(view, params)
            val entry = OverlayEntry(view = view, params = params, profile = profile)
            overlays[profile.id] = entry
            applyPosition(entry)
        } catch (_: Exception) {
            // Safely ignore if window token or permission revoked concurrently.
        }
    }

    private fun styleButtonView(view: TextView, profile: FloatingButtonProfile, isTyping: Boolean) {
        val accentColor = profile.colorHex.toInt()
        val fillColor = if (isTyping) accentColor else Color.parseColor("#E80E1420")
        val textColor = if (isTyping) Color.parseColor("#041A24") else accentColor
        val strokeColor = if (isTyping) Color.WHITE else accentColor

        view.text = when {
            isTyping && isHoldTyping -> "⚡"
            isTyping -> "■"
            else -> profile.displayBadge()
        }
        view.setTextColor(textColor)
        view.setTextSize(
            TypedValue.COMPLEX_UNIT_SP,
            when {
                isTyping -> 16f
                profile.displayBadge().length >= 3 -> 11f
                else -> 14f
            }
        )
        view.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(fillColor)
            setStroke(dp(if (isTyping) 3 else 2), strokeColor)
        }
    }

    private fun handleButtonHoldStart(profile: FloatingButtonProfile) {
        val dispatched = AutoWriterAccessibilityService.triggerContinuousHold(profile)
        if (!dispatched) {
            notifyAccessibilityMissing()
        }
    }

    private fun handleButtonTap(profile: FloatingButtonProfile) {
        val dispatched = AutoWriterAccessibilityService.triggerButton(profile)
        if (!dispatched) {
            notifyAccessibilityMissing()
        }
    }

    private fun notifyAccessibilityMissing() {
        Toast.makeText(
            this,
            getString(R.string.a11y_required_toast),
            Toast.LENGTH_LONG
        ).show()
        runCatching {
            startActivity(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }
    }

    private fun applyPosition(entry: OverlayEntry) {
        val (screenW, screenH) = screenSizePx()
        val clamped = entry.profile.position.clamped()
        val sizePx = dp(BUTTON_SIZE_DP)
        entry.params.x = ((screenW - sizePx) * clamped.xFraction)
            .toInt()
            .coerceIn(0, (screenW - sizePx).coerceAtLeast(0))
        entry.params.y = ((screenH - sizePx) * clamped.yFraction)
            .toInt()
            .coerceIn(0, (screenH - sizePx).coerceAtLeast(0))
        runCatching {
            windowManager.updateViewLayout(entry.view, entry.params)
        }
    }

    private fun setAllVisibility(visibility: Int) {
        overlays.values.forEach { it.view.visibility = visibility }
    }

    private fun removeAllOverlays() {
        holdHandler.removeCallbacksAndMessages(null)
        overlays.values.forEach { entry ->
            runCatching { windowManager.removeView(entry.view) }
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
        private const val BUTTON_SIZE_DP = 48
        private const val HOLD_THRESHOLD_MS = 200L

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
