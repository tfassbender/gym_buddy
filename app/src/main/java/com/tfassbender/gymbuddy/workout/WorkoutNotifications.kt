package com.tfassbender.gymbuddy.workout

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.tfassbender.gymbuddy.MainActivity
import com.tfassbender.gymbuddy.R
import com.tfassbender.gymbuddy.domain.workout.WorkoutState
import java.util.Locale

/** The ongoing notification of a running workout. The countdown is drawn by the system chronometer. */
class WorkoutNotifications(private val context: Context) {

    private val manager = context.getSystemService(NotificationManager::class.java)

    init {
        val channel = NotificationChannel(CHANNEL_ID, context.getString(R.string.notification_channel_workout), NotificationManager.IMPORTANCE_LOW)
        manager.createNotificationChannel(channel)
    }

    fun placeholder() = builder().setContentTitle(context.getString(R.string.workout_running)).build()

    fun show(state: WorkoutState) {
        val now = System.currentTimeMillis()
        val rest = state.activeRest(now)?.takeIf { !state.isPaused }
        val builder = builder().setContentTitle(state.planName ?: context.getString(R.string.workout_free))
        when {
            state.isPaused -> builder.setContentText(context.getString(R.string.workout_paused))
            rest != null -> builder
                .setContentText(context.getString(R.string.workout_rest))
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setWhen(rest.endsAt)
                .setShowWhen(true)
            else -> builder
                .setContentText(currentSetText(state))
                .setUsesChronometer(true)
                .setWhen(now - state.activeDurationMs(now))
                .setShowWhen(true)
        }
        manager.notify(NOTIFICATION_ID, builder.build())
    }

    private fun currentSetText(state: WorkoutState): String {
        val exercise = state.currentExercise ?: return context.getString(R.string.workout_all_done)
        val language = if (Locale.getDefault().language == "de") "de" else "en"
        val setNumber = exercise.doneSetCount + 1
        return context.getString(R.string.workout_notification_set, exercise.displayName(language), setNumber, exercise.sets.size)
    }

    private fun builder(): NotificationCompat.Builder {
        val openApp = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setContentIntent(openApp)
    }

    companion object {
        const val CHANNEL_ID = "workout"
        const val NOTIFICATION_ID = 1
    }
}
