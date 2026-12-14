package com.tfassbender.gymbuddy.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The kind of an exercise. Decides which [SetValues] variant its sets use. */
@Serializable
enum class ExerciseType { STRENGTH, CARDIO, TIMED }

/** The device a workout was started on or a journal entry came from. */
@Serializable
enum class Device { PHONE, WATCH }

/** How changes made during a workout are carried over into the plan ("Save to plan?"). */
@Serializable
enum class PlanUpdateMode { ASK, ALWAYS, NEVER }

/**
 * A free key/value setting of an exercise, e.g. "Seat position" = "6".
 * The value is text on purpose: "high" or "3 / left" are valid settings.
 */
@Serializable
data class ExerciseSetting(val key: String, val value: String)

/**
 * Target or actual values of one set. Which variant is valid depends on the exercise's [ExerciseType].
 * Weights are grams, durations seconds and distances meters, so +/- steps and comparisons are exact.
 */
@Serializable
sealed interface SetValues {

    @Serializable
    @SerialName("strength")
    data class Strength(val weightG: Int, val reps: Int) : SetValues

    @Serializable
    @SerialName("timed")
    data class Timed(val durationSec: Int) : SetValues

    @Serializable
    @SerialName("cardio")
    data class Cardio(
        val durationSec: Int,
        val speedKmh: Double? = null,
        val inclinePercent: Double? = null,
        val distanceM: Int? = null,
    ) : SetValues

    /** True if these values fit an exercise of the given type. */
    fun matches(type: ExerciseType): Boolean = when (this) {
        is Strength -> type == ExerciseType.STRENGTH
        is Timed -> type == ExerciseType.TIMED
        is Cardio -> type == ExerciseType.CARDIO
    }
}
