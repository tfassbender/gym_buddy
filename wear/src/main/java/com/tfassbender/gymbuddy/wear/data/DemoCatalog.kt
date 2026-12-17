package com.tfassbender.gymbuddy.wear.data

import com.tfassbender.gymbuddy.domain.Exercise
import com.tfassbender.gymbuddy.domain.ExerciseSetting
import com.tfassbender.gymbuddy.domain.ExerciseType
import com.tfassbender.gymbuddy.domain.Plan
import com.tfassbender.gymbuddy.domain.PlanCatalog
import com.tfassbender.gymbuddy.domain.PlanItem
import com.tfassbender.gymbuddy.domain.PlanItemSet
import com.tfassbender.gymbuddy.domain.PlanUpdateMode
import com.tfassbender.gymbuddy.domain.SetValues

/**
 * A small plan for trying the watch app without a paired phone. Offered only in debug builds while no
 * plans are synced; the next catalog from the phone replaces it (it has the oldest possible timestamp).
 */
object DemoCatalog {
    fun create(): PlanCatalog {
        val exercises = listOf(
            Exercise(id = "demo-leg-press", nameKey = "leg_press", type = ExerciseType.STRENGTH, defaultSettings = listOf(ExerciseSetting("Seat", "6"))),
            Exercise(id = "demo-butterfly", nameKey = "butterfly", type = ExerciseType.STRENGTH, defaultSettings = listOf(ExerciseSetting("Seat", "3"))),
            Exercise(id = "demo-plank", nameKey = "plank", type = ExerciseType.TIMED),
            Exercise(id = "demo-treadmill", nameKey = "treadmill", type = ExerciseType.CARDIO),
        )
        val plan = Plan(
            id = "demo-plan", name = "Demo plan", position = 0, restBetweenSetsSec = 30, restBetweenExercisesSec = 45,
            items = listOf(
                item("leg-press", 0, listOf(SetValues.Strength(60_000, 12), SetValues.Strength(65_000, 10), SetValues.Strength(65_000, 10)), "Seat position" to "6", "Back rest" to "2", "Foot position" to "high"),
                item("butterfly", 1, List(3) { SetValues.Strength(35_000, 10) }, "Seat" to "3"),
                item("plank", 2, List(2) { SetValues.Timed(45) }),
                item("treadmill", 3, listOf(SetValues.Cardio(600, speedKmh = 6.0, inclinePercent = 5.0))),
            ),
        )
        return PlanCatalog(exercises, listOf(plan), PlanUpdateMode.ASK, createdAt = 0)
    }

    private fun item(name: String, position: Int, targets: List<SetValues>, vararg settings: Pair<String, String>) = PlanItem(
        id = "demo-item-$name",
        exerciseId = "demo-$name",
        position = position,
        settings = settings.map { ExerciseSetting(it.first, it.second) },
        sets = targets.mapIndexed { i, target -> PlanItemSet("demo-set-$name-$i", i + 1, target) },
    )
}
