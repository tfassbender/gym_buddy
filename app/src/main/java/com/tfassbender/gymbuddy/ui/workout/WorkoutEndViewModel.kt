package com.tfassbender.gymbuddy.ui.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tfassbender.gymbuddy.data.repo.ExerciseRepository
import com.tfassbender.gymbuddy.data.repo.WorkoutRepository
import com.tfassbender.gymbuddy.domain.Exercise
import com.tfassbender.gymbuddy.domain.workout.CalorieSummary
import com.tfassbender.gymbuddy.domain.workout.PlanUpdates
import com.tfassbender.gymbuddy.domain.workout.WorkoutExercise
import com.tfassbender.gymbuddy.domain.workout.WorkoutSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the end screen shows (mockup phone-05). */
data class WorkoutEndUiState(
    val planName: String?,
    val startedAt: Long,
    val summary: WorkoutSummary,
    /** Null if the user's weight is not known. */
    val calories: CalorieSummary?,
    val exercisesById: Map<String, Exercise>,
    /** Exercises with changes and no "Save to plan?" answer yet; empty once saved. */
    val openQuestions: List<WorkoutExercise>,
    /** The selected (checked) exercises among [openQuestions]. */
    val selected: Set<String>,
    val saved: Boolean,
)

/**
 * The end of a workout: summary, open "Save to plan?" questions, and storing the session.
 * If the session was already stored (e.g. ended on the watch), only the summary is shown.
 */
class WorkoutEndViewModel(
    private val sessionId: String,
    private val workouts: WorkoutRepository,
    private val exercises: ExerciseRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow<WorkoutEndUiState?>(null)
    val uiState: StateFlow<WorkoutEndUiState?> = _uiState.asStateFlow()

    init {
        viewModelScope.launch { load() }
    }

    fun toggle(sessionExerciseId: String) = _uiState.update { state ->
        state?.copy(selected = if (sessionExerciseId in state.selected) state.selected - sessionExerciseId else state.selected + sessionExerciseId)
    }

    /** Stores the session; [applySelected] = apply the selected changes, otherwise keep the plan as it is. */
    fun save(applySelected: Boolean) {
        val state = _uiState.value ?: return
        val answers = state.openQuestions.associate { it.sessionExerciseId to (applySelected && it.sessionExerciseId in state.selected) }
        viewModelScope.launch {
            workouts.save(sessionId, answers)
            _uiState.value = state.copy(openQuestions = emptyList(), saved = true)
        }
    }

    private suspend fun load() {
        val exercisesById = exercises.allExercises.first().associateBy { it.id }
        val ended = workouts.endedState(sessionId)
        if (ended != null) {
            val open = PlanUpdates.undecided(ended)
            _uiState.value = WorkoutEndUiState(
                planName = ended.planName,
                startedAt = ended.startedAt,
                summary = WorkoutSummary.of(ended, System.currentTimeMillis()),
                calories = workouts.preview(ended)?.let(CalorieSummary::of),
                exercisesById = exercisesById,
                openQuestions = open,
                selected = open.map { it.sessionExerciseId }.toSet(),
                saved = false,
            )
            return
        }
        val session = workouts.session(sessionId) ?: return
        _uiState.value = WorkoutEndUiState(
            planName = session.planName,
            startedAt = session.startedAt,
            summary = WorkoutSummary.of(session),
            calories = CalorieSummary.of(session),
            exercisesById = exercisesById,
            openQuestions = emptyList(),
            selected = emptySet(),
            saved = true,
        )
    }
}
