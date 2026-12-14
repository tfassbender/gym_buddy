package com.tfassbender.gymbuddy.ui.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tfassbender.gymbuddy.GymBuddyApp
import com.tfassbender.gymbuddy.R
import com.tfassbender.gymbuddy.domain.Formatting
import com.tfassbender.gymbuddy.domain.Session
import com.tfassbender.gymbuddy.domain.workout.WorkoutSummary
import com.tfassbender.gymbuddy.ui.common.SectionCard
import com.tfassbender.gymbuddy.ui.common.currentLocale
import java.text.DateFormat
import java.util.Date

/**
 * Summary after a workout (mockup phone-05). "Apply changes to plan?" and the heart rate follow
 * in milestone 6 and later; the session is already stored when this screen opens.
 */
@Composable
fun WorkoutEndScreen(sessionId: String, onDone: () -> Unit) {
    val context = LocalContext.current
    val session by produceState<Session?>(null, sessionId) {
        value = (context.applicationContext as GymBuddyApp).container.workoutRepository.session(sessionId)
    }
    val current = session ?: return
    val summary = WorkoutSummary.of(current)
    val locale = currentLocale()

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val date = DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(Date(current.startedAt))
        Text(
            "${current.planName ?: stringResource(R.string.workout_free)} · $date",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(stringResource(R.string.workout_done_title), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(stringResource(R.string.workout_stat_duration), Formatting.minutesSeconds((summary.durationMs / 1000).toInt()), Modifier.weight(1f))
            StatTile(stringResource(R.string.workout_stat_sets), stringResource(R.string.workout_sets_of, summary.setsDone, summary.setsTotal), Modifier.weight(1f))
        }
        StatTile(
            stringResource(R.string.workout_stat_volume),
            stringResource(R.string.unit_kg, Formatting.decimal(summary.volumeKg, locale)),
            Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.weight(1f))
        Button(onClick = onDone, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text(stringResource(R.string.workout_done)) }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier) {
    SectionCard(modifier) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    }
}
