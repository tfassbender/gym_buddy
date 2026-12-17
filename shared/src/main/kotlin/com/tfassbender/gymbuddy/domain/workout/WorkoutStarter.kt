package com.tfassbender.gymbuddy.domain.workout

import com.tfassbender.gymbuddy.domain.AppSettings
import com.tfassbender.gymbuddy.domain.Exercise
import com.tfassbender.gymbuddy.domain.ExerciseSetting
import com.tfassbender.gymbuddy.domain.ExerciseType
import com.tfassbender.gymbuddy.domain.IdGenerator
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.ExerciseAdded
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.WorkoutStarted
import com.tfassbender.gymbuddy.domain.Plan
import com.tfassbender.gymbuddy.domain.PlanItem
import com.tfassbender.gymbuddy.domain.SetValues
import com.tfassbender.gymbuddy.domain.WorkoutExerciseSnapshot
import com.tfassbender.gymbuddy.domain.WorkoutSetSnapshot
import com.tfassbender.gymbuddy.domain.defaultTarget

/** Builds the payloads that bring exercises into a workout: the plan snapshot at the start, or an added exercise. */
object WorkoutStarter {

    /**
     * A full snapshot of the plan (data-model.md §6, "Why the snapshot"). Plan items whose exercise is
     * unknown are left out; new ids are created for every exercise and set of this workout.
     */
    fun fromPlan(plan: Plan, exercisesById: Map<String, Exercise>, settings: AppSettings, ids: IdGenerator) = WorkoutStarted(
        planId = plan.id,
        planName = plan.name,
        restBetweenSetsSec = plan.restBetweenSetsSec,
        restBetweenExercisesSec = plan.restBetweenExercisesSec,
        planUpdateMode = settings.planUpdateMode,
        exercises = plan.items.sortedBy { it.position }.mapNotNull { item ->
            exercisesById[item.exerciseId]?.let { snapshot(item, it, ids) }
        },
        increaseTarget = settings.increaseTarget,
    )

    /** A workout without a plan: no exercises yet, rest values from the settings. */
    fun freeWorkout(settings: AppSettings) = WorkoutStarted(
        restBetweenSetsSec = settings.restBetweenSetsSec,
        restBetweenExercisesSec = settings.effectiveRestBetweenExercisesSec,
        planUpdateMode = settings.planUpdateMode,
        exercises = emptyList(),
    )

    /**
     * An exercise added during the workout, with the exercise's default settings and the default sets.
     * Strength sets start with [lastWeightG] (the weight from the last session) if known, else 0.
     */
    fun addExercise(
        exercise: Exercise,
        position: Int,
        settings: AppSettings,
        lastWeightG: Int?,
        ids: IdGenerator,
    ): ExerciseAdded {
        val base = defaultTarget(exercise.type, settings)
        val target = if (base is SetValues.Strength && lastWeightG != null) base.copy(weightG = lastWeightG) else base
        val setCount = if (exercise.type == ExerciseType.CARDIO) 1 else settings.defaultSets.coerceAtLeast(1)
        val snapshot = exercise.toSnapshot(
            sessionExerciseId = ids.newId(),
            planItemId = null,
            settings = exercise.defaultSettings,
            sets = List(setCount) { WorkoutSetSnapshot(ids.newId(), null, target) },
        )
        return ExerciseAdded(snapshot, position)
    }

    private fun snapshot(item: PlanItem, exercise: Exercise, ids: IdGenerator): WorkoutExerciseSnapshot =
        exercise.toSnapshot(
            sessionExerciseId = ids.newId(),
            planItemId = item.id,
            settings = item.settings,
            note = item.note,
            restBetweenSetsSec = item.restBetweenSetsSec,
            restAfterExerciseSec = item.restAfterExerciseSec,
            sets = item.sets.sortedBy { it.setNumber }.map { WorkoutSetSnapshot(ids.newId(), it.id, it.target) },
        )

    private fun Exercise.toSnapshot(
        sessionExerciseId: String,
        planItemId: String?,
        settings: List<ExerciseSetting>,
        sets: List<WorkoutSetSnapshot>,
        note: String? = null,
        restBetweenSetsSec: Int? = null,
        restAfterExerciseSec: Int? = null,
    ) = WorkoutExerciseSnapshot(
        sessionExerciseId = sessionExerciseId,
        planItemId = planItemId,
        exerciseId = id,
        nameKey = nameKey,
        customName = customName,
        type = type,
        weightStepG = weightStepG,
        settings = settings,
        note = note,
        restBetweenSetsSec = restBetweenSetsSec,
        restAfterExerciseSec = restAfterExerciseSec,
        sets = sets,
    )
}
