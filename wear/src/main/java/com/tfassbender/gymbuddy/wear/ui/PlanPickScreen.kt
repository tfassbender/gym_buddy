package com.tfassbender.gymbuddy.wear.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.tfassbender.gymbuddy.domain.Exercise
import com.tfassbender.gymbuddy.domain.Formatting
import com.tfassbender.gymbuddy.domain.Plan
import com.tfassbender.gymbuddy.domain.PlanCatalog
import com.tfassbender.gymbuddy.domain.displayName
import com.tfassbender.gymbuddy.wear.BuildConfig
import com.tfassbender.gymbuddy.wear.R
import java.util.Locale

/**
 * "Start workout": the synced plans, the first one highlighted (mockup watch-01). No free workout here:
 * picking exercises one by one is too fiddly on the small screen. Free workouts are started on the
 * phone (and still mirrored to the watch).
 */
@Composable
internal fun PlanPickScreen(catalog: PlanCatalog?, viewModel: WearViewModel, onPick: (Plan) -> Unit) {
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
                    onClick = { onPick(plan) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = colors,
                    label = { Text(plan.name, maxLines = 1) },
                    secondaryLabel = { Text(pluralStringResource(R.plurals.exercise_count, plan.items.size, plan.items.size)) },
                )
            }
        }
    }
}

/**
 * A plan before the start: "Start" on top, so it takes just one more tap, and below it what the workout
 * contains. A tap on the wrong plan therefore no longer starts a workout.
 */
@Composable
internal fun PlanStartScreen(plan: Plan, exercises: List<Exercise>, onStart: () -> Unit) {
    val listState = rememberScalingLazyListState()
    val exercisesById = exercises.associateBy { it.id }
    val language = currentLanguage()
    ScreenScaffold(scrollState = listState) {
        ScalingLazyColumn(
            Modifier.fillMaxSize(),
            state = listState,
            autoCentering = null,
            contentPadding = PaddingValues(top = 32.dp, bottom = 48.dp, start = 16.dp, end = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item {
                Text(plan.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2)
            }
            item {
                Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.start), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            }
            items(plan.items.sortedBy { it.position }, key = { it.id }) { item ->
                Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                    Text(
                        exercisesById[item.exerciseId]?.displayName(language).orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        Formatting.sets(item.sets.sortedBy { it.setNumber }.map { it.target }, Locale.getDefault()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
