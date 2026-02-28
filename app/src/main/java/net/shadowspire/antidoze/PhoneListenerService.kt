package net.shadowspire.antidoze

import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import net.shadowspire.antidoze.shared.Settings
import net.shadowspire.antidoze.shared.toNextAlarmTime
import net.shadowspire.antidoze.shared.toStartPayload

private const val PREFS_NAME = "antidoze_prefs"
private const val PREF_SYNC_ENABLED = "sync_enabled"
private const val KEY_SYNC_ENABLED = "sync_enabled"

class PhoneListenerService : WearableListenerService() {

    private val syncManager get() = (application as AntidozeApplication).syncManager
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onMessageReceived(event: MessageEvent) {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        if (!prefs.getBoolean(PREF_SYNC_ENABLED, false)) return

        when (event.path) {
            PATH_START -> {
                // The watch is the session authority; it sends settings + first alarm time
                // so we schedule our alarm for the exact same epoch ms.
                val payload = event.data.toStartPayload()
                // Persist settings so the service can recover them if the OS kills and
                // restarts it between buzzes (ACTION_RESCHEDULE path).
                persistSettings(payload.settings)
                ContextCompat.startForegroundService(
                    this,
                    AntidozeService.startIntent(this, payload.settings, payload.nextVibrateAt, isAuthority = false),
                )
                mainHandler.post { syncManager.onRemoteStart?.invoke(payload.settings) }
            }
            PATH_STOP -> {
                ContextCompat.startForegroundService(this, AntidozeService.stopIntent(this))
                mainHandler.post { syncManager.onRemoteStop?.invoke() }
            }
            PATH_NEXT -> {
                // The authority fired and scheduled its next alarm; reschedule ours to match.
                // Use startForegroundService: startService() throws from a background context
                // (no foreground component) on Android 8+.
                val nextVibrateAt = event.data.toNextAlarmTime()
                ContextCompat.startForegroundService(this, AntidozeService.rescheduleIntent(this, nextVibrateAt))
                mainHandler.post { syncManager.onRemoteNextAlarm?.invoke(nextVibrateAt) }
            }
        }
    }

    /**
     * Writes settings to the SharedPreferences that the service reads on restart.
     * Uses the same keys as AntidozeViewModel so both stay in sync.
     */
    private fun persistSettings(settings: Settings) {
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit()
            .putLong("min_interval_ms", settings.minIntervalMs)
            .putLong("max_interval_ms", settings.maxIntervalMs)
            .putString("buzz_pattern", settings.buzzPattern.name)
            .apply()
    }

    override fun onDataChanged(events: DataEventBuffer) {
        events.forEach { event ->
            if (event.dataItem.uri.path == PATH_WATCH_SYNC) {
                val enabled = DataMapItem.fromDataItem(event.dataItem)
                    .dataMap.getBoolean(KEY_SYNC_ENABLED, false)
                getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                    .edit().putBoolean("peer_sync_enabled", enabled).apply()
                mainHandler.post { syncManager.onPeerSyncStateChanged(enabled) }
            }
        }
    }
}
