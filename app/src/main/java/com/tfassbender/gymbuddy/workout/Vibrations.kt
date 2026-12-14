package com.tfassbender.gymbuddy.workout

import android.content.Context
import android.os.VibrationEffect
import android.os.VibratorManager

/** Vibration patterns of the rest timer (plan.md §3). */
object Vibrations {

    /** Two short pulses: the rest ends soon. */
    fun restWarning(context: Context) = vibrate(context, longArrayOf(0, 150, 150, 150))

    /** One long pulse: the rest is over, next set. */
    fun restOver(context: Context) = vibrate(context, longArrayOf(0, 700))

    private fun vibrate(context: Context, pattern: LongArray) {
        val vibrator = context.getSystemService(VibratorManager::class.java)?.defaultVibrator ?: return
        vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
    }
}
