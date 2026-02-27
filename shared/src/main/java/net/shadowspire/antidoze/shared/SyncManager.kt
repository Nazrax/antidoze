package net.shadowspire.antidoze.shared

interface SyncManager {
    fun onSessionStarted(settings: Settings)
    fun onSessionStopped()
    fun onSettingsChanged(settings: Settings)
}

object NoOpSyncManager : SyncManager {
    override fun onSessionStarted(settings: Settings) = Unit
    override fun onSessionStopped() = Unit
    override fun onSettingsChanged(settings: Settings) = Unit
}
