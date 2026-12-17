package com.tfassbender.gymbuddy.wear.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.CompactButton
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.EdgeButtonSize
import androidx.wear.compose.material3.FilledTonalButton
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.tfassbender.gymbuddy.domain.Formatting
import com.tfassbender.gymbuddy.domain.workout.PlanChange
import com.tfassbender.gymbuddy.domain.workout.PlanUpdates
import com.tfassbender.gymbuddy.domain.workout.Rest
import com.tfassbender.gymbuddy.domain.workout.WeightIncrease
import com.tfassbender.gymbuddy.domain.workout.WorkoutExercise
import com.tfassbender.gymbuddy.domain.workout.WorkoutState
import com.tfassbender.gymbuddy.wear.R
import java.util.Locale

/** Rest between sets with a progress ring, "+30 s" and "Skip" (mockup watch-03). */
@Composable
internal fun RestScreen(workout: WorkoutState, rest: Rest, now: Long, viewModel: WearViewModel) {
    RestLayout(rest, now, edgeButton = { SkipEdgeButton(stringResource(R.string.rest_skip), viewModel::skipRest) }) {
        val bpm by viewModel.heartRate.collectAsStateWithLifecycle()
        Label(stringResource(R.string.rest) + (bpm?.let { " · ♥ $it" } ?: ""))
        BigNumber(countdown(rest, now))
        workout.currentExercise?.let { exercise ->
            exercise.currentSet?.let { set ->
                Text(
                    stringResource(R.string.next_set_short, exercise.doneSetCount + 1, exercise.sets.size, Formatting.setValues(set.planned, Locale.getDefault())),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * After an exercise: what comes next (mockup watch-04), with its sets and machine settings, so the machine
 * can be set up during the rest. A smaller countdown than between sets leaves the room for that.
 */
@Composable
internal fun NextExerciseScreen(next: WorkoutExercise, rest: Rest, now: Long, viewModel: WearViewModel, onSkipExercise: () -> Unit) {
    RestLayout(rest, now, spacing = 0.dp, edgeButton = { SkipEdgeButton(stringResource(R.string.start_now), viewModel::skipRest) }) {
        Text(countdown(rest, now), fontSize = 28.sp, fontWeight = FontWeight.Bold, maxLines = 1, lineHeight = 30.sp)
        Text(
            next.displayName(currentLanguage()),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            Formatting.sets(next.sets.filter { !it.isDone }.map { it.planned }, Locale.getDefault()),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        next.settingsText()?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // Not a CompactButton: its invisible touch margin does not fit below two lines of settings.
        FilledTonalButton(onClick = onSkipExercise, modifier = Modifier.height(32.dp), contentPadding = PaddingValues(horizontal = 14.dp)) {
            Text(stringResource(R.string.skip_exercise), style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

/**
 * "Skip exercise": do it later because the machine is taken, or leave it out today. Asked on its own
 * screen, because leaving an exercise out cannot be undone.
 */
@Composable
internal fun SkipScreen(workout: WorkoutState, exercise: WorkoutExercise, viewModel: WearViewModel, onClose: () -> Unit) {
    val listState = rememberScalingLazyListState()
    ScreenScaffold(scrollState = listState) {
        ScalingLazyColumn(
            Modifier.fillMaxSize(),
            state = listState,
            autoCentering = null,
            contentPadding = PaddingValues(top = 32.dp, bottom = 40.dp, start = 16.dp, end = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item {
                Text(
                    exercise.displayName(currentLanguage()),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (workout.canPostpone) {
                item {
                    Button(
                        onClick = { viewModel.postpone(exercise.sessionExerciseId); onClose() },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.skip_taken), maxLines = 1) },
                        secondaryLabel = { Text(stringResource(R.string.skip_taken_hint), maxLines = 1) },
                    )
                }
            }
            item {
                FilledTonalButton(
                    onClick = { viewModel.skipExercise(exercise.sessionExerciseId); onClose() },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.skip_today), maxLines = 1) },
                )
            }
            item { FilledTonalButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.back)) } }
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
            YesNo { viewModel.answerPlanQuestion(exercise.sessionExerciseId, it) }
        }
    }
}

/** "More weight next time?" after an exercise that reached the target (data-model.md §7), e.g. "30 → 32.5 kg". */
@Composable
internal fun WeightQuestionScreen(workout: WorkoutState, exercise: WorkoutExercise, viewModel: WearViewModel) {
    val change = WeightIncrease.proposal(workout, exercise) ?: return
    ScreenScaffold {
        CenteredColumn {
            Label(stringResource(R.string.target_reached), color = MaterialTheme.colorScheme.primary)
            Text(exercise.displayName(currentLanguage()), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(stringResource(R.string.weight_question), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            Text(Formatting.weightChange(change, Locale.getDefault()), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            YesNo { viewModel.answerWeightQuestion(exercise.sessionExerciseId, it) }
        }
    }
}

@Composable
private fun YesNo(onAnswer: (Boolean) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Button(onClick = { onAnswer(true) }) { Text(stringResource(R.string.answer_yes)) }
        FilledTonalButton(onClick = { onAnswer(false) }) { Text(stringResource(R.string.answer_no)) }
    }
}

/**
 * Every exercise done or skipped (or a free workout from the phone without exercises yet). Exercises
 * are added on the phone only; the watch shows them as soon as they arrive.
 */
@Composable
internal fun AllDoneScreen(workout: WorkoutState, viewModel: WearViewModel) {
    ScreenScaffold {
        CenteredColumn {
            Text(
                stringResource(if (workout.exercises.isEmpty()) R.string.add_first_exercise else R.string.workout_all_done),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            Button(onClick = viewModel::end, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.end_save)) }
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
            exercise.settingsText()?.let { Text(it, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center) }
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
    // Large enough to read at arm's length during a set; "10:00" still fits the round screen.
    Text(text, fontSize = 58.sp, fontWeight = FontWeight.Bold, maxLines = 1, lineHeight = 60.sp)
}

private fun countdown(rest: Rest, now: Long): String = Formatting.minutesSeconds(((rest.remainingMs(now) + 999) / 1000).toInt())

/**
 * The rest as an orange ring along the edge of the round screen: full when the rest starts, empty when
 * it is over. Drawn directly instead of with CircularProgressIndicator, which did not redraw when only
 * the remaining time changed (the ring stayed at its first value).
 */
@Composable
private fun RestRing(rest: Rest, now: Long) {
    val total = (rest.endsAt - rest.startedAt).coerceAtLeast(1)
    val progress = (rest.remainingMs(now).toFloat() / total).coerceIn(0f, 1f)
    val orange = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceContainer
    Canvas(Modifier.fillMaxSize()) {
        val stroke = 10.dp.toPx()
        val inset = stroke / 2
        val arcSize = Size(size.width - stroke, size.height - stroke)
        val topLeft = Offset(inset, inset)
        drawArc(track, startAngle = 0f, sweepAngle = 360f, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(stroke))
        // From 12 o'clock clockwise; shrinks toward 12 o'clock as the rest runs out.
        drawArc(
            orange,
            startAngle = -90f,
            sweepAngle = 360f * progress,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(stroke, cap = StrokeCap.Round),
        )
    }
}

/**
 * A rest screen: the orange ring along the edge, the content centered above, and the main action as an
 * edge button that follows the round bottom of the screen (a normal button there is cut off).
 */
@Composable
private fun RestLayout(rest: Rest, now: Long, spacing: Dp = 2.dp, edgeButton: @Composable () -> Unit, content: @Composable () -> Unit) {
    ScreenScaffold {
        Box(Modifier.fillMaxSize()) {
            RestRing(rest, now)
            Column(
                Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 54.dp),
                verticalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) { content() }
            Box(Modifier.align(Alignment.BottomCenter)) { edgeButton() }
        }
    }
}

@Composable
private fun SkipEdgeButton(text: String, onClick: () -> Unit) {
    EdgeButton(onClick = onClick, buttonSize = EdgeButtonSize.Small) {
        Text(text, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}
