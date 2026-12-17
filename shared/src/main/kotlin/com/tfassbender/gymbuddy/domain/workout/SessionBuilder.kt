package com.tfassbender.gymbuddy.domain.workout

import com.tfassbender.gymbuddy.domain.HeartRateStats
import com.tfassbender.gymbuddy.domain.Session
import com.tfassbender.gymbuddy.domain.SessionExercise
import com.tfassbender.gymbuddy.domain.SetLog
import com.tfassbender.gymbuddy.domain.SetValues

/** Turns an ended workout into its history entry (data-model.md §7). Built once, by the phone. */
object SessionBuilder {

    /** Null if the workout has not ended or was discarded (nothing goes into history then). */
    fun build(state: WorkoutState): Session? {
        val endedAt = state.endedAt ?: return null
        if (state.discarded) return null
        // A batch can be measured across the end, and a retried one can contain the same time twice.
        val heartRate = state.heartRateSamples.filter { it.time in state.startedAt..endedAt }.distinctBy { it.time }.sortedBy { it.time }
        return Session(
            id = state.sessionId,
            planId = state.planId,
            planName = state.planName,
            startedOn = state.startedOn,
            startedAt = state.startedAt,
            endedAt = endedAt,
            pausedDurationSec = (state.pausedDurationMs / 1000).toInt(),
            avgHeartRate = HeartRateStats.of(heartRate)?.average,
            heartRateSamples = heartRate,
            exercises = state.exercises.mapIndexed { index, exercise -> exercise.toSessionExercise(index) },
        )
    }

    private fun WorkoutExercise.toSessionExercise(position: Int) = SessionExercise(
        id = sessionExerciseId,
        exerciseId = exerciseId,
        planItemId = planItemId,
        position = position,
        // An exercise left without any done set when the workout ended counts as skipped.
        skipped = skipped || sets.none { it.isDone },
        settings = settings,
        note = note,
        sets = sets.mapIndexed { index, set ->
            SetLog(
                id = set.setId,
                planItemSetId = set.planItemSetId,
                setNumber = index + 1,
                target = set.target,
                actual = set.actual,
                completedAt = set.completedAt,
                heartRate = set.heartRate,
            )
        },
    )
}

/** Key figures of a workout for the end screen (mockup phone-05). Not stored; derived from the state. */
data class WorkoutSummary(val durationMs: Long, val setsDone: Int, val setsTotal: Int, val volumeKg: Double) {
    companion object {
        fun of(state: WorkoutState, now: Long): WorkoutSummary {
            val sets = state.exercises.flatMap { it.sets }
            return WorkoutSummary(
                durationMs = state.activeDurationMs(now),
                setsDone = sets.count { it.isDone },
                setsTotal = sets.size,
                volumeKg = volumeKg(sets.mapNotNull { it.actual }),
            )
        }

        /** The same figures for a stored session (the end screen reads it after the journal is gone). */
        fun of(session: Session): WorkoutSummary {
            val sets = session.exercises.flatMap { it.sets }
            return WorkoutSummary(
                durationMs = session.endedAt - session.startedAt - session.pausedDurationSec * 1000L,
                setsDone = sets.count { it.actual != null },
                setsTotal = sets.size,
                volumeKg = volumeKg(sets.mapNotNull { it.actual }),
            )
        }

        /** Σ weight × reps of the done strength sets. */
        private fun volumeKg(actuals: List<SetValues>): Double =
            actuals.filterIsInstance<SetValues.Strength>().sumOf { it.weightG.toLong() * it.reps } / 1000.0
    }
}
