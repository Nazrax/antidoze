package net.shadowspire.antidoze.shared

import android.os.VibrationEffect

/**
 * Converts a BuzzPattern into a VibrationEffect for playback.
 * Builds timings/amplitudes arrays from the steps, with no looping.
 */
fun BuzzPattern.toVibrationEffect(): VibrationEffect {
    val timings = mutableListOf<Long>()
    val amplitudes = mutableListOf<Int>()

    for (step in steps) {
        timings.add(step.onMs)
        amplitudes.add(VibrationEffect.DEFAULT_AMPLITUDE)
        if (step.offMs > 0) {
            timings.add(step.offMs)
            amplitudes.add(0)
        }
    }

    return VibrationEffect.createWaveform(
        timings.toLongArray(),
        amplitudes.toIntArray(),
        -1, // no repeat
    )
}
