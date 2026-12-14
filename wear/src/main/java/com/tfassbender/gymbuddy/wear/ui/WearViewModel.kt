package com.tfassbender.gymbuddy.wear.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tfassbender.gymbuddy.domain.AppSettings
import com.tfassbender.gymbuddy.domain.Exercise
import com.tfassbender.gymbuddy.domain.JournalEntryPayload
import com.tfassbender.gymbuddy.domain.Plan
import com.tfassbender.gymbuddy.domain.PlanCatalog
import com.tfassbender.gymbuddy.domain.SetField
import com.tfassbender.gymbuddy.domain.adjust
import com.tfassbender.gymbuddy.domain.workout.WorkoutStarter
import com.tfassbender.gymbuddy.domain.workout.WorkoutState
import com.tfassbender.gymbuddy.wear.WearContainer
import com.tfassbender.gymbuddy.wear.data.DemoCatalog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The watch app's state: the synced plans and the running workout (mirrored with the phone).
 * Every button press becomes one journal entry, exactly like on the phone.
 */
class WearViewModel(container: WearContainer) : ViewModel() {
    private val workouts = container.workoutRepository
    private val catalogStore = container.catalogStore
    private val ids = container.ids

    val catalog: StateFlow<PlanCatalog?> = catalogStore.catalog

    private val _running = MutableStateFlow<WorkoutState?>(null)
    val running: StateFlow<WorkoutState?> = _running.asStateFlow()

    private val _loaded = MutableStateFlow(false)
    /** False until the journal was read once (avoids flashing the plan list before a running workout). */
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    init {
        viewModelScope.launch { workouts.catchUp() }
        viewModelScope.launch {
            workouts.running.collect {
                _running.value = it
                _loaded.value = true
            }
        }
    }

    /** Starts a workout from the synced copy of the plan; works without the phone. */
    fun start(plan: Plan) {
        val copy = catalog.value ?: return
        val payload = WorkoutStarter.fromPlan(plan, copy.exercises.associateBy { it.id }, settings(copy), ids)
        viewModelScope.launch { workouts.start(payload) }
    }

    fun startFreeWorkout() {
        val copy = catalog.value ?: return
        viewModelScope.launch { workouts.start(WorkoutStarter.freeWorkout(settings(copy))) }
    }

    fun loadDemoPlan() {
        viewModelScope.launch { catalogStore.save(DemoCatalog.create()) }
    }

    fun adjust(field: SetField, steps: Int) {
        val state = running.value ?: return
        val exercise = state.currentExercise ?: return
        val set = exercise.currentSet ?: return
        val values = set.planned.adjust(field, steps, exercise.weightStepG)
        if (values != set.planned) record(JournalEntryPayload.SetValuesChanged(set.setId, values))
    }

    fun completeCurrentSet() {
        val set = running.value?.currentExercise?.currentSet ?: return
        record(JournalEntryPayload.SetCompleted(set.setId, set.planned))
    }

    /** "Taken · pick another": the next exercise moves one place back, the one after it comes first. */
    fun takeAnother() {
        val open = running.value?.exercises?.filter { !it.isFinished }?.map { it.sessionExerciseId } ?: return
        if (open.size < 2) return
        record(JournalEntryPayload.ExercisesReordered(listOf(open[1], open[0]) + open.drop(2)))
    }

    fun addExercise(exercise: Exercise) {
        val state = running.value ?: return
        val copy = catalog.value ?: return
        // The watch has no history, so added exercises start at 0 kg (the phone knows the last weight).
        val payload = WorkoutStarter.addExercise(exercise, state.exercises.size, settings(copy), lastWeightG = null, ids = ids)
        record(payload)
    }

    /** Answer to "Save to plan?"; the phone applies it when it stores the workout. */
    fun answerPlanQuestion(sessionExerciseId: String, apply: Boolean) =
        record(JournalEntryPayload.PlanUpdateDecided(sessionExerciseId, apply))

    fun extendRest() = record(JournalEntryPayload.RestExtended(30))
    fun skipRest() = record(JournalEntryPayload.RestSkipped)
    fun pause() = record(JournalEntryPayload.WorkoutPaused)
    fun resume() = record(JournalEntryPayload.WorkoutResumed)

    fun end() {
        val state = running.value ?: return
        viewModelScope.launch { workouts.end(state.sessionId) }
    }

    fun discard() {
        val state = running.value ?: return
        viewModelScope.launch { workouts.discard(state.sessionId) }
    }

    private fun record(payload: JournalEntryPayload) {
        val sessionId = running.value?.sessionId ?: return
        viewModelScope.launch { workouts.record(sessionId, payload) }
    }

    /** The watch has no settings screen: defaults, plus the phone's "Save to plan" mode from the catalog. */
    private fun settings(copy: PlanCatalog) = AppSettings(planUpdateMode = copy.planUpdateMode)
}
