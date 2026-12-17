package com.tfassbender.gymbuddy.domain.workout

import com.tfassbender.gymbuddy.domain.JournalEntryPayload.ExerciseAdded
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.SetAdded
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.SetCompleted
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.SetValuesChanged
import com.tfassbender.gymbuddy.domain.SetValues

// The state changes of the single journal entry types, used by WorkoutEngine.apply.

internal fun WorkoutState.mapExercise(sessionExerciseId: String, change: (WorkoutExercise) -> WorkoutExercise) =
    copy(exercises = exercises.map { if (it.sessionExerciseId == sessionExerciseId) change(it) else it })

private fun WorkoutState.mapExerciseOfSet(setId: String, change: (WorkoutExercise) -> WorkoutExercise): WorkoutState {
    val exercise = exerciseOfSet(setId) ?: return this
    return mapExercise(exercise.sessionExerciseId, change)
}

/**
 * The +/- rule (data-model.md §6): the change also applies to the following not-done sets of the
 * exercise whose field had the same value as the changed set before the change; each field on its own.
 * A done set is corrected in place (its actual values), without passing anything on.
 */
internal fun WorkoutState.changeSetValues(payload: SetValuesChanged) = mapExerciseOfSet(payload.setId) { exercise ->
    val index = exercise.sets.indexOfFirst { it.setId == payload.setId }
    val changed = exercise.sets[index]
    if (changed.isDone) {
        return@mapExerciseOfSet exercise.copy(sets = exercise.sets.replace(index, changed.copy(actual = payload.values)))
    }
    val old = changed.planned
    val sets = exercise.sets.mapIndexed { i, set ->
        when {
            i == index -> set.copy(planned = payload.values)
            i > index && !set.isDone -> set.copy(planned = set.planned.passOn(old, payload.values))
            else -> set
        }
    }
    exercise.copy(sets = sets)
}

/** This set's values with every field that equalled [old] replaced by the value from [new]. */
internal fun SetValues.passOn(old: SetValues, new: SetValues): SetValues = when {
    this is SetValues.Strength && old is SetValues.Strength && new is SetValues.Strength -> copy(
        weightG = if (weightG == old.weightG) new.weightG else weightG,
        reps = if (reps == old.reps) new.reps else reps,
    )
    this is SetValues.Timed && old is SetValues.Timed && new is SetValues.Timed ->
        if (durationSec == old.durationSec) new else this
    this is SetValues.Cardio && old is SetValues.Cardio && new is SetValues.Cardio -> copy(
        durationSec = if (durationSec == old.durationSec) new.durationSec else durationSec,
        speedKmh = if (speedKmh == old.speedKmh) new.speedKmh else speedKmh,
        inclinePercent = if (inclinePercent == old.inclinePercent) new.inclinePercent else inclinePercent,
        distanceM = if (distanceM == old.distanceM) new.distanceM else distanceM,
    )
    else -> this
}

/** Marks the set as done and starts the rest that follows it. If both devices completed it, the later entry wins. */
internal fun WorkoutState.completeSet(payload: SetCompleted, ts: Long): WorkoutState {
    val updated = mapExerciseOfSet(payload.setId) { exercise ->
        exercise.copy(sets = exercise.sets.map {
            if (it.setId == payload.setId) it.copy(actual = payload.actual, completedAt = ts, heartRate = payload.heartRate) else it
        })
    }
    val exercise = updated.exerciseOfSet(payload.setId) ?: return updated
    // Time has passed since the postponed machines were taken, so they get their turn again.
    val next = if (exercise.isFinished) updated.clearPostponed() else updated
    return next.copy(rest = next.restAfter(exercise, ts))
}

/**
 * Rest after a completed set: between sets while the exercise has open sets, otherwise between exercises
 * (if another exercise is open). Per-exercise overrides win over the plan's values; 0 means no rest.
 */
