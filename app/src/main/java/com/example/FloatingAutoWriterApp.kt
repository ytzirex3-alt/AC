package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.example.data.SettingsRepository
import com.example.engine.AutoWriterEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class AppContainer(application: Application) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val settingsRepository = SettingsRepository(application)
    val autoWriterEngine = AutoWriterEngine(
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
        onSessionRecorded = { charsWritten, peakCps ->
            settingsRepository.recordWriteSession(charsWritten, peakCps)
        }
    )
}

class FloatingAutoWriterApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return

            val serviceChannel = NotificationChannel(
                CHANNEL_OVERLAY_SERVICE,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_desc)
                setShowBadge(false)
            }

            val bootChannel = NotificationChannel(
                CHANNEL_BOOT_RESTORE,
                getString(R.string.notif_boot_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = getString(R.string.perm_boot_desc)
            }

            manager.createNotificationChannel(serviceChannel)
            manager.createNotificationChannel(bootChannel)
        }
    }

    companion object {
        const val CHANNEL_OVERLAY_SERVICE = "floating_writer_service"
        const val CHANNEL_BOOT_RESTORE = "floating_writer_boot"
    }
}
