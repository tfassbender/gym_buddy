package com.tfassbender.gymbuddy.wear.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tfassbender.gymbuddy.domain.AppSettings
import com.tfassbender.gymbuddy.domain.JournalEntryPayload
import com.tfassbender.gymbuddy.domain.Plan
import com.tfassbender.gymbuddy.domain.PlanCatalog
import com.tfassbender.gymbuddy.domain.workout.WorkoutStarter
import com.tfassbender.gymbuddy.domain.workout.WorkoutState
import com.tfassbender.gymbuddy.wear.WearContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The watch app's state: the synced plans and the running workout (mirrored with the phone). */
class WearViewModel(container: WearContainer) : ViewModel() {
    private val workouts = container.workoutRepository
    private val ids = container.ids

    val catalog: StateFlow<PlanCatalog?> = container.catalogStore.catalog

    val running: StateFlow<WorkoutState?> =
        workouts.running.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch { workouts.catchUp() }
    }

    /** Starts a workout from the synced copy of the plan; works without the phone. */
    fun start(plan: Plan) {
        val copy = catalog.value ?: return
        // The watch has no settings screen yet: the plan's values are used, and the phone's update mode.
        val settings = AppSettings(planUpdateMode = copy.planUpdateMode)
        val payload = WorkoutStarter.fromPlan(plan, copy.exercises.associateBy { it.id }, settings, ids)
        viewModelScope.launch { workouts.start(payload) }
    }

    fun completeCurrentSet() {
        val state = running.value ?: return
        val set = state.currentExercise?.currentSet ?: return
        viewModelScope.launch { workouts.record(state.sessionId, JournalEntryPayload.SetCompleted(set.setId, set.planned)) }
    }

    fun end() {
        val state = running.value ?: return
        viewModelScope.launch { workouts.end(state.sessionId) }
    }
}
