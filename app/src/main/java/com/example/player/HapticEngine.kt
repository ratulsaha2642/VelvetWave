package com.example.player

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View

class HapticEngine(private val context: Context) {

    @Volatile
    var enabled: Boolean = true

    @Volatile
    var intensity: Float = 0.85f

    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun tick(view: View? = null) {
        if (!enabled) return
        if (view != null) {
            val handled = runCatching { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }.getOrDefault(false)
            if (handled) return
        }
        vibratePulse(durationMs = 14L, ampScale = 0.45f)
    }

    fun trackSkip(view: View? = null) {
        if (!enabled) return
        if (view != null) {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.CONTEXT_CLICK
            }
            if (runCatching { view.performHapticFeedback(constant) }.getOrDefault(false)) return
        }
        vibratePulse(durationMs = 26L, ampScale = 0.75f)
    }

    fun eqDetent(view: View? = null) {
        if (!enabled) return
        if (view != null) {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                HapticFeedbackConstants.TEXT_HANDLE_MOVE
            } else {
                HapticFeedbackConstants.CLOCK_TICK
            }
            if (runCatching { view.performHapticFeedback(constant) }.getOrDefault(false)) return
        }
        vibratePulse(durationMs = 18L, ampScale = 0.6f)
    }

    fun toggleConfirm(view: View? = null) {
        if (!enabled) return
        if (view != null) {
            if (runCatching { view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK) }.getOrDefault(false)) return
        }
        vibratePulse(durationMs = 20L, ampScale = 0.65f)
    }

    fun previewIntensity() {
        if (!enabled) return
        vibratePulse(durationMs = 22L, ampScale = 0.9f)
    }

    private fun vibratePulse(durationMs: Long, ampScale: Float) {
        val vib = vibrator ?: return
        runCatching {
            if (!vib.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val amp = (255 * intensity * ampScale).toInt().coerceIn(1, 255)
                vib.vibrate(VibrationEffect.createOneShot(durationMs, amp))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(durationMs)
            }
        }
    }
}
