package com.tfassbender.gymbuddy.wear.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.CompactButton
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.tfassbender.gymbuddy.domain.Formatting
import com.tfassbender.gymbuddy.domain.workout.PlanChange
import com.tfassbender.gymbuddy.domain.workout.PlanUpdates
import com.tfassbender.gymbuddy.domain.workout.Rest
import com.tfassbender.gymbuddy.domain.workout.WorkoutExercise
import com.tfassbender.gymbuddy.domain.workout.WorkoutState
import com.tfassbender.gymbuddy.wear.R
import java.util.Locale

/** Rest between sets with a progress ring, "+30 s" and "Skip" (mockup watch-03). */
@Composable
internal fun RestScreen(workout: WorkoutState, rest: Rest, now: Long, viewModel: WearViewModel) {
    val total = (rest.endsAt - rest.startedAt).coerceAtLeast(1)
    ScreenScaffold {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(progress = { rest.remainingMs(now).toFloat() / total }, modifier = Modifier.fillMaxSize())
            CenteredColumn {
                Label(stringResource(R.string.rest))
                BigNumber(countdown(rest, now))
                workout.currentExercise?.let { exercise ->
                    val set = exercise.currentSet
                    if (set != null) {
                        Text(
                            stringResource(R.string.next_set, exercise.doneSetCount + 1, exercise.sets.size, Formatting.setValues(set.planned, Locale.getDefault())),
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilledTonalButton(onClick = viewModel::extendRest) { Text(stringResource(R.string.rest_extend)) }
                    Button(onClick = viewModel::skipRest) { Text(stringResource(R.string.rest_skip)) }
                }
            }
        }
    }
}

/** After an exercise: what comes next, "Start now" or "Taken · pick another" (mockup watch-04). */
@Composable
internal fun NextExerciseScreen(workout: WorkoutState, next: WorkoutExercise, rest: Rest, now: Long, viewModel: WearViewModel) {
    val language = currentLanguage()
    val previous = workout.exercises.takeWhile { it.sessionExerciseId != next.sessionExerciseId }.lastOrNull { it.isFinished }
    ScreenScaffold {
        CenteredColumn {
            Text(
                listOfNotNull(previous?.let { stringResource(R.string.exercise_done, it.displayName(language)) }, stringResource(R.string.rest_short, countdown(rest, now)))
                    .joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Label(stringResource(R.string.next_exercise), color = MaterialTheme.colorScheme.primary)
            Text(next.displayName(language), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(next.summary(), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            // Compact buttons: two full-size buttons do not fit below the text on a small round screen.
            CompactButton(onClick = viewModel::skipRest, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.start_now), modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            }
            if (workout.upcomingExercises.isNotEmpty()) {
                CompactButton(
                    onClick = viewModel::takeAnother,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.filledTonalButtonColors(),
                ) { Text(stringResource(R.string.taken_pick_another), modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, maxLines = 1) }
            }
        }
    }
}

/** Paused workout with resume and end; ending asks once more (mockup watch-05). */
@Composable
internal fun PauseScreen(workout: WorkoutState, now: Long, viewModel: WearViewModel) {
    var confirmEnd by remember { mutableStateOf(false) }
    val sets = workout.exercises.flatMap { it.sets }
    ScreenScaffold {
        CenteredColumn {
            if (confirmEnd) {
                Label(stringResource(R.string.end_question))
                Button(onClick = viewModel::end, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.end_save)) }
                FilledTonalButton(onClick = viewModel::discard, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.discard), color = MaterialTheme.colorScheme.error)
                }
                FilledTonalButton(onClick = { confirmEnd = false }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.back)) }
            } else {
                Label(stringResource(R.string.paused))
                BigNumber(elapsed(workout, now))
                Text(
                    stringResource(R.string.sets_progress, workout.planName ?: stringResource(R.string.workout_free), sets.count { it.isDone }, sets.size),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(onClick = viewModel::resume) { Text(stringResource(R.string.resume)) }
                    FilledTonalButton(onClick = { confirmEnd = true }) { Text(stringResource(R.string.workout_end)) }
                }
            }
        }
    }
}

/** "Save to plan?" after leaving an exercise with changes (data-model.md §7), e.g. "35 → 37.5 kg". */
@Composable
internal fun PlanQuestionScreen(exercise: WorkoutExercise, viewModel: WearViewModel) {
    val changes = PlanUpdates.changes(exercise)
    val first = changes.firstOrNull()
    val locale = Locale.getDefault()
    ScreenScaffold {
        CenteredColumn {
            Label(stringResource(R.string.plan_question), color = MaterialTheme.colorScheme.primary)
            Text(exercise.displayName(currentLanguage()), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            val detail = when (first) {
                is PlanChange.ChangedValues -> "${Formatting.setValues(first.from, locale)} → ${Formatting.setValues(first.to, locale)}"
                is PlanChange.AddedSets -> stringResource(R.string.change_added_sets, first.count)
                is PlanChange.RemovedSets -> stringResource(R.string.change_removed_sets, first.count)
                else -> stringResource(R.string.change_added_exercise)
            }
            Text(
                if (changes.size > 1) stringResource(R.string.change_more, detail, changes.size - 1) else detail,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onClick = { viewModel.answerPlanQuestion(exercise.sessionExerciseId, true) }) { Text(stringResource(R.string.answer_yes)) }
                FilledTonalButton(onClick = { viewModel.answerPlanQuestion(exercise.sessionExerciseId, false) }) { Text(stringResource(R.string.answer_no)) }
            }
        }
    }
}

/** Every exercise done or skipped (or a free workout without exercises yet). */
@Composable
internal fun AllDoneScreen(workout: WorkoutState, viewModel: WearViewModel, onAddExercise: () -> Unit) {
    ScreenScaffold {
        CenteredColumn {
            Text(
                stringResource(if (workout.exercises.isEmpty()) R.string.add_first_exercise else R.string.workout_all_done),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            Button(onClick = onAddExercise, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.add_exercise)) }
            FilledTonalButton(onClick = viewModel::end, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.end_save)) }
        }
    }
}

/**
 * Ambient mode (screen dimmed): only text, no buttons, mostly black pixels (plan.md §3). The screen is
 * redrawn about once per minute, so it shows what is current instead of a ticking countdown.
 */
@Composable
internal fun AmbientScreen(workout: WorkoutState, now: Long) {
    val exercise = workout.currentExercise
    val rest = workout.activeRest(now)
    CenteredColumn {
        Label(
            when {
                workout.isPaused -> stringResource(R.string.paused)
                rest != null -> stringResource(R.string.rest)
                else -> workout.planName ?: stringResource(R.string.workout_free)
            },
        )
        if (exercise != null) {
            Text(exercise.displayName(currentLanguage()), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            exercise.currentSet?.let {
                Text(
                    stringResource(R.string.next_set, exercise.doneSetCount + 1, exercise.sets.size, Formatting.setValues(it.planned, Locale.getDefault())),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun CenteredColumn(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 26.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) { content() }
}

@Composable
private fun Label(text: String, color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.Bold)
}

@Composable
private fun BigNumber(text: String) {
    Text(text, fontSize = 44.sp, fontWeight = FontWeight.Bold)
}

private fun countdown(rest: Rest, now: Long): String = Formatting.minutesSeconds(((rest.remainingMs(now) + 999) / 1000).toInt())
