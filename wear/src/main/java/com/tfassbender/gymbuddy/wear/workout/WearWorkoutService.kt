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
 * - vibration at the end of a rest (if switched on on the phone),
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
        // Type "health" only with the heart rate permission: starting it without throws a SecurityException.
        val types = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or
            (if (container.heartRate.hasPermission()) ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH else 0)
        ServiceCompat.startForeground(this, NOTIFICATION_ID, ongoingNotification(null), types)
        scope.launch {
            container.workoutRepository.running.collect { state ->
                if (state == null) {
                    container.heartRate.stop()
                    stopSelf()
                } else {
                    onState(state)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        // The exercise must not outlive the workout, or the sensor keeps running.
        CoroutineScope(Dispatchers.Main).launch { container.heartRate.stop() }
        super.onDestroy()
    }

    private fun onState(state: WorkoutState) {
        updateHeartRate()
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
            if (rest.endsAt > now()) {
                delay(rest.endsAt - now())
                // The watch has no settings screen: it follows the phone's setting from the synced catalog.
                val vibrate = container.catalogStore.catalog.value?.restEndVibration ?: Defaults.REST_END_VIBRATION
                if (vibrate) Vibrations.restOver(this@WearWorkoutService)
            }
        }
    }

    /** Heart rate follows the phone's setting (synced with the plans); default on. */
    private fun updateHeartRate() {
        val enabled = container.catalogStore.catalog.value?.heartRateEnabled ?: Defaults.HEART_RATE_ENABLED
        scope.launch { if (enabled) container.heartRate.start() else container.heartRate.stop() }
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
