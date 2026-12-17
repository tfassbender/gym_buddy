package com.tfassbender.gymbuddy.wear.workout

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager

/** Vibration patterns of the rest timer (plan.md §3). Same patterns as on the phone. */
object Vibrations {

    /** One long pulse: the rest is over, next set. */
    fun restOver(context: Context) = vibrate(context, longArrayOf(0, 700))

    private fun vibrate(context: Context, pattern: LongArray) {
        val vibrator = context.getSystemService(VibratorManager::class.java)?.defaultVibrator ?: return
        val effect = VibrationEffect.createWaveform(pattern, -1)
        // As an alarm: other vibrations are dropped by the system while the screen is off or in silent mode.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            @Suppress("DEPRECATION") // the replacement needs Android 13
            vibrator.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
        }
    }
}
