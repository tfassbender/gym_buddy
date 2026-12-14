package com.tfassbender.gymbuddy.ui.plans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tfassbender.gymbuddy.R
import com.tfassbender.gymbuddy.ui.common.AppSwitch
import com.tfassbender.gymbuddy.domain.ExerciseSetting
import com.tfassbender.gymbuddy.domain.Plan
import com.tfassbender.gymbuddy.domain.PlanItem
import com.tfassbender.gymbuddy.ui.common.AddButton
import com.tfassbender.gymbuddy.ui.common.SectionHeader
import com.tfassbender.gymbuddy.ui.common.Stepper

/**
 * Settings, note and rest overrides of one plan item. Edits a local draft; nothing is saved until "Save",
 * because typing into text fields would otherwise write to the database on every key press.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlanItemEditSheet(item: PlanItem, plan: Plan, onSave: (PlanItem) -> Unit, onDismiss: () -> Unit) {
    var draft by remember(item.id) { mutableStateOf(item) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Text(stringResource(R.string.plan_item_edit), style = MaterialTheme.typography.titleLarge)
            SettingsRows(draft.settings, onChange = { draft = draft.copy(settings = it) })
            SectionHeader(stringResource(R.string.plan_item_note))
            OutlinedTextField(
                value = draft.note.orEmpty(),
                onValueChange = { draft = draft.copy(note = it) },
                placeholder = { Text(stringResource(R.string.plan_item_note_hint)) },
                modifier = Modifier.fillMaxWidth(),
            )
            SectionHeader(stringResource(R.string.plan_item_rest))
            RestOverride(stringResource(R.string.settings_rest_sets), draft.restBetweenSetsSec, plan.restBetweenSetsSec) {
                draft = draft.copy(restBetweenSetsSec = it)
            }
            RestOverride(stringResource(R.string.plan_item_rest_after), draft.restAfterExerciseSec, plan.restBetweenExercisesSec) {
                draft = draft.copy(restAfterExerciseSec = it)
            }
            Button(
                onClick = { onSave(draft.cleaned()) },
                modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
            ) { Text(stringResource(R.string.action_save)) }
        }
    }
}

private fun PlanItem.cleaned() = copy(
    settings = settings.filter { it.key.isNotBlank() },
    note = note?.trim()?.ifEmpty { null },
)

@Composable
private fun SettingsRows(settings: List<ExerciseSetting>, onChange: (List<ExerciseSetting>) -> Unit) {
    SectionHeader(stringResource(R.string.exercise_settings_plan))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        settings.forEachIndexed { index, setting ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = setting.key,
                    onValueChange = { key -> onChange(settings.replaceAt(index, setting.copy(key = key))) },
                    placeholder = { Text(stringResource(R.string.setting_key_hint)) },
                    singleLine = true,
                    modifier = Modifier.weight(1.4f),
                )
                OutlinedTextField(
                    value = setting.value,
                    onValueChange = { value -> onChange(settings.replaceAt(index, setting.copy(value = value))) },
                    placeholder = { Text(stringResource(R.string.setting_value_hint)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { onChange(settings.filterIndexed { i, _ -> i != index }) }) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_remove))
                }
            }
        }
        AddButton(stringResource(R.string.setting_add), onClick = { onChange(settings + ExerciseSetting("", "")) }, modifier = Modifier.fillMaxWidth())
    }
}

private fun List<ExerciseSetting>.replaceAt(index: Int, setting: ExerciseSetting) =
    mapIndexed { i, s -> if (i == index) setting else s }

/** Switch "own value" plus a stepper; off = null = use the plan's value [planValue]. */
@Composable
private fun RestOverride(label: String, value: Int?, planValue: Int, onChange: (Int?) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
        Column(Modifier.weight(1f)) {
            Text(label)
            if (value == null) {
                Text(
                    stringResource(R.string.plan_item_rest_from_plan, planValue),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        AppSwitch(checked = value != null, onCheckedChange = { own -> onChange(if (own) planValue else null) })
    }
    if (value != null) {
        Stepper(
            stringResource(R.string.unit_seconds, value),
            { onChange((value - 5).coerceAtLeast(0)) },
            { onChange(value + 5) },
            Modifier.fillMaxWidth(),
        )
    }
}
