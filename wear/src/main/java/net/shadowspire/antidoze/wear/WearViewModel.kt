package net.shadowspire.antidoze.wear

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import net.shadowspire.antidoze.shared.BuzzPattern
import net.shadowspire.antidoze.shared.Session
import net.shadowspire.antidoze.shared.Settings

class WearViewModel(app: Application) : AndroidViewModel(app) {

    private val syncManager get() = getApplication<WearApplication>().syncManager

    var settings by mutableStateOf(Settings())
        private set

    var session by mutableStateOf(Session())
        private set

    fun updateMinInterval(ms: Long) {
        settings = settings.copy(
            minIntervalMs = ms,
            maxIntervalMs = maxOf(ms, settings.maxIntervalMs),
        )
        if (session.isRunning) syncManager.onSettingsChanged(settings)
    }

    fun updateMaxInterval(ms: Long) {
        settings = settings.copy(
            minIntervalMs = minOf(ms, settings.minIntervalMs),
            maxIntervalMs = ms,
        )
        if (session.isRunning) syncManager.onSettingsChanged(settings)
    }

    fun updateBuzzPattern(pattern: BuzzPattern) {
        settings = settings.copy(buzzPattern = pattern)
        if (session.isRunning) syncManager.onSettingsChanged(settings)
    }

    fun start() {
        session = Session(isRunning = true, startedAt = System.currentTimeMillis())
        ContextCompat.startForegroundService(getApplication(), WearAntidozeService.startIntent(getApplication(), settings))
        syncManager.onSessionStarted(settings)
    }

    fun stop() {
        session = Session()
        getApplication<Application>().startService(WearAntidozeService.stopIntent(getApplication()))
        syncManager.onSessionStopped()
    }
}
