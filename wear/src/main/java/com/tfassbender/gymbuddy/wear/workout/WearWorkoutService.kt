package com.tfassbender.gymbuddy.wear.workout

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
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
import kotlinx.coroutines.flow.first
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
    private var heartRateJob: Job? = null
    private var lastRestKey: Pair<String, Long>? = null
    private var sessionId: String? = null

    /** Held during a rest: while the CPU sleeps (screen off), the timer below would not run. */
    private val wakeLock by lazy {
        getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "GymBuddy:rest").apply { setReferenceCounted(false) }
    }

    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, getString(R.string.workout_running), NotificationManager.IMPORTANCE_LOW),
        )
        manager.cancel(OPEN_APP_NOTIFICATION_ID)
        goToForeground(null)
        scope.launch {
            container.catalogStore.load() // the vibration and heart rate settings, after a restart by the system
            container.workoutRepository.running.collect { state ->
                if (state == null) {
                    sessionId?.let { container.workoutRepository.onEndedElsewhere(it) }
                    container.heartRate.stop()
                    stopSelf()
                } else {
                    onState(state)
                }
            }
        }
    }

    /** Called again when the app is opened: a service started in the background may only now use the sensor. */
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        scope.launch {
            val state = container.workoutRepository.running.first() ?: return@launch
            goToForeground(state)
            updateHeartRate()
        }
        return START_STICKY
    }

    private fun goToForeground(state: WorkoutState?) {
        val notification = ongoingNotification(state)
        // Type "health" needs the heart rate permission, which does not count while the app is in the background.
        if (container.heartRate.hasPermission()) {
            try {
                val types = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
                ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, types)
                return
            } catch (e: SecurityException) {
                Log.i(TAG, "No heart rate until the app is opened", e)
            }
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        wakeLock.release()
        CoroutineScope(Dispatchers.Main).launch {
            // From now on the phone has to vibrate.
            sessionId?.let { container.workoutRepository.setAlertsActive(it, false) }
            // The exercise must not outlive the workout, or the sensor keeps running.
            container.heartRate.stop()
        }
        super.onDestroy()
    }

    private fun onState(state: WorkoutState) {
        if (sessionId != state.sessionId) {
            sessionId = state.sessionId
            scope.launch { container.workoutRepository.setAlertsActive(state.sessionId, true) }
            recordHeartRate(state.sessionId)
        }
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

    /** Moves the measured heart rate into the journal every minute, so a crash loses only little of it. */
    private fun recordHeartRate(sessionId: String) {
        heartRateJob?.cancel()
        heartRateJob = scope.launch {
            while (true) {
                delay(HEART_RATE_RECORD_INTERVAL_MS)
                container.workoutRepository.recordHeartRate(sessionId)
            }
        }
    }

    private fun scheduleRestAlarms(state: WorkoutState) {
        val rest = state.rest?.takeIf { !state.isPaused }
        val key = rest?.let { state.sessionId to it.endsAt }
        if (key == lastRestKey) return
        lastRestKey = key
        restAlarmJob?.cancel()
        wakeLock.release()
        if (rest == null) return
        // Released by its timeout, shortly after the vibration.
        if (rest.endsAt > now()) wakeLock.acquire(rest.endsAt - now() + WAKE_LOCK_MARGIN_MS)
        restAlarmJob = scope.launch {
            if (rest.endsAt > now()) {
                delay(rest.endsAt - now())
                // The watch has no settings screen: it follows the phone's setting from the synced catalog.
                val vibrate = container.catalogStore.catalog.value?.restEndVibration ?: Defaults.REST_END_VIBRATION
                if (vibrate) {
                    Log.i(TAG, "Rest over, vibrating")
                    Vibrations.restOver(this@WearWorkoutService)
                }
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

        private const val TAG = "GymBuddyWorkout"
        private const val OPEN_APP_CHANNEL_ID = "open_app"
        private const val OPEN_APP_NOTIFICATION_ID = 2
        private const val WAKE_LOCK_MARGIN_MS = 5_000L
        private const val HEART_RATE_RECORD_INTERVAL_MS = 60_000L

        fun start(context: Context) {
            context.startForegroundService(Intent(context, WearWorkoutService::class.java))
        }

        /**
         * For a workout that arrives from the phone while the watch app is closed. If the system does not
         * allow starting the service from the background, a notification offers to open the app instead.
         */
        fun startFromBackground(context: Context) {
            try {
                start(context)
            } catch (e: IllegalStateException) { // ForegroundServiceStartNotAllowedException, new in Android 12
                Log.i(TAG, "Service start not allowed in the background", e)
                askToOpenApp(context)
            }
        }

        private fun askToOpenApp(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(OPEN_APP_CHANNEL_ID, context.getString(R.string.workout_on_phone), NotificationManager.IMPORTANCE_HIGH),
            )
            val openApp = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE,
            )
            val notification = NotificationCompat.Builder(context, OPEN_APP_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.workout_on_phone))
                .setContentText(context.getString(R.string.workout_on_phone_hint))
                .setContentIntent(openApp)
                .setAutoCancel(true)
                // Every set done on the phone comes through here; alert only for the first one.
                .setOnlyAlertOnce(true)
                .build()
            manager.notify(OPEN_APP_NOTIFICATION_ID, notification)
        }
    }
}
