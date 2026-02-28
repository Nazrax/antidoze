package net.shadowspire.antidoze.wear

import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import net.shadowspire.antidoze.shared.Settings
import net.shadowspire.antidoze.shared.toStartPayload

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
                // The phone is the session authority; it sends settings + first alarm time
                // so we schedule our alarm for the exact same epoch ms. Subsequent alarms
                // are computed deterministically on each device independently.
                val payload = event.data.toStartPayload()
                // Estimate how far our clock is ahead of the authority's clock.
                // deliveryDelay ≈ clockOffset + networkLatency; assuming small networkLatency
                // this is a good-enough estimate of clockOffset so both devices fire at the
                // same real-world instant despite minor clock drift between phone and watch.
                val clockOffsetMs = System.currentTimeMillis() - payload.sentAt
                // Persist settings so the service can recover them if Wear OS kills and
                // restarts it between buzzes (settings travel in every alarm PendingIntent).
                persistSettings(payload.settings)
                ContextCompat.startForegroundService(
                    this,
                    WearAntidozeService.startIntent(this, payload.settings, payload.nextVibrateAt, clockOffsetMs),
                )
                mainHandler.post { syncManager.onRemoteStart?.invoke(payload.settings) }
            }
            PATH_STOP -> {
                // startForegroundService, not startService: the app may have no foreground
                // component if Wear OS killed WearAntidozeService, and startService() throws
                // IllegalStateException from a background context on Android 8+.
                ContextCompat.startForegroundService(this, WearAntidozeService.stopIntent(this))
                mainHandler.post { syncManager.onRemoteStop?.invoke() }
            }
        }
    }

    /**
     * Writes settings to the SharedPreferences that the service reads on restart.
     * Uses the same keys as WearViewModel so both stay in sync.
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
