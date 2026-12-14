package com.tfassbender.gymbuddy.wear.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TimeText
import com.tfassbender.gymbuddy.domain.PlanCatalog
import com.tfassbender.gymbuddy.domain.workout.WorkoutState
import com.tfassbender.gymbuddy.wear.GymBuddyWearApp
import com.tfassbender.gymbuddy.wear.R

/**
 * Entry screen of the watch app. For now a simple version to test the sync: pick a plan, see the
 * mirrored workout, finish sets and end it. The real workout screens follow in milestone 5.
 */
@Composable
fun WearRoot() {
    val app = LocalContext.current.applicationContext as GymBuddyWearApp
    val viewModel: WearViewModel = viewModel(factory = viewModelFactory { initializer { WearViewModel(app.container) } })
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    val running by viewModel.running.collectAsStateWithLifecycle()

    AppScaffold(timeText = { TimeText() }) {
        ScreenScaffold {
            val workout = running
            if (workout != null) RunningWorkout(workout, viewModel) else PlanList(catalog, viewModel)
        }
    }
}

@Composable
private fun PlanList(catalog: PlanCatalog?, viewModel: WearViewModel) {
    val plans = catalog?.plans.orEmpty().filterNot { it.archived }.sortedBy { it.position }
    ScalingLazyColumn(Modifier.fillMaxSize()) {
        item { Text(stringResource(R.string.app_name), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium) }
        if (plans.isEmpty()) {
            item { Text(stringResource(R.string.no_plans_yet), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall) }
        }
        items(plans, key = { it.id }) { plan ->
            Button(onClick = { viewModel.start(plan) }, modifier = Modifier.fillMaxWidth()) { Text(plan.name) }
        }
    }
}

@Composable
private fun RunningWorkout(workout: WorkoutState, viewModel: WearViewModel) {
    val language = if (LocalConfiguration.current.locales[0].language == "de") "de" else "en"
    val exercise = workout.currentExercise
    Column(
        Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(workout.planName ?: stringResource(R.string.workout_free), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
        if (exercise != null) {
            Text(exercise.displayName(language), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Text(stringResource(R.string.workout_set_of, exercise.doneSetCount + 1, exercise.sets.size), style = MaterialTheme.typography.bodySmall)
            Button(onClick = viewModel::completeCurrentSet) { Text(stringResource(R.string.workout_set_done)) }
        } else {
            Text(stringResource(R.string.workout_all_done), textAlign = TextAlign.Center)
        }
        FilledTonalButton(onClick = viewModel::end) { Text(stringResource(R.string.workout_end)) }
    }
}
