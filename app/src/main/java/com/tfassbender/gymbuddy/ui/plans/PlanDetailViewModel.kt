package com.tfassbender.gymbuddy.ui.plans

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tfassbender.gymbuddy.data.repo.ExerciseRepository
import com.tfassbender.gymbuddy.data.repo.PlanRepository
import com.tfassbender.gymbuddy.data.repo.WorkoutRepository
import com.tfassbender.gymbuddy.data.settings.SettingsRepository
import com.tfassbender.gymbuddy.domain.AppSettings
import com.tfassbender.gymbuddy.domain.Exercise
import com.tfassbender.gymbuddy.domain.IdGenerator
import com.tfassbender.gymbuddy.domain.Plan
import com.tfassbender.gymbuddy.domain.PlanItem
import com.tfassbender.gymbuddy.domain.SetField
import com.tfassbender.gymbuddy.domain.SetValues
import com.tfassbender.gymbuddy.domain.addExercise
import com.tfassbender.gymbuddy.domain.addSet
import com.tfassbender.gymbuddy.domain.adjustSet
import com.tfassbender.gymbuddy.domain.moveItem
import com.tfassbender.gymbuddy.domain.orderItems
import com.tfassbender.gymbuddy.domain.removeItem
import com.tfassbender.gymbuddy.domain.removeSet
import com.tfassbender.gymbuddy.domain.setTarget
import com.tfassbender.gymbuddy.domain.updateItem
import com.tfassbender.gymbuddy.domain.workout.WorkoutStarter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Edits one plan. Every change is saved immediately (no save button), because +/- must be one tap.
 * The plan is held here and written to the database in the background; reading it back from the
 * database after each tap would let fast taps overwrite each other.
 */
class PlanDetailViewModel(
    private val planId: String,
    private val plans: PlanRepository,
    exercises: ExerciseRepository,
    settingsRepository: SettingsRepository,
    private val workouts: WorkoutRepository,
    private val ids: IdGenerator,
) : ViewModel() {

    private val _plan = MutableStateFlow<Plan?>(null)
    val plan: StateFlow<Plan?> = _plan.asStateFlow()

    /** All exercises incl. archived ones: a plan may still contain an archived exercise. */
    val exercisesById: StateFlow<Map<String, Exercise>> = exercises.allExercises
        .map { list -> list.associateBy { it.id } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val activeExercises: StateFlow<List<Exercise>> = exercises.activeExercises
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private val _archived = MutableStateFlow(false)
    /** True after the plan was archived; the screen then navigates back. */
    val archived: StateFlow<Boolean> = _archived.asStateFlow()

    private val saveLock = Mutex()

    init {
        viewModelScope.launch { _plan.value = plans.get(planId) }
    }

    fun rename(name: String) = edit { it.copy(name = name) }

    fun setRest(betweenSetsSec: Int, betweenExercisesSec: Int) =
        edit { it.copy(restBetweenSetsSec = betweenSetsSec, restBetweenExercisesSec = betweenExercisesSec) }

    fun addExercise(exercise: Exercise) = edit { it.addExercise(exercise, settings.value, ids) }
    fun removeItem(itemId: String) = edit { it.removeItem(itemId) }
    fun moveItem(itemId: String, delta: Int) = edit { it.moveItem(itemId, delta) }
    fun orderItems(itemIds: List<String>) = edit { it.orderItems(itemIds) }
    fun replaceItem(item: PlanItem) = edit { plan -> plan.updateItem(item.id) { item } }

    fun addSet(itemId: String) = editItem(itemId) { item ->
        val type = exercisesById.value[item.exerciseId]?.type ?: return@editItem item
        item.addSet(type, settings.value, ids)
    }

    fun removeLastSet(itemId: String) = editItem(itemId) { item ->
        // Keep at least one set: an exercise without sets cannot be trained.
        if (item.sets.size <= 1) item else item.removeSet(item.sets.last().id)
    }

    fun adjustSet(itemId: String, setId: String, field: SetField, steps: Int) = editItem(itemId) { item ->
        val weightStep = exercisesById.value[item.exerciseId]?.weightStepG ?: settings.value.weightStepG
        item.adjustSet(setId, field, steps, weightStep)
    }

    /** A value typed in the number dialog. */
    fun setTarget(itemId: String, setId: String, target: SetValues) = editItem(itemId) { it.setTarget(setId, target) }

    /**
     * Starts a workout with this plan (after pending saves, so the snapshot has the newest values).
     * If a workout is already running, that one is continued instead.
     */
    fun startWorkout(onStarted: () -> Unit) {
        val current = _plan.value ?: return
        viewModelScope.launch {
            saveLock.withLock { }
            workouts.start(WorkoutStarter.fromPlan(current, exercisesById.value, settings.value, ids))
            onStarted()
        }
    }

    /** Archives through the normal edit path, so a pending save cannot bring the plan back. */
    fun archive() {
        edit { it.copy(archived = true) }
        _archived.value = true
    }

    private fun editItem(itemId: String, change: (PlanItem) -> PlanItem) = edit { it.updateItem(itemId, change) }

    private fun edit(change: (Plan) -> Plan) {
        val updated = _plan.value?.let(change) ?: return
        _plan.value = updated
        // The lock keeps saves in order; each save writes the newest state, so skipped states do no harm.
        viewModelScope.launch { saveLock.withLock { _plan.value?.let { plans.save(it) } } }
    }
}
