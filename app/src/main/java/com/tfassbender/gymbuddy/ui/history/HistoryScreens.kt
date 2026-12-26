package com.tfassbender.gymbuddy.ui.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.tfassbender.gymbuddy.R
import com.tfassbender.gymbuddy.data.repo.ExerciseRepository
import com.tfassbender.gymbuddy.data.repo.WorkoutRepository
import com.tfassbender.gymbuddy.domain.Exercise
import com.tfassbender.gymbuddy.domain.Formatting
import com.tfassbender.gymbuddy.domain.HeartRateSample
import com.tfassbender.gymbuddy.domain.Session
import com.tfassbender.gymbuddy.domain.SessionExercise
import com.tfassbender.gymbuddy.domain.workout.CalorieSummary
import com.tfassbender.gymbuddy.domain.workout.WorkoutSummary
import com.tfassbender.gymbuddy.ui.common.BackTopBar
import com.tfassbender.gymbuddy.ui.common.ConfirmDialog
import com.tfassbender.gymbuddy.ui.common.EmptyHint
import com.tfassbender.gymbuddy.ui.common.SectionCard
import com.tfassbender.gymbuddy.ui.common.appViewModel
import com.tfassbender.gymbuddy.ui.common.currentLocale
import com.tfassbender.gymbuddy.ui.common.localizedName
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HistoryViewModel(private val workouts: WorkoutRepository, exercises: ExerciseRepository) : ViewModel() {
    val sessions: StateFlow<List<Session>?> = workouts.sessions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** All exercises incl. archived ones: history keeps showing exercises that were archived later. */
    val exercisesById: StateFlow<Map<String, Exercise>> = exercises.allExercises
        .map { list -> list.associateBy { it.id } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** The list's sessions come without heart rate, so the detail screen loads it. */
    suspend fun heartRate(sessionId: String): List<HeartRateSample> = workouts.session(sessionId)?.heartRateSamples.orEmpty()

    /** Deletes the workout, then calls [onDeleted] (e.g. to leave the detail screen). */
    fun delete(sessionId: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            workouts.deleteSession(sessionId)
            onDeleted()
        }
    }
}

/** All finished workouts, newest first. */
@Composable
fun HistoryScreen(onOpen: (String) -> Unit) {
    val viewModel = appViewModel { HistoryViewModel(it.workoutRepository, it.exerciseRepository) }
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val list = sessions ?: return
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text(stringResource(R.string.tab_history), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold) }
        if (list.isEmpty()) item { EmptyHint(stringResource(R.string.history_empty)) }
        items(list, key = { it.id }) { session -> SessionCard(session, onClick = { onOpen(session.id) }) }
    }
}

@Composable
private fun SessionCard(session: Session, onClick: () -> Unit) {
    val summary = WorkoutSummary.of(session)
    SectionCard(Modifier.clickable(onClick = onClick)) {
        Text(session.title(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        // "16:17 Uhr · 14 min · 15/15 Sätze": start time, training time (without pauses) and sets.
        val startTime = DateFormat.getTimeInstance(DateFormat.SHORT, currentLocale()).format(Date(session.startedAt))
        Text(
            stringResource(R.string.history_summary, startTime, durationText(summary.durationMs), summary.setsDone, summary.setsTotal),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        CalorieSummary.of(session)?.let {
            Text(stringResource(R.string.calories_about, it.totalKcal), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** One finished workout: every exercise with its sets, planned vs. done. */
@Composable
fun SessionDetailScreen(sessionId: String, onBack: () -> Unit) {
    val viewModel = appViewModel { HistoryViewModel(it.workoutRepository, it.exerciseRepository) }
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val exercises by viewModel.exercisesById.collectAsStateWithLifecycle()
    val heartRate by produceState(emptyList<HeartRateSample>(), sessionId) { value = viewModel.heartRate(sessionId) }
    var confirmDelete by remember { mutableStateOf(false) }
    val session = sessions?.firstOrNull { it.id == sessionId } ?: return
    Scaffold(
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            BackTopBar(session.title(), onBack, actions = {
                IconButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.history_delete))
                }
            })
        },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CalorieSummary.of(session)?.let { item { CaloriesCard(it, exercises) } }
            if (heartRate.isNotEmpty()) item { HeartRateCard(session, heartRate) }
            items(session.exercises, key = { it.id }) { exercise -> SessionExerciseCard(exercise, exercises[exercise.exerciseId]) }
        }
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.history_delete),
            message = stringResource(R.string.history_delete_message),
            confirmText = stringResource(R.string.action_delete),
            onConfirm = { confirmDelete = false; viewModel.delete(sessionId, onDeleted = onBack) },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun SessionExerciseCard(exercise: SessionExercise, info: Exercise?) {
    val locale = currentLocale()
    SectionCard {
        Text(info?.localizedName().orEmpty(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (exercise.skipped) Text(stringResource(R.string.history_skipped), color = MaterialTheme.colorScheme.onSurfaceVariant)
        exercise.sets.forEach { set ->
            Row(Modifier.padding(top = 4.dp)) {
                Text(stringResource(R.string.plan_set_number, set.setNumber), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(64.dp))
                val actual = set.actual
                Text(
                    if (actual == null) stringResource(R.string.history_not_done, Formatting.setValues(set.target, locale))
                    else if (actual == set.target) Formatting.setValues(actual, locale)
                    else stringResource(R.string.history_changed, Formatting.setValues(actual, locale), Formatting.setValues(set.target, locale)),
                )
            }
        }
    }
}

/** "Plan A · 14 Dec 2026". */
@Composable
private fun Session.title(): String {
    val date = DateFormat.getDateInstance(DateFormat.MEDIUM, currentLocale()).format(Date(startedAt))
    return "${planName ?: stringResource(R.string.workout_free)} · $date"
}

/** "14 min" or "1 h 5 min": a workout's length, rounded to whole minutes. */
@Composable
private fun durationText(durationMs: Long): String {
    val minutes = ((durationMs + 30_000) / 60_000).toInt()
    return if (minutes < 60) stringResource(R.string.duration_minutes, minutes)
    else stringResource(R.string.duration_hours_minutes, minutes / 60, minutes % 60)
}
