package com.tfassbender.gymbuddy.ui.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tfassbender.gymbuddy.data.repo.ExerciseRepository
import com.tfassbender.gymbuddy.data.repo.WorkoutRepository
import com.tfassbender.gymbuddy.data.settings.SettingsRepository
import com.tfassbender.gymbuddy.domain.Exercise
import com.tfassbender.gymbuddy.domain.IdGenerator
import com.tfassbender.gymbuddy.domain.JournalEntryPayload
import com.tfassbender.gymbuddy.domain.SetField
import com.tfassbender.gymbuddy.domain.SetValues
import com.tfassbender.gymbuddy.domain.adjust
import com.tfassbender.gymbuddy.domain.workout.WorkoutStarter
import com.tfassbender.gymbuddy.domain.workout.WorkoutState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** How the workout screen is left: to the end screen of the stored session, or back. */
sealed interface WorkoutExit {
    data class Ended(val sessionId: String) : WorkoutExit
    data object Gone : WorkoutExit
}

/** What the workout screen shows; [Loading] until the journal was read once. */
sealed interface WorkoutUiState {
    data object Loading : WorkoutUiState
    data object NoWorkout : WorkoutUiState
    data class Running(val workout: WorkoutState) : WorkoutUiState
}

/**
 * The running workout on the phone. Every button press becomes one journal entry; the screen shows the
 * state folded from the journal, so it is the same after an app restart (recovery).
 */
class WorkoutViewModel(
    private val workouts: WorkoutRepository,
    private val settingsRepository: SettingsRepository,
    exercises: ExerciseRepository,
    private val ids: IdGenerator,
) : ViewModel() {

    private val _uiState = MutableStateFlow<WorkoutUiState>(WorkoutUiState.Loading)
    val uiState: StateFlow<WorkoutUiState> = _uiState.asStateFlow()

    val activeExercises: StateFlow<List<Exercise>> =
        exercises.activeExercises.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _exit = MutableStateFlow<WorkoutExit?>(null)
    /** Where the screen goes when the workout is over; null while it runs. */
    val exit: StateFlow<WorkoutExit?> = _exit.asStateFlow()

    /** Set while ending or discarding, so the disappearing workout is not mistaken for "no workout". */
    private var leaving = false

    init {
        viewModelScope.launch {
            workouts.running.collect { state ->
                _uiState.value = state?.let { WorkoutUiState.Running(it) } ?: WorkoutUiState.NoWorkout
                // Ended elsewhere (automatic end, later: on the watch): leave the screen.
                if (state == null && !leaving) _exit.value = WorkoutExit.Gone
            }
        }
    }

    private val workout: WorkoutState? get() = (uiState.value as? WorkoutUiState.Running)?.workout

    fun adjust(setId: String, field: SetField, steps: Int) {
        val state = workout ?: return
        val exercise = state.exerciseOfSet(setId) ?: return
        val set = exercise.sets.first { it.setId == setId }
        val values = set.planned.adjust(field, steps, exercise.weightStepG)
        if (values != set.planned) record(JournalEntryPayload.SetValuesChanged(setId, values))
    }

    /** A value typed in the number dialog. */
    fun setValues(setId: String, values: SetValues) {
        val set = workout?.exerciseOfSet(setId)?.sets?.firstOrNull { it.setId == setId } ?: return
        if (values != set.planned) record(JournalEntryPayload.SetValuesChanged(setId, values))
    }

    /** "Finish set": the planned values become the actual values. */
    fun completeCurrentSet() {
        val set = workout?.currentExercise?.currentSet ?: return
        record(JournalEntryPayload.SetCompleted(set.setId, set.planned))
    }

    fun addSet(sessionExerciseId: String) {
        val exercise = workout?.exercise(sessionExerciseId) ?: return
        val target = exercise.sets.lastOrNull()?.planned ?: return
        record(JournalEntryPayload.SetAdded(sessionExerciseId, ids.newId(), target))
    }

    /** Removes the last set that is not done yet. */
    fun removeOpenSet(sessionExerciseId: String) {
        val exercise = workout?.exercise(sessionExerciseId) ?: return
        val set = exercise.sets.lastOrNull { !it.isDone } ?: return
        record(JournalEntryPayload.SetRemoved(set.setId))
    }

    /** "Skip today": leave the exercise out of this workout. */
    fun skipExercise(sessionExerciseId: String) = record(JournalEntryPayload.ExerciseSkipped(sessionExerciseId))

    /** "Machine taken": do the exercise later, the next one in line comes first. */
    fun postpone(sessionExerciseId: String) = record(JournalEntryPayload.ExercisePostponed(sessionExerciseId))

    /** Makes an upcoming exercise the current one. */
    fun doNow(sessionExerciseId: String) {
        val order = workout?.orderDoNow(sessionExerciseId) ?: return
        record(JournalEntryPayload.ExercisesReordered(order))
    }

    /** Moves an upcoming exercise one place back. */
    fun moveDown(sessionExerciseId: String) {
        val order = workout?.orderMovedDown(sessionExerciseId) ?: return
        record(JournalEntryPayload.ExercisesReordered(order))
    }

    /** Puts the upcoming exercises in the order of [sessionExerciseIds] (drag and drop). */
    fun reorderUpcoming(sessionExerciseIds: List<String>) {
        val order = workout?.orderUpcoming(sessionExerciseIds) ?: return
        record(JournalEntryPayload.ExercisesReordered(order))
    }

    fun addExercise(exercise: Exercise) {
        val state = workout ?: return
        viewModelScope.launch {
            val payload = WorkoutStarter.addExercise(
                exercise = exercise,
                position = state.exercises.size,
                settings = settingsRepository.current(),
                lastWeightG = workouts.lastWeightG(exercise.id),
                ids = ids,
            )
            workouts.record(state.sessionId, payload)
        }
    }

    fun skipRest() = record(JournalEntryPayload.RestSkipped)
    fun pause() = record(JournalEntryPayload.WorkoutPaused)
    fun resume() = record(JournalEntryPayload.WorkoutResumed)

    /** Ends the workout; the end screen then asks open "Save to plan?" questions and stores it. */
    fun end() {
        val sessionId = workout?.sessionId ?: return
        leaving = true
        viewModelScope.launch {
            workouts.end(sessionId)
            _exit.value = WorkoutExit.Ended(sessionId)
        }
    }

    /** Answer to "Save to plan?" for an exercise the user has left. */
    fun answerPlanQuestion(sessionExerciseId: String, apply: Boolean) =
        record(JournalEntryPayload.PlanUpdateDecided(sessionExerciseId, apply))

    /** Answer to "More weight next time?"; applied to the plan when the workout is stored. */
    fun answerWeightQuestion(sessionExerciseId: String, apply: Boolean) =
        record(JournalEntryPayload.WeightIncreaseDecided(sessionExerciseId, apply))

    fun discard() {
        val sessionId = workout?.sessionId ?: return
        leaving = true
        viewModelScope.launch {
            workouts.discard(sessionId)
            _exit.value = WorkoutExit.Gone
        }
    }

    private fun record(payload: JournalEntryPayload) {
        val sessionId = workout?.sessionId ?: return
        viewModelScope.launch { workouts.record(sessionId, payload) }
    }
}
