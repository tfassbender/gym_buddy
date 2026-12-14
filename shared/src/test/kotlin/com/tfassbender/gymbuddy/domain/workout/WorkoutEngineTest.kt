package com.tfassbender.gymbuddy.domain.workout

import com.tfassbender.gymbuddy.domain.Device
import com.tfassbender.gymbuddy.domain.ExerciseType
import com.tfassbender.gymbuddy.domain.JournalEntryPayload
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.ExerciseAdded
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.ExerciseSkipped
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.ExercisesReordered
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.RestExtended
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.RestSkipped
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.SetAdded
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.SetCompleted
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.SetRemoved
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.SetValuesChanged
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.WorkoutEnded
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.WorkoutPaused
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.WorkoutResumed
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.WorkoutStarted
import com.tfassbender.gymbuddy.domain.PlanUpdateMode
import com.tfassbender.gymbuddy.domain.SetValues.Strength
import com.tfassbender.gymbuddy.domain.WorkoutExerciseSnapshot
import com.tfassbender.gymbuddy.domain.WorkoutJournalEntry
import com.tfassbender.gymbuddy.domain.WorkoutSetSnapshot
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

class WorkoutEngineTest {

    private var nextId = 0

    /** Journal entry at [sec] seconds after the start. */
    private fun entry(sec: Int, payload: JournalEntryPayload, device: Device = Device.WATCH) =
        WorkoutJournalEntry("e${++nextId}".padStart(4, '0'), "w1", device, sec * 1000L, payload)

    private fun exercise(id: String, vararg sets: Strength, restSets: Int? = null, restAfter: Int? = null) =
        WorkoutExerciseSnapshot(
            sessionExerciseId = id, planItemId = "pi-$id", exerciseId = "x-$id", customName = id,
            type = ExerciseType.STRENGTH, weightStepG = 2_500,
            restBetweenSetsSec = restSets, restAfterExerciseSec = restAfter,
            sets = sets.mapIndexed { i, target -> WorkoutSetSnapshot("$id-s${i + 1}", "ps-$id-${i + 1}", target) },
        )

    private val butterfly = exercise("bf", Strength(35_000, 10), Strength(35_000, 10), Strength(35_000, 10))
    private val curl = exercise("curl", Strength(20_000, 12))

    private fun start(vararg exercises: WorkoutExerciseSnapshot) =
        entry(0, WorkoutStarted("p1", "Plan A", 90, 120, PlanUpdateMode.ASK, exercises.toList()))

    private fun fold(vararg entries: WorkoutJournalEntry): WorkoutState = requireNotNull(WorkoutEngine.fold(entries.toList()))

    private fun WorkoutState.planned(exerciseId: String) = exercise(exerciseId)!!.sets.map { it.planned }

    @Test
    fun `the start snapshot defines the exercises and the first set is current`() {
        val state = fold(start(butterfly, curl))

        assertEquals("bf", state.currentExercise?.sessionExerciseId)
        assertEquals("bf-s1", state.currentExercise?.currentSet?.setId)
        assertEquals(listOf("curl"), state.upcomingExercises.map { it.sessionExerciseId })
    }

    @Test
    fun `no state without a start entry`() {
        assertNull(WorkoutEngine.fold(listOf(entry(5, RestSkipped))))
    }

    @Nested
    inner class PlusMinusRule {

        @Test
        fun `equal following sets get the new value`() {
            val state = fold(start(butterfly), entry(10, SetValuesChanged("bf-s1", Strength(37_500, 10))))

            assertEquals(List(3) { Strength(37_500, 10) }, state.planned("bf"))
        }

        @Test
        fun `a pyramid keeps the other sets`() {
            val pyramid = exercise("py", Strength(30_000, 10), Strength(40_000, 10), Strength(45_000, 10))

            val state = fold(start(pyramid), entry(10, SetValuesChanged("py-s1", Strength(32_500, 10))))

            assertEquals(listOf(Strength(32_500, 10), Strength(40_000, 10), Strength(45_000, 10)), state.planned("py"))
        }

        @Test
        fun `done sets stay and each field is compared on its own`() {
            val state = fold(
                start(butterfly),
                entry(10, SetCompleted("bf-s1", Strength(35_000, 10))),
                entry(20, SetValuesChanged("bf-s2", Strength(35_000, 8))),
            )

            assertEquals(listOf(Strength(35_000, 10), Strength(35_000, 8), Strength(35_000, 8)), state.planned("bf"))
            assertEquals(Strength(35_000, 10), state.exercise("bf")!!.sets[0].actual)
        }

        @Test
        fun `the target from the start is never changed`() {
            val state = fold(start(butterfly), entry(10, SetValuesChanged("bf-s1", Strength(37_500, 10))))

            assertEquals(Strength(35_000, 10), state.exercise("bf")!!.sets[0].target)
        }
    }

