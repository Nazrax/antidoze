package net.shadowspire.antidoze.shared

import android.os.Bundle

private const val KEY_MIN_INTERVAL = "minIntervalMs"
private const val KEY_MAX_INTERVAL = "maxIntervalMs"
private const val KEY_BUZZ_PATTERN = "buzzPattern"

fun Settings.toBundle(): Bundle = Bundle().apply {
    putLong(KEY_MIN_INTERVAL, minIntervalMs)
    putLong(KEY_MAX_INTERVAL, maxIntervalMs)
    putString(KEY_BUZZ_PATTERN, buzzPattern.name)
}

fun Bundle.toSettings(): Settings {
    val patternName = getString(KEY_BUZZ_PATTERN) ?: ""
    val pattern = BuzzPatterns.all.find { it.name == patternName } ?: BuzzPatterns.all.first()
    return Settings(
        minIntervalMs = getLong(KEY_MIN_INTERVAL, 60_000L),
        maxIntervalMs = getLong(KEY_MAX_INTERVAL, 300_000L),
        buzzPattern = pattern,
    )
}
