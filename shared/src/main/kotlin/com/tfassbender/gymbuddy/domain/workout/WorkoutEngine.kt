package com.tfassbender.gymbuddy.domain.workout

import com.tfassbender.gymbuddy.domain.Defaults
import com.tfassbender.gymbuddy.domain.Device
import com.tfassbender.gymbuddy.domain.JournalEntryPayload
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.ExerciseAdded
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.ExercisePostponed
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.ExerciseSkipped
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.ExercisesReordered
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.HeartRateRecorded
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.PlanUpdateDecided
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.RestExtended
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.RestSkipped
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.SetAdded
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.SetCompleted
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.SetRemoved
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.SetValuesChanged
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.WeightIncreaseDecided
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.WorkoutDiscarded
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.WorkoutEnded
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.WorkoutPaused
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.WorkoutResumed
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.WorkoutStarted
import com.tfassbender.gymbuddy.domain.WorkoutJournalEntry

/**
 * Computes the workout state from the journal (data-model.md §6). Pure and deterministic, so phone and
 * watch get the same state from the same entries, in any order of arrival.
 */
object WorkoutEngine {

    /** The order of entries: timestamp, then id as tie-breaker. */
    val entryOrder: Comparator<WorkoutJournalEntry> = compareBy({ it.timestamp }, { it.id })

    /**
     * Folds the journal of one session into its state. Duplicates (same id) are ignored.
     * Returns null while the journal has no WorkoutStarted entry (e.g. it has not arrived yet).
     *
     * The start is always applied first, even if another entry sorts before it: entries can have the same
     * millisecond, and the clocks of phone and watch can differ a little.
     */
    fun fold(entries: List<WorkoutJournalEntry>): WorkoutState? {
        val ordered = entries.distinctBy { it.id }.sortedWith(entryOrder)
        val start = ordered.firstOrNull { it.payload is WorkoutStarted } ?: return null
        return ordered.filterNot { it.id == start.id }.fold(started(start, start.payload as WorkoutStarted)) { state, entry ->
            apply(state, entry)
        }
    }

    /**
     * The WorkoutEnded entry for a forgotten workout: no entry for [Defaults.AUTO_END_AFTER_MS].
     * Its timestamp is right after the last entry, so the forgotten time does not count as training.
     */
    fun autoEndEntry(state: WorkoutState, now: Long, entryId: String, device: Device): WorkoutJournalEntry? {
        if (state.isEnded || now - state.lastEntryAt < Defaults.AUTO_END_AFTER_MS) return null
        return WorkoutJournalEntry(entryId, state.sessionId, device, state.lastEntryAt + 1, WorkoutEnded(auto = true))
    }

    private fun started(entry: WorkoutJournalEntry, payload: WorkoutStarted) = WorkoutState(
        sessionId = entry.sessionId,
        planId = payload.planId,
        planName = payload.planName,
        startedOn = entry.device,
        startedAt = entry.timestamp,
        restBetweenSetsSec = payload.restBetweenSetsSec,
        restBetweenExercisesSec = payload.restBetweenExercisesSec,
        planUpdateMode = payload.planUpdateMode,
        increaseTarget = payload.increaseTarget,
        exercises = payload.exercises.map(WorkoutExercise::from),
        lastEntryAt = entry.timestamp,
    )

    private fun apply(state: WorkoutState, entry: WorkoutJournalEntry): WorkoutState {
        val ts = entry.timestamp
        val payload = entry.payload
        // Before the checks below: the last readings can arrive after the end, and they are no user input,
        // so they must not count as the last entry (automatic end of a forgotten workout).
        if (payload is HeartRateRecorded) return state.copy(heartRateSamples = state.heartRateSamples + payload.samples)
        // After the end only the answers to the questions still count (they can come from the end screen).
        if (state.isEnded && payload !is PlanUpdateDecided && payload !is WeightIncreaseDecided) return state
        val next = when (payload) {
            is WorkoutStarted -> state // a second start of the same session is ignored
            is SetValuesChanged -> state.changeSetValues(payload)
            is SetCompleted -> state.completeSet(payload, ts)
            is SetAdded -> state.addSet(payload)
            is SetRemoved -> state.removeSet(payload.setId)
            is ExerciseAdded -> state.addExercise(payload)
            is ExerciseSkipped -> state.mapExercise(payload.sessionExerciseId) { it.copy(skipped = true) }
            is ExercisePostponed -> state.postpone(payload.sessionExerciseId)
            is ExercisesReordered -> state.reorder(payload.sessionExerciseIds)
            is RestExtended -> state.extendRest(payload.seconds, ts)
            is RestSkipped -> state.copy(rest = null)
            is WorkoutPaused -> if (state.isPaused) state else state.copy(pausedAt = ts)
            is WorkoutResumed -> state.resume(ts)
            is WorkoutEnded -> state.resume(ts).copy(endedAt = ts, endedAuto = payload.auto, endedOn = entry.device, rest = null)
            is WorkoutDiscarded -> state.copy(endedAt = ts, discarded = true, endedOn = entry.device, rest = null)
            is PlanUpdateDecided -> state.copy(planUpdateDecisions = state.planUpdateDecisions + (payload.sessionExerciseId to payload.apply))
            is WeightIncreaseDecided ->
                state.copy(weightIncreaseDecisions = state.weightIncreaseDecisions + (payload.sessionExerciseId to payload.apply))
            is HeartRateRecorded -> state // handled above
        }
        return next.withRestFor(state.currentExercise).copy(lastEntryAt = maxOf(state.lastEntryAt, ts))
    }
}
