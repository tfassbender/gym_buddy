package com.tfassbender.gymbuddy.domain

import kotlinx.serialization.Serializable

/**
 * Something the user trains: a machine, a free-weight or a body-weight exercise.
 * Exactly one of [nameKey] (predefined, translated in the UI) and [customName] (free text) is set.
 */
@Serializable
data class Exercise(
    val id: String,
    val nameKey: String? = null,
    val customName: String? = null,
    val type: ExerciseType,
    val weightStepG: Int = Defaults.WEIGHT_STEP_G,
    val defaultSettings: List<ExerciseSetting> = emptyList(),
    val info: String? = null,
    val location: String? = null,
    val photoUri: String? = null,
    val archived: Boolean = false,
) {
    init {
        require((nameKey == null) != (customName == null)) { "Exactly one of nameKey and customName must be set" }
    }
}

/** A training plan. Its exercises are the [items], in order. */
@Serializable
data class Plan(
    val id: String,
    val name: String,
    val position: Int,
    val restBetweenSetsSec: Int = Defaults.REST_BETWEEN_SETS_SEC,
    /** 0 = switched off. */
    val restBetweenExercisesSec: Int = Defaults.REST_BETWEEN_EXERCISES_SEC,
    val archived: Boolean = false,
    val items: List<PlanItem> = emptyList(),
)

/** One exercise in a plan, with its own copy of the settings and the targets per set. */
@Serializable
data class PlanItem(
    val id: String,
    val exerciseId: String,
    val position: Int,
    val settings: List<ExerciseSetting> = emptyList(),
    /** Override; null = use the plan's value. */
    val restBetweenSetsSec: Int? = null,
    /** Override; null = use the plan's value. */
    val restAfterExerciseSec: Int? = null,
    val note: String? = null,
    val sets: List<PlanItemSet> = emptyList(),
)

/** The target of one set. [setNumber] is 1-based and gapless within its plan item. */
@Serializable
data class PlanItemSet(
    val id: String,
    val setNumber: Int,
    val target: SetValues,
)

/**
 * Read-only copy of the setup data that the phone sends to the watch, replaced as a whole on every sync.
 * Holds all exercises (not only those in plans) so the watch can add exercises during a workout.
 */
@Serializable
data class PlanCatalog(
    val exercises: List<Exercise>,
    val plans: List<Plan>,
    val planUpdateMode: PlanUpdateMode,
    /** The phone's setting, so the watch vibrates at the end of a rest (or not) the same way. */
    val restEndVibration: Boolean = Defaults.REST_END_VIBRATION,
    /** The phone's "Heart rate" setting: the watch measures heart rate during a workout only if on. */
    val heartRateEnabled: Boolean = Defaults.HEART_RATE_ENABLED,
    /** The phone's target and "More weight next time?" settings, for workouts started on the watch. */
    val targetSets: Int = Defaults.SETS,
    val targetReps: Int = Defaults.REPS,
    val askWeightIncrease: Boolean = Defaults.ASK_WEIGHT_INCREASE,
    val createdAt: Long,
) {
    /** The watch has no settings screen: defaults, plus what the phone sent. */
    fun toSettings() = AppSettings(
        defaultSets = targetSets,
        defaultReps = targetReps,
        restEndVibration = restEndVibration,
        planUpdateMode = planUpdateMode,
        askWeightIncrease = askWeightIncrease,
        heartRateEnabled = heartRateEnabled,
    )
}
