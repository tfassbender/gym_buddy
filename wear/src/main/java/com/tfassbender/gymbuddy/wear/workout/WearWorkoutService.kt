package com.tfassbender.gymbuddy.wear.workout

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.wear.ongoing.OngoingActivity
import androidx.wear.ongoing.Status
import com.tfassbender.gymbuddy.domain.Defaults
import com.tfassbender.gymbuddy.domain.workout.WorkoutState
import com.tfassbender.gymbuddy.wear.GymBuddyWearApp
import com.tfassbender.gymbuddy.wear.MainActivity
import com.tfassbender.gymbuddy.wear.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Keeps a running workout alive on the watch (plan.md §3):
 * - the Ongoing Activity keeps the app in front when the screen turns off and shows an icon on the
 *   watch face with one-tap return,
 * - vibration before and at the end of a rest,
 * - automatic end of a forgotten workout.
 * Stops itself when no workout is running, so the normal system behavior applies again.
 */
class WearWorkoutService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val container get() = (application as GymBuddyWearApp).container
    private var restAlarmJob: Job? = null
    private var autoEndJob: Job? = null
    private var lastRestKey: Pair<String, Long>? = null

    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, getString(R.string.workout_running), NotificationManager.IMPORTANCE_LOW),
        )
        ServiceCompat.startForeground(this, NOTIFICATION_ID, ongoingNotification(null), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        scope.launch {
            container.workoutRepository.running.collect { state ->
                if (state == null) stopSelf() else onState(state)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun onState(state: WorkoutState) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, ongoingNotification(state))
        scheduleRestAlarms(state)
        scheduleAutoEnd(state)
    }

    /** The notification with its Ongoing Activity: icon on the watch face, training time as status. */
    private fun ongoingNotification(state: WorkoutState?): android.app.Notification {
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE,
        )
        val title = state?.planName ?: getString(R.string.workout_running)
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setContentIntent(openApp)
        val now = System.currentTimeMillis()
        // The stopwatch counts from the start minus pauses, so it shows the training time.
        val stopwatchStart = state?.let { now - it.activeDurationMs(now) } ?: now
        val status = Status.Builder()
            .addTemplate("#name# · #time#")
            .addPart("name", Status.TextPart(title))
            .addPart("time", Status.StopwatchPart(stopwatchStart))
            .build()
        OngoingActivity.Builder(this, NOTIFICATION_ID, builder)
            .setStaticIcon(R.drawable.ic_notification)
            .setTouchIntent(openApp)
            .setStatus(status)
            .build()
            .apply(this)
        return builder.build()
    }

    private fun scheduleRestAlarms(state: WorkoutState) {
        val rest = state.rest?.takeIf { !state.isPaused }
        val key = rest?.let { state.sessionId to it.endsAt }
        if (key == lastRestKey) return
        lastRestKey = key
        restAlarmJob?.cancel()
        if (rest == null) return
        restAlarmJob = scope.launch {
            // The watch has no settings screen yet: it uses the default warning time.
            val warningAt = rest.endsAt - Defaults.REST_WARNING_SEC * 1000L
            if (warningAt > now()) {
                delay(warningAt - now())
                Vibrations.restWarning(this@WearWorkoutService)
            }
            if (rest.endsAt > now()) {
                delay(rest.endsAt - now())
                Vibrations.restOver(this@WearWorkoutService)
            }
        }
    }

    private fun scheduleAutoEnd(state: WorkoutState) {
        autoEndJob?.cancel()
        autoEndJob = scope.launch {
            delay((state.lastEntryAt + Defaults.AUTO_END_AFTER_MS - now()).coerceAtLeast(0))
            container.workoutRepository.catchUp()
        }
    }

    private fun now() = System.currentTimeMillis()

    companion object {
        private const val CHANNEL_ID = "workout"
        private const val NOTIFICATION_ID = 1

        fun start(context: Context) {
            context.startForegroundService(Intent(context, WearWorkoutService::class.java))
        }
    }
}
