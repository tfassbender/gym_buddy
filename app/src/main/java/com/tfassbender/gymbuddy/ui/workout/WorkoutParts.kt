package com.tfassbender.gymbuddy.ui.workout

import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.layout.height
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tfassbender.gymbuddy.R
import com.tfassbender.gymbuddy.domain.Formatting
import com.tfassbender.gymbuddy.domain.SetField
import com.tfassbender.gymbuddy.domain.SetValues
import com.tfassbender.gymbuddy.domain.workout.Rest
import com.tfassbender.gymbuddy.domain.workout.WorkoutExercise
import com.tfassbender.gymbuddy.domain.workout.WorkoutState
import com.tfassbender.gymbuddy.ui.common.AddButton
import com.tfassbender.gymbuddy.ui.common.SectionCard
import com.tfassbender.gymbuddy.ui.common.currentLanguage
import com.tfassbender.gymbuddy.ui.common.formatField
import com.tfassbender.gymbuddy.domain.editableFields

/** "Plan A · exercise 2 of 6", the training time, pause/resume and end (mockup phone-04). */
@Composable
internal fun WorkoutHeader(workout: WorkoutState, now: Long, onPause: () -> Unit, onResume: () -> Unit, onEnd: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            val title = workout.planName ?: stringResource(R.string.workout_free)
            val finished = workout.exercises.count { it.isFinished }
            val position = (finished + 1).coerceAtMost(workout.exercises.size)
            Text(
                if (workout.exercises.isEmpty()) title else stringResource(R.string.workout_header, title, position, workout.exercises.size),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                Formatting.minutesSeconds((workout.activeDurationMs(now) / 1000).toInt()),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            if (workout.isPaused) {
                Text(stringResource(R.string.workout_paused), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            }
        }
        FilledTonalIconButton(onClick = if (workout.isPaused) onResume else onPause) {
            Icon(
                if (workout.isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                contentDescription = stringResource(if (workout.isPaused) R.string.workout_resume else R.string.workout_pause),
            )
        }
        OutlinedButton(onClick = onEnd, modifier = Modifier.padding(start = 8.dp)) { Text(stringResource(R.string.workout_end)) }
    }
}

/**
 * The rest (plan.md §3): the countdown on its own line, an orange bar below that is full when the rest
 * starts and empty when it is over (like the ring on the watch), then "Skip".
 */
@Composable
internal fun RestCard(rest: Rest, now: Long, onSkip: () -> Unit) {
    val total = (rest.endsAt - rest.startedAt).coerceAtLeast(1)
    // Animated between the timer ticks, so the bar shrinks smoothly instead of in one-second steps.
    val progress by animateFloatAsState(
        targetValue = (rest.remainingMs(now).toFloat() / total).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 300, easing = LinearEasing),
        label = "rest",
    )
    SectionCard {
        Text(
            stringResource(if (rest.afterExercise) R.string.workout_rest_exercise else R.string.workout_rest),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            Formatting.minutesSeconds(((rest.remainingMs(now) + 999) / 1000).toInt()),
            style = MaterialTheme.typography.displayLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.fillMaxWidth(),
        )
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).height(12.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
        // Only "Skip": a longer rest needs no button, just wait.
        Button(onClick = onSkip, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text(stringResource(R.string.workout_rest_skip))
        }
    }
}

/** Shown when every exercise is done or skipped: add one more or end the workout. */
@Composable
internal fun AllDoneCard(isEmpty: Boolean, onAddExercise: () -> Unit, onEnd: () -> Unit) {
    SectionCard {
        // A free workout starts without exercises: then the first one is added here.
        Text(stringResource(if (isEmpty) R.string.workout_add_first else R.string.workout_all_done), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AddButton(stringResource(R.string.plan_add_exercise), onClick = onAddExercise)
            Button(onClick = onEnd) { Text(stringResource(R.string.workout_end_save)) }
        }
    }
}

/** The following exercises; each can be moved or skipped if its machine is taken. */
@Composable
internal fun UpNext(workout: WorkoutState, viewModel: WorkoutViewModel, onAddExercise: () -> Unit) {
    val upcoming = workout.upcomingExercises
    // Without a current exercise the card above already offers "+ Exercise".
    if (workout.currentExercise == null) return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.workout_up_next),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        AddButton(stringResource(R.string.plan_add_exercise), onClick = onAddExercise)
    }
    upcoming.forEachIndexed { index, exercise ->
        UpNextRow(
            exercise = exercise,
            onDoNow = { viewModel.doNow(exercise.sessionExerciseId) },
            onMoveDown = { viewModel.moveDown(exercise.sessionExerciseId) }.takeIf { index < upcoming.lastIndex },
            onSkip = { viewModel.skipExercise(exercise.sessionExerciseId) },
        )
    }
}

@Composable
private fun UpNextRow(exercise: WorkoutExercise, onDoNow: () -> Unit, onMoveDown: (() -> Unit)?, onSkip: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(exercise.displayName(currentLanguage()), style = MaterialTheme.typography.titleMedium)
                if (exercise.postponed) {
                    Text(stringResource(R.string.workout_machine_taken), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            Text(exercise.summary(), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.action_more))
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    // "Do now": the current machine is taken, so this exercise comes first.
                    DropdownMenuItem(text = { Text(stringResource(R.string.workout_do_now)) }, onClick = { menuOpen = false; onDoNow() })
                    onMoveDown?.let {
                        DropdownMenuItem(text = { Text(stringResource(R.string.action_move_down)) }, onClick = { menuOpen = false; it() })
                    }
                    DropdownMenuItem(text = { Text(stringResource(R.string.workout_skip_exercise)) }, onClick = { menuOpen = false; onSkip() })
                }
            }
        }
    }
}

/** "3 × 12 · 22.5 kg": open sets and the values of the next open set. */
@Composable
private fun WorkoutExercise.summary(): String {
    val open = sets.filter { !it.isDone }
    val next = open.firstOrNull()?.planned ?: return ""
    if (next is SetValues.Strength) return "${open.size} × ${next.reps} · ${next.formatField(SetField.WEIGHT)}"
    // formatField is composable, so the texts are collected in a loop instead of inside joinToString's lambda.
    val values = mutableListOf<String>()
    for (field in type.editableFields()) values += next.formatField(field)
    return "${open.size} × " + values.joinToString(" · ")
}
