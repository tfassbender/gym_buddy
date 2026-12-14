package com.tfassbender.gymbuddy.ui.exercises

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.tfassbender.gymbuddy.R
import com.tfassbender.gymbuddy.data.repo.ExerciseRepository
import com.tfassbender.gymbuddy.domain.Exercise
import com.tfassbender.gymbuddy.domain.ExerciseType
import com.tfassbender.gymbuddy.ui.common.AddButton
import com.tfassbender.gymbuddy.ui.common.EmptyHint
import com.tfassbender.gymbuddy.ui.common.SectionHeader
import com.tfassbender.gymbuddy.ui.common.appViewModel
import com.tfassbender.gymbuddy.ui.common.label
import com.tfassbender.gymbuddy.ui.common.localizedName
import com.tfassbender.gymbuddy.ui.common.summary
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class ExerciseListViewModel(repository: ExerciseRepository) : ViewModel() {
    val exercises: StateFlow<List<Exercise>?> =
        repository.activeExercises.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/** All active exercises, grouped by type. */
@Composable
fun ExerciseListScreen(onOpen: (String) -> Unit, onCreate: () -> Unit) {
    val viewModel = appViewModel { ExerciseListViewModel(it.exerciseRepository) }
    val exercises by viewModel.exercises.collectAsStateWithLifecycle()
    val list = exercises ?: return

    // Sorting needs the translated names, so it happens here and not in the ViewModel.
    val groups = ExerciseType.entries.associateWith { type ->
        list.filter { it.type == type }.map { it to it.localizedName() }.sortedBy { it.second.lowercase() }
    }
    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp)) {
        item {
            Text(stringResource(R.string.tab_exercises), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            AddButton(stringResource(R.string.exercise_new), onClick = onCreate, modifier = Modifier.padding(top = 16.dp))
        }
        if (list.isEmpty()) item { EmptyHint(stringResource(R.string.exercise_list_empty)) }
        groups.forEach { (type, entries) ->
            if (entries.isNotEmpty()) {
                item(key = type.name) { SectionHeader(type.label()) }
                items(entries, key = { it.first.id }) { (exercise, name) ->
                    ExerciseRow(name, exercise.defaultSettings.summary(), onClick = { onOpen(exercise.id) })
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                }
            }
        }
    }
}

@Composable
private fun ExerciseRow(name: String, details: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleMedium)
            if (details.isNotEmpty()) {
                Text(details, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
