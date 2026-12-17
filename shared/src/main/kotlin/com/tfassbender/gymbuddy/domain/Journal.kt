package com.tfassbender.gymbuddy.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One persisted user action of a running workout. The entries of a session form the workout journal;
 * the workout state is computed from them (see data-model.md §6). Duplicates are ignored by [id];
 * entries are ordered by [timestamp], with [id] as tie-breaker.
 */
@Serializable
data class WorkoutJournalEntry(
    val id: String,
    val sessionId: String,
    val device: Device,
    val timestamp: Long,
    val payload: JournalEntryPayload,
)

/**
 * Type-specific data of a journal entry. Entries refer to exercises and sets only by the stable
 * `sessionExerciseId` / `setId` created in the workout, never by position or set number.
 */
@Serializable
sealed interface JournalEntryPayload {

    /** Starts a workout with a full snapshot of the plan; planId and planName are null for a free workout. */
    @Serializable
    @SerialName("WorkoutStarted")
    data class WorkoutStarted(
        val planId: String? = null,
        val planName: String? = null,
        val restBetweenSetsSec: Int,
        val restBetweenExercisesSec: Int,
        val planUpdateMode: PlanUpdateMode,
        val exercises: List<WorkoutExerciseSnapshot>,
        /** Reaching it offers more weight for the next workout; null = never ask (switched off, or an older entry). */
        val increaseTarget: IncreaseTarget? = null,
    ) : JournalEntryPayload

    /** The +/- buttons. Also applies to the following not-done sets with the same value (the "+/- rule"). */
    @Serializable
    @SerialName("SetValuesChanged")
    data class SetValuesChanged(val setId: String, val values: SetValues) : JournalEntryPayload

    @Serializable
    @SerialName("SetCompleted")
    data class SetCompleted(val setId: String, val actual: SetValues, val heartRate: Int? = null) : JournalEntryPayload

    @Serializable
    @SerialName("SetAdded")
    data class SetAdded(val sessionExerciseId: String, val setId: String, val target: SetValues) : JournalEntryPayload

    /** Only sets that are not done yet can be removed. */
    @Serializable
    @SerialName("SetRemoved")
    data class SetRemoved(val setId: String) : JournalEntryPayload

    @Serializable
    @SerialName("ExerciseAdded")
    data class ExerciseAdded(val exercise: WorkoutExerciseSnapshot, val position: Int) : JournalEntryPayload

    @Serializable
    @SerialName("RestExtended")
    data class RestExtended(val seconds: Int) : JournalEntryPayload

    @Serializable
    @SerialName("RestSkipped")
    data object RestSkipped : JournalEntryPayload

    @Serializable
    @SerialName("ExerciseSkipped")
    data class ExerciseSkipped(val sessionExerciseId: String) : JournalEntryPayload

    /** "Machine taken": do this exercise later. It is proposed again after another exercise was finished. */
    @Serializable
    @SerialName("ExercisePostponed")
    data class ExercisePostponed(val sessionExerciseId: String) : JournalEntryPayload

    /** The new order of the remaining exercises; the first one becomes the current exercise. */
    @Serializable
    @SerialName("ExercisesReordered")
    data class ExercisesReordered(val sessionExerciseIds: List<String>) : JournalEntryPayload

    @Serializable
    @SerialName("WorkoutPaused")
    data object WorkoutPaused : JournalEntryPayload

    @Serializable
    @SerialName("WorkoutResumed")
    data object WorkoutResumed : JournalEntryPayload

    /** [auto] = ended automatically after 3 h without input; the entry then carries the last entry's timestamp. */
    @Serializable
    @SerialName("WorkoutEnded")
    data class WorkoutEnded(val auto: Boolean = false) : JournalEntryPayload

    /** "Save to plan?" answer for one exercise; [auto] = decided by the setting, not by the user. */
    @Serializable
    @SerialName("PlanUpdateDecided")
    data class PlanUpdateDecided(
        val sessionExerciseId: String,
        val apply: Boolean,
        val auto: Boolean = false,
    ) : JournalEntryPayload

    /** "More weight next time?" answer for one exercise that reached the target. */
    @Serializable
    @SerialName("WeightIncreaseDecided")
    data class WeightIncreaseDecided(val sessionExerciseId: String, val apply: Boolean) : JournalEntryPayload

    /**
     * Heart rate measured by the watch, sent in small batches during the workout. Not a user action:
     * it does not keep a forgotten workout alive.
     */
    @Serializable
    @SerialName("HeartRateRecorded")
    data class HeartRateRecorded(val samples: List<HeartRateSample>) : JournalEntryPayload

    /** Nothing of this workout is stored in history. */
    @Serializable
    @SerialName("WorkoutDiscarded")
    data object WorkoutDiscarded : JournalEntryPayload
}

/**
 * Snapshot of one exercise as it enters a workout (from the plan or added during the workout).
 * Copied so both devices compute the same state even if their plan copies differ.
 */
@Serializable
data class WorkoutExerciseSnapshot(
    val sessionExerciseId: String,
    val planItemId: String? = null,
    val exerciseId: String,
    val nameKey: String? = null,
    val customName: String? = null,
    val type: ExerciseType,
    val weightStepG: Int,
    val settings: List<ExerciseSetting> = emptyList(),
    val note: String? = null,
    val restBetweenSetsSec: Int? = null,
    val restAfterExerciseSec: Int? = null,
    val sets: List<WorkoutSetSnapshot>,
)

/** The "Target" setting at the start of the workout: at least [sets] sets with at least [reps] reps. */
@Serializable
data class IncreaseTarget(val sets: Int, val reps: Int)

@Serializable
data class WorkoutSetSnapshot(
    val setId: String,
    val planItemSetId: String? = null,
    val target: SetValues,
)
