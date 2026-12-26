package com.tfassbender.gymbuddy.ui.workout

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tfassbender.gymbuddy.domain.inOrderOf
import com.tfassbender.gymbuddy.domain.workout.PlanUpdates
import com.tfassbender.gymbuddy.domain.workout.WeightIncrease
import com.tfassbender.gymbuddy.domain.workout.WorkoutState
import com.tfassbender.gymbuddy.ui.common.DragItem
import com.tfassbender.gymbuddy.ui.common.appViewModel
import com.tfassbender.gymbuddy.ui.common.rememberDragOrder
import com.tfassbender.gymbuddy.workout.WorkoutService
import kotlinx.coroutines.delay

/** Which dialog of the workout screen is open. */
internal enum class WorkoutDialog { END, PICK_EXERCISE }

/** The running workout on the phone (mockup phone-04). */
@Composable
fun WorkoutScreen(onEnded: (String) -> Unit, onGone: () -> Unit) {
    val viewModel = appViewModel {
        WorkoutViewModel(it.workoutRepository, it.settingsRepository, it.exerciseRepository, it.ids)
    }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val exit by viewModel.exit.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<WorkoutDialog?>(null) }

    LaunchedEffect(exit) {
        when (val target = exit) {
            is WorkoutExit.Ended -> onEnded(target.sessionId)
            WorkoutExit.Gone -> onGone()
            null -> Unit
        }
    }
    val workout = (uiState as? WorkoutUiState.Running)?.workout ?: return
    KeepWorkoutServiceRunning()

    val now = rememberNow()
    val listState = rememberLazyListState()
    val dragOrder = rememberDragOrder(listState, workout.upcomingExercises.map { it.sessionExerciseId }, onDrop = viewModel::reorderUpcoming)
    val upcoming = workout.upcomingExercises.inOrderOf(dragOrder.ids) { it.sessionExerciseId }
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        state = listState,
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // One item for everything above the list: as separate items, a new card (rest, question) would
        // appear above the visible area when the screen is scrolled down a bit.
        item(key = "current") {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                WorkoutHeader(workout, now, onPause = viewModel::pause, onResume = viewModel::resume, onEnd = { dialog = WorkoutDialog.END })
                WorkoutProgress(workout)
                workout.activeRest(now)?.takeIf { !workout.isPaused }?.let { rest ->
                    RestCard(rest, now, onSkip = viewModel::skipRest)
                }
                PlanUpdates.pendingQuestion(workout)?.let { exercise ->
                    PlanQuestionCard(exercise, onAnswer = { apply -> viewModel.answerPlanQuestion(exercise.sessionExerciseId, apply) })
                }
                WeightIncrease.pendingQuestion(workout)?.let { exercise ->
                    WeightQuestionCard(workout, exercise, onAnswer = { apply -> viewModel.answerWeightQuestion(exercise.sessionExerciseId, apply) })
                }
                val current = workout.currentExercise
                if (current != null) {
                    CurrentExercise(workout, current, viewModel)
                } else {
                    AllDoneCard(isEmpty = workout.exercises.isEmpty(), onAddExercise = { dialog = WorkoutDialog.PICK_EXERCISE }, onEnd = viewModel::end)
                }
                // Without a current exercise the card above already offers "+ Exercise".
                if (current != null) UpNextHeader(onAddExercise = { dialog = WorkoutDialog.PICK_EXERCISE })
            }
        }
        itemsIndexed(upcoming, key = { _, exercise -> exercise.sessionExerciseId }) { index, exercise ->
            val id = exercise.sessionExerciseId
            DragItem(dragOrder, id) { handle ->
                UpNextRow(
                    exercise = exercise,
                    dragHandle = handle.takeIf { upcoming.size > 1 },
                    onDoNow = { viewModel.doNow(id) },
                    onMoveDown = { viewModel.moveDown(id) }.takeIf { index < upcoming.lastIndex },
                    onSkip = { viewModel.skipExercise(id) },
                )
            }
        }
    }
    dialog?.let { WorkoutDialogHost(it, viewModel, onClose = { dialog = null }) }
}

@Composable
private fun WorkoutProgress(workout: WorkoutState) {
    val sets = workout.exercises.flatMap { it.sets }
    val progress = if (sets.isEmpty()) 0f else sets.count { it.isDone }.toFloat() / sets.size
    LinearProgressIndicator(
        progress = { progress },
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}

/** The current time, updated a few times per second for the timers on screen. */
@Composable
internal fun rememberNow(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(250)
        }
    }
    return now
}

/**
 * Starts the foreground service (rest vibration, notification) and asks for the notification
 * permission once; without it the workout still works, only the notification is hidden.
 */
@Composable
private fun KeepWorkoutServiceRunning() {
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        WorkoutService.start(context)
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !granted) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