    @Nested
    inner class RestTimer {

        @Test
        fun `rest between sets starts when a set is done`() {
            val state = fold(start(butterfly), entry(60, SetCompleted("bf-s1", Strength(35_000, 10))))

            assertEquals(Rest(60_000, 150_000, afterExercise = false), state.rest)
            assertEquals("bf-s2", state.currentExercise?.currentSet?.setId)
        }

        @Test
        fun `after the last set of an exercise the rest between exercises follows`() {
            val state = fold(start(curl, butterfly), entry(60, SetCompleted("curl-s1", Strength(20_000, 12))))

            assertEquals(Rest(60_000, 180_000, afterExercise = true), state.rest)
            assertEquals("bf", state.currentExercise?.sessionExerciseId)
        }

        @Test
        fun `overrides of the exercise win and the last set of the workout has no rest`() {
            val custom = exercise("c", Strength(10_000, 10), Strength(10_000, 10), restSets = 30)

            val state = fold(start(custom), entry(10, SetCompleted("c-s1", Strength(10_000, 10))))
            assertEquals(40_000, state.rest?.endsAt)

            val done = fold(start(custom), entry(10, SetCompleted("c-s1", Strength(10_000, 10))), entry(50, SetCompleted("c-s2", Strength(10_000, 10))))
            assertNull(done.rest)
            assertTrue(done.allDone)
        }

        @Test
        fun `rest can be extended and skipped`() {
            val completed = entry(60, SetCompleted("bf-s1", Strength(35_000, 10)))

            assertEquals(180_000, fold(start(butterfly), completed, entry(70, RestExtended(30))).rest?.endsAt)
            assertNull(fold(start(butterfly), completed, entry(70, RestSkipped)).rest)
        }

        @Test
        fun `a pause moves the end of the rest and does not count as training time`() {
            val state = fold(
                start(butterfly),
                entry(60, SetCompleted("bf-s1", Strength(35_000, 10))),
                entry(100, WorkoutPaused),
                entry(160, WorkoutResumed),
            )

            assertEquals(210_000, state.rest?.endsAt)
            assertEquals(140_000, state.activeDurationMs(now = 200_000))
        }
    }

    @Nested
    inner class Changes {

        @Test
        fun `sets can be added and only open sets removed`() {
            val state = fold(
                start(curl),
                entry(10, SetCompleted("curl-s1", Strength(20_000, 12))),
                entry(20, SetAdded("curl", "curl-new", Strength(20_000, 12))),
                entry(30, SetRemoved("curl-s1")),
            )

            assertEquals(listOf("curl-s1", "curl-new"), state.exercise("curl")!!.sets.map { it.setId })
            assertEquals("curl-new", state.currentExercise?.currentSet?.setId)
        }

        @Test
        fun `exercises can be added, skipped and reordered`() {
            val plank = exercise("pl", Strength(0, 1))
            val state = fold(
                start(butterfly, curl),
                entry(10, ExerciseAdded(plank, position = 1)),
                entry(20, ExercisesReordered(listOf("curl", "pl", "bf"))),
                entry(30, ExerciseSkipped("curl")),
            )

            assertEquals(listOf("curl", "pl", "bf"), state.exercises.map { it.sessionExerciseId })
            assertEquals("pl", state.currentExercise?.sessionExerciseId)
        }
    }

    @Nested
    inner class Journal {

        @Test
        fun `arrival order and duplicates do not change the state`() {
            val entries = listOf(
                start(butterfly),
                entry(10, SetValuesChanged("bf-s1", Strength(37_500, 10)), Device.PHONE),
                entry(60, SetCompleted("bf-s1", Strength(37_500, 10))),
                entry(70, RestSkipped, Device.PHONE),
            )

            val inOrder = WorkoutEngine.fold(entries)
            val shuffled = WorkoutEngine.fold(entries.reversed() + entries[1])

            assertEquals(inOrder, shuffled)
        }

        @Test
        fun `an entry before the start (clock difference between devices) still counts`() {
            val completed = WorkoutJournalEntry("aaaa", "w1", Device.PHONE, -2_000, SetCompleted("bf-s1", Strength(35_000, 10)))

            val state = fold(start(butterfly), completed)

            assertEquals(1, state.exercise("bf")!!.doneSetCount)
        }

        @Test
        fun `entries after the end are ignored`() {
            val state = fold(start(butterfly), entry(30, WorkoutEnded()), entry(40, SetCompleted("bf-s1", Strength(35_000, 10))))

            assertEquals(30_000, state.endedAt)
            assertEquals(0, state.exercise("bf")!!.doneSetCount)
        }

        @Test
        fun `a forgotten workout is ended right after its last entry`() {
            val state = fold(start(butterfly), entry(60, SetCompleted("bf-s1", Strength(35_000, 10))))

            assertNull(WorkoutEngine.autoEndEntry(state, now = 60_000 + 3 * 3_600_000L - 1, "end", Device.PHONE))

            val end = WorkoutEngine.autoEndEntry(state, now = 60_000 + 3 * 3_600_000L, "end", Device.PHONE)
            assertEquals(60_001, end?.timestamp)
            assertEquals(WorkoutEnded(auto = true), end?.payload)
        }
    }
}
