package com.tfassbender.gymbuddy.ui.exercises

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import com.tfassbender.gymbuddy.R
import com.tfassbender.gymbuddy.ui.common.currentLanguage
import com.tfassbender.gymbuddy.ui.common.label

/** Name input with the catalog as suggestions: "Pick from the list or type your own name" (mockup phone-03). */
@Composable
internal fun NameField(form: ExerciseForm, viewModel: ExerciseEditViewModel) {
    val language = currentLanguage()
    var expanded by remember { mutableStateOf(false) }
    // Only suggest while the name is not already a catalog name.
    val suggestions = if (form.nameKey == null) viewModel.suggestions(form.name).take(12) else emptyList()

    Box(Modifier.padding(top = 8.dp)) {
        OutlinedTextField(
            value = form.name,
            onValueChange = {
                viewModel.onNameChange(it)
                expanded = true
            },
            label = { Text(stringResource(R.string.exercise_name)) },
            supportingText = { Text(stringResource(R.string.exercise_name_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused && form.isNew) expanded = true },
        )
        DropdownMenu(
            expanded = expanded && suggestions.isNotEmpty(),
            onDismissRequest = { expanded = false },
            // Not focusable, so the keyboard stays in the text field while the list is open.
            properties = PopupProperties(focusable = false),
            modifier = Modifier.heightIn(max = 320.dp),
        ) {
            suggestions.forEach { entry ->
                DropdownMenuItem(
                    text = { Text(entry.name.get(language)) },
                    trailingIcon = {
                        Text(entry.type.label(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    },
                    onClick = {
                        viewModel.onCatalogPick(entry)
                        expanded = false
                    },
                )
            }
        }
    }
}
