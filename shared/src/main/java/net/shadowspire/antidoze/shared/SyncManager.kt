package net.shadowspire.antidoze.shared

interface SyncManager {
    /** Whether the paired device last reported sync as enabled. */
    val peerSyncEnabled: Boolean

    /** Called (on main thread) when the remote device initiates a session start. */
    var onRemoteStart: ((Settings) -> Unit)?

    /** Called (on main thread) when the remote device stops the session. */
    var onRemoteStop: (() -> Unit)?

    /**
     * Called (on main thread) when the remote authority schedules the next vibration.
     * The follower uses this to reschedule its own alarm to the same epoch ms.
     */
    var onRemoteNextAlarm: ((nextVibrateAt: Long) -> Unit)?

    /** Publish this device's sync-enabled preference to the peer. */
    fun publishSyncEnabled(enabled: Boolean)

    /**
     * Called when a local session starts.
     * Sends a START message to the peer (if both have sync on) containing the settings
     * and the first [nextVibrateAt] epoch ms so both devices buzz at the same time.
     */
    fun onSessionStarted(syncEnabled: Boolean, settings: Settings, nextVibrateAt: Long)

    /** Called when a local session stops; sends stop command to peer if sync is on. */
    fun onSessionStopped(syncEnabled: Boolean)

    /** Called when settings change mid-session (no-op for sync transport). */
    fun onSettingsChanged(settings: Settings)

    /**
     * Called by the authority's service after each vibration with the newly scheduled
     * alarm time. Sends a NEXT message to the peer so it can reschedule to match.
     */
    fun onNextAlarmScheduled(syncEnabled: Boolean, nextVibrateAt: Long)

    /** Called by the WearableListenerService when the peer's sync state changes. */
    fun onPeerSyncStateChanged(enabled: Boolean)
}

object NoOpSyncManager : SyncManager {
    override val peerSyncEnabled: Boolean = false
    override var onRemoteStart: ((Settings) -> Unit)? = null
    override var onRemoteStop: (() -> Unit)? = null
    override var onRemoteNextAlarm: ((Long) -> Unit)? = null
    override fun publishSyncEnabled(enabled: Boolean) = Unit
    override fun onSessionStarted(syncEnabled: Boolean, settings: Settings, nextVibrateAt: Long) = Unit
    override fun onSessionStopped(syncEnabled: Boolean) = Unit
    override fun onSettingsChanged(settings: Settings) = Unit
    override fun onNextAlarmScheduled(syncEnabled: Boolean, nextVibrateAt: Long) = Unit
    override fun onPeerSyncStateChanged(enabled: Boolean) = Unit
}
