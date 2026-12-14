package com.tfassbender.gymbuddy.ui.plans

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tfassbender.gymbuddy.R
import com.tfassbender.gymbuddy.ui.common.AppSwitch
import com.tfassbender.gymbuddy.domain.Exercise
import com.tfassbender.gymbuddy.domain.Plan
import com.tfassbender.gymbuddy.ui.common.AddButton
import com.tfassbender.gymbuddy.ui.common.ConfirmDialog
import com.tfassbender.gymbuddy.ui.common.EmptyHint
import com.tfassbender.gymbuddy.ui.common.Stepper
import com.tfassbender.gymbuddy.ui.common.TextInputDialog
import com.tfassbender.gymbuddy.ui.common.label
import com.tfassbender.gymbuddy.ui.common.localizedName

@Composable
internal fun PlanDialogHost(
    dialog: PlanDialog,
    plan: Plan,
    viewModel: PlanDetailViewModel,
    onCreateExercise: () -> Unit,
    onClose: () -> Unit,
) {
    when (dialog) {
        PlanDialog.Rename -> TextInputDialog(
            title = stringResource(R.string.plan_rename),
            label = stringResource(R.string.plan_name),
            initial = plan.name,
            onConfirm = { viewModel.rename(it); onClose() },
            onDismiss = onClose,
        )
        PlanDialog.Rest -> RestDialog(plan, onConfirm = { sets, exercises -> viewModel.setRest(sets, exercises); onClose() }, onDismiss = onClose)
        PlanDialog.Archive -> ConfirmDialog(
            title = stringResource(R.string.plan_archive),
            message = stringResource(R.string.plan_archive_message),
            confirmText = stringResource(R.string.plan_archive),
            onConfirm = { onClose(); viewModel.archive() },
            onDismiss = onClose,
        )
        PlanDialog.PickExercise -> {
            val exercises by viewModel.activeExercises.collectAsStateWithLifecycle()
            ExercisePickerSheet(
                exercises = exercises,
                onPick = { viewModel.addExercise(it); onClose() },
                onCreate = { onClose(); onCreateExercise() },
                onDismiss = onClose,
            )
        }
        is PlanDialog.EditItem -> {
            val item = plan.items.firstOrNull { it.id == dialog.itemId } ?: return
            PlanItemEditSheet(item, plan, onSave = { viewModel.replaceItem(it); onClose() }, onDismiss = onClose)
        }
    }
}

/** Rest between sets and between exercises of the whole plan; 0 between exercises = off. */
@Composable
private fun RestDialog(plan: Plan, onConfirm: (Int, Int) -> Unit, onDismiss: () -> Unit) {
    var sets by rememberSaveable { mutableIntStateOf(plan.restBetweenSetsSec) }
    var exercises by rememberSaveable { mutableIntStateOf(plan.restBetweenExercisesSec.takeIf { it > 0 } ?: 120) }
    var exercisesOn by rememberSaveable { mutableStateOf(plan.restBetweenExercisesSec > 0) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.plan_rest_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.settings_rest_sets))
                Stepper(stringResource(R.string.unit_seconds, sets), { sets = (sets - 5).coerceAtLeast(0) }, { sets += 5 }, Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.settings_rest_exercises), modifier = Modifier.weight(1f))
                    AppSwitch(checked = exercisesOn, onCheckedChange = { exercisesOn = it })
                }
                if (exercisesOn) {
                    Stepper(
                        stringResource(R.string.unit_seconds, exercises),
                        { exercises = (exercises - 5).coerceAtLeast(5) },
                        { exercises += 5 },
                        Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(sets, if (exercisesOn) exercises else 0) }) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExercisePickerSheet(
    exercises: List<Exercise>,
    onPick: (Exercise) -> Unit,
    onCreate: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sorted = exercises.map { it to it.localizedName() }.sortedBy { it.second.lowercase() }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(
            stringResource(R.string.plan_pick_exercise),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        AddButton(stringResource(R.string.exercise_new), onClick = onCreate, modifier = Modifier.padding(20.dp))
        if (sorted.isEmpty()) EmptyHint(stringResource(R.string.exercise_list_empty))
        LazyColumn {
            items(sorted, key = { it.first.id }) { (exercise, name) ->
                Row(
                    Modifier.fillMaxWidth().clickable { onPick(exercise) }.padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Text(exercise.type.label(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
