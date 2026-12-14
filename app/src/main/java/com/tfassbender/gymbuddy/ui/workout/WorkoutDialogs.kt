package com.tfassbender.gymbuddy.ui.workout

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tfassbender.gymbuddy.R
import com.tfassbender.gymbuddy.ui.common.EmptyHint
import com.tfassbender.gymbuddy.ui.common.label
import com.tfassbender.gymbuddy.ui.common.localizedName

@Composable
internal fun WorkoutDialogHost(dialog: WorkoutDialog, viewModel: WorkoutViewModel, onClose: () -> Unit) {
    when (dialog) {
        WorkoutDialog.END -> EndDialog(
            onSave = { onClose(); viewModel.end() },
            onDiscard = { onClose(); viewModel.discard() },
            onDismiss = onClose,
        )
        WorkoutDialog.PICK_EXERCISE -> AddExerciseSheet(viewModel, onClose)
    }
}

/** End and save, or discard (nothing goes into the history). */
@Composable
private fun EndDialog(onSave: () -> Unit, onDiscard: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.workout_end_title)) },
        text = { Text(stringResource(R.string.workout_end_message)) },
        confirmButton = { TextButton(onClick = onSave) { Text(stringResource(R.string.workout_end_save)) } },
        dismissButton = {
            Row {
                TextButton(onClick = onDiscard) {
                    Text(stringResource(R.string.workout_discard), color = MaterialTheme.colorScheme.error)
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddExerciseSheet(viewModel: WorkoutViewModel, onClose: () -> Unit) {
    val exercises by viewModel.activeExercises.collectAsStateWithLifecycle()
    val sorted = exercises.map { it to it.localizedName() }.sortedBy { it.second.lowercase() }
    ModalBottomSheet(onDismissRequest = onClose) {
        Text(
            stringResource(R.string.plan_pick_exercise),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
        if (sorted.isEmpty()) EmptyHint(stringResource(R.string.exercise_list_empty))
        LazyColumn {
            items(sorted, key = { it.first.id }) { (exercise, name) ->
                Row(
                    Modifier.fillMaxWidth().clickable { viewModel.addExercise(exercise); onClose() }.padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Text(exercise.type.label(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
