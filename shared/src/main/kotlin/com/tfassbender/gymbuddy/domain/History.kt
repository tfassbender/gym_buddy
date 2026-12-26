package com.tfassbender.gymbuddy.domain

import kotlinx.serialization.Serializable

/**
 * One finished workout. Built once by the phone from the merged workout journal and never changed afterwards.
 * [planId] and [planName] are null for a free workout.
 */
@Serializable
data class Session(
    val id: String,
    val planId: String? = null,
    val planName: String? = null,
    val startedOn: Device,
    val startedAt: Long,
    val endedAt: Long,
    val pausedDurationSec: Int = 0,
    val avgHeartRate: Int? = null,
    /** The estimate of [com.tfassbender.gymbuddy.domain.workout.Calories]; null if the user's weight was unknown. */
    val restingKcal: Double? = null,
    /** The user's weight at that time, which the estimate is based on. */
    val bodyWeightG: Int? = null,
    /** Measured by the watch, by time. Only loaded for the detail view and the backup, empty in lists. */
    val heartRateSamples: List<HeartRateSample> = emptyList(),
    val exercises: List<SessionExercise> = emptyList(),
)

/** One exercise as actually done. [planItemId] is null if it was added during the workout. */
@Serializable
data class SessionExercise(
    val id: String,
    val exerciseId: String,
    val planItemId: String? = null,
    val position: Int,
    val skipped: Boolean = false,
    val settings: List<ExerciseSetting> = emptyList(),
    val note: String? = null,
    val sets: List<SetLog> = emptyList(),
)

/** One set: planned vs. actually done. [actual] is null if the set was not done. */
@Serializable
data class SetLog(
    val id: String,
    val planItemSetId: String? = null,
    val setNumber: Int,
    val target: SetValues,
    val actual: SetValues? = null,
    val completedAt: Long? = null,
    val heartRate: Int? = null,
    /** Without the resting part ([Session.restingKcal]). Null if the set was not done or the weight was unknown. */
    val activeKcal: Double? = null,
)
