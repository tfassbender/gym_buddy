package com.tfassbender.gymbuddy.domain.workout

import com.tfassbender.gymbuddy.domain.inOrderOf
import com.tfassbender.gymbuddy.domain.Device
import com.tfassbender.gymbuddy.domain.ExerciseSetting
import com.tfassbender.gymbuddy.domain.ExerciseType
import com.tfassbender.gymbuddy.domain.HeartRateSample
import com.tfassbender.gymbuddy.domain.IncreaseTarget
import com.tfassbender.gymbuddy.domain.PlanUpdateMode
import com.tfassbender.gymbuddy.domain.SetValues
import com.tfassbender.gymbuddy.domain.WorkoutExerciseSnapshot
import com.tfassbender.gymbuddy.domain.exerciseDisplayName

/**
 * One set of a running workout.
 * [target] is the value from the start (plan or when added) and never changes; [planned] is what the user
 * is about to do (changed by +/-); [actual] is set when the set is done.
 */
data class WorkoutSet(
    val setId: String,
    val planItemSetId: String?,
    val target: SetValues,
    val planned: SetValues,
    val actual: SetValues? = null,
    val completedAt: Long? = null,
    val heartRate: Int? = null,
) {
    val isDone: Boolean get() = actual != null
}

/** One exercise of a running workout: the snapshot from the journal plus progress. */
data class WorkoutExercise(
    val sessionExerciseId: String,
    val planItemId: String?,
    val exerciseId: String,
    val nameKey: String?,
    val customName: String?,
    val type: ExerciseType,
    val weightStepG: Int,
    val settings: List<ExerciseSetting>,
    val note: String?,
    val restBetweenSetsSec: Int?,
    val restAfterExerciseSec: Int?,
    val sets: List<WorkoutSet>,
    val skipped: Boolean = false,
    /** "Machine taken": others come first until one of them is finished. */
    val postponed: Boolean = false,
    /** The plan sets this exercise started with; a missing one was removed during the workout. */
    val originalPlanItemSetIds: List<String> = sets.mapNotNull { it.planItemSetId },
) {
    /** Skipped, or all sets done. An exercise without sets counts as not finished until skipped. */
    val isFinished: Boolean get() = skipped || (sets.isNotEmpty() && sets.all { it.isDone })
    val currentSet: WorkoutSet? get() = if (skipped) null else sets.firstOrNull { !it.isDone }
    val doneSetCount: Int get() = sets.count { it.isDone }

    fun displayName(language: String): String = exerciseDisplayName(nameKey, customName, language)

    companion object {
        fun from(snapshot: WorkoutExerciseSnapshot) = WorkoutExercise(
            sessionExerciseId = snapshot.sessionExerciseId,
            planItemId = snapshot.planItemId,
            exerciseId = snapshot.exerciseId,
            nameKey = snapshot.nameKey,
            customName = snapshot.customName,
            type = snapshot.type,
            weightStepG = snapshot.weightStepG,
            settings = snapshot.settings,
            note = snapshot.note,
            restBetweenSetsSec = snapshot.restBetweenSetsSec,
            restAfterExerciseSec = snapshot.restAfterExerciseSec,
            sets = snapshot.sets.map { WorkoutSet(it.setId, it.planItemSetId, it.target, it.target) },
        )
    }
}

/** A running rest period. Not stored: derived from the last completed set and rest entries. */
data class Rest(val startedAt: Long, val endsAt: Long, val afterExercise: Boolean) {
    fun remainingMs(now: Long): Long = (endsAt - now).coerceAtLeast(0)
    fun isOver(now: Long): Boolean = now >= endsAt
}

