package com.tfassbender.gymbuddy.domain.workout

import com.tfassbender.gymbuddy.domain.AppSettings
import com.tfassbender.gymbuddy.domain.Device
import com.tfassbender.gymbuddy.domain.Exercise
import com.tfassbender.gymbuddy.domain.ExerciseType
import com.tfassbender.gymbuddy.domain.IdGenerator
import com.tfassbender.gymbuddy.domain.JournalEntryPayload
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.PlanUpdateDecided
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.SetAdded
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.SetCompleted
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.SetRemoved
import com.tfassbender.gymbuddy.domain.Plan
import com.tfassbender.gymbuddy.domain.PlanItem
import com.tfassbender.gymbuddy.domain.PlanItemSet
import com.tfassbender.gymbuddy.domain.PlanUpdateMode
import com.tfassbender.gymbuddy.domain.SetValues.Strength
import com.tfassbender.gymbuddy.domain.WorkoutJournalEntry
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PlanUpdatesTest {

    private val legPress = Exercise(id = "x1", nameKey = "leg_press", type = ExerciseType.STRENGTH)
    private val curl = Exercise(id = "x2", nameKey = "dumbbell_curl", type = ExerciseType.STRENGTH)
    private val plan = Plan(
        id = "p1", name = "A", position = 0, items = listOf(
            PlanItem("i1", "x1", 0, sets = listOf(PlanItemSet("ps1", 1, Strength(30_000, 10)), PlanItemSet("ps2", 2, Strength(30_000, 10)))),
            PlanItem("i2", "x2", 1, sets = listOf(PlanItemSet("ps3", 1, Strength(10_000, 12)))),
        ),
    )

    private fun sequentialIds(prefix: String): IdGenerator {
        var next = 0
        return IdGenerator { "$prefix${++next}" }
    }

    /** A workout of [plan] with [mode]; set ids: w1 = leg press, w2/w3 its sets, w4 = curl, w5 its set. */
    private fun workout(mode: PlanUpdateMode, vararg payloads: JournalEntryPayload): WorkoutState {
        val start = WorkoutStarter.fromPlan(plan, mapOf("x1" to legPress, "x2" to curl), AppSettings(planUpdateMode = mode), sequentialIds("w"))
        val entries = (listOf(start) + payloads).mapIndexed { i, p -> WorkoutJournalEntry("e$i".padStart(4, '0'), "s", Device.PHONE, i * 1000L, p) }
        return requireNotNull(WorkoutEngine.fold(entries))
    }

    private val heavier = SetCompleted("w2", Strength(32_500, 10))

    @Test
    fun `a done set with other values is a change`() {
        val state = workout(PlanUpdateMode.ASK, heavier)

        assertEquals(listOf(PlanChange.ChangedValues(1, Strength(30_000, 10), Strength(32_500, 10))), PlanUpdates.changes(state.exercise("w1")!!))
    }

    @Test
    fun `the question comes when the exercise is left, and only once`() {
        val inExercise = workout(PlanUpdateMode.ASK, heavier)
        assertNull(PlanUpdates.pendingQuestion(inExercise))

        val left = workout(PlanUpdateMode.ASK, heavier, SetCompleted("w3", Strength(30_000, 10)))
        assertEquals("w1", PlanUpdates.pendingQuestion(left)?.sessionExerciseId)

        val answered = workout(PlanUpdateMode.ASK, heavier, SetCompleted("w3", Strength(30_000, 10)), PlanUpdateDecided("w1", apply = false))
        assertNull(PlanUpdates.pendingQuestion(answered))
    }

    @Test
    fun `no question in always and never mode`() {
        assertNull(PlanUpdates.pendingQuestion(workout(PlanUpdateMode.ALWAYS, heavier, SetCompleted("w3", Strength(30_000, 10)))))
        assertTrue(PlanUpdates.undecided(workout(PlanUpdateMode.NEVER, heavier)).isEmpty())
    }

    @Test
    fun `accepted changes become the new targets, added and removed sets included`() {
        val state = workout(
            PlanUpdateMode.ASK,
            heavier,
            SetRemoved("w3"),
            SetAdded("w1", "extra", Strength(32_500, 10)),
            SetCompleted("extra", Strength(32_500, 8)),
            PlanUpdateDecided("w1", apply = true),
        )

        val updated = PlanUpdates.apply(plan, state, sequentialIds("n"))

        assertEquals(
            listOf(PlanItemSet("ps1", 1, Strength(32_500, 10)), PlanItemSet("n1", 2, Strength(32_500, 8))),
            updated.items[0].sets,
        )
        assertEquals(plan.items[1], updated.items[1])
    }

    @Test
    fun `declined or unanswered changes leave the plan as it is`() {
        assertEquals(plan, PlanUpdates.apply(plan, workout(PlanUpdateMode.ASK, heavier), sequentialIds("n")))
        assertEquals(plan, PlanUpdates.apply(plan, workout(PlanUpdateMode.ASK, heavier, PlanUpdateDecided("w1", apply = false)), sequentialIds("n")))
        assertEquals(plan, PlanUpdates.apply(plan, workout(PlanUpdateMode.NEVER, heavier), sequentialIds("n")))
    }

    @Test
    fun `always mode applies every change, including added exercises`() {
        val added = WorkoutStarter.addExercise(legPress, 2, AppSettings(defaultSets = 1), 50_000, sequentialIds("a"))
        val state = workout(PlanUpdateMode.ALWAYS, heavier, added, SetCompleted(added.exercise.sets[0].setId, Strength(50_000, 12)))

        val updated = PlanUpdates.apply(plan, state, sequentialIds("n"))

        assertEquals(Strength(32_500, 10), updated.items[0].sets[0].target)
        assertEquals(3, updated.items.size)
        assertEquals(listOf(Strength(50_000, 12)), updated.items[2].sets.map { it.target })
    }
}
