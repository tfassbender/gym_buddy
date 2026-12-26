package com.tfassbender.gymbuddy.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

class PlanEditingTest {

    private val settings = AppSettings(defaultSets = 3, defaultReps = 12)
    private val legPress = Exercise(
        id = "x1", nameKey = "leg_press", type = ExerciseType.STRENGTH,
        defaultSettings = listOf(ExerciseSetting("Seat position", "6")),
    )
    private val plank = Exercise(id = "x2", customName = "Plank", type = ExerciseType.TIMED)

    /** Predictable ids: id1, id2, ... */
    private fun sequentialIds(): IdGenerator {
        var next = 0
        return IdGenerator { "id${++next}" }
    }

    @Nested
    inner class Plans {

        @Test
        fun `a new plan uses the rest values from the settings`() {
            val plan = newPlan("Plan A", 2, settings.copy(restBetweenExercisesEnabled = false), sequentialIds())

            assertEquals(Plan(id = "id1", name = "Plan A", position = 2, restBetweenSetsSec = 90, restBetweenExercisesSec = 0), plan)
        }

        @Test
        fun `adding an exercise copies its settings and creates the default sets`() {
            val plan = Plan(id = "p", name = "A", position = 0).addExercise(legPress, settings, sequentialIds())

            val item = plan.items.single()
            assertEquals(legPress.defaultSettings, item.settings)
            assertEquals(listOf(1, 2, 3), item.sets.map { it.setNumber })
            assertEquals(SetValues.Strength(weightG = 0, reps = 12), item.sets.first().target)
        }

        @Test
        fun `a timed exercise gets duration targets`() {
            val plan = Plan(id = "p", name = "A", position = 0).addExercise(plank, settings, sequentialIds())

            assertEquals(SetValues.Timed(60), plan.items.single().sets.first().target)
        }

        @Test
        fun `a cardio exercise gets a single set`() {
            val treadmill = Exercise(id = "x3", nameKey = "treadmill", type = ExerciseType.CARDIO)

            val plan = Plan(id = "p", name = "A", position = 0).addExercise(treadmill, settings, sequentialIds())

            assertEquals(listOf(PlanItemSet("id2", 1, SetValues.Cardio(1_200))), plan.items.single().sets)
        }

        @Test
        fun `removing and moving items keeps positions gapless`() {
            val ids = sequentialIds()
            val plan = Plan(id = "p", name = "A", position = 0)
                .addExercise(legPress, settings, ids)
                .addExercise(plank, settings, ids)
                .addExercise(legPress, settings, ids)
            val (first, second, third) = plan.items

            val moved = plan.moveItem(third.id, -5)
            assertEquals(listOf(third.id, first.id, second.id), moved.items.map { it.id })
            assertEquals(listOf(0, 1, 2), moved.items.map { it.position })

            val removed = moved.removeItem(first.id)
            assertEquals(listOf(third.id, second.id), removed.items.map { it.id })
            assertEquals(listOf(0, 1), removed.items.map { it.position })
        }

        @Test
        fun `ordering items ignores unknown ids and puts unlisted items last`() {
            val ids = sequentialIds()
            val plan = Plan(id = "p", name = "A", position = 0)
                .addExercise(legPress, settings, ids)
                .addExercise(plank, settings, ids)
                .addExercise(legPress, settings, ids)
            val (first, second, third) = plan.items

            val ordered = plan.orderItems(listOf(third.id, "removed", first.id))

            assertEquals(listOf(third.id, first.id, second.id), ordered.items.map { it.id })
            assertEquals(listOf(0, 1, 2), ordered.items.map { it.position })
        }
    }

    @Nested
    inner class Sets {
        private val item = PlanItem(
            id = "i", exerciseId = "x1", position = 0, sets = listOf(
                PlanItemSet("s1", 1, SetValues.Strength(30_000, 15)),
                PlanItemSet("s2", 2, SetValues.Strength(40_000, 12)),
            ),
        )

        @Test
        fun `a new set copies the last set`() {
            val changed = item.addSet(ExerciseType.STRENGTH, settings, sequentialIds())

            assertEquals(PlanItemSet("id1", 3, SetValues.Strength(40_000, 12)), changed.sets.last())
        }

        @Test
        fun `removing a set renumbers the rest`() {
            val changed = item.removeSet("s1")

            assertEquals(listOf(PlanItemSet("s2", 1, SetValues.Strength(40_000, 12))), changed.sets)
        }

        @Test
        fun `adjusting a set changes only that set`() {
            val changed = item.adjustSet("s1", SetField.WEIGHT, +1, weightStepG = 2_500)

            assertEquals(SetValues.Strength(32_500, 15), changed.sets[0].target)
            assertEquals(SetValues.Strength(40_000, 12), changed.sets[1].target)
        }
    }
}
