package com.tfassbender.gymbuddy.ui.exercises

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tfassbender.gymbuddy.R
import com.tfassbender.gymbuddy.domain.ExerciseSetting
import com.tfassbender.gymbuddy.domain.ExerciseType
import com.tfassbender.gymbuddy.ui.common.AddButton
import com.tfassbender.gymbuddy.ui.common.BackTopBar
import com.tfassbender.gymbuddy.ui.common.ConfirmDialog
import com.tfassbender.gymbuddy.ui.common.SectionHeader
import com.tfassbender.gymbuddy.ui.common.Stepper
import com.tfassbender.gymbuddy.ui.common.appViewModel
import com.tfassbender.gymbuddy.ui.common.currentLanguage
import com.tfassbender.gymbuddy.ui.common.formatKg
import com.tfassbender.gymbuddy.ui.common.label

/** Create or edit an exercise (mockup phone-03). [exerciseId] null = new exercise. */
@Composable
fun ExerciseEditScreen(exerciseId: String?, onDone: () -> Unit) {
    val language = currentLanguage()
    val viewModel = appViewModel(key = "exercise-$exerciseId") {
        ExerciseEditViewModel(exerciseId, language, it.exerciseRepository, it.settingsRepository, it.ids)
    }
    val form by viewModel.form.collectAsStateWithLifecycle()
    val done by viewModel.done.collectAsStateWithLifecycle()
    var confirmArchive by remember { mutableStateOf(false) }

    LaunchedEffect(done) { if (done) onDone() }
    val current = form ?: return

    Scaffold(
        topBar = {
            BackTopBar(
                title = stringResource(if (current.isNew) R.string.exercise_new_title else R.string.exercise_edit_title),
                onBack = onDone,
                actions = {
                    Button(onClick = viewModel::save, enabled = current.canSave, modifier = Modifier.padding(end = 8.dp)) {
                        Text(stringResource(R.string.action_save))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        ) {
            NameField(current, viewModel)
            SectionHeader(stringResource(R.string.exercise_type))
            TypeSelector(current.type, viewModel::onTypeChange)
            if (current.type == ExerciseType.STRENGTH) WeightStepRow(current.weightStepG, viewModel::onWeightStepChange)
            SettingsEditor(current.settings, viewModel)
            SectionHeader(stringResource(R.string.exercise_info))
            OutlinedTextField(
                value = current.info,
                onValueChange = viewModel::onInfoChange,
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
            )
            if (!current.isNew) {
                OutlinedButton(onClick = { confirmArchive = true }, modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp)) {
                    Text(stringResource(R.string.exercise_archive))
                }
            }
        }
    }
    if (confirmArchive) {
        ConfirmDialog(
            title = stringResource(R.string.exercise_archive),
            message = stringResource(R.string.exercise_archive_message),
            confirmText = stringResource(R.string.exercise_archive),
            onConfirm = { confirmArchive = false; viewModel.archive() },
            onDismiss = { confirmArchive = false },
        )
    }
}

@Composable
private fun TypeSelector(selected: ExerciseType, onSelect: (ExerciseType) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        ExerciseType.entries.forEachIndexed { index, type ->
            SegmentedButton(
                selected = type == selected,
                onClick = { onSelect(type) },
                shape = SegmentedButtonDefaults.itemShape(index, ExerciseType.entries.size),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = MaterialTheme.colorScheme.primary,
                    activeContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                icon = {},
            ) { Text(type.label()) }
        }
    }
}

@Composable
private fun WeightStepRow(weightStepG: Int, onChange: (Int) -> Unit) {
    Row(Modifier.padding(top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.settings_weight_step), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.exercise_weight_step_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Stepper(formatKg(weightStepG), { onChange(-250) }, { onChange(250) }, Modifier.width(170.dp))
    }
}

@Composable
private fun SettingsEditor(settings: List<ExerciseSetting>, viewModel: ExerciseEditViewModel) {
    SectionHeader(stringResource(R.string.exercise_settings))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        settings.forEachIndexed { index, setting ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = setting.key,
                    onValueChange = { viewModel.onSettingChange(index, setting.copy(key = it)) },
                    placeholder = { Text(stringResource(R.string.setting_key_hint)) },
                    singleLine = true,
                    modifier = Modifier.weight(1.4f),
                )
                OutlinedTextField(
                    value = setting.value,
                    onValueChange = { viewModel.onSettingChange(index, setting.copy(value = it)) },
                    placeholder = { Text(stringResource(R.string.setting_value_hint)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { viewModel.onRemoveSetting(index) }) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_remove))
                }
            }
        }
        AddButton(stringResource(R.string.setting_add), onClick = viewModel::onAddSetting, modifier = Modifier.fillMaxWidth())
    }
}
