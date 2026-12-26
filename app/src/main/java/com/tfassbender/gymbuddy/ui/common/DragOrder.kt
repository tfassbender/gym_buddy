package com.tfassbender.gymbuddy.ui.common

import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.tfassbender.gymbuddy.domain.inOrderOf
import kotlinx.coroutines.delay
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.ReorderableLazyListState
import sh.calvin.reorderable.rememberReorderableLazyListState

/** How long a dropped order is shown while the stored one does not match it yet. */
private const val SAVE_TIMEOUT_MS = 1_000L

/** The order of a list whose items can be dragged. It is only stored when the item is dropped. */
class DragOrder internal constructor(
    internal val listState: ReorderableLazyListState,
    /** All ids in the order to show, including the current drag. */
    val ids: List<String>,
    internal val onStart: (String) -> Unit,
    internal val onStop: () -> Unit,
)

/**
 * Drag and drop for the items with these [ids] in the lazy list of [listState]; the ids must be their list keys.
 * Wrap each one in a [DragItem]. [onDrop] gets all ids in the new order.
 */
@Composable
fun rememberDragOrder(listState: LazyListState, ids: List<String>, onDrop: (List<String>) -> Unit): DragOrder {
    val haptics = LocalHapticFeedback.current
    val storedIds by rememberUpdatedState(ids)
    val currentOnDrop by rememberUpdatedState(onDrop)
    var draggedId by remember { mutableStateOf<String?>(null) }
    var draggedOrder by remember { mutableStateOf<List<String>?>(null) }

    // The list can change during a drag, e.g. when the watch finishes an exercise.
    fun shownIds(): List<String> = draggedOrder?.let { order -> storedIds.inOrderOf(order) { it } } ?: storedIds

    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        val order = shownIds().toMutableList()
        val fromIndex = order.indexOf(from.key)
        val toIndex = order.indexOf(to.key)
        if (fromIndex >= 0 && toIndex >= 0) {
            order.add(toIndex, order.removeAt(fromIndex))
            draggedOrder = order
            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
        }
    }

    // Saving takes a moment. Without the dropped order the item would jump back until then.
    val dragging = draggedId in ids
    LaunchedEffect(ids, dragging) {
        if (dragging) return@LaunchedEffect
        if (draggedOrder != null && draggedOrder != ids) delay(SAVE_TIMEOUT_MS)
        draggedOrder = null
    }

    return DragOrder(
        listState = reorderState,
        ids = draggedOrder?.let { order -> ids.inOrderOf(order) { it } } ?: ids,
        onStart = { id ->
            draggedId = id
            haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
        },
        onStop = {
            val order = shownIds()
            draggedId = null
            if (order != storedIds) currentOnDrop(order)
            haptics.performHapticFeedback(HapticFeedbackType.GestureEnd)
        },
    )
}

/** One item of a [DragOrder]. [content] puts the given modifier on its [DragHandle]. */
@Composable
fun LazyItemScope.DragItem(order: DragOrder, id: String, content: @Composable (handle: Modifier) -> Unit) {
    ReorderableItem(order.listState, key = id) {
        content(Modifier.draggableHandle(onDragStarted = { order.onStart(id) }, onDragStopped = { order.onStop() }))
    }
}

/** Touch and drag to move the item. Hidden from screen readers: they use the entries of the item's menu. */
@Composable
fun DragHandle(modifier: Modifier) {
    // A button without action, so a tap does not count as a tap on the card.
    IconButton(onClick = {}, modifier = modifier.clearAndSetSemantics {}) {
        Icon(Icons.Filled.DragHandle, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
