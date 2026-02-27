package net.shadowspire.antidoze.wear

import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import net.shadowspire.antidoze.shared.toSettings

private const val PREFS_NAME = "antidoze_prefs"
private const val PREF_SYNC_ENABLED = "sync_enabled"
private const val KEY_SYNC_ENABLED = "sync_enabled"

class WearListenerService : WearableListenerService() {

    private val syncManager get() = (application as WearApplication).syncManager
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onMessageReceived(event: MessageEvent) {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        if (!prefs.getBoolean(PREF_SYNC_ENABLED, false)) return

        when (event.path) {
            PATH_START -> {
                val settings = event.data.toSettings()
                ContextCompat.startForegroundService(this, WearAntidozeService.startIntent(this, settings))
                mainHandler.post { syncManager.onRemoteStart?.invoke(settings) }
            }
            PATH_STOP -> {
                startService(WearAntidozeService.stopIntent(this))
                mainHandler.post { syncManager.onRemoteStop?.invoke() }
            }
        }
    }

    override fun onDataChanged(events: DataEventBuffer) {
        events.forEach { event ->
            if (event.dataItem.uri.path == PATH_PHONE_SYNC) {
                val enabled = DataMapItem.fromDataItem(event.dataItem)
                    .dataMap.getBoolean(KEY_SYNC_ENABLED, false)
                getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                    .edit().putBoolean("peer_sync_enabled", enabled).apply()
                mainHandler.post { syncManager.onPeerSyncStateChanged(enabled) }
            }
        }
    }
}
