package com.tfassbender.gymbuddy.domain.workout

import com.tfassbender.gymbuddy.domain.Device
import com.tfassbender.gymbuddy.domain.ExerciseType
import com.tfassbender.gymbuddy.domain.JournalEntryPayload
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.ExercisePostponed
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.ExerciseSkipped
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.ExercisesReordered
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.SetCompleted
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.WorkoutStarted
import com.tfassbender.gymbuddy.domain.PlanUpdateMode
import com.tfassbender.gymbuddy.domain.SetValues.Strength
import com.tfassbender.gymbuddy.domain.WorkoutExerciseSnapshot
import com.tfassbender.gymbuddy.domain.WorkoutJournalEntry
import com.tfassbender.gymbuddy.domain.WorkoutSetSnapshot
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** "Machine taken" (do later), "Skip today" and "Do now". Every exercise has two sets: "a1", "a2", ... */
class PostponeTest {

    private val values = Strength(20_000, 12)

    private fun exercise(id: String) = WorkoutExerciseSnapshot(
        sessionExerciseId = id, planItemId = "pi-$id", exerciseId = "x-$id", customName = id, type = ExerciseType.STRENGTH,
        weightStepG = 2_500, sets = listOf(1, 2).map { WorkoutSetSnapshot("$id$it", "ps-$id$it", values) },
    )

    private fun workout(ids: String, vararg payloads: JournalEntryPayload): WorkoutState {
        val start = WorkoutStarted("p", "Plan", 90, 120, PlanUpdateMode.ASK, ids.map { exercise(it.toString()) })
        val entries = (listOf(start) + payloads).mapIndexed { i, p -> WorkoutJournalEntry("e$i".padStart(4, '0'), "s", Device.WATCH, i * 1000L, p) }
        return requireNotNull(WorkoutEngine.fold(entries))
    }

    private fun taken(id: String) = ExercisePostponed(id)
    private fun done(id: String) = arrayOf(SetCompleted("${id}1", values), SetCompleted("${id}2", values))
    private val WorkoutState.current get() = currentExercise?.sessionExerciseId
    private val WorkoutState.upcoming get() = upcomingExercises.joinToString("") { it.sessionExerciseId }

    @Test
    fun `a second taken machine leads to the third exercise, not back to the first`() {
        assertEquals("b", workout("abc", taken("a")).current)
        assertEquals("c", workout("abc", taken("a"), taken("b")).current)
    }

    @Test
    fun `after an exercise was done the first postponed one is proposed again`() {
        assertEquals("a", workout("abcd", taken("a"), taken("b"), *done("c")).current)
        assertEquals("b", workout("abcd", taken("a"), taken("b"), *done("c"), taken("a")).current)
    }

    @Test
    fun `one finished set does not bring the postponed exercise back`() {
        assertEquals("b", workout("abc", taken("a"), SetCompleted("b1", values)).current)
    }

    @Test
    fun `when all are taken the round starts again, every exercise in turn`() {
        val taps = mutableListOf<JournalEntryPayload>()
        val proposed = (1..7).map {
            val current = workout("abc", *taps.toTypedArray()).current!!
            taps += taken(current)
            current
        }
        assertEquals("abcabca", proposed.joinToString(""))
    }

    @Test
    fun `postponing the only open exercise changes nothing`() {
        val state = workout("ab", *done("a"), taken("b"))

        assertEquals("b", state.current)
        assertTrue(!state.canPostpone)
    }

    @Test
    fun `a started exercise can be postponed and keeps its done sets`() {
        val state = workout("ab", SetCompleted("a1", values), taken("a"))
        assertEquals("b", state.current)

        val back = workout("ab", SetCompleted("a1", values), taken("a"), *done("b"))
        assertEquals("a2", back.currentExercise?.currentSet?.setId)
    }

    @Test
    fun `postponing during a rest makes it the rest before another exercise`() {
        val state = workout("ab", SetCompleted("a1", values), taken("a"))

        assertEquals(Rest(1_000, 91_000, afterExercise = true), state.rest)
    }

    @Test
    fun `skipping for today is final and leaves postponed exercises postponed`() {
        val state = workout("abc", taken("a"), ExerciseSkipped("b"))
        assertEquals("c", state.current)
        assertEquals("a", state.upcoming)

        assertEquals("a", workout("abc", taken("a"), ExerciseSkipped("b"), *done("c")).current)
    }

    @Test
    fun `skipping the last exercise ends the rest`() {
        assertNull(workout("ab", *done("a"), ExerciseSkipped("b")).rest)
    }

    @Test
    fun `do now starts a postponed exercise right away`() {
        val before = workout("abc", taken("a"))
        val state = workout("abc", taken("a"), ExercisesReordered(before.orderDoNow("a")))

        assertEquals("a", state.current)
        assertEquals("bc", state.upcoming)
    }

    @Test
    fun `moving a postponed exercise down does not change the current one`() {
        val before = workout("abcd", taken("a"))
        assertEquals("acd", before.upcoming)

        val state = workout("abcd", taken("a"), ExercisesReordered(before.orderMovedDown("a")!!))

        assertEquals("b", state.current)
        assertEquals("cad", state.upcoming)
        assertNull(state.orderMovedDown("d"))
    }

    @Test
    fun `dragging changes the upcoming exercises, not the current one`() {
        val before = workout("abcd", taken("a"))
        val state = workout("abcd", taken("a"), ExercisesReordered(before.orderUpcoming(listOf("d", "a", "c"))))

        assertEquals("b", state.current)
        assertEquals("dac", state.upcoming)
    }

    @Test
    fun `an outdated drag order keeps the current exercise and all upcoming ones`() {
        // "b" became the current exercise during the drag, "d" was added.
        val before = workout("abcd", *done("a"))
        val state = workout("abcd", *done("a"), ExercisesReordered(before.orderUpcoming(listOf("c", "b"))))

        assertEquals("b", state.current)
        assertEquals("cd", state.upcoming)
    }

    @Test
    fun `save to plan is not asked while the exercise is only postponed`() {
        val heavier = SetCompleted("a1", Strength(22_500, 12))

        assertNull(PlanUpdates.pendingQuestion(workout("ab", heavier, taken("a"))))
        assertEquals("a", PlanUpdates.pendingQuestion(workout("ab", heavier, ExerciseSkipped("a")))?.sessionExerciseId)
    }
}
