package com.tfassbender.gymbuddy.domain.workout

import com.tfassbender.gymbuddy.domain.AppSettings
import com.tfassbender.gymbuddy.domain.Device
import com.tfassbender.gymbuddy.domain.Exercise
import com.tfassbender.gymbuddy.domain.ExerciseSetting
import com.tfassbender.gymbuddy.domain.ExerciseType
import com.tfassbender.gymbuddy.domain.IdGenerator
import com.tfassbender.gymbuddy.domain.JournalEntryPayload
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.SetCompleted
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.WorkoutEnded
import com.tfassbender.gymbuddy.domain.Plan
import com.tfassbender.gymbuddy.domain.PlanItem
import com.tfassbender.gymbuddy.domain.PlanItemSet
import com.tfassbender.gymbuddy.domain.SetValues
import com.tfassbender.gymbuddy.domain.WorkoutJournalEntry
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class WorkoutStarterAndSessionTest {

    private fun sequentialIds(): IdGenerator {
        var next = 0
        return IdGenerator { "id${++next}" }
    }

    private val legPress = Exercise(id = "x1", nameKey = "leg_press", type = ExerciseType.STRENGTH, weightStepG = 5_000)
    private val plan = Plan(
        id = "p1", name = "Plan A", position = 0, restBetweenSetsSec = 60, restBetweenExercisesSec = 0,
        items = listOf(
            PlanItem(
                id = "i1", exerciseId = "x1", position = 0, settings = listOf(ExerciseSetting("Seat", "6")), note = "slow",
                sets = listOf(PlanItemSet("s1", 1, SetValues.Strength(30_000, 15)), PlanItemSet("s2", 2, SetValues.Strength(40_000, 12))),
            ),
            PlanItem(id = "i2", exerciseId = "unknown", position = 1),
        ),
    )

    @Test
    fun `the start snapshot copies the plan with new ids and skips unknown exercises`() {
        val started = WorkoutStarter.fromPlan(plan, mapOf("x1" to legPress), AppSettings(), sequentialIds())

        assertEquals(60, started.restBetweenSetsSec)
        val exercise = started.exercises.single()
        assertEquals("id1", exercise.sessionExerciseId)
        assertEquals(listOf("id2", "id3"), exercise.sets.map { it.setId })
        assertEquals(listOf("s1", "s2"), exercise.sets.map { it.planItemSetId })
        assertEquals(5_000, exercise.weightStepG)
        assertEquals("slow", exercise.note)
    }

    @Test
    fun `an added exercise starts with the last used weight`() {
        val added = WorkoutStarter.addExercise(legPress, 3, AppSettings(defaultSets = 2, defaultReps = 10), 50_000, sequentialIds())

        assertEquals(3, added.position)
        assertEquals(List(2) { SetValues.Strength(50_000, 10) }, added.exercise.sets.map { it.target })
    }

    @Test
    fun `an ended workout becomes a session with target and actual per set`() {
        val start = WorkoutStarter.fromPlan(plan, mapOf("x1" to legPress), AppSettings(), sequentialIds())
        val journal = listOf(
            WorkoutJournalEntry("a", "w1", Device.PHONE, 1_000, start),
            WorkoutJournalEntry("b", "w1", Device.PHONE, 2_000, JournalEntryPayload.SetValuesChanged("id2", SetValues.Strength(32_500, 15))),
            WorkoutJournalEntry("c", "w1", Device.PHONE, 3_000, SetCompleted("id2", SetValues.Strength(32_500, 15))),
            WorkoutJournalEntry("d", "w1", Device.PHONE, 9_000, WorkoutEnded()),
        )
        val state = requireNotNull(WorkoutEngine.fold(journal))

        val session = requireNotNull(SessionBuilder.build(state))

        assertEquals(1_000, session.startedAt)
        assertEquals(9_000, session.endedAt)
        val sets = session.exercises.single().sets
        assertEquals(SetValues.Strength(30_000, 15), sets[0].target)
        assertEquals(SetValues.Strength(32_500, 15), sets[0].actual)
        assertNull(sets[1].actual)
        assertEquals(WorkoutSummary(durationMs = 8_000, setsDone = 1, setsTotal = 2, volumeKg = 487.5), WorkoutSummary.of(state, 99_000))
    }

    @Test
    fun `a running workout has no session yet`() {
        val start = WorkoutStarter.freeWorkout(AppSettings())
        val state = requireNotNull(WorkoutEngine.fold(listOf(WorkoutJournalEntry("a", "w1", Device.PHONE, 0, start))))

        assertNull(SessionBuilder.build(state))
    }
}
