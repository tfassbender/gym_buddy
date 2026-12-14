package com.tfassbender.gymbuddy.workout

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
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
        super.onDestroy()
    }

    private fun onState(state: WorkoutState) {
        notifications.show(state)
        scheduleRestAlarms(state)
        scheduleAutoEnd(state)
    }

    /** Warning vibration before the rest ends and a longer one at the end; rescheduled when the rest changes. */
    private fun scheduleRestAlarms(state: WorkoutState) {
        val rest = state.rest?.takeIf { !state.isPaused }
        val key = rest?.let { state.sessionId to it.endsAt }
        if (key == lastRestKey) return
        lastRestKey = key
        restAlarmJob?.cancel()
        if (rest == null) return
        restAlarmJob = scope.launch {
            val warningSec = container.settingsRepository.current().restWarningSec
            val warningAt = rest.endsAt - warningSec * 1000L
            if (warningSec > 0 && warningAt > now()) {
                delay(warningAt - now())
                Vibrations.restWarning(this@WorkoutService)
            }
            if (rest.endsAt > now()) {
                delay(rest.endsAt - now())
                Vibrations.restOver(this@WorkoutService)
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
        fun start(context: Context) {
            context.startForegroundService(Intent(context, WorkoutService::class.java))
        }
    }
}
