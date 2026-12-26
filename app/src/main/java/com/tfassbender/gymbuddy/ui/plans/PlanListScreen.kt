package com.tfassbender.gymbuddy.ui.plans

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tfassbender.gymbuddy.R
import com.tfassbender.gymbuddy.domain.Plan
import com.tfassbender.gymbuddy.domain.inOrderOf
import com.tfassbender.gymbuddy.domain.workout.WorkoutState
import com.tfassbender.gymbuddy.ui.common.AddButton
import com.tfassbender.gymbuddy.ui.common.DragHandle
import com.tfassbender.gymbuddy.ui.common.DragItem
import com.tfassbender.gymbuddy.ui.common.EmptyHint
import com.tfassbender.gymbuddy.ui.common.SectionHeader
import com.tfassbender.gymbuddy.ui.common.TextInputDialog
import com.tfassbender.gymbuddy.ui.common.appViewModel
import com.tfassbender.gymbuddy.ui.common.rememberDragOrder

/** The plan list (mockup phone-01). The "next up" card follows with workouts in milestone 3. */
@Composable
fun PlanListScreen(onOpen: (String) -> Unit, onOpenWorkout: () -> Unit) {
    val viewModel = appViewModel { PlanListViewModel(it.planRepository, it.settingsRepository, it.workoutRepository, it.ids) }
    val plans by viewModel.activePlans.collectAsStateWithLifecycle()
    val running by viewModel.runningWorkout.collectAsStateWithLifecycle()
    var showCreate by rememberSaveable { mutableStateOf(false) }
    val stored = plans ?: return
    val listState = rememberLazyListState()
    val dragOrder = rememberDragOrder(listState, stored.map { it.id }, onDrop = viewModel::reorder)
    val list = stored.inOrderOf(dragOrder.ids) { it.id }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        state = listState,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(stringResource(R.string.app_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            WorkoutCard(
                running = running,
                onContinue = onOpenWorkout,
                onStartFree = { viewModel.startFreeWorkout(onOpenWorkout) },
                modifier = Modifier.padding(top = 16.dp),
            )
            SectionHeader(stringResource(R.string.plans_my_plans))
        }
        if (list.isEmpty()) item { EmptyHint(stringResource(R.string.plans_empty)) }
        itemsIndexed(list, key = { _, plan -> plan.id }) { index, plan ->
            DragItem(dragOrder, plan.id) { handle ->
                PlanCard(
                    plan = plan,
                    canMoveUp = index > 0,
                    canMoveDown = index < list.lastIndex,
                    dragHandle = handle.takeIf { list.size > 1 },
                    onClick = { onOpen(plan.id) },
                    onMove = { delta -> viewModel.move(plan.id, delta) },
                )
            }
        }
        item {
            AddButton(stringResource(R.string.plans_new), onClick = { showCreate = true }, modifier = Modifier.fillMaxWidth())
        }
    }
    if (showCreate) {
        TextInputDialog(
            title = stringResource(R.string.plans_new),
            label = stringResource(R.string.plan_name),
            initial = "",
            onConfirm = { name ->
                showCreate = false
                viewModel.create(name, onCreated = onOpen)
            },
            onDismiss = { showCreate = false },
        )
    }
}

@Composable
private fun PlanCard(
    plan: Plan,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    dragHandle: Modifier?,
    onClick: () -> Unit,
    onMove: (Int) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            PlanLetter(plan.name)
            Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                Text(plan.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    pluralStringResource(R.plurals.plan_exercise_count, plan.items.size, plan.items.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            dragHandle?.let { DragHandle(it) }
            MoveMenu(canMoveUp, canMoveDown, onMove)
        }
    }
}

/**
 * Orange card on top (mockup phone-01): continue the running workout, or start a free workout.
 * Workouts with a plan start from the plan's page.
 */
@Composable
private fun WorkoutCard(running: WorkoutState?, onContinue: () -> Unit, onStartFree: () -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.primary) {
        Column(Modifier.padding(20.dp)) {
            val title = when {
                running == null -> stringResource(R.string.plans_free_workout_title)
                else -> running.planName ?: stringResource(R.string.workout_free)
            }
            Text(
                stringResource(if (running != null) R.string.workout_running else R.string.plans_start_hint).uppercase(),
                style = MaterialTheme.typography.labelLarge,
            )
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
            Button(
                onClick = if (running != null) onContinue else onStartFree,
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.primary,
                ),
            ) { Text(stringResource(if (running != null) R.string.workout_continue else R.string.plans_start_free)) }
        }
    }
}

/** Orange letter tile (mockup phone-01): the first letter or digit of the plan name. */
@Composable
private fun PlanLetter(name: String) {
    Box(
        Modifier.size(48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxSize()) {}
        Text(
            text = name.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?",
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun MoveMenu(canMoveUp: Boolean, canMoveDown: Boolean, onMove: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.action_more))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_move_up)) },
                enabled = canMoveUp,
                onClick = { open = false; onMove(-1) },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_move_down)) },
                enabled = canMoveDown,
                onClick = { open = false; onMove(+1) },
            )
        }
    }
}