private fun WorkoutState.restAfter(exercise: WorkoutExercise, ts: Long): Rest? {
    val afterExercise = exercise.isFinished
    val seconds = when {
        !afterExercise -> exercise.restBetweenSetsSec ?: restBetweenSetsSec
        exercises.any { !it.isFinished } -> exercise.restAfterExerciseSec ?: restBetweenExercisesSec
        else -> 0
    }
    return if (seconds > 0) Rest(ts, ts + seconds * 1000L, afterExercise) else null
}

internal fun WorkoutState.extendRest(seconds: Int, ts: Long): WorkoutState {
    val current = rest ?: return this
    // Extending a rest that is already over restarts the count from now.
    val base = maxOf(current.endsAt, ts)
    return copy(rest = current.copy(endsAt = base + seconds * 1000L))
}

/** Ends a pause: its length counts as pause time and moves the end of a running rest back. */
internal fun WorkoutState.resume(ts: Long): WorkoutState {
    val since = pausedAt ?: return this
    val pause = (ts - since).coerceAtLeast(0)
    return copy(
        pausedAt = null,
        pausedDurationMs = pausedDurationMs + pause,
        rest = rest?.let { it.copy(endsAt = it.endsAt + pause) },
    )
}

internal fun WorkoutState.addSet(payload: SetAdded) = mapExercise(payload.sessionExerciseId) { exercise ->
    exercise.copy(sets = exercise.sets + WorkoutSet(payload.setId, null, payload.target, payload.target), skipped = false)
}

/** Only sets that are not done can be removed. */
internal fun WorkoutState.removeSet(setId: String) = mapExerciseOfSet(setId) { exercise ->
    exercise.copy(sets = exercise.sets.filterNot { it.setId == setId && !it.isDone })
}

internal fun WorkoutState.addExercise(payload: ExerciseAdded): WorkoutState {
    if (exercise(payload.exercise.sessionExerciseId) != null) return this
    val position = payload.position.coerceIn(0, exercises.size)
    return copy(exercises = exercises.toMutableList().apply { add(position, WorkoutExercise.from(payload.exercise)) })
}

/**
 * "Machine taken": the next exercise in line comes first. When every open exercise was postponed, the
 * round starts again with the first one, so each is proposed once before any is proposed twice.
 */
internal fun WorkoutState.postpone(sessionExerciseId: String): WorkoutState {
    val updated = mapExercise(sessionExerciseId) { it.copy(postponed = true) }
    if (updated.exercises.any { !it.isFinished && !it.postponed }) return updated
    val nextRound = updated.clearPostponed()
    // The one just postponed must not be proposed right away.
    return if (nextRound.currentExercise?.sessionExerciseId != sessionExerciseId) nextRound
    else nextRound.mapExercise(sessionExerciseId) { it.copy(postponed = true) }
}

private fun WorkoutState.clearPostponed() = copy(exercises = exercises.map { if (it.postponed) it.copy(postponed = false) else it })

/**
 * A running rest after a change of the current exercise ([before]): it is now the rest before another
 * exercise, and without an open exercise there is nothing to rest for.
 */
internal fun WorkoutState.withRestFor(before: WorkoutExercise?): WorkoutState {
    val running = rest ?: return this
    val current = currentExercise ?: return copy(rest = null)
    return if (current.sessionExerciseId == before?.sessionExerciseId) this else copy(rest = running.copy(afterExercise = true))
}

/**
 * New order of the remaining exercises. The first one is what the user wants to do now, even if it was postponed. Exercises not in the list (done or skipped ones, or ones added
 * on the other device in the meantime) keep their place in front, so no exercise is ever lost.
 */
internal fun WorkoutState.reorder(ids: List<String>): WorkoutState {
    val listed = ids.mapNotNull { exercise(it) }.mapIndexed { index, it -> if (index == 0) it.copy(postponed = false) else it }
    val rest = exercises.filterNot { ex -> ids.contains(ex.sessionExerciseId) }
    return copy(exercises = rest + listed)
}

private fun <T> List<T>.replace(index: Int, value: T): List<T> = mapIndexed { i, v -> if (i == index) value else v }
