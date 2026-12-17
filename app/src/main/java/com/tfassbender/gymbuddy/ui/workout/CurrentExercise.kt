package com.tfassbender.gymbuddy.ui.workout

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tfassbender.gymbuddy.R
import com.tfassbender.gymbuddy.domain.SetField
import com.tfassbender.gymbuddy.domain.editableFields
import com.tfassbender.gymbuddy.domain.workout.WorkoutExercise
import com.tfassbender.gymbuddy.domain.workout.WorkoutSet
import com.tfassbender.gymbuddy.domain.workout.WorkoutState
import com.tfassbender.gymbuddy.ui.common.SetValueDialog
import com.tfassbender.gymbuddy.ui.common.SetValueEdit
import com.tfassbender.gymbuddy.ui.common.currentLanguage
import com.tfassbender.gymbuddy.ui.common.formatField
import com.tfassbender.gymbuddy.ui.common.label

/** The exercise to do now: name, settings, set progress, +/- per value and "Finish set" (mockup phone-04). */
@Composable
internal fun CurrentExercise(workout: WorkoutState, exercise: WorkoutExercise, viewModel: WorkoutViewModel) {
    val set = exercise.currentSet ?: return
    var typing by remember { mutableStateOf<SetValueEdit?>(null) }
    typing?.let { edit ->
        // The current set may change while the dialog is open (e.g. finished on the watch): then close it.
        if (edit.setId != set.setId) {
            typing = null
        } else {
            SetValueDialog(
                values = set.planned,
                field = edit.field,
                onConfirm = { values -> viewModel.setValues(set.setId, values); typing = null },
                onDismiss = { typing = null },
            )
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(exercise.displayName(currentLanguage()), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        SettingChips(exercise)
        exercise.note?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        SetProgress(exercise)
        ValueCards(exercise, set, onType = { field -> typing = SetValueEdit(set.setId, field) }) { field, steps ->
            viewModel.adjust(set.setId, field, steps)
        }
        val restSec = workout.restSecAfterCurrentSet()
        Button(onClick = viewModel::completeCurrentSet, modifier = Modifier.fillMaxWidth().height(64.dp)) {
            Text(
                if (restSec > 0) stringResource(R.string.workout_finish_set_rest, restSec) else stringResource(R.string.workout_finish_set),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        // Wraps onto a second line when the texts are too long (German, large font).
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { viewModel.addSet(exercise.sessionExerciseId) }) { Text(stringResource(R.string.workout_add_set)) }
            if (exercise.sets.count { !it.isDone } > 1) {
                TextButton(onClick = { viewModel.removeOpenSet(exercise.sessionExerciseId) }) { Text(stringResource(R.string.workout_remove_set)) }
            }
            if (workout.canPostpone) {
                TextButton(onClick = { viewModel.postpone(exercise.sessionExerciseId) }) { Text(stringResource(R.string.workout_machine_taken)) }
            }
            TextButton(onClick = { viewModel.skipExercise(exercise.sessionExerciseId) }) { Text(stringResource(R.string.workout_skip_exercise)) }
        }
    }
}

@Composable
private fun SettingChips(exercise: WorkoutExercise) {
    val settings = exercise.settings.filter { it.value.isNotBlank() }
    if (settings.isEmpty()) return
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        settings.forEach { setting ->
            Surface(shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                Text("${setting.key} ${setting.value}", modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
            }
        }
    }
}

/** "Set 2 of 3" with one dot per set: filled = done, ring = current, grey = open. */
@Composable
private fun SetProgress(exercise: WorkoutExercise) {
    val current = exercise.currentSet
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.workout_set_of, exercise.doneSetCount + 1, exercise.sets.size),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
        exercise.sets.forEach { set -> SetDot(set, isCurrent = set.setId == current?.setId) }
    }
}

@Composable
private fun SetDot(set: WorkoutSet, isCurrent: Boolean) {
    val orange = MaterialTheme.colorScheme.primary
    val modifier = Modifier.size(14.dp)
    when {
        set.isDone -> Box(modifier.background(orange, CircleShape))
        isCurrent -> Box(modifier.border(2.dp, orange, CircleShape))
        else -> Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape))
    }
}

/** One card per value (weight, reps, ...) with large +/- buttons; cardio's three values are stacked. */
@Composable
private fun ValueCards(exercise: WorkoutExercise, set: WorkoutSet, onType: (SetField) -> Unit, onAdjust: (SetField, Int) -> Unit) {
    val fields = exercise.type.editableFields()
    if (fields.size <= 2) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            fields.forEach { ValueCard(it, set, onType, onAdjust, Modifier.weight(1f)) }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            fields.forEach { ValueCard(it, set, onType, onAdjust, Modifier.fillMaxWidth()) }
        }
    }
}

@Composable
private fun ValueCard(field: SetField, set: WorkoutSet, onType: (SetField) -> Unit, onAdjust: (SetField, Int) -> Unit, modifier: Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(field.label(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                set.planned.formatField(field),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                // Tap the value to type it.
                modifier = Modifier.fillMaxWidth().clickable { onType(field) },
            )
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { onAdjust(field, -1) }, modifier = Modifier.weight(1f).height(52.dp)) {
                    Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.action_decrease))
                }
                FilledTonalButton(onClick = { onAdjust(field, +1) }, modifier = Modifier.weight(1f).height(52.dp)) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.action_increase), tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
