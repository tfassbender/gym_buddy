package com.tfassbender.gymbuddy.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tfassbender.gymbuddy.R
import com.tfassbender.gymbuddy.domain.Exercise
import com.tfassbender.gymbuddy.domain.workout.CalorieSummary
import com.tfassbender.gymbuddy.domain.workout.ExerciseCalories
import com.tfassbender.gymbuddy.ui.common.SectionCard
import com.tfassbender.gymbuddy.ui.common.localizedName
import kotlin.math.roundToInt

/** Muted, because the resting calories are only the background of the active ones. */
private val RestingColor = Color(0xFF6E6E78)

/** The estimated calories of a finished workout: the total, active vs. resting, and the active ones per exercise. */
@Composable
internal fun CaloriesCard(calories: CalorieSummary, exercisesById: Map<String, Exercise>) {
    SectionCard {
        Text(stringResource(R.string.calories), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(
            stringResource(R.string.calories_about, calories.totalKcal),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
        )
        SplitBar(calories)
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Part(MaterialTheme.colorScheme.primary, stringResource(R.string.calories_active), calories.activeKcal, Modifier.weight(1f))
            Part(RestingColor, stringResource(R.string.calories_resting), calories.restingKcal, Modifier.weight(1f))
        }
        if (calories.exercises.isNotEmpty()) {
            HorizontalDivider(Modifier.padding(vertical = 16.dp), color = MaterialTheme.colorScheme.outline)
            Text(
                stringResource(R.string.calories_by_exercise),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val most = calories.exercises.maxOf { it.activeKcal }
            calories.exercises.forEach { ExerciseBar(it, exercisesById[it.exerciseId]?.localizedName().orEmpty(), most) }
        }
        Text(
            stringResource(R.string.calories_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 16.dp),
        )
    }
}

/** One bar for the whole workout: active, then resting. The numbers are in the legend below. */
@Composable
private fun SplitBar(calories: CalorieSummary) {
    Row(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(4.dp)), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        // A weight must be positive, so an empty part is left out.
        if (calories.activeKcal > 0) {
            Box(Modifier.weight(calories.activeKcal.toFloat()).height(12.dp).background(MaterialTheme.colorScheme.primary))
        }
        if (calories.restingKcal > 0) {
            Box(Modifier.weight(calories.restingKcal.toFloat()).height(12.dp).background(RestingColor))
        }
    }
}

@Composable
private fun Part(color: Color, label: String, kcal: Int, modifier: Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(8.dp).background(color, CircleShape))
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(stringResource(R.string.calories_kcal, kcal), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

/** Name, sets and kcal above a bar whose length compares the exercise with the one that burned the [most]. */
@Composable
private fun ExerciseBar(exercise: ExerciseCalories, name: String, most: Double) {
    Column(Modifier.padding(top = 12.dp).semantics(mergeDescendants = true) {}) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(name, modifier = Modifier.weight(1f))
            Text(
                pluralStringResource(R.plurals.calories_sets, exercise.setsDone, exercise.setsDone),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(stringResource(R.string.calories_kcal, exercise.activeKcal.roundToInt()), fontWeight = FontWeight.SemiBold)
        }
        val part = if (most > 0) (exercise.activeKcal / most).toFloat() else 0f
        Box(
            Modifier
                .padding(top = 6.dp)
                .fillMaxWidth(part)
                .height(8.dp)
                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)),
        )
    }
}
