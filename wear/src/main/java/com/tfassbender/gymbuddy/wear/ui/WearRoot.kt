package com.tfassbender.gymbuddy.wear.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.TimeText
import com.tfassbender.gymbuddy.domain.workout.PlanUpdates
import com.tfassbender.gymbuddy.domain.workout.WorkoutState
import com.tfassbender.gymbuddy.wear.GymBuddyWearApp
import com.tfassbender.gymbuddy.wear.workout.WearWorkoutService
import kotlinx.coroutines.delay

/**
 * Entry of the watch app. Which screen is shown follows from the workout state (no navigation stack):
 * no workout → plan list; paused → pause screen; rest → rest or next exercise; otherwise the current set.
 * In ambient mode (screen dimmed) a reduced screen is shown instead (plan.md §3).
 */
@Composable
fun WearRoot(isAmbient: Boolean) {
    val app = LocalContext.current.applicationContext as GymBuddyWearApp
    val viewModel: WearViewModel = viewModel(factory = viewModelFactory { initializer { WearViewModel(app.container) } })
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    val running by viewModel.running.collectAsStateWithLifecycle()
    val loaded by viewModel.loaded.collectAsStateWithLifecycle()
    var picking by remember { mutableStateOf(false) }

    AppScaffold(timeText = { if (!isAmbient) TimeText() }) {
        val workout = running
        when {
            !loaded -> Unit
            workout == null -> PlanPickScreen(catalog, viewModel)
            else -> {
                KeepWorkoutServiceRunning()
                if (picking) {
                    BackHandler { picking = false }
                    ExercisePickerScreen(catalog, onPick = { viewModel.addExercise(it); picking = false })
                } else {
                    WorkoutScreens(workout, isAmbient, viewModel, onAddExercise = { picking = true })
                }
            }
        }
    }
}

@Composable
private fun WorkoutScreens(workout: WorkoutState, isAmbient: Boolean, viewModel: WearViewModel, onAddExercise: () -> Unit) {
    val now = rememberNow(isAmbient)
    val rest = workout.activeRest(now)?.takeIf { !workout.isPaused }
    val current = workout.currentExercise
    val question = PlanUpdates.pendingQuestion(workout)
    // Swipe back (or the back button) pauses instead of closing the app in the middle of a workout;
    // the pause screen offers "End", so pause and end are reachable from every screen.
    BackHandler(enabled = !workout.isPaused && !isAmbient) { viewModel.pause() }
    when {
        isAmbient -> AmbientScreen(workout, now)
        workout.isPaused -> PauseScreen(workout, now, viewModel)
        // Asked when leaving an exercise with changes; the rest keeps running in the background.
        question != null -> PlanQuestionScreen(question, viewModel)
        rest != null && rest.afterExercise && current != null -> NextExerciseScreen(workout, current, rest, now, viewModel)
        rest != null -> RestScreen(workout, rest, now, viewModel)
        current == null -> AllDoneScreen(workout, viewModel, onAddExercise)
        else -> CurrentSetScreen(workout, current, now, viewModel, onAddExercise)
    }
}

/** The current time for the timers; in ambient mode the screen is only redrawn rarely, so no ticking. */
@Composable
internal fun rememberNow(isAmbient: Boolean = false): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(isAmbient) {
        now = System.currentTimeMillis()
        while (!isAmbient) {
            delay(250)
            now = System.currentTimeMillis()
        }
    }
    return now
}

/** "de" or "en": the language of the catalog names. */
@Composable
internal fun currentLanguage(): String = if (LocalConfiguration.current.locales[0].language == "de") "de" else "en"

@Composable
private fun KeepWorkoutServiceRunning() {
    val context = LocalContext.current
    LaunchedEffect(Unit) { WearWorkoutService.start(context) }
}
