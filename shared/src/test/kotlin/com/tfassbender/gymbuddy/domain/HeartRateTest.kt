package com.tfassbender.gymbuddy.domain

import com.tfassbender.gymbuddy.domain.JournalEntryPayload.HeartRateRecorded
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.WorkoutEnded
import com.tfassbender.gymbuddy.domain.workout.SessionBuilder
import com.tfassbender.gymbuddy.domain.workout.WorkoutEngine
import com.tfassbender.gymbuddy.domain.workout.WorkoutStarter
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HeartRateTest {

    private fun entry(sec: Int, payload: JournalEntryPayload) = WorkoutJournalEntry("e$sec", "s", Device.WATCH, sec * 1000L, payload)
    private val start = entry(0, WorkoutStarter.freeWorkout(AppSettings()))

    @Test
    fun `readings are averaged per interval and the newest interval waits`() {
        val buffer = HeartRateBuffer()
        listOf(0L to 100, 1_000L to 110, 5_000L to 120, 10_000L to 130).forEach { (time, bpm) -> buffer.add(time, bpm) }

        assertEquals(listOf(HeartRateSample(0, 105), HeartRateSample(5_000, 120)), buffer.drain())
        assertTrue(buffer.drain().isEmpty())
        assertEquals(listOf(HeartRateSample(10_000, 130)), buffer.drain(all = true))
    }

    @Test
    fun `the session gets the samples by time with their average`() {
        val state = WorkoutEngine.fold(
            listOf(
                start,
                entry(20, HeartRateRecorded(listOf(HeartRateSample(10_000, 120), HeartRateSample(5_000, 100)))),
                entry(30, WorkoutEnded()),
                // Arrives after the end, and the last reading is from after the workout.
                entry(31, HeartRateRecorded(listOf(HeartRateSample(25_000, 140), HeartRateSample(35_000, 90)))),
            ),
        )!!

        val session = SessionBuilder.build(state)!!

        assertEquals(listOf(5_000L, 10_000L, 25_000L), session.heartRateSamples.map { it.time })
        assertEquals(120, session.avgHeartRate)
        assertEquals(HeartRateStats(120, 100, 140), HeartRateStats.of(session.heartRateSamples))
    }

    @Test
    fun `readings do not keep a forgotten workout alive`() {
        val state = WorkoutEngine.fold(listOf(start, entry(7_200, HeartRateRecorded(listOf(HeartRateSample(7_200_000, 70))))))!!

        assertNotNull(WorkoutEngine.autoEndEntry(state, now = Defaults.AUTO_END_AFTER_MS, "end", Device.WATCH))
    }

    @Test
    fun `a workout without a watch has no heart rate`() {
        val session = SessionBuilder.build(WorkoutEngine.fold(listOf(start, entry(30, WorkoutEnded())))!!)!!

        assertNull(session.avgHeartRate)
        assertNull(HeartRateStats.of(session.heartRateSamples))
    }

    @Test
    fun `a workout started by an older app version can still be read`() {
        val json = """{"type":"WorkoutStarted","restBetweenSetsSec":90,"restBetweenExercisesSec":120,"planUpdateMode":"ASK","exercises":[]}"""

        val payload = GymBuddyJson.decodeFromString(JournalEntryPayload.serializer(), json)

        assertNull((payload as JournalEntryPayload.WorkoutStarted).increaseTarget)
    }
}
