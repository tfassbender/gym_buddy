package com.tfassbender.gymbuddy.ui.plans

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tfassbender.gymbuddy.data.repo.PlanRepository
import com.tfassbender.gymbuddy.data.repo.WorkoutRepository
import com.tfassbender.gymbuddy.data.settings.SettingsRepository
import com.tfassbender.gymbuddy.domain.IdGenerator
import com.tfassbender.gymbuddy.domain.Plan
import com.tfassbender.gymbuddy.domain.inOrderOf
import com.tfassbender.gymbuddy.domain.newPlan
import com.tfassbender.gymbuddy.domain.workout.WorkoutStarter
import com.tfassbender.gymbuddy.domain.workout.WorkoutState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PlanListViewModel(
    private val plans: PlanRepository,
    private val settingsRepository: SettingsRepository,
    private val workouts: WorkoutRepository,
    private val ids: IdGenerator,
) : ViewModel() {

    val runningWorkout: StateFlow<WorkoutState?> =
        workouts.running.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Starts a workout without a plan; exercises are added as you go. */
    fun startFreeWorkout(onStarted: () -> Unit) {
        viewModelScope.launch {
            workouts.start(WorkoutStarter.freeWorkout(settingsRepository.current()))
            onStarted()
        }
    }

    val activePlans: StateFlow<List<Plan>?> =
        plans.activePlans.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Creates an empty plan at the end of the list and reports its id (the screen then opens it). */
    fun create(name: String, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val position = activePlans.value.orEmpty().size
            val plan = newPlan(name, position, settingsRepository.current(), ids)
            plans.save(plan)
            onCreated(plan.id)
        }
    }

    /** Moves a plan up (-1) or down (+1) in the list. */
    fun move(planId: String, delta: Int) {
        val current = activePlans.value ?: return
        val from = current.indexOfFirst { it.id == planId }
        val to = from + delta
        if (from < 0 || to !in current.indices) return
        val reordered = current.map { it.id }.toMutableList().apply { add(to, removeAt(from)) }
        viewModelScope.launch { plans.reorder(reordered) }
    }

    /** Puts the plans in the order of [planIds] (drag and drop). */
    fun reorder(planIds: List<String>) {
        val current = activePlans.value ?: return
        viewModelScope.launch { plans.reorder(current.map { it.id }.inOrderOf(planIds) { it }) }
    }
}
