package com.tfassbender.gymbuddy.ui.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tfassbender.gymbuddy.R
import com.tfassbender.gymbuddy.domain.Formatting
import com.tfassbender.gymbuddy.domain.workout.PlanChange
import com.tfassbender.gymbuddy.domain.workout.PlanUpdates
import com.tfassbender.gymbuddy.domain.workout.WeightIncrease
import com.tfassbender.gymbuddy.domain.workout.WorkoutExercise
import com.tfassbender.gymbuddy.domain.workout.WorkoutState
import com.tfassbender.gymbuddy.ui.common.SectionCard
import com.tfassbender.gymbuddy.ui.common.currentLanguage
import com.tfassbender.gymbuddy.ui.common.currentLocale

/** One line per change: "Set 1: 30 kg × 10 → 32.5 kg × 10", "+1 set", "New exercise in the plan". */
@Composable
internal fun planChangeText(change: PlanChange): String {
    val locale = currentLocale()
    return when (change) {
        is PlanChange.ChangedValues -> stringResource(
            R.string.plan_change_values, change.setNumber,
            Formatting.setValues(change.from, locale), Formatting.setValues(change.to, locale),
        )
        is PlanChange.AddedSets -> pluralStringResource(R.plurals.plan_change_added_sets, change.count, change.count)
        is PlanChange.RemovedSets -> pluralStringResource(R.plurals.plan_change_removed_sets, change.count, change.count)
        PlanChange.AddedExercise -> stringResource(R.string.plan_change_added_exercise)
    }
}

/** All changes of an exercise, one per line. */
@Composable
internal fun planChangesText(exercise: WorkoutExercise): String {
    val lines = mutableListOf<String>()
    for (change in PlanUpdates.changes(exercise)) lines += planChangeText(change)
    return lines.joinToString("\n")
}

/** "Save to plan?" during the workout, after leaving an exercise with changes (data-model.md §7). */
@Composable
internal fun PlanQuestionCard(exercise: WorkoutExercise, onAnswer: (Boolean) -> Unit) {
    SectionCard {
        Text(stringResource(R.string.plan_question), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(exercise.displayName(currentLanguage()), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(planChangesText(exercise), color = MaterialTheme.colorScheme.onSurfaceVariant)
        YesNo(onAnswer)
    }
}

/** "More weight next time?" after an exercise that reached the target (data-model.md §7 "Weight increase"). */
@Composable
internal fun WeightQuestionCard(workout: WorkoutState, exercise: WorkoutExercise, onAnswer: (Boolean) -> Unit) {
    val change = WeightIncrease.proposal(workout, exercise) ?: return
    val target = workout.increaseTarget ?: return
    SectionCard {
        Text(stringResource(R.string.weight_question), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(exercise.displayName(currentLanguage()), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(Formatting.weightChange(change, currentLocale()), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.weight_question_hint, target.sets, target.reps), color = MaterialTheme.colorScheme.onSurfaceVariant)
        YesNo(onAnswer)
    }
}

@Composable
private fun YesNo(onAnswer: (Boolean) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { onAnswer(true) }) { Text(stringResource(R.string.answer_yes)) }
        OutlinedButton(onClick = { onAnswer(false) }) { Text(stringResource(R.string.answer_no)) }
    }
}