/** The state of a workout, computed from its journal by [WorkoutEngine.fold]. Identical on phone and watch. */
data class WorkoutState(
    val sessionId: String,
    val planId: String?,
    val planName: String?,
    val startedOn: Device,
    val startedAt: Long,
    val restBetweenSetsSec: Int,
    val restBetweenExercisesSec: Int,
    val planUpdateMode: PlanUpdateMode,
    val exercises: List<WorkoutExercise>,
    val rest: Rest? = null,
    val pausedAt: Long? = null,
    val pausedDurationMs: Long = 0,
    val endedAt: Long? = null,
    val endedAuto: Boolean = false,
    /** The device that ended the workout: the phone still asks open questions on its end screen. */
    val endedOn: Device? = null,
    val discarded: Boolean = false,
    val planUpdateDecisions: Map<String, Boolean> = emptyMap(),
    /** See [WeightIncrease]; null = do not ask. */
    val increaseTarget: IncreaseTarget? = null,
    val weightIncreaseDecisions: Map<String, Boolean> = emptyMap(),
    val heartRateSamples: List<HeartRateSample> = emptyList(),
    val lastEntryAt: Long,
) {
    val isFreeWorkout: Boolean get() = planId == null
    val isPaused: Boolean get() = pausedAt != null
    val isEnded: Boolean get() = endedAt != null

    private val openExercises: List<WorkoutExercise> get() = exercises.filter { !it.isFinished }

    /** The exercise to train now: the first unfinished one in the current order, postponed ones last. */
    val currentExercise: WorkoutExercise? get() = openExercises.let { open -> open.firstOrNull { !it.postponed } ?: open.firstOrNull() }

    /**
     * The other unfinished exercises ("Up next"), in order. A postponed one keeps its place, because it
     * is proposed again as soon as the current exercise is finished.
     */
    val upcomingExercises: List<WorkoutExercise>
        get() = currentExercise.let { current -> openExercises.filter { it.sessionExerciseId != current?.sessionExerciseId } }

    /** "Machine taken" only makes sense if there is another exercise to do instead. */
    val canPostpone: Boolean get() = openExercises.size > 1

    /** New order for [com.tfassbender.gymbuddy.domain.JournalEntryPayload.ExercisesReordered]: this one now, the current one after it. */
    fun orderDoNow(sessionExerciseId: String): List<String> =
        (listOfNotNull(sessionExerciseId, currentExercise?.sessionExerciseId) + upcomingExercises.map { it.sessionExerciseId }).distinct()

    /** New order with an upcoming exercise one place later; null if it is the last one already. */
    fun orderMovedDown(sessionExerciseId: String): List<String>? {
        val upcoming = upcomingExercises.map { it.sessionExerciseId }
        val index = upcoming.indexOf(sessionExerciseId)
        if (index < 0 || index == upcoming.lastIndex) return null
        val moved = upcoming.toMutableList().apply { add(index + 1, removeAt(index)) }
        return listOfNotNull(currentExercise?.sessionExerciseId) + moved
    }

    /**
     * New order with the upcoming exercises as in [sessionExerciseIds] (drag and drop); the current one stays first.
     * Always lists all open exercises, because one that is left out would come before the current one.
     */
    fun orderUpcoming(sessionExerciseIds: List<String>): List<String> =
        listOfNotNull(currentExercise?.sessionExerciseId) +
            upcomingExercises.map { it.sessionExerciseId }.inOrderOf(sessionExerciseIds) { it }

    /** All sets are done or skipped (the user may still add more or end the workout). */
    val allDone: Boolean get() = exercises.isNotEmpty() && exercises.all { it.isFinished }

    /** Training time without pauses, up to [now] (or the end). */
    fun activeDurationMs(now: Long): Long {
        val end = endedAt ?: now
        val runningPause = pausedAt?.let { (end - it).coerceAtLeast(0) } ?: 0
        return (end - startedAt - pausedDurationMs - runningPause).coerceAtLeast(0)
    }

    /** The active rest, or null when there is none or it is over. */
    fun activeRest(now: Long): Rest? = rest?.takeIf { !it.isOver(now) }

    /** The rest that will start when the current set is finished, in seconds (0 = none), e.g. for "Finish set · rest 90 s". */
    fun restSecAfterCurrentSet(): Int {
        val exercise = currentExercise ?: return 0
        val lastSetOfExercise = exercise.sets.count { !it.isDone } <= 1
        val moreExercises = exercises.any { !it.isFinished && it.sessionExerciseId != exercise.sessionExerciseId }
        return when {
            !lastSetOfExercise -> exercise.restBetweenSetsSec ?: restBetweenSetsSec
            moreExercises -> exercise.restAfterExerciseSec ?: restBetweenExercisesSec
            else -> 0
        }
    }

    fun exercise(sessionExerciseId: String): WorkoutExercise? = exercises.firstOrNull { it.sessionExerciseId == sessionExerciseId }
    fun exerciseOfSet(setId: String): WorkoutExercise? = exercises.firstOrNull { ex -> ex.sets.any { it.setId == setId } }
}
