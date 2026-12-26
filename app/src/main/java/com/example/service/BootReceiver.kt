package com.example.service

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import com.example.FloatingAutoWriterApp
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Restores the Floating Auto Writer service after device reboot or app update,
 * gracefully respecting Android 12+ background foreground-service restrictions.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? FloatingAutoWriterApp ?: return@launch
                val settings = app.container.settingsRepository.getSnapshot()
                if (!settings.restoreOnBoot || !settings.overlayServiceEnabled) return@launch
                if (!Settings.canDrawOverlays(context)) return@launch

                val started = FloatingOverlayService.sendAction(
                    context,
                    if (settings.overlayVisible) FloatingOverlayService.ACTION_START
                    else FloatingOverlayService.ACTION_HIDE
                )

                if (!started) {
                    postRestoreNotification(context)
                }
            } catch (_: Exception) {
                postRestoreNotification(context)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun postRestoreNotification(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context,
            200,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(
            context,
            FloatingAutoWriterApp.CHANNEL_BOOT_RESTORE
        )
            .setSmallIcon(android.R.drawable.ic_menu_edit)
            .setContentTitle(context.getString(R.string.notif_boot_title))
            .setContentText(context.getString(R.string.notif_boot_body))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            manager.notify(BOOT_NOTIF_ID, notification)
        }
    }

    companion object {
        private const val BOOT_NOTIF_ID = 4202
    }
}
