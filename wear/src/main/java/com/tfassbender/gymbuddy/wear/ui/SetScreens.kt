package com.tfassbender.gymbuddy.wear.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.FilledTonalIconButton
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.tfassbender.gymbuddy.domain.Formatting
import com.tfassbender.gymbuddy.domain.SetField
import com.tfassbender.gymbuddy.domain.SetValues
import com.tfassbender.gymbuddy.domain.editableFields
import com.tfassbender.gymbuddy.domain.workout.WorkoutExercise
import com.tfassbender.gymbuddy.domain.workout.WorkoutState
import com.tfassbender.gymbuddy.wear.R
import java.util.Locale

/** The current set with +/- per value and "Set done" (mockup watch-02). Pause and "+ Exercise" below. */
@Composable
internal fun CurrentSetScreen(
    workout: WorkoutState,
    exercise: WorkoutExercise,
    now: Long,
    viewModel: WearViewModel,
    onAddExercise: () -> Unit,
) {
    val set = exercise.currentSet ?: return
    val listState = rememberScalingLazyListState()
    ScreenScaffold(scrollState = listState) {
        // Starts at the top (no auto centering), so values and "Set done" fit on the first screen like in
        // the mockup; pause and "+ Exercise" are reached by scrolling.
        ScalingLazyColumn(
            Modifier.fillMaxSize(),
            state = listState,
            autoCentering = null,
            contentPadding = PaddingValues(top = 28.dp, bottom = 40.dp, start = 10.dp, end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item {
                Text(
                    "${elapsed(workout, now)} · " + stringResource(R.string.set_short, exercise.doneSetCount + 1, exercise.sets.size),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            item {
                Text(
                    exercise.displayName(currentLanguage()),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
            }
            exercise.settingsText()?.let { text ->
                item { Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            exercise.type.editableFields().forEach { field ->
                item { ValueStepper(set.planned, field, onAdjust = { steps -> viewModel.adjust(field, steps) }) }
            }
            item {
                Button(onClick = viewModel::completeCurrentSet, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.workout_set_done), fontWeight = FontWeight.Bold)
                }
            }
            item { FilledTonalButton(onClick = viewModel::pause, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.pause)) } }
            item { FilledTonalButton(onClick = onAddExercise, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.add_exercise)) } }
        }
    }
}

/** "−  35 kg  +" as one pill; the buttons use the exercise's weight step (plan.md §3). */
@Composable
private fun ValueStepper(values: SetValues, field: SetField, onAdjust: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(42.dp).background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(26.dp)).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledTonalIconButton(onClick = { onAdjust(-1) }, modifier = Modifier.size(36.dp)) { Text("−", style = MaterialTheme.typography.titleMedium) }
        Text(
            fieldText(values, field),
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        FilledTonalIconButton(onClick = { onAdjust(+1) }, modifier = Modifier.size(36.dp)) {
            Text("+", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

/** One value with its unit ("35 kg", "10 reps", "1:00", "6.5 km/h", "–" for an unset optional value). */
@Composable
private fun fieldText(values: SetValues, field: SetField): String {
    val locale = Locale.getDefault()
    return when (values) {
        is SetValues.Strength -> if (field == SetField.WEIGHT) "${Formatting.kilograms(values.weightG, locale)} kg"
        else stringResource(R.string.reps_value, values.reps)
        is SetValues.Timed -> Formatting.minutesSeconds(values.durationSec)
        is SetValues.Cardio -> when (field) {
            SetField.SPEED -> values.speedKmh?.let { "${Formatting.decimal(it, locale)} km/h" } ?: "– km/h"
            SetField.INCLINE -> values.inclinePercent?.let { "${Formatting.decimal(it, locale)} %" } ?: "– %"
            else -> Formatting.minutesSeconds(values.durationSec)
        }
    }
}

/** "Seat 3 · Handles 2", or null without settings. */
internal fun WorkoutExercise.settingsText(): String? =
    settings.filter { it.value.isNotBlank() }.joinToString(" · ") { "${it.key} ${it.value}" }.ifEmpty { null }

/** "3 × 12 · 22.5 kg · Seat 5": open sets, the next set's values and the settings (mockup watch-04). */
internal fun WorkoutExercise.summary(): String {
    val open = sets.filter { !it.isDone }
    val next = open.firstOrNull()?.planned
    val values = when (next) {
        is SetValues.Strength -> "${open.size} × ${next.reps} · ${Formatting.kilograms(next.weightG, Locale.getDefault())} kg"
        null -> null
        else -> "${open.size} × ${Formatting.setValues(next, Locale.getDefault())}"
    }
    return listOfNotNull(values, settingsText()).joinToString(" · ")
}

/** Training time without pauses, "24:13". */
internal fun elapsed(workout: WorkoutState, now: Long): String =
    Formatting.minutesSeconds((workout.activeDurationMs(now) / 1000).toInt())
