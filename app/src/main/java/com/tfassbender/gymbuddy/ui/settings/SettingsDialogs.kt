package com.tfassbender.gymbuddy.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tfassbender.gymbuddy.R
import com.tfassbender.gymbuddy.domain.AppSettings
import com.tfassbender.gymbuddy.domain.BodyField
import com.tfassbender.gymbuddy.domain.PlanUpdateMode
import com.tfassbender.gymbuddy.ui.common.NumberDialog
import com.tfassbender.gymbuddy.ui.common.Stepper
import com.tfassbender.gymbuddy.ui.common.formatKg

@Composable
internal fun SettingsDialogHost(
    dialog: SettingsDialog,
    settings: AppSettings,
    onChange: ((AppSettings) -> AppSettings) -> Unit,
    onClose: () -> Unit,
) {
    // Applies a change and closes the dialog.
    fun save(change: (AppSettings) -> AppSettings) {
        onChange(change)
        onClose()
    }
    when (dialog) {
        SettingsDialog.SETS_REPS -> SetsRepsDialog(settings, onConfirm = { sets, reps ->
            save { it.copy(defaultSets = sets, defaultReps = reps) }
        }, onDismiss = onClose)
        SettingsDialog.WEIGHT_STEP -> NumberDialog(
            stringResource(R.string.settings_weight_step), settings.weightStepG, step = 250, min = 250, max = 20_000,
            format = { formatKg(it) }, onConfirm = { v -> save { it.copy(weightStepG = v) } }, onDismiss = onClose,
        )
        SettingsDialog.REST_SETS -> NumberDialog(
            stringResource(R.string.settings_rest_sets), settings.restBetweenSetsSec, step = 5, min = 0, max = 600,
            format = { seconds(it) }, onConfirm = { v -> save { it.copy(restBetweenSetsSec = v) } }, onDismiss = onClose,
        )
        SettingsDialog.REST_EXERCISES -> NumberDialog(
            stringResource(R.string.settings_rest_exercises), settings.restBetweenExercisesSec, step = 5, min = 5, max = 900,
            format = { seconds(it) }, onConfirm = { v -> save { it.copy(restBetweenExercisesSec = v) } }, onDismiss = onClose,
        )
        SettingsDialog.PLAN_UPDATE -> PlanUpdateDialog(settings.planUpdateMode, onSelect = { mode ->
            save { it.copy(planUpdateMode = mode) }
        }, onDismiss = onClose)
        SettingsDialog.BODY_WEIGHT -> BodyValueDialog(settings.body, BodyField.WEIGHT, { body -> save { it.copy(body = body) } }, onClose)
        SettingsDialog.BODY_HEIGHT -> BodyValueDialog(settings.body, BodyField.HEIGHT, { body -> save { it.copy(body = body) } }, onClose)
        SettingsDialog.BIRTH_YEAR -> BodyValueDialog(settings.body, BodyField.BIRTH_YEAR, { body -> save { it.copy(body = body) } }, onClose)
        SettingsDialog.SEX -> SexDialog(settings.body.sex, onSelect = { sex -> save { it.copy(body = it.body.copy(sex = sex)) } }, onDismiss = onClose)
    }
}

@Composable
private fun SetsRepsDialog(settings: AppSettings, onConfirm: (Int, Int) -> Unit, onDismiss: () -> Unit) {
    var sets by rememberSaveable { mutableIntStateOf(settings.defaultSets) }
    var reps by rememberSaveable { mutableIntStateOf(settings.defaultReps) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_sets_reps)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.label_sets))
                Stepper("$sets", { sets = (sets - 1).coerceAtLeast(1) }, { sets = (sets + 1).coerceAtMost(20) }, Modifier.fillMaxWidth())
                Text(stringResource(R.string.label_reps))
                Stepper("$reps", { reps = (reps - 1).coerceAtLeast(1) }, { reps = (reps + 1).coerceAtMost(100) }, Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(sets, reps) }) { Text(stringResource(R.string.action_ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun PlanUpdateDialog(current: PlanUpdateMode, onSelect: (PlanUpdateMode) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_plan_update)) },
        text = {
            Column {
                Text(stringResource(R.string.settings_plan_update_hint), modifier = Modifier.padding(bottom = 8.dp))
                PlanUpdateMode.entries.forEach { mode ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onSelect(mode) }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = mode == current, onClick = { onSelect(mode) })
                        Text(planUpdateLabel(mode))
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
internal fun planUpdateLabel(mode: PlanUpdateMode): String = stringResource(
    when (mode) {
        PlanUpdateMode.ASK -> R.string.plan_update_ask
        PlanUpdateMode.ALWAYS -> R.string.plan_update_always
        PlanUpdateMode.NEVER -> R.string.plan_update_never
    },
)
