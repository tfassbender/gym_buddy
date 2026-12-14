package com.tfassbender.gymbuddy.wear.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.tfassbender.gymbuddy.domain.PlanCatalog
import com.tfassbender.gymbuddy.domain.displayName
import com.tfassbender.gymbuddy.wear.BuildConfig
import com.tfassbender.gymbuddy.wear.R
import com.tfassbender.gymbuddy.domain.Exercise

/** "Start workout": the synced plans, the first one highlighted (mockup watch-01). */
@Composable
internal fun PlanPickScreen(catalog: PlanCatalog?, viewModel: WearViewModel) {
    val plans = catalog?.plans.orEmpty().filterNot { it.archived }.sortedBy { it.position }
    val listState = rememberScalingLazyListState()
    ScreenScaffold(scrollState = listState) {
        ScalingLazyColumn(Modifier.fillMaxSize(), state = listState) {
            item { Text(stringResource(R.string.start_workout), style = MaterialTheme.typography.titleMedium) }
            if (plans.isEmpty()) {
                item { Text(stringResource(R.string.no_plans_yet), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall) }
                if (BuildConfig.DEBUG) {
                    item { FilledTonalButton(onClick = viewModel::loadDemoPlan) { Text(stringResource(R.string.load_demo_plan)) } }
                }
            }
            items(plans, key = { it.id }) { plan ->
                val colors = if (plan == plans.first()) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors()
                Button(
                    onClick = { viewModel.start(plan) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = colors,
                    label = { Text(plan.name, maxLines = 1) },
                    secondaryLabel = { Text(pluralStringResource(R.plurals.exercise_count, plan.items.size, plan.items.size)) },
                )
            }
            if (catalog != null) {
                item {
                    FilledTonalButton(onClick = viewModel::startFreeWorkout, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.workout_free))
                    }
                }
            }
        }
    }
}

/** Adds an exercise to the running workout (free workout, or one more exercise at the end). */
@Composable
internal fun ExercisePickerScreen(catalog: PlanCatalog?, onPick: (Exercise) -> Unit) {
    val language = currentLanguage()
    val exercises = catalog?.exercises.orEmpty().filterNot { it.archived }
        .map { it to it.displayName(language) }.sortedBy { it.second.lowercase() }
    val listState = rememberScalingLazyListState()
    ScreenScaffold(scrollState = listState) {
        ScalingLazyColumn(Modifier.fillMaxSize(), state = listState) {
            item { Text(stringResource(R.string.add_exercise), style = MaterialTheme.typography.titleMedium) }
            items(exercises, key = { it.first.id }) { (exercise, name) ->
                FilledTonalButton(onClick = { onPick(exercise) }, modifier = Modifier.fillMaxWidth()) { Text(name) }
            }
        }
    }
}
