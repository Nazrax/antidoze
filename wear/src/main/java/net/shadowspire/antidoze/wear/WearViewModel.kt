package net.shadowspire.antidoze.wear

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import net.shadowspire.antidoze.shared.BuzzPattern
import net.shadowspire.antidoze.shared.BuzzPatterns
import net.shadowspire.antidoze.shared.Session
import net.shadowspire.antidoze.shared.Settings
import kotlin.random.Random

private const val PREFS_NAME = "antidoze_prefs"
private const val PREF_SYNC_ENABLED = "sync_enabled"
private const val PREF_MIN_INTERVAL = "min_interval_ms"
private const val PREF_MAX_INTERVAL = "max_interval_ms"
private const val PREF_BUZZ_PATTERN = "buzz_pattern"

class WearViewModel(app: Application) : AndroidViewModel(app) {

    private val syncManager get() = getApplication<WearApplication>().syncManager
    private val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var settings by mutableStateOf(loadSettings())
        private set

    var session by mutableStateOf(Session())
        private set

    var syncEnabled by mutableStateOf(prefs.getBoolean(PREF_SYNC_ENABLED, false))
        private set

    init {
        syncManager.onRemoteStart = { remoteSettings ->
            settings = remoteSettings
            session = Session(isRunning = true, startedAt = System.currentTimeMillis())
        }
        syncManager.onRemoteStop = {
            session = Session()
        }
        syncManager.onRemoteNextAlarm = { nextVibrateAt ->
            // Keep session state in sync so the running screen can display the next buzz time.
            session = session.copy(nextVibrateAt = nextVibrateAt)
        }
    }

    fun updateMinInterval(ms: Long) {
        settings = settings.copy(
            minIntervalMs = ms,
            maxIntervalMs = maxOf(ms, settings.maxIntervalMs),
        )
        persistSettings()
        if (session.isRunning) syncManager.onSettingsChanged(settings)
    }

    fun updateMaxInterval(ms: Long) {
        settings = settings.copy(
            minIntervalMs = minOf(ms, settings.minIntervalMs),
            maxIntervalMs = ms,
        )
        persistSettings()
        if (session.isRunning) syncManager.onSettingsChanged(settings)
    }

    fun updateBuzzPattern(pattern: BuzzPattern) {
        settings = settings.copy(buzzPattern = pattern)
        persistSettings()
        if (session.isRunning) syncManager.onSettingsChanged(settings)
    }

    fun toggleSync(enabled: Boolean) {
        syncEnabled = enabled
        prefs.edit().putBoolean(PREF_SYNC_ENABLED, enabled).apply()
        syncManager.publishSyncEnabled(enabled)
    }

    fun start() {
        // Compute the first alarm time here so we can hand the same epoch ms to both
        // the local service (to schedule the alarm) and the sync manager (to send it
        // to the peer). This guarantees both devices fire at the exact same moment.
        val nextVibrateAt = computeNextVibrateAt(settings)
        session = Session(isRunning = true, startedAt = System.currentTimeMillis(), nextVibrateAt = nextVibrateAt)
        ContextCompat.startForegroundService(
            getApplication(),
            WearAntidozeService.startIntent(getApplication(), settings, nextVibrateAt, isAuthority = true),
        )
        syncManager.onSessionStarted(syncEnabled, settings, nextVibrateAt)
    }

    fun stop() {
        session = Session()
        getApplication<Application>().startService(WearAntidozeService.stopIntent(getApplication()))
        syncManager.onSessionStopped(syncEnabled)
    }

    override fun onCleared() {
        super.onCleared()
        syncManager.onRemoteStart = null
        syncManager.onRemoteStop = null
        syncManager.onRemoteNextAlarm = null
    }

    private fun loadSettings(): Settings {
        val patternName = prefs.getString(PREF_BUZZ_PATTERN, null)
        val pattern = BuzzPatterns.all.find { it.name == patternName } ?: BuzzPatterns.all.first()
        return Settings(
            minIntervalMs = prefs.getLong(PREF_MIN_INTERVAL, 60_000L),
            maxIntervalMs = prefs.getLong(PREF_MAX_INTERVAL, 300_000L),
            buzzPattern = pattern,
        )
    }

    private fun persistSettings() {
        prefs.edit()
            .putLong(PREF_MIN_INTERVAL, settings.minIntervalMs)
            .putLong(PREF_MAX_INTERVAL, settings.maxIntervalMs)
            .putString(PREF_BUZZ_PATTERN, settings.buzzPattern.name)
            .apply()
    }

    /** Picks a random alarm offset within [minIntervalMs, maxIntervalMs) from now. */
    private fun computeNextVibrateAt(s: Settings): Long {
        val delayMs = if (s.minIntervalMs < s.maxIntervalMs)
            Random.nextLong(s.minIntervalMs, s.maxIntervalMs)
        else
            s.minIntervalMs
        return System.currentTimeMillis() + delayMs
    }
}
