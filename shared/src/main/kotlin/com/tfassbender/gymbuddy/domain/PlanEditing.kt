package com.tfassbender.gymbuddy.domain

// Editing operations on the plan aggregate. All functions return a new plan; positions and set numbers
// are kept gapless (0-based positions, 1-based set numbers).

/** A new, empty plan at the end of the plan list, with the rest values from the settings. */
fun newPlan(name: String, position: Int, settings: AppSettings, ids: IdGenerator): Plan = Plan(
    id = ids.newId(),
    name = name,
    position = position,
    restBetweenSetsSec = settings.restBetweenSetsSec,
    restBetweenExercisesSec = settings.effectiveRestBetweenExercisesSec,
)

/**
 * Appends an exercise with a copy of the exercise's default settings and the default number of sets.
 * Cardio gets a single set: a treadmill session is one block, not "3 × 20 minutes".
 */
fun Plan.addExercise(exercise: Exercise, settings: AppSettings, ids: IdGenerator): Plan {
    val target = defaultTarget(exercise.type, settings)
    val setCount = if (exercise.type == ExerciseType.CARDIO) 1 else settings.defaultSets.coerceAtLeast(1)
    val item = PlanItem(
        id = ids.newId(),
        exerciseId = exercise.id,
        position = items.size,
        settings = exercise.defaultSettings,
        sets = (1..setCount).map { PlanItemSet(ids.newId(), it, target) },
    )
    return copy(items = items + item)
}

fun Plan.removeItem(itemId: String): Plan =
    copy(items = items.filterNot { it.id == itemId }.renumberItems())

/** Moves an item up (negative [delta]) or down; moves beyond the ends are clamped. */
fun Plan.moveItem(itemId: String, delta: Int): Plan {
    val from = items.indexOfFirst { it.id == itemId }
    if (from < 0) return this
    val to = (from + delta).coerceIn(0, items.lastIndex)
    val reordered = items.toMutableList().apply { add(to, removeAt(from)) }
    return copy(items = reordered.renumberItems())
}

/** Puts the items in the order of [itemIds] (drag and drop). */
fun Plan.orderItems(itemIds: List<String>): Plan = copy(items = items.inOrderOf(itemIds) { it.id }.renumberItems())

fun Plan.updateItem(itemId: String, change: (PlanItem) -> PlanItem): Plan =
    copy(items = items.map { if (it.id == itemId) change(it) else it })

/** Adds a set that copies the last set's target (or the default target if there is none). */
fun PlanItem.addSet(type: ExerciseType, settings: AppSettings, ids: IdGenerator): PlanItem {
    val target = sets.lastOrNull()?.target ?: defaultTarget(type, settings)
    return copy(sets = sets + PlanItemSet(ids.newId(), sets.size + 1, target))
}

fun PlanItem.removeSet(setId: String): PlanItem =
    copy(sets = sets.filterNot { it.id == setId }.mapIndexed { index, set -> set.copy(setNumber = index + 1) })

/** Changes only this set: in a plan, every set has its own target (pyramids, drop sets). */
fun PlanItem.adjustSet(setId: String, field: SetField, steps: Int, weightStepG: Int): PlanItem =
    copy(sets = sets.map { if (it.id == setId) it.copy(target = it.target.adjust(field, steps, weightStepG)) else it })

/** Replaces the target of one set, e.g. with a value typed in the number dialog. */
fun PlanItem.setTarget(setId: String, target: SetValues): PlanItem =
    copy(sets = sets.map { if (it.id == setId) it.copy(target = target) else it })

private fun List<PlanItem>.renumberItems(): List<PlanItem> = mapIndexed { index, item -> item.copy(position = index) }
