package net.shadowspire.antidoze.wear

import android.content.Context
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import net.shadowspire.antidoze.shared.Settings
import net.shadowspire.antidoze.shared.StartPayload
import net.shadowspire.antidoze.shared.SyncManager
import net.shadowspire.antidoze.shared.toBytes
import net.shadowspire.antidoze.shared.toNextAlarmBytes

private const val PREFS_NAME = "antidoze_prefs"
private const val PREF_PEER_SYNC_ENABLED = "peer_sync_enabled"

const val PATH_WATCH_SYNC = "/antidoze/sync/watch"
const val PATH_PHONE_SYNC = "/antidoze/sync/phone"
const val PATH_START = "/antidoze/start"
const val PATH_STOP = "/antidoze/stop"
/** Sent by the authority after each vibration with the next alarm epoch ms. */
const val PATH_NEXT = "/antidoze/next"
private const val KEY_SYNC_ENABLED = "sync_enabled"

class WearWearableSyncManager(private val context: Context) : SyncManager {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override val peerSyncEnabled: Boolean
        get() = prefs.getBoolean(PREF_PEER_SYNC_ENABLED, false)

    override var onRemoteStart: ((Settings) -> Unit)? = null
    override var onRemoteStop: (() -> Unit)? = null
    override var onRemoteNextAlarm: ((Long) -> Unit)? = null

    override fun publishSyncEnabled(enabled: Boolean) {
        val request = PutDataMapRequest.create(PATH_WATCH_SYNC).apply {
            dataMap.putBoolean(KEY_SYNC_ENABLED, enabled)
        }.asPutDataRequest().setUrgent()
        Wearable.getDataClient(context).putDataItem(request)
    }

    override fun onSessionStarted(syncEnabled: Boolean, settings: Settings, nextVibrateAt: Long) {
        // Send whenever local sync is on — don't gate on peerSyncEnabled. The peer's
        // DataItem may not have been delivered yet (race on first use), and the receiver
        // already enforces its own sync-enabled guard.
        if (syncEnabled) {
            sendMessageToAllNodes(PATH_START, StartPayload(settings, nextVibrateAt).toBytes())
        }
    }

    override fun onSessionStopped(syncEnabled: Boolean) {
        if (syncEnabled) {
            sendMessageToAllNodes(PATH_STOP, byteArrayOf())
        }
    }

    override fun onSettingsChanged(settings: Settings) = Unit

    override fun onNextAlarmScheduled(syncEnabled: Boolean, nextVibrateAt: Long) {
        if (syncEnabled) {
            sendMessageToAllNodes(PATH_NEXT, nextVibrateAt.toNextAlarmBytes())
        }
    }

    override fun onPeerSyncStateChanged(enabled: Boolean) {
        prefs.edit().putBoolean(PREF_PEER_SYNC_ENABLED, enabled).apply()
    }

    private fun sendMessageToAllNodes(path: String, data: ByteArray) {
        Wearable.getNodeClient(context).connectedNodes.addOnSuccessListener { nodes ->
            nodes.forEach { node ->
                Wearable.getMessageClient(context).sendMessage(node.id, path, data)
            }
        }
    }
}
