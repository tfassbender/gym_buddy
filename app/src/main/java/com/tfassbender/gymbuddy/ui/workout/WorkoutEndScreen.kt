package com.tfassbender.gymbuddy.ui.workout

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tfassbender.gymbuddy.R
import com.tfassbender.gymbuddy.ui.history.CaloriesCard
import com.tfassbender.gymbuddy.domain.Formatting
import com.tfassbender.gymbuddy.domain.workout.WorkoutExercise
import com.tfassbender.gymbuddy.ui.common.SectionCard
import com.tfassbender.gymbuddy.ui.common.appViewModel
import com.tfassbender.gymbuddy.ui.common.currentLanguage
import com.tfassbender.gymbuddy.ui.common.currentLocale
import java.text.DateFormat
import java.util.Date

/** Summary after a workout and "Apply changes to plan?" before it is stored (mockup phone-05). */
@Composable
fun WorkoutEndScreen(sessionId: String, onDone: () -> Unit) {
    val viewModel = appViewModel(key = "end-$sessionId") { WorkoutEndViewModel(sessionId, it.workoutRepository, it.exerciseRepository) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val current = state ?: return
    val locale = currentLocale()
    val summary = current.summary

    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val date = DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(Date(current.startedAt))
        Text("${current.planName ?: stringResource(R.string.workout_free)} · $date", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.workout_done_title), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(stringResource(R.string.workout_stat_duration), Formatting.minutesSeconds((summary.durationMs / 1000).toInt()), Modifier.weight(1f))
            StatTile(stringResource(R.string.workout_stat_sets), stringResource(R.string.workout_sets_of, summary.setsDone, summary.setsTotal), Modifier.weight(1f))
        }
        StatTile(stringResource(R.string.workout_stat_volume), stringResource(R.string.unit_kg, Formatting.decimal(summary.volumeKg, locale)), Modifier.fillMaxWidth())
        if (current.openQuestions.isNotEmpty()) {
            Text(stringResource(R.string.plan_apply_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.plan_apply_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
            current.openQuestions.forEach { exercise ->
                ChangeRow(exercise, checked = exercise.sessionExerciseId in current.selected, onToggle = { viewModel.toggle(exercise.sessionExerciseId) })
            }
        }
        val calories = current.calories
        if (calories != null) {
            CaloriesCard(calories, current.exercisesById)
        } else {
            Text(
                stringResource(R.string.calories_no_weight),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        EndButtons(current, onSave = viewModel::save, onDone = onDone)
    }
}

@Composable
private fun EndButtons(state: WorkoutEndUiState, onSave: (Boolean) -> Unit, onDone: () -> Unit) {
    val modifier = Modifier.fillMaxWidth().height(56.dp)
    when {
        state.saved -> Button(onClick = onDone, modifier = modifier) { Text(stringResource(R.string.workout_done)) }
        state.openQuestions.isEmpty() -> Button(onClick = { onSave(false) }, modifier = modifier) { Text(stringResource(R.string.workout_save)) }
        else -> {
            val count = state.selected.size
            Button(onClick = { onSave(true) }, enabled = count > 0, modifier = modifier) {
                Text(pluralStringResource(R.plurals.plan_apply_and_save, count, count))
            }
            OutlinedButton(onClick = { onSave(false) }, modifier = modifier) { Text(stringResource(R.string.plan_keep_and_save)) }
        }
    }
}

@Composable
private fun ChangeRow(exercise: WorkoutExercise, checked: Boolean, onToggle: () -> Unit) {
    SectionCard(Modifier.clickable(onClick = onToggle)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = checked, onCheckedChange = { onToggle() })
            Column(Modifier.padding(start = 8.dp)) {
                Text(exercise.displayName(currentLanguage()), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(planChangesText(exercise), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier) {
    SectionCard(modifier) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    }
}
