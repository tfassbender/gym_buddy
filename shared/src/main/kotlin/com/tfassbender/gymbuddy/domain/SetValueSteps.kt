package com.tfassbender.gymbuddy.domain

/** A single value of a set that the +/- buttons change. */
enum class SetField { WEIGHT, REPS, DURATION, SPEED, INCLINE }

/** The fields shown with +/- buttons for an exercise type, in display order. */
fun ExerciseType.editableFields(): List<SetField> = when (this) {
    ExerciseType.STRENGTH -> listOf(SetField.WEIGHT, SetField.REPS)
    ExerciseType.TIMED -> listOf(SetField.DURATION)
    ExerciseType.CARDIO -> listOf(SetField.DURATION, SetField.SPEED, SetField.INCLINE)
}

/** Step sizes of the +/- buttons. The weight step comes from the exercise. */
object SetSteps {
    const val REPS = 1
    const val TIMED_DURATION_SEC = 5
    const val CARDIO_DURATION_SEC = 60
    const val SPEED_KMH = 0.5
    const val INCLINE_PERCENT = 0.5
}

/** Default target of a new set when there is no previous set to copy. */
fun defaultTarget(type: ExerciseType, settings: AppSettings): SetValues = when (type) {
    ExerciseType.STRENGTH -> SetValues.Strength(weightG = 0, reps = settings.defaultReps)
    ExerciseType.TIMED -> SetValues.Timed(durationSec = 60)
    ExerciseType.CARDIO -> SetValues.Cardio(durationSec = 20 * 60)
}

/**
 * Changes one field by [steps] steps (negative = down). Values never go below their minimum:
 * weight 0, reps 1, duration one step. Optional cardio values become null at 0 ("not set").
 * Fields that the variant does not have are ignored.
 */
fun SetValues.adjust(field: SetField, steps: Int, weightStepG: Int): SetValues = when (this) {
    is SetValues.Strength -> when (field) {
        SetField.WEIGHT -> copy(weightG = (weightG + steps * weightStepG).coerceAtLeast(0))
        SetField.REPS -> copy(reps = (reps + steps * SetSteps.REPS).coerceAtLeast(1))
        else -> this
    }
    is SetValues.Timed -> when (field) {
        SetField.DURATION -> copy(durationSec = stepDuration(durationSec, steps, SetSteps.TIMED_DURATION_SEC))
        else -> this
    }
    is SetValues.Cardio -> when (field) {
        SetField.DURATION -> copy(durationSec = stepDuration(durationSec, steps, SetSteps.CARDIO_DURATION_SEC))
        SetField.SPEED -> copy(speedKmh = stepOptional(speedKmh, steps, SetSteps.SPEED_KMH))
        SetField.INCLINE -> copy(inclinePercent = stepOptional(inclinePercent, steps, SetSteps.INCLINE_PERCENT))
        else -> this
    }
}

private fun stepDuration(current: Int, steps: Int, step: Int): Int = (current + steps * step).coerceAtLeast(step)

private fun stepOptional(current: Double?, steps: Int, step: Double): Double? {
    // Round to the step grid so repeated 0.5 steps do not accumulate floating point errors.
    val next = Math.round(((current ?: 0.0) + steps * step) / step) * step
    return next.takeIf { it > 0.0 }
}
