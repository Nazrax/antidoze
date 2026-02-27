package net.shadowspire.antidoze.shared

data class BuzzStep(val onMs: Long, val offMs: Long)

data class BuzzPattern(val name: String, val steps: List<BuzzStep>)

data class Settings(
    val minIntervalMs: Long = 60_000L,
    val maxIntervalMs: Long = 300_000L,
    val buzzPattern: BuzzPattern = BuzzPatterns.all.first(),
)

data class Session(
    val isRunning: Boolean = false,
    val startedAt: Long? = null,
    val nextVibrateAt: Long? = null,
)
