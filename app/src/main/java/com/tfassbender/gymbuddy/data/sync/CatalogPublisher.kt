package com.tfassbender.gymbuddy.data.sync

import com.tfassbender.gymbuddy.data.repo.ExerciseRepository
import com.tfassbender.gymbuddy.data.repo.PlanRepository
import com.tfassbender.gymbuddy.data.settings.SettingsRepository
import com.tfassbender.gymbuddy.domain.Exercise
import com.tfassbender.gymbuddy.domain.Plan
import com.tfassbender.gymbuddy.domain.PlanCatalog
import com.tfassbender.gymbuddy.domain.PlanUpdateMode
import com.tfassbender.gymbuddy.sync.JournalSync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Sends the plans and exercises to the watch whenever they change (plan.md §5: the phone owns all
 * data, the watch keeps a read-only copy). Runs while the app process lives; the Data Layer delivers
 * the latest catalog when the watch connects.
 */
class CatalogPublisher(
    private val exercises: ExerciseRepository,
    private val plans: PlanRepository,
    private val settings: SettingsRepository,
    private val sync: JournalSync,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    @OptIn(FlowPreview::class)
    fun start(scope: CoroutineScope) {
        scope.launch {
            combine(exercises.allExercises, plans.activePlans, settings.settings) { allExercises, activePlans, appSettings ->
                // All exercises (archived ones too): plans may still use archived exercises.
                CatalogContent(
                    exercises = allExercises,
                    plans = activePlans,
                    planUpdateMode = appSettings.planUpdateMode,
                    restEndVibration = appSettings.restEndVibration,
                    heartRateEnabled = appSettings.heartRateEnabled,
                    targetSets = appSettings.defaultSets,
                    targetReps = appSettings.defaultReps,
                    askWeightIncrease = appSettings.askWeightIncrease,
                )
            }
                .distinctUntilChanged()
                // +/- taps in the plan editor change the plan many times in a row; send only the result.
                .debounce(1_000)
                .collect { content ->
                    sync.publishCatalog(
                        PlanCatalog(
                            exercises = content.exercises,
                            plans = content.plans,
                            planUpdateMode = content.planUpdateMode,
                            restEndVibration = content.restEndVibration,
                            heartRateEnabled = content.heartRateEnabled,
                            targetSets = content.targetSets,
                            targetReps = content.targetReps,
                            askWeightIncrease = content.askWeightIncrease,
                            createdAt = clock(),
                        ),
                    )
                }
        }
    }

    /** What the watch gets; compared to skip republishing when only other settings change. */
    private data class CatalogContent(
        val exercises: List<Exercise>,
        val plans: List<Plan>,
        val planUpdateMode: PlanUpdateMode,
        val restEndVibration: Boolean,
        val heartRateEnabled: Boolean,
        val targetSets: Int,
        val targetReps: Int,
        val askWeightIncrease: Boolean,
    )
}
