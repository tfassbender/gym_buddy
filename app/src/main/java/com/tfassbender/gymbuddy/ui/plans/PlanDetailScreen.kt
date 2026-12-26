package com.tfassbender.gymbuddy.ui.plans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tfassbender.gymbuddy.R
import com.tfassbender.gymbuddy.domain.Plan
import com.tfassbender.gymbuddy.domain.inOrderOf
import com.tfassbender.gymbuddy.ui.common.AddButton
import com.tfassbender.gymbuddy.ui.common.BackTopBar
import com.tfassbender.gymbuddy.ui.common.DragItem
import com.tfassbender.gymbuddy.ui.common.EmptyHint
import com.tfassbender.gymbuddy.ui.common.SetValueDialog
import com.tfassbender.gymbuddy.ui.common.SetValueEdit
import com.tfassbender.gymbuddy.ui.common.appViewModel
import com.tfassbender.gymbuddy.ui.common.rememberDragOrder

/** Which dialog or sheet of the plan detail screen is open. */
internal sealed interface PlanDialog {
    data object Rename : PlanDialog
    data object Rest : PlanDialog
    data object Archive : PlanDialog
    data object PickExercise : PlanDialog
    data class EditItem(val itemId: String) : PlanDialog
}

/** One plan with its exercises and per-set targets (mockup phone-02). Changes are saved immediately. */
@Composable
fun PlanDetailScreen(planId: String, onBack: () -> Unit, onCreateExercise: () -> Unit, onWorkoutStarted: () -> Unit) {
    val viewModel = appViewModel(key = "plan-$planId") {
        PlanDetailViewModel(planId, it.planRepository, it.exerciseRepository, it.settingsRepository, it.workoutRepository, it.ids)
    }
    val plan by viewModel.plan.collectAsStateWithLifecycle()
    val exercisesById by viewModel.exercisesById.collectAsStateWithLifecycle()
    val archived by viewModel.archived.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<PlanDialog?>(null) }
    // Collapsed by default, so the whole plan fits on the screen; saved across rotation.
    var expandedIds by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var typing by remember { mutableStateOf<Pair<String, SetValueEdit>?>(null) }

    LaunchedEffect(archived) { if (archived) onBack() }
    val current = plan ?: return
    val listState = rememberLazyListState()
    val dragOrder = rememberDragOrder(listState, current.items.map { it.id }, onDrop = viewModel::orderItems)
    val shownItems = current.items.inOrderOf(dragOrder.ids) { it.id }

    Scaffold(
        // The bottom bar of AppRoot already keeps the content above the navigation bar.
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            BackTopBar(title = current.name, onBack = onBack, actions = { PlanMenu(onSelect = { dialog = it }) })
        },
        bottomBar = {
            if (current.items.isNotEmpty()) {
                Button(
                    onClick = { viewModel.startWorkout(onWorkoutStarted) },
                    modifier = Modifier.fillMaxWidth().padding(16.dp).height(56.dp),
                ) { Text(stringResource(R.string.workout_start), style = MaterialTheme.typography.titleMedium) }
            }
        },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                val allExpanded = current.items.isNotEmpty() && current.items.all { it.id in expandedIds }
                PlanHeaderRow(
                    current,
                    allExpanded = allExpanded,
                    onToggleAll = { expandedIds = if (allExpanded) emptyList() else current.items.map { it.id } },
                    onRest = { dialog = PlanDialog.Rest },
                    onAdd = { dialog = PlanDialog.PickExercise },
                )
            }
            if (current.items.isEmpty()) item { EmptyHint(stringResource(R.string.plan_empty)) }
            itemsIndexed(shownItems, key = { _, item -> item.id }) { index, item ->
                DragItem(dragOrder, item.id) { handle ->
                    PlanItemCard(
                        item = item,
                        number = index + 1,
                        exercise = exercisesById[item.exerciseId],
                        expanded = item.id in expandedIds,
                        isFirst = index == 0,
                        isLast = index == shownItems.lastIndex,
                        dragHandle = handle.takeIf { shownItems.size > 1 },
                        actions = PlanItemActions(
                            onAddSet = { viewModel.addSet(item.id) },
                            onRemoveSet = { viewModel.removeLastSet(item.id) },
                            onAdjust = { setId, field, steps -> viewModel.adjustSet(item.id, setId, field, steps) },
                            onTypeValue = { setId, field -> typing = item.id to SetValueEdit(setId, field) },
                            onToggleExpanded = {
                                expandedIds = if (item.id in expandedIds) expandedIds - item.id else expandedIds + item.id
                            },
                            onEdit = { dialog = PlanDialog.EditItem(item.id) },
                            onMove = { delta -> viewModel.moveItem(item.id, delta) },
                            onRemove = { viewModel.removeItem(item.id) },
                        ),
                    )
                }
            }
        }
    }
    dialog?.let { PlanDialogHost(it, current, viewModel, onCreateExercise, onClose = { dialog = null }) }
    typing?.let { (itemId, edit) ->
        val set = current.items.firstOrNull { it.id == itemId }?.sets?.firstOrNull { it.id == edit.setId }
        if (set == null) {
            typing = null
        } else {
            SetValueDialog(
                values = set.target,
                field = edit.field,
                onConfirm = { values -> viewModel.setTarget(itemId, edit.setId, values); typing = null },
                onDismiss = { typing = null },
            )
        }
    }
}

@Composable
private fun PlanHeaderRow(plan: Plan, allExpanded: Boolean, onToggleAll: () -> Unit, onRest: () -> Unit, onAdd: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AssistChip(onClick = onRest, label = { Text(restSummary(plan)) }, modifier = Modifier.weight(1f))
        if (plan.items.isNotEmpty()) {
            IconButton(onClick = onToggleAll) {
                Icon(
                    if (allExpanded) Icons.Filled.UnfoldLess else Icons.Filled.UnfoldMore,
                    contentDescription = stringResource(if (allExpanded) R.string.action_collapse_all else R.string.action_expand_all),
                )
            }
        }
        AddButton(stringResource(R.string.plan_add_exercise), onClick = onAdd)
    }
}

@Composable
private fun restSummary(plan: Plan): String {
    val exercises = if (plan.restBetweenExercisesSec > 0) {
        stringResource(R.string.unit_seconds, plan.restBetweenExercisesSec)
    } else {
        stringResource(R.string.rest_off)
    }
    return stringResource(R.string.plan_rest_summary, plan.restBetweenSetsSec, exercises)
}

@Composable
private fun PlanMenu(onSelect: (PlanDialog) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.action_edit)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.plan_rename)) }, onClick = { open = false; onSelect(PlanDialog.Rename) })
            DropdownMenuItem(text = { Text(stringResource(R.string.plan_archive)) }, onClick = { open = false; onSelect(PlanDialog.Archive) })
        }
    }
}
