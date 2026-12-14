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

/**
 * "Start workout": the synced plans, the first one highlighted (mockup watch-01). No free workout here:
 * picking exercises one by one is too fiddly on the small screen. Free workouts are started on the
 * phone (and still mirrored to the watch).
 */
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
        }
    }
}
