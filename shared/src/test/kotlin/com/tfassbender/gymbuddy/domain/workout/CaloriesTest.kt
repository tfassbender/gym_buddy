package com.tfassbender.gymbuddy.domain.workout

import com.tfassbender.gymbuddy.domain.BodyData
import com.tfassbender.gymbuddy.domain.BodyDataInput
import com.tfassbender.gymbuddy.domain.BodyField
import com.tfassbender.gymbuddy.domain.Device
import com.tfassbender.gymbuddy.domain.ExerciseType
import com.tfassbender.gymbuddy.domain.HeartRateSample
import com.tfassbender.gymbuddy.domain.JournalEntryPayload
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.HeartRateRecorded
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.SetCompleted
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.WorkoutEnded
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.WorkoutPaused
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.WorkoutResumed
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.WorkoutStarted
import com.tfassbender.gymbuddy.domain.PlanUpdateMode
import com.tfassbender.gymbuddy.domain.Session
import com.tfassbender.gymbuddy.domain.SetValues
import com.tfassbender.gymbuddy.domain.SetValues.Cardio
import com.tfassbender.gymbuddy.domain.SetValues.Strength
import com.tfassbender.gymbuddy.domain.SetValues.Timed
import com.tfassbender.gymbuddy.domain.Sex
import com.tfassbender.gymbuddy.domain.WorkoutExerciseSnapshot
import com.tfassbender.gymbuddy.domain.WorkoutJournalEntry
import com.tfassbender.gymbuddy.domain.WorkoutSetSnapshot
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CaloriesTest {
    private val body = BodyData(weightG = 80_000, heightCm = 180, birthYear = 1991, sex = Sex.MALE)
    private val strength = Strength(50_000, 10)

    private fun kcal(values: SetValues, nameKey: String? = null, effort: Double = 0.0) = Calories.activeKcal(values, nameKey, 80_000, effort)

    @Test
    fun `twenty strength sets burn 133 active kcal at 80 kg`() {
        assertEquals(133.3, 20 * kcal(strength), 0.1)
        assertEquals(kcal(strength), kcal(Strength(100_000, 5)))
    }

    @Test
    fun `cardio counts its duration without the resting part`() {
        // (5.0 - 1) MET x 80 kg x 0.5 h, and 9.0 MET with full effort.
        assertEquals(160.0, kcal(Cardio(1800), "cross_trainer"), 0.01)
        assertEquals(320.0, kcal(Cardio(1800), "cross_trainer", effort = 1.0), 0.01)
        assertEquals(160.0, kcal(Cardio(1800), nameKey = null), 0.01)
    }

    @Test
    fun `treadmill depends on speed and incline`() {
        val hour = 3600
        assertEquals(3.8 * 80, kcal(Cardio(hour, speedKmh = 6.0), "treadmill"), 0.01)
        // 100 m/min x 8 % x 1.8 / 3.5 = 4.11 MET more.
        assertEquals((3.8 + 4.114) * 80, kcal(Cardio(hour, speedKmh = 6.0, inclinePercent = 8.0), "treadmill"), 0.1)
        assertEquals(kcal(Cardio(hour, speedKmh = 6.0), "treadmill"), kcal(Cardio(hour, distanceM = 6_000), "treadmill"), 0.01)
        assertEquals(1.3 * 80, kcal(Cardio(hour, speedKmh = 0.5), "treadmill"), 0.01)
        assertEquals(13.8 * 80, kcal(Cardio(hour, speedKmh = 25.0), "treadmill"), 0.01)
        assertTrue(kcal(Cardio(hour), "treadmill") > 0)
    }

    @Test
    fun `a long plank counts longer than a short one`() {
        assertEquals(kcal(Timed(30)), kcal(Timed(60)))
        assertEquals(2 * kcal(Timed(60)), kcal(Timed(240)), 0.01)
    }

    @Test
    fun `effort follows the heart rate`() {
        fun effort(bpm: Int, age: Int? = 40) = Calories.effort(listOf(HeartRateSample(0, bpm)), age) // maximum 180
        assertEquals(0.0, effort(80))
        assertEquals(1.0, effort(170))
        assertEquals(0.5, effort(122), 0.01)
        assertEquals(0.0, effort(170, age = null))
        assertEquals(0.0, Calories.effort(emptyList(), 40))
    }

    @Test
    fun `resting kcal use all body data, or only the weight`() {
        assertEquals(73.1, Calories.restingKcal(body, 35, 60.0)!!, 0.1)
        assertEquals(80.0, Calories.restingKcal(body.copy(sex = null), 35, 60.0)!!, 0.01)
        assertEquals(80.0, Calories.restingKcal(body, null, 60.0)!!, 0.01)
        assertNull(Calories.restingKcal(body.copy(weightG = null), 35, 60.0))
    }

    // --- Whole workouts ---

    private val startedAt = LocalDateTime.of(2026, 6, 1, 18, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun exercise(id: String, exerciseId: String, type: ExerciseType, nameKey: String, values: SetValues, sets: Int) = WorkoutExerciseSnapshot(
        sessionExerciseId = id, planItemId = null, exerciseId = exerciseId, nameKey = nameKey, type = type,
        weightStepG = 2_500, sets = (1..sets).map { WorkoutSetSnapshot("$id$it", null, values) },
    )

    private val cardio = Cardio(600)

    /** Leg press (3 sets), cross trainer, leg press again (1 set); entries at the given minutes. */
    private fun session(body: BodyData, vararg entries: Pair<Int, JournalEntryPayload>): Session {
        val exercises = listOf(
            exercise("a", "x1", ExerciseType.STRENGTH, "leg_press", strength, 3),
            exercise("b", "x2", ExerciseType.CARDIO, "cross_trainer", cardio, 1),
            exercise("c", "x1", ExerciseType.STRENGTH, "leg_press", strength, 1),
        )
        val all = listOf(0 to WorkoutStarted("p", "Plan", 90, 120, PlanUpdateMode.ASK, exercises)) + entries
        val journal = all.mapIndexed { i, (minute, payload) ->
            WorkoutJournalEntry("e$i".padStart(4, '0'), "s", Device.PHONE, startedAt + minute * 60_000L, payload)
        }
        return SessionBuilder.build(WorkoutEngine.fold(journal)!!, body)!!
    }

    @Test
    fun `long breaks only add resting calories`() {
        val short = CalorieSummary.of(session(body, 3 to SetCompleted("a1", strength), 6 to SetCompleted("a2", strength), 30 to WorkoutEnded()))!!
        val long = CalorieSummary.of(session(body, 3 to SetCompleted("a1", strength), 50 to SetCompleted("a2", strength), 60 to WorkoutEnded()))!!

        assertEquals(short.activeKcal, long.activeKcal)
        assertEquals(37, short.restingKcal)
        assertEquals(73, long.restingKcal)
        assertEquals(long.activeKcal + 73, long.totalKcal)
    }

    @Test
    fun `pauses do not count`() {
        val session = session(body, 10 to WorkoutPaused, 40 to WorkoutResumed, 60 to WorkoutEnded())
        assertEquals(36.6, session.restingKcal!!, 0.1)
    }

    @Test
    fun `calories are split by exercise, the most first`() {
        val session = session(
            body, 3 to SetCompleted("a1", strength), 20 to SetCompleted("b1", cardio), 25 to SetCompleted("c1", strength), 30 to WorkoutEnded(),
        )
        val summary = CalorieSummary.of(session)!!

        assertEquals(listOf("x2", "x1"), summary.exercises.map { it.exerciseId })
        assertEquals(listOf(1, 2), summary.exercises.map { it.setsDone })
        assertEquals(53.3, summary.exercises[0].activeKcal, 0.1)
        assertEquals(13.3, summary.exercises[1].activeKcal, 0.1)
        assertEquals(80_000, session.bodyWeightG)
        assertNull(session.exercises[0].sets[1].activeKcal)
    }

    @Test
    fun `only the heart rate during cardio counts`() {
        fun kcal(minute: Int): Double {
            val samples = HeartRateRecorded(listOf(HeartRateSample(startedAt + minute * 60_000L, 180)))
            return session(body, 20 to SetCompleted("b1", cardio), 29 to samples, 30 to WorkoutEnded()).exercises[1].sets[0].activeKcal!!
        }
        assertEquals(53.3, kcal(minute = 5), 0.1)
        assertEquals(106.7, kcal(minute = 15), 0.1)
    }

    @Test
    fun `without a weight there is no estimate`() {
        val session = session(BodyData(heightCm = 180), 3 to SetCompleted("a1", strength), 30 to WorkoutEnded())
        assertNull(CalorieSummary.of(session))
        assertNull(session.exercises[0].sets[0].activeKcal)
    }

    @Test
    fun `typed body data is checked`() {
        fun typed(field: BodyField, text: String) = BodyDataInput.apply(body, field, text, currentYear = 2026)
        assertEquals(72_500, typed(BodyField.WEIGHT, " 72,5 ")?.weightG)
        assertNull(typed(BodyField.WEIGHT, "7"))
        assertNull(typed(BodyField.HEIGHT, "1.80"))
        assertEquals(175, typed(BodyField.HEIGHT, "175")?.heightCm)
        assertNull(typed(BodyField.BIRTH_YEAR, "35"))
        assertEquals(body.copy(birthYear = null), typed(BodyField.BIRTH_YEAR, ""))
    }
}
