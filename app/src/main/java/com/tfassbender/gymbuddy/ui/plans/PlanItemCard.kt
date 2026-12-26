package com.tfassbender.gymbuddy.ui.plans

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.tfassbender.gymbuddy.domain.Exercise
import com.tfassbender.gymbuddy.domain.ExerciseType
import com.tfassbender.gymbuddy.domain.Formatting
import com.tfassbender.gymbuddy.domain.PlanItem
import com.tfassbender.gymbuddy.domain.PlanItemSet
import com.tfassbender.gymbuddy.domain.SetField
import com.tfassbender.gymbuddy.domain.editableFields
import com.tfassbender.gymbuddy.ui.common.AddButton
import com.tfassbender.gymbuddy.ui.common.DragHandle
import com.tfassbender.gymbuddy.ui.common.SectionCard
import com.tfassbender.gymbuddy.ui.common.Stepper
import com.tfassbender.gymbuddy.ui.common.currentLocale
import com.tfassbender.gymbuddy.ui.common.formatField
import com.tfassbender.gymbuddy.ui.common.label
import com.tfassbender.gymbuddy.ui.common.localizedName
import com.tfassbender.gymbuddy.ui.common.summary

/** Callbacks of one plan item card, bundled to keep the parameter lists short. */
internal class PlanItemActions(
    val onAddSet: () -> Unit,
    val onRemoveSet: () -> Unit,
    val onAdjust: (setId: String, field: SetField, steps: Int) -> Unit,
    /** Tap on a value: opens the dialog to type it. */
    val onTypeValue: (setId: String, field: SetField) -> Unit,
    val onToggleExpanded: () -> Unit,
    val onEdit: () -> Unit,
    val onMove: (delta: Int) -> Unit,
    val onRemove: () -> Unit,
)

/**
 * One exercise of a plan (mockup phone-02). Expanded: its sets with +/- buttons. Collapsed: one line
 * with all sets, so a whole plan fits on the screen. Tapping the header switches between the two.
 * [number] is the place in the list, which changes during a drag; without [dragHandle] the card cannot be dragged.
 */
@Composable
internal fun PlanItemCard(
    item: PlanItem,
    number: Int,
    exercise: Exercise?,
    expanded: Boolean,
    isFirst: Boolean,
    isLast: Boolean,
    dragHandle: Modifier?,
    actions: PlanItemActions,
) {
    val type = exercise?.type ?: ExerciseType.STRENGTH
    SectionCard(contentPadding = 12.dp) {
        Row(Modifier.clickable(onClick = actions.onToggleExpanded), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "$number",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(28.dp),
            )
            Text(
                exercise?.localizedName().orEmpty(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Icon(
                if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = stringResource(if (expanded) R.string.action_collapse else R.string.action_expand),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            dragHandle?.let { DragHandle(it) }
            ItemMenu(isFirst, isLast, actions)
        }
        ItemDetails(item)
        if (!expanded) {
            SetsSummary(item)
            return@SectionCard
        }
        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item.sets.forEach { set ->
                SetRow(set, type, onAdjust = { field, steps -> actions.onAdjust(set.id, field, steps) }, onType = { field -> actions.onTypeValue(set.id, field) })
            }
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AddButton(stringResource(R.string.plan_add_set), onClick = actions.onAddSet)
            if (item.sets.size > 1) {
                TextButton(onClick = actions.onRemoveSet) { Text(stringResource(R.string.plan_remove_set)) }
            }
        }
    }
}

/** Collapsed card: all sets in one line, e.g. "80 kg × 12 · 80 kg × 10". */
@Composable
private fun SetsSummary(item: PlanItem) {
    val locale = currentLocale()
    Text(
        item.sets.joinToString("  ·  ") { Formatting.setValues(it.target, locale) },
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.padding(start = 28.dp, top = 4.dp),
    )
}

/** Settings summary and note under the exercise name. */
@Composable
private fun ItemDetails(item: PlanItem) {
    val details = listOfNotNull(item.settings.summary().ifEmpty { null }, item.note?.ifBlank { null })
    details.forEach {
        Text(
            it,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 28.dp, top = 2.dp),
        )
    }
}

/** "Set n" with one stepper per field. Two fields fit in one row; cardio's three fields are stacked. */
@Composable
private fun SetRow(set: PlanItemSet, type: ExerciseType, onAdjust: (SetField, Int) -> Unit, onType: (SetField) -> Unit) {
    val fields = type.editableFields()
    val label = stringResource(R.string.plan_set_number, set.setNumber)
    if (fields.size <= 2) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SetLabel(label)
            fields.forEach { field -> FieldStepper(set, field, onAdjust, onType, Modifier.weight(1f)) }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            fields.forEach { field ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SetLabel(field.label())
                    FieldStepper(set, field, onAdjust, onType, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SetLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(48.dp))
}

@Composable
private fun FieldStepper(set: PlanItemSet, field: SetField, onAdjust: (SetField, Int) -> Unit, onType: (SetField) -> Unit, modifier: Modifier) {
    Stepper(
        value = set.target.formatField(field),
        onDecrease = { onAdjust(field, -1) },
        onIncrease = { onAdjust(field, +1) },
        modifier = modifier,
        onValueClick = { onType(field) },
    )
}

@Composable
private fun ItemMenu(isFirst: Boolean, isLast: Boolean, actions: PlanItemActions) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.action_more)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.plan_item_edit)) }, onClick = { open = false; actions.onEdit() })
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_move_up)) },
                enabled = !isFirst,
                onClick = { open = false; actions.onMove(-1) },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_move_down)) },
                enabled = !isLast,
                onClick = { open = false; actions.onMove(+1) },
            )
            DropdownMenuItem(text = { Text(stringResource(R.string.plan_item_remove)) }, onClick = { open = false; actions.onRemove() })
        }
    }
}
