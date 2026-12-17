package com.tfassbender.gymbuddy.domain.workout

import com.tfassbender.gymbuddy.domain.IdGenerator
import com.tfassbender.gymbuddy.domain.Plan
import com.tfassbender.gymbuddy.domain.PlanItem
import com.tfassbender.gymbuddy.domain.PlanItemSet
import com.tfassbender.gymbuddy.domain.PlanUpdateMode
import com.tfassbender.gymbuddy.domain.SetValues

/** One difference between what was done and the plan (data-model.md §7, "What counts as a change"). */
sealed interface PlanChange {
    /** A done set with other values than planned; [setNumber] is 1-based. */
    data class ChangedValues(val setNumber: Int, val from: SetValues, val to: SetValues) : PlanChange
    data class AddedSets(val count: Int) : PlanChange
    data class RemovedSets(val count: Int) : PlanChange
    /** The exercise was added during the workout and is not in the plan. */
    data object AddedExercise : PlanChange
}

/** "Save to plan?" (data-model.md §7 "Plan updates"): which changes exist, when to ask, and applying them. */
object PlanUpdates {

    /** The changes of one exercise compared with its plan item. Empty = nothing to save. */
    fun changes(exercise: WorkoutExercise): List<PlanChange> {
        if (exercise.planItemId == null) {
            return if (exercise.sets.any { it.isDone }) listOf(PlanChange.AddedExercise) else emptyList()
        }
        val changed = exercise.sets.mapIndexedNotNull { index, set ->
            val actual = set.actual
            if (set.planItemSetId != null && actual != null && actual != set.target) PlanChange.ChangedValues(index + 1, set.target, actual) else null
        }
        val added = exercise.sets.count { it.planItemSetId == null && it.isDone }
        val kept = exercise.sets.mapNotNull { it.planItemSetId }.toSet()
        val removed = exercise.originalPlanItemSetIds.count { it !in kept }
        return changed +
            listOfNotNull(PlanChange.AddedSets(added).takeIf { added > 0 }, PlanChange.RemovedSets(removed).takeIf { removed > 0 })
    }

    /**
     * The exercise to ask "Save to plan?" for now (mode ASK only): one that has changes, no answer yet,
     * and that is finished or skipped. A postponed exercise is not asked yet: the user comes back to it.
     */
    fun pendingQuestion(state: WorkoutState): WorkoutExercise? {
        if (state.isFreeWorkout || state.planUpdateMode != PlanUpdateMode.ASK || state.isEnded) return null
        return state.exercises.firstOrNull { it.isFinished && isUndecided(state, it) }
    }

    /** Exercises with changes and no answer yet: listed on the end screen before saving. */
    fun undecided(state: WorkoutState): List<WorkoutExercise> {
        if (state.isFreeWorkout || state.planUpdateMode != PlanUpdateMode.ASK) return emptyList()
        return state.exercises.filter { isUndecided(state, it) }
    }

    private fun isUndecided(state: WorkoutState, exercise: WorkoutExercise) =
        exercise.sessionExerciseId !in state.planUpdateDecisions && changes(exercise).isNotEmpty()

    /** True if the plan gets (or already got promised) this exercise's changes. */
    internal fun isAccepted(state: WorkoutState, exercise: WorkoutExercise): Boolean = when (state.planUpdateMode) {
        PlanUpdateMode.ALWAYS -> true
        PlanUpdateMode.NEVER -> false
        PlanUpdateMode.ASK -> state.planUpdateDecisions[exercise.sessionExerciseId] == true
    }

    /**
     * The plan after applying the accepted changes of an ended workout. ALWAYS applies everything, NEVER
     * nothing, ASK the "yes" answers (no answer = no). Plan items or sets deleted in the meantime are skipped.
     */
    fun apply(plan: Plan, state: WorkoutState, ids: IdGenerator): Plan {
        if (state.planId != plan.id || state.planUpdateMode == PlanUpdateMode.NEVER) return plan
        val accepted = state.exercises.filter { isAccepted(state, it) }
        var updated = plan
        accepted.forEach { exercise ->
            updated = if (exercise.planItemId == null) updated.withAddedExercise(exercise, ids) else updated.withChangedItem(exercise, ids)
        }
        return updated
    }

    private fun Plan.withChangedItem(exercise: WorkoutExercise, ids: IdGenerator): Plan {
        val item = items.firstOrNull { it.id == exercise.planItemId } ?: return this
        val kept = exercise.sets.mapNotNull { it.planItemSetId }.toSet()
        val removed = exercise.originalPlanItemSetIds.filter { it !in kept }.toSet()
        val updatedSets = item.sets.filterNot { it.id in removed }.map { planSet ->
            val done = exercise.sets.firstOrNull { it.planItemSetId == planSet.id }?.actual
            if (done != null) planSet.copy(target = done) else planSet
        }
        val addedSets = exercise.sets.filter { it.planItemSetId == null && it.isDone }
            .map { PlanItemSet(ids.newId(), 0, it.actual ?: it.target) }
        val sets = (updatedSets + addedSets).mapIndexed { index, set -> set.copy(setNumber = index + 1) }
        return copy(items = items.map { if (it.id == item.id) it.copy(sets = sets) else it })
    }

    private fun Plan.withAddedExercise(exercise: WorkoutExercise, ids: IdGenerator): Plan {
        val sets = exercise.sets.filter { it.isDone }.ifEmpty { exercise.sets }
            .mapIndexed { index, set -> PlanItemSet(ids.newId(), index + 1, set.actual ?: set.target) }
        val item = PlanItem(
            id = ids.newId(),
            exerciseId = exercise.exerciseId,
            position = items.size,
            settings = exercise.settings,
            note = exercise.note,
            sets = sets,
        )
        return copy(items = items + item)
    }
}
