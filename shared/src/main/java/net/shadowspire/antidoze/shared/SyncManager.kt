package net.shadowspire.antidoze.shared

interface SyncManager {
    /** Whether the paired device last reported sync as enabled. */
    val peerSyncEnabled: Boolean

    /** Called (on main thread) when the remote device initiates a session start. */
    var onRemoteStart: ((Settings) -> Unit)?

    /** Called (on main thread) when the remote device stops the session. */
    var onRemoteStop: (() -> Unit)?

    /** Publish this device's sync-enabled preference to the peer. */
    fun publishSyncEnabled(enabled: Boolean)

    /** Called when a local session starts; sends start command to peer if both have sync on. */
    fun onSessionStarted(syncEnabled: Boolean, settings: Settings)

    /** Called when a local session stops; sends stop command to peer if sync is on. */
    fun onSessionStopped(syncEnabled: Boolean)

    /** Called when settings change mid-session (no-op for sync transport). */
    fun onSettingsChanged(settings: Settings)

    /** Called by the WearableListenerService when the peer's sync state changes. */
    fun onPeerSyncStateChanged(enabled: Boolean)
}

object NoOpSyncManager : SyncManager {
    override val peerSyncEnabled: Boolean = false
    override var onRemoteStart: ((Settings) -> Unit)? = null
    override var onRemoteStop: (() -> Unit)? = null
    override fun publishSyncEnabled(enabled: Boolean) = Unit
    override fun onSessionStarted(syncEnabled: Boolean, settings: Settings) = Unit
    override fun onSessionStopped(syncEnabled: Boolean) = Unit
    override fun onSettingsChanged(settings: Settings) = Unit
    override fun onPeerSyncStateChanged(enabled: Boolean) = Unit
}
