package net.shadowspire.antidoze.shared

object IntervalOptions {
    val all: List<Long> = listOf(
	5_000L,
	10_000L,
        15_000L,
        30_000L,
        45_000L,
        60_000L,
        90_000L,
        120_000L,
        180_000L,
        240_000L,
        300_000L,
    )

    fun format(ms: Long): String = when {
        ms < 60_000L -> "${ms / 1000}s"
        ms % 60_000L == 0L -> "${ms / 60_000}m"
        else -> "${ms / 60_000}m ${(ms % 60_000) / 1000}s"
    }
}

object BuzzPatterns {
    val all: List<BuzzPattern> = listOf(
        BuzzPattern("Short",            listOf(BuzzStep(100, 0))),
        BuzzPattern("Long",             listOf(BuzzStep(500, 0))),
        BuzzPattern("Double short",     listOf(BuzzStep(100, 100), BuzzStep(100, 0))),
        BuzzPattern("Double long",      listOf(BuzzStep(500, 200), BuzzStep(500, 0))),
        BuzzPattern("Short-Long",       listOf(BuzzStep(100, 100), BuzzStep(500, 0))),
        BuzzPattern("Short-Long-Short", listOf(BuzzStep(100, 100), BuzzStep(500, 100), BuzzStep(100, 0))),
        BuzzPattern("Triple short",     listOf(BuzzStep(100, 100), BuzzStep(100, 100), BuzzStep(100, 0))),
    )
}
