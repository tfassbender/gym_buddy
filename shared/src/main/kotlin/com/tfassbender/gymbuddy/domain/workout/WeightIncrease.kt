package com.tfassbender.gymbuddy.domain.workout

import com.tfassbender.gymbuddy.domain.Plan
import com.tfassbender.gymbuddy.domain.SetValues
import com.tfassbender.gymbuddy.domain.catalog.ExerciseCatalog

/** The weights of an exercise's sets in the next workout, without and with the increase. */
data class WeightChange(val fromG: List<Int>, val toG: List<Int>)

/**
 * Progressive overload, "More weight next time?" (data-model.md §7 "Weight increase"): once an exercise
 * reached the target, the user can raise its weights in the plan by one step. The running workout is not
 * changed, and the number of sets and reps stays the same.
 */
object WeightIncrease {

    /** The change to offer, or null if the target was not reached (or there is no plan to change). */
    fun proposal(state: WorkoutState, exercise: WorkoutExercise): WeightChange? {
        if (exercise.planItemId == null || !exercise.isFinished || !isTargetReached(state, exercise)) return null
        val changesAccepted = PlanUpdates.isAccepted(state, exercise)
        val from = exercise.sets
            .filter { it.planItemSetId != null || (changesAccepted && it.isDone) }
            .mapNotNull { set -> ((if (changesAccepted) set.actual else null) ?: set.target) as? SetValues.Strength }
            .map { it.weightG }
        val to = from.map { increased(it, exercise) }
        return WeightChange(from, to).takeIf { to != from }
    }

    /** The exercise to ask about now. An open "Save to plan?" comes first: its answer decides which weight is raised. */
    fun pendingQuestion(state: WorkoutState): WorkoutExercise? {
        if (state.isFreeWorkout || state.isEnded) return null
        val undecided = PlanUpdates.undecided(state).map { it.sessionExerciseId }
        return state.exercises.firstOrNull {
            it.sessionExerciseId !in state.weightIncreaseDecisions && it.sessionExerciseId !in undecided && proposal(state, it) != null
        }
    }

    /** The plan with the accepted increases. Must run after [PlanUpdates.apply], whose new weights it raises. */
    fun apply(plan: Plan, state: WorkoutState): Plan {
        if (state.planId != plan.id) return plan
        val accepted = state.exercises
            .filter { state.weightIncreaseDecisions[it.sessionExerciseId] == true && it.planItemId != null }
            .associateBy { it.planItemId }
        return plan.copy(
            items = plan.items.map { item ->
                val exercise = accepted[item.id] ?: return@map item
                item.copy(sets = item.sets.map { set ->
                    val target = set.target
                    if (target is SetValues.Strength) set.copy(target = target.copy(weightG = increased(target.weightG, exercise))) else set
                })
            },
        )
    }

    /** Sets without weight (push-ups) do not count: there is no weight to raise. */
    private fun isTargetReached(state: WorkoutState, exercise: WorkoutExercise): Boolean {
        val target = state.increaseTarget ?: return false
        return exercise.sets.count { set ->
            val actual = set.actual
            actual is SetValues.Strength && actual.weightG > 0 && actual.reps >= target.reps
        } >= target.sets
    }

    /** One step harder: more weight, or less help on an assisted machine. */
    private fun increased(weightG: Int, exercise: WorkoutExercise): Int {
        val assisted = exercise.nameKey?.let { ExerciseCatalog.find(it) }?.weightIsAssistance == true
        return (weightG + if (assisted) -exercise.weightStepG else exercise.weightStepG).coerceAtLeast(0)
    }
}
