package com.tfassbender.gymbuddy.domain

/**
 * User settings (plan.md §4), stored per device. They only provide defaults for new exercises and plans;
 * existing data keeps its own values. The language follows the system (no setting).
 */
data class AppSettings(
    val weightStepG: Int = Defaults.WEIGHT_STEP_G,
    val defaultSets: Int = Defaults.SETS,
    val defaultReps: Int = Defaults.REPS,
    val restBetweenSetsSec: Int = Defaults.REST_BETWEEN_SETS_SEC,
    /** Used when rest between exercises is switched on. */
    val restBetweenExercisesSec: Int = Defaults.REST_BETWEEN_EXERCISES_SEC,
    val restBetweenExercisesEnabled: Boolean = true,
    /** Vibrate when a rest is over; off = no vibration at all. */
    val restEndVibration: Boolean = Defaults.REST_END_VIBRATION,
    val planUpdateMode: PlanUpdateMode = Defaults.PLAN_UPDATE_MODE,
    val keepScreenOn: Boolean = Defaults.KEEP_SCREEN_ON,
    val heartRateEnabled: Boolean = Defaults.HEART_RATE_ENABLED,
) {
    /** The value stored in a new plan: 0 means "switched off" (data-model.md §5). */
    val effectiveRestBetweenExercisesSec: Int
        get() = if (restBetweenExercisesEnabled) restBetweenExercisesSec else 0
}
