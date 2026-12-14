package com.tfassbender.gymbuddy.ui.common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import com.tfassbender.gymbuddy.R
import com.tfassbender.gymbuddy.domain.SetField
import com.tfassbender.gymbuddy.domain.SetValueInput
import com.tfassbender.gymbuddy.domain.SetValues

/** Which set value is typed in the dialog: the set's id and the field. */
data class SetValueEdit(val setId: String, val field: SetField)

/**
 * Types one set value with the keyboard instead of the +/- buttons. The text starts selected, so typing
 * replaces it. OK stays disabled while the text is not a valid value (e.g. reps "0" or time "1:75").
 */
@Composable
fun SetValueDialog(values: SetValues, field: SetField, onConfirm: (SetValues) -> Unit, onDismiss: () -> Unit) {
    val locale = currentLocale()
    val initial = remember(values, field) { SetValueInput.text(values, field, locale) }
    var text by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initial, selection = TextRange(0, initial.length)))
    }
    val result = SetValueInput.apply(values, field, text.text)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(field.label()) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    isError = result == null,
                    supportingText = { Text(inputHint(values, field)) },
                    keyboardOptions = KeyboardOptions(keyboardType = keyboardType(field), imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { result?.let(onConfirm) }),
                    modifier = Modifier.focusRequester(focus),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { result?.let(onConfirm) }, enabled = result != null) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Reps are whole numbers; durations need ":" ("m:ss"), which only the full keyboard has on most phones. */
private fun keyboardType(field: SetField): KeyboardType = when (field) {
    SetField.REPS -> KeyboardType.Number
    SetField.DURATION -> KeyboardType.Text
    else -> KeyboardType.Decimal
}

@Composable
private fun inputHint(values: SetValues, field: SetField): String = stringResource(
    when (field) {
        SetField.WEIGHT -> R.string.input_hint_weight
        SetField.REPS -> R.string.input_hint_reps
        SetField.DURATION -> if (values is SetValues.Cardio) R.string.input_hint_duration_min else R.string.input_hint_duration_sec
        SetField.SPEED -> R.string.input_hint_speed
        SetField.INCLINE -> R.string.input_hint_incline
    },
)
