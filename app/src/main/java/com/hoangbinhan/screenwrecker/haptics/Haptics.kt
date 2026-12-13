package com.hoangbinhan.screenwrecker.haptics

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Short vibration pulses for every hit. */
class Haptics(context: Context, var enabled: Boolean) {

    private val vibrator: Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

    private val hasAmplitude = vibrator?.hasAmplitudeControl() == true
    private var busyUntil = 0L

    /**
     * One pulse of [ms] at [strength] 0..1. A pulse already running is not cut short by a weaker
     * one unless [force] is set.
     */
    fun pulse(ms: Long, strength: Float, force: Boolean = false) {
        val v = vibrator ?: return
        if (!enabled || !v.hasVibrator()) return
        val now = SystemClock.uptimeMillis()
        if (!force && now < busyUntil) return
        busyUntil = now + ms
        val amp = if (hasAmplitude) (strength.coerceIn(0.05f, 1f) * 255).toInt().coerceIn(1, 255)
        else VibrationEffect.DEFAULT_AMPLITUDE
        try {
            v.vibrate(VibrationEffect.createOneShot(ms, amp))
        } catch (_: Exception) {
            // Some OEM builds throw when vibration is disabled system-wide; ignore.
        }
    }

    /** Explosion-style rumble: strong hit then fading tail. */
    fun boom() {
        val v = vibrator ?: return
        if (!enabled || !v.hasVibrator()) return
        busyUntil = SystemClock.uptimeMillis() + 420
        try {
            if (hasAmplitude) {
                v.vibrate(
                    VibrationEffect.createWaveform(
                        longArrayOf(0, 120, 30, 90, 30, 70, 20, 60),
                        intArrayOf(0, 255, 60, 200, 40, 140, 20, 80),
                        -1,
                    ),
                )
            } else {
                v.vibrate(VibrationEffect.createOneShot(380, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        } catch (_: Exception) {
        }
    }

    fun cancel() {
        try {
            vibrator?.cancel()
        } catch (_: Exception) {
        }
        busyUntil = 0
    }
}
