package com.tfassbender.gymbuddy.wear.workout

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.concurrent.futures.await
import androidx.health.services.client.ExerciseUpdateCallback
import androidx.health.services.client.HealthServices
import androidx.health.services.client.data.Availability
import androidx.health.services.client.data.DataType
import androidx.health.services.client.data.ExerciseConfig
import androidx.health.services.client.data.ExerciseLapSummary
import androidx.health.services.client.data.ExerciseTrackedStatus
import androidx.health.services.client.data.ExerciseType
import androidx.health.services.client.data.ExerciseUpdate
import com.tfassbender.gymbuddy.domain.HeartRateBuffer
import com.tfassbender.gymbuddy.domain.HeartRateSample
import java.time.Instant
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Heart rate during a workout via a Health Services exercise (plan.md §3). The exercise keeps the
 * optical sensor running while the screen is off; Health Services batches the readings then.
 * Only one app can own an exercise: if another app (e.g. Samsung Health) runs one, we do not take
 * it over and simply measure nothing.
 */
class HeartRateTracker(private val context: Context) {
    private val client by lazy { HealthServices.getClient(context).exerciseClient }

    private val _bpm = MutableStateFlow<Int?>(null)
    /** The latest heart rate, or null while nothing is measured. */
    val bpm: StateFlow<Int?> = _bpm.asStateFlow()

    /** The readings that are not stored in the journal yet. Guarded by its own lock. */
    private val buffer = HeartRateBuffer()

    private var active = false
    // The workout service asks on every state change; start and stop must not overlap.
    private val mutex = Mutex()

    private val callback = object : ExerciseUpdateCallback {
        override fun onExerciseUpdateReceived(update: ExerciseUpdate) {
            // With the screen off, one update brings the readings of the last minutes at once, so keep them all.
            val readings = update.latestMetrics.getData(DataType.HEART_RATE_BPM).filter { it.value > 0 }
            val bootTime = Instant.ofEpochMilli(System.currentTimeMillis() - SystemClock.elapsedRealtime())
            synchronized(buffer) {
                readings.forEach { buffer.add(it.getTimeInstant(bootTime).toEpochMilli(), it.value.roundToInt()) }
            }
            val latest = readings.lastOrNull()?.value
            if (latest != null) {
                _bpm.value = latest.roundToInt()
                Log.d(TAG, "heart rate ${_bpm.value}")
            }
            if (update.exerciseStateInfo.state.isEnded) _bpm.value = null
        }

        override fun onLapSummaryReceived(lapSummary: ExerciseLapSummary) = Unit
        override fun onRegistered() = Unit
        override fun onRegistrationFailed(throwable: Throwable) {
            Log.w(TAG, "Exercise callback registration failed", throwable)
        }

        override fun onAvailabilityChanged(dataType: DataType<*, *>, availability: Availability) {
            Log.d(TAG, "availability $dataType: $availability")
        }
    }

    fun hasPermission(): Boolean = context.checkSelfPermission(permission()) == PackageManager.PERMISSION_GRANTED

    /** Starts measuring. Returns false if it cannot (no permission, no sensor, another app's exercise). */
    suspend fun start(): Boolean = mutex.withLock { startLocked() }

    private suspend fun startLocked(): Boolean {
        if (active) return true
        if (!hasPermission()) {
            Log.i(TAG, "No heart rate permission")
            return false
        }
        return try {
            val info = client.getCurrentExerciseInfoAsync().await()
            when (info.exerciseTrackedStatus) {
                ExerciseTrackedStatus.OTHER_APP_IN_PROGRESS -> {
                    Log.i(TAG, "Another app runs an exercise, no heart rate")
                    return false
                }
                // Our exercise survived an app restart: only listen again.
                ExerciseTrackedStatus.OWNED_EXERCISE_IN_PROGRESS -> {
                    client.setUpdateCallback(callback)
                    active = true
                    return true
                }
            }
            val capabilities = client.getCapabilitiesAsync().await()
            val type = PREFERRED_TYPES.firstOrNull { it in capabilities.supportedExerciseTypes }
            if (type == null || DataType.HEART_RATE_BPM !in capabilities.getExerciseTypeCapabilities(type).supportedDataTypes) {
                Log.i(TAG, "No exercise type with heart rate supported")
                return false
            }
            client.setUpdateCallback(callback)
            val config = ExerciseConfig.builder(type)
                .setDataTypes(setOf(DataType.HEART_RATE_BPM))
                .setIsAutoPauseAndResumeEnabled(false)
                .setIsGpsEnabled(false)
                .build()
            client.startExerciseAsync(config).await()
            active = true
            Log.i(TAG, "Exercise started ($type)")
            true
        } catch (e: Exception) {
            Log.w(TAG, "Could not start heart rate measurement", e)
            false
        }
    }

    /**
     * Hands over the readings collected so far, averaged per few seconds. [all] = the workout is ending:
     * also asks Health Services for readings it still holds back.
     */
    suspend fun drain(all: Boolean): List<HeartRateSample> {
        if (all && active) {
            withTimeoutOrNull(FLUSH_TIMEOUT_MS) {
                try {
                    client.flushAsync().await()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Could not flush the heart rate", e)
                }
            }
        }
        return synchronized(buffer) { buffer.drain(all) }
    }

    /** Ends the exercise, so the sensor turns off. Safe to call when nothing runs. */
    suspend fun stop() = mutex.withLock { stopLocked() }

    private suspend fun stopLocked() {
        if (!active) return
        active = false
        _bpm.value = null
        // Nothing of this workout may end up in the next one.
        synchronized(buffer) { buffer.drain(all = true) }
        try {
            client.endExerciseAsync().await()
            client.clearUpdateCallbackAsync(callback).await()
            Log.i(TAG, "Exercise ended")
        } catch (e: Exception) {
            Log.w(TAG, "Could not end the exercise", e)
        }
    }

    companion object {
        private const val TAG = "GymBuddyHeartRate"
        private const val FLUSH_TIMEOUT_MS = 2_000L

        /** Strength training first; older watches may only know the generic types. */
        private val PREFERRED_TYPES = listOf(ExerciseType.STRENGTH_TRAINING, ExerciseType.WEIGHTLIFTING, ExerciseType.WORKOUT)

        /** Wear OS 6+ (API 36) has a granular health permission; before, the body sensors permission. */
        fun permission(): String =
            if (Build.VERSION.SDK_INT >= 36) "android.permission.health.READ_HEART_RATE" else Manifest.permission.BODY_SENSORS
    }
}
