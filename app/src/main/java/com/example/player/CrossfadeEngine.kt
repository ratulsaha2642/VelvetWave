package com.example.player

import androidx.media3.common.Player
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure audio-fade curve & transition timing policy shared by [PlaybackService] and unit tests.
 */
object CrossfadeEngine {

    /**
     * Equal-power (cosine/sine) gain curve preserves constant perceived acoustic loudness
     * across overlapping crossfades without a mid-transition volume dip.
     */
    fun equalPowerGains(fraction: Float, masterVolume: Float): Pair<Float, Float> {
        val f = fraction.coerceIn(0f, 1f)
        val vol = masterVolume.coerceIn(0f, 1f)
        val angle = f * (PI / 2.0)
        val outgoing = (cos(angle) * vol).toFloat().coerceIn(0f, 1f)
        val incoming = (sin(angle) * vol).toFloat().coerceIn(0f, 1f)
        return outgoing to incoming
    }

    /**
     * Returns true when dual-player overlap crossfade should begin before natural track end.
     * Disabled on [isExtremeLowEnd] devices where running two parallel audio decoders is unsafe.
     */
    fun shouldTriggerOverlapCrossfade(
        crossfadeEnabled: Boolean,
        crossfadeSeconds: Int,
        isExtremeLowEnd: Boolean,
        hasNextItem: Boolean,
        repeatMode: Int,
        isPlaying: Boolean,
        durationMs: Long,
        positionMs: Long
    ): Boolean {
        if (!crossfadeEnabled || crossfadeSeconds <= 0 || isExtremeLowEnd) return false
        if (!isPlaying || !hasNextItem || repeatMode == Player.REPEAT_MODE_ONE) return false
        val crossfadeMs = crossfadeSeconds.coerceIn(1, 12) * 1_000L
        if (durationMs < crossfadeMs * 2L) return false
        val remainingMs = durationMs - positionMs
        return remainingMs in 250L..crossfadeMs
    }

    /**
     * Computes scaled tail volume during single-player fade-out (low-RAM crossfade fallback
     * or explicit Fade-Out setting). Returns null outside the tail window.
     */
    fun computeTailFadeVolume(
        crossfadeEnabled: Boolean,
        crossfadeSeconds: Int,
        fadeOutEnabled: Boolean,
        fadeDurationSeconds: Int,
        isExtremeLowEnd: Boolean,
        masterVolume: Float,
        isMuted: Boolean,
        durationMs: Long,
        positionMs: Long
    ): Float? {
        if (isMuted || masterVolume <= 0f) return null
        val fadeSecs = when {
            isExtremeLowEnd && crossfadeEnabled && crossfadeSeconds > 0 -> crossfadeSeconds.coerceIn(1, 6)
            fadeOutEnabled && fadeDurationSeconds > 0 -> fadeDurationSeconds.coerceIn(1, 8)
            else -> return null
        }
        val fadeMs = fadeSecs * 1_000L
        if (durationMs < fadeMs * 2L) return null
        val remainingMs = durationMs - positionMs
        if (remainingMs !in 0L..fadeMs) return null
        val fraction = (remainingMs.toFloat() / fadeMs.toFloat()).coerceIn(0f, 1f)
        return (masterVolume * fraction).coerceIn(0f, masterVolume)
    }
}
