package com.tfassbender.gymbuddy.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.tfassbender.gymbuddy.R
import com.tfassbender.gymbuddy.domain.BodyData
import com.tfassbender.gymbuddy.domain.BodyDataInput
import com.tfassbender.gymbuddy.domain.BodyField
import com.tfassbender.gymbuddy.domain.Formatting
import com.tfassbender.gymbuddy.domain.Sex
import com.tfassbender.gymbuddy.ui.common.SectionCard
import com.tfassbender.gymbuddy.ui.common.SectionHeader
import com.tfassbender.gymbuddy.ui.common.currentLocale
import com.tfassbender.gymbuddy.ui.common.formatKg
import java.time.Year

/** The body data for the calorie estimate; all of it is optional. */
@Composable
internal fun BodySection(body: BodyData, onOpen: (SettingsDialog) -> Unit) {
    val notSet = stringResource(R.string.body_not_set)
    SectionHeader(stringResource(R.string.settings_body))
    SectionCard {
        SettingRow(stringResource(R.string.body_weight), body.weightG?.let { formatKg(it) } ?: notSet) { onOpen(SettingsDialog.BODY_WEIGHT) }
        RowDivider()
        SettingRow(stringResource(R.string.body_height), body.heightCm?.let { stringResource(R.string.unit_cm, it) } ?: notSet) {
            onOpen(SettingsDialog.BODY_HEIGHT)
        }
        RowDivider()
        SettingRow(stringResource(R.string.body_birth_year), body.birthYear?.toString() ?: notSet) { onOpen(SettingsDialog.BIRTH_YEAR) }
        RowDivider()
        SettingRow(stringResource(R.string.body_sex), body.sex?.let { sexLabel(it) } ?: notSet) { onOpen(SettingsDialog.SEX) }
    }
    Text(
        stringResource(R.string.settings_body_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp),
    )
}

/** Types one body value. OK stays disabled while it is not plausible; an empty text clears the value. */
@Composable
internal fun BodyValueDialog(body: BodyData, field: BodyField, onConfirm: (BodyData) -> Unit, onDismiss: () -> Unit) {
    val locale = currentLocale()
    val initial = when (field) {
        BodyField.WEIGHT -> body.weightG?.let { Formatting.kilograms(it, locale) }
        BodyField.HEIGHT -> body.heightCm?.toString()
        BodyField.BIRTH_YEAR -> body.birthYear?.toString()
    }.orEmpty()
    // The old value starts selected, so typing replaces it.
    var text by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initial, selection = TextRange(0, initial.length)))
    }
    val result = BodyDataInput.apply(body, field, text.text, currentYear = Year.now().value)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val (title, hint) = when (field) {
        BodyField.WEIGHT -> R.string.body_weight to R.string.body_weight_hint
        BodyField.HEIGHT -> R.string.body_height to R.string.body_height_hint
        BodyField.BIRTH_YEAR -> R.string.body_birth_year to R.string.body_birth_year_hint
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                isError = result == null,
                supportingText = { Text(stringResource(hint)) },
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (field == BodyField.WEIGHT) KeyboardType.Decimal else KeyboardType.Number,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { result?.let(onConfirm) }),
                modifier = Modifier.focusRequester(focus),
            )
        },
        confirmButton = {
            TextButton(onClick = { result?.let(onConfirm) }, enabled = result != null) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
internal fun SexDialog(current: Sex?, onSelect: (Sex?) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.body_sex)) },
        text = {
            Column {
                Text(stringResource(R.string.body_sex_hint), modifier = Modifier.padding(bottom = 8.dp))
                (Sex.entries + null).forEach { sex ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onSelect(sex) }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = sex == current, onClick = { onSelect(sex) })
                        Text(sex?.let { sexLabel(it) } ?: stringResource(R.string.body_not_set))
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun sexLabel(sex: Sex): String = stringResource(if (sex == Sex.FEMALE) R.string.body_sex_female else R.string.body_sex_male)
