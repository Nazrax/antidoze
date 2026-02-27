package net.shadowspire.antidoze.wear

import android.app.Application
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import net.shadowspire.antidoze.shared.BuzzPattern
import net.shadowspire.antidoze.shared.Session
import net.shadowspire.antidoze.shared.Settings

class WearViewModel(app: Application) : AndroidViewModel(app) {

    var settings by mutableStateOf(Settings())
        private set

    var session by mutableStateOf(Session())
        private set

    fun updateMinInterval(ms: Long) {
        settings = settings.copy(
            minIntervalMs = ms,
            maxIntervalMs = maxOf(ms, settings.maxIntervalMs),
        )
    }

    fun updateMaxInterval(ms: Long) {
        settings = settings.copy(
            minIntervalMs = minOf(ms, settings.minIntervalMs),
            maxIntervalMs = ms,
        )
    }

    fun updateBuzzPattern(pattern: BuzzPattern) {
        settings = settings.copy(buzzPattern = pattern)
    }

    fun start() {
        session = Session(isRunning = true, startedAt = System.currentTimeMillis())
        // TODO: bind and start WearAntidozeService
        Toast.makeText(getApplication(), "Session started", Toast.LENGTH_SHORT).show()
    }

    fun stop() {
        session = Session()
        // TODO: stop WearAntidozeService
        Toast.makeText(getApplication(), "Session stopped", Toast.LENGTH_SHORT).show()
    }
}
