package com.tfassbender.gymbuddy.workout

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import com.tfassbender.gymbuddy.GymBuddyApp
import com.tfassbender.gymbuddy.domain.Defaults
import com.tfassbender.gymbuddy.domain.workout.WorkoutState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Keeps a running workout alive while the app is in the background or the screen is off:
 * shows the ongoing notification (with the rest countdown), vibrates before and at the end of a rest,
 * and ends forgotten workouts. Stops itself when no workout is running.
 */
class WorkoutService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var restAlarmJob: Job? = null
    private var autoEndJob: Job? = null
    private var lastRestKey: Pair<String, Long>? = null

    /** Held during a rest: while the CPU sleeps (screen off), the timer below would not run. */
    private val wakeLock by lazy {
        getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "GymBuddy:rest").apply { setReferenceCounted(false) }
    }

    private val container get() = (application as GymBuddyApp).container
    private lateinit var notifications: WorkoutNotifications

    override fun onCreate() {
        super.onCreate()
        notifications = WorkoutNotifications(this)
        // Must be in the foreground right away (within a few seconds of startForegroundService).
        ServiceCompat.startForeground(
            this, WorkoutNotifications.NOTIFICATION_ID, notifications.placeholder(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
        )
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
        wakeLock.release()
        super.onDestroy()
    }

    private fun onState(state: WorkoutState) {
        notifications.show(state)
        scheduleRestAlarms(state)
        scheduleAutoEnd(state)
    }

    /**
     * Vibration at the end of a rest (if switched on); rescheduled when the rest changes. The phone only
     * vibrates if no watch does: in the gym it is often in a pocket or a locker.
     */
    private fun scheduleRestAlarms(state: WorkoutState) {
        val rest = state.rest?.takeIf { !state.isPaused }
        val key = rest?.let { state.sessionId to it.endsAt }
        if (key == lastRestKey) return
        lastRestKey = key
        restAlarmJob?.cancel()
        wakeLock.release()
        if (rest == null) return
        // Released by its timeout, which leaves enough time to ask for the watch and to vibrate.
        if (rest.endsAt > now()) wakeLock.acquire(rest.endsAt - now() + WAKE_LOCK_MARGIN_MS)
        restAlarmJob = scope.launch {
            if (rest.endsAt > now()) {
                delay(rest.endsAt - now())
                val vibrate = container.settingsRepository.current().restEndVibration &&
                    !container.workoutRepository.watchHandlesAlerts(state.sessionId)
                if (vibrate) Vibrations.restOver(this@WorkoutService)
            }
            // The countdown is over: show the next set instead of a rest running below zero.
            notifications.show(state)
        }
    }

    private fun scheduleAutoEnd(state: WorkoutState) {
        autoEndJob?.cancel()
        autoEndJob = scope.launch {
            delay((state.lastEntryAt + Defaults.AUTO_END_AFTER_MS - now()).coerceAtLeast(0))
            container.workoutRepository.finishStaleWorkouts()
        }
    }

    private fun now() = System.currentTimeMillis()

    companion object {
        private const val WAKE_LOCK_MARGIN_MS = 5_000L

        fun start(context: Context) {
            context.startForegroundService(Intent(context, WorkoutService::class.java))
        }
    }
}
