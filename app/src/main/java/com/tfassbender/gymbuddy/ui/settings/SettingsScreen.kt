package com.tfassbender.gymbuddy.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tfassbender.gymbuddy.R
import com.tfassbender.gymbuddy.ui.common.AppSwitch
import com.tfassbender.gymbuddy.domain.AppSettings
import com.tfassbender.gymbuddy.ui.common.SectionCard
import com.tfassbender.gymbuddy.ui.common.SectionHeader
import com.tfassbender.gymbuddy.ui.common.appViewModel
import com.tfassbender.gymbuddy.ui.common.formatKg

/** Which settings dialog is open. Saved as its name so it survives rotation. */
internal enum class SettingsDialog { SETS_REPS, WEIGHT_STEP, REST_SETS, REST_WARNING, REST_EXERCISES, PLAN_UPDATE }

/** Settings screen (mockup phone-07). Backup and restore follow in milestone 6. */
@Composable
fun SettingsScreen() {
    val viewModel = appViewModel { SettingsViewModel(it.settingsRepository, it.backupRepository, it.workoutRepository, it.contentResolver) }
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var openDialog by rememberSaveable { mutableStateOf<SettingsDialog?>(null) }

    val current = settings ?: return
    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Text(
            stringResource(R.string.tab_settings),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 24.dp),
        )
        WorkoutDefaults(current, onOpen = { openDialog = it }, onChange = viewModel::update)
        DuringWorkout(current, onOpen = { openDialog = it }, onChange = viewModel::update)
        DataSection(viewModel)
        Text(
            stringResource(R.string.settings_language_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 16.dp),
        )
    }
    openDialog?.let { dialog ->
        SettingsDialogHost(dialog, current, onChange = viewModel::update, onClose = { openDialog = null })
    }
}

@Composable
private fun WorkoutDefaults(
    settings: AppSettings,
    onOpen: (SettingsDialog) -> Unit,
    onChange: ((AppSettings) -> AppSettings) -> Unit,
) {
    SectionHeader(stringResource(R.string.settings_workout_defaults))
    SectionCard {
        SettingRow(stringResource(R.string.settings_sets_reps), "${settings.defaultSets} × ${settings.defaultReps}") {
            onOpen(SettingsDialog.SETS_REPS)
        }
        RowDivider()
        SettingRow(stringResource(R.string.settings_weight_step), formatKg(settings.weightStepG)) {
            onOpen(SettingsDialog.WEIGHT_STEP)
        }
        RowDivider()
        SettingRow(stringResource(R.string.settings_rest_sets), seconds(settings.restBetweenSetsSec)) {
            onOpen(SettingsDialog.REST_SETS)
        }
        RowDivider()
        SettingRow(stringResource(R.string.settings_rest_warning), seconds(settings.restWarningSec)) {
            onOpen(SettingsDialog.REST_WARNING)
        }
        RowDivider()
        SettingRow(
            label = stringResource(R.string.settings_rest_exercises),
            value = seconds(settings.restBetweenExercisesSec),
            onClick = { onOpen(SettingsDialog.REST_EXERCISES) },
            trailing = {
                AppSwitch(
                    checked = settings.restBetweenExercisesEnabled,
                    onCheckedChange = { enabled -> onChange { it.copy(restBetweenExercisesEnabled = enabled) } },
                )
            },
        )
    }
}

@Composable
private fun DuringWorkout(
    settings: AppSettings,
    onOpen: (SettingsDialog) -> Unit,
    onChange: ((AppSettings) -> AppSettings) -> Unit,
) {
    SectionHeader(stringResource(R.string.settings_during_workout))
    SectionCard {
        SettingRow(stringResource(R.string.settings_plan_update), planUpdateLabel(settings.planUpdateMode)) {
            onOpen(SettingsDialog.PLAN_UPDATE)
        }
        RowDivider()
        SwitchRow(stringResource(R.string.settings_keep_screen_on), settings.keepScreenOn) { on ->
            onChange { it.copy(keepScreenOn = on) }
        }
        RowDivider()
        SwitchRow(stringResource(R.string.settings_heart_rate), settings.heartRateEnabled) { on ->
            onChange { it.copy(heartRateEnabled = on) }
        }
    }
}

@Composable
internal fun seconds(value: Int): String = stringResource(R.string.unit_seconds, value)

@Composable
private fun SettingRow(
    label: String,
    value: String,
    trailing: @Composable (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier.clickable(onClick = onClick).padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(
            value,
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(end = if (trailing != null) 12.dp else 0.dp),
        )
        trailing?.invoke()
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        AppSwitch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun RowDivider() = HorizontalDivider(color = MaterialTheme.colorScheme.outline)
