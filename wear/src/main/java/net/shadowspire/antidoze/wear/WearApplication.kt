package net.shadowspire.antidoze.wear

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import net.shadowspire.antidoze.shared.NoOpSyncManager
import net.shadowspire.antidoze.shared.SyncManager

class WearApplication : Application() {

    val syncManager: SyncManager = NoOpSyncManager

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            WearAntidozeService.CHANNEL_ID,
            "Antidoze Session",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Shown while an Antidoze session is running"
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }
}
