package com.example.audio

import kotlin.math.pow

object VolumeCurve {

    private const val TAIL_FADE_OUT_MS = 350L

    /**
     * Computes player gain in [0f, 1f] for a progressive volume envelope:
     * - Starts at 0.0f (silent)
     * - Smoothly ramps up using a perceptual curve (p^1.8) over [rampDurationSeconds]
     * - Holds at [maxVolumePercent] / 100f until near [totalDurationSeconds]
     * - Gently fades out over the final 350ms to prevent speaker click/pop
     */
    fun computeGain(
        elapsedMillis: Long,
        rampDurationSeconds: Int,
        maxVolumePercent: Int,
        totalDurationSeconds: Int
    ): Float {
        if (elapsedMillis <= 0L) return 0f
        val totalMs = (totalDurationSeconds.coerceAtLeast(1)) * 1000L
        if (elapsedMillis >= totalMs) return 0f

        val maxGain = (maxVolumePercent.coerceIn(0, 100) / 100f)
        val effectiveRampMs = (rampDurationSeconds.coerceIn(0, totalDurationSeconds)) * 1000L

        val rampGain = if (effectiveRampMs <= 0L || elapsedMillis >= effectiveRampMs) {
            maxGain
        } else {
            val linearProgress = (elapsedMillis.toFloat() / effectiveRampMs.toFloat()).coerceIn(0f, 1f)
            maxGain * linearProgress.pow(1.8f)
        }

        val remainingMs = totalMs - elapsedMillis
        return if (totalMs > TAIL_FADE_OUT_MS * 2 && remainingMs < TAIL_FADE_OUT_MS) {
            val tailFactor = (remainingMs.toFloat() / TAIL_FADE_OUT_MS.toFloat()).coerceIn(0f, 1f)
            (rampGain * tailFactor).coerceIn(0f, 1f)
        } else {
            rampGain.coerceIn(0f, 1f)
        }
    }
}
