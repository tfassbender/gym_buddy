package com.tfassbender.gymbuddy.domain

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource

class SerializationTest {

    @ParameterizedTest
    @MethodSource("allSetValues")
    fun `set values survive a JSON round trip`(values: SetValues) {
        val json = GymBuddyJson.encodeToString<SetValues>(values)

        assertEquals(values, GymBuddyJson.decodeFromString<SetValues>(json))
    }

    @Test
    fun `set values use the type names of the backup format`() {
        val json = GymBuddyJson.encodeToString<SetValues>(SetValues.Strength(weightG = 30_000, reps = 15))

        assertEquals("strength", GymBuddyJson.parseToJsonElement(json).jsonObject["type"]?.jsonPrimitive?.content)
    }

    @ParameterizedTest
    @MethodSource("allPayloads")
    fun `journal entries survive a JSON round trip`(payload: JournalEntryPayload) {
        val entry = WorkoutJournalEntry(
            id = "e1", sessionId = "s1", device = Device.WATCH, timestamp = 1_765_400_000_000, payload = payload,
        )

        val json = GymBuddyJson.encodeToString(entry)

        assertEquals(entry, GymBuddyJson.decodeFromString<WorkoutJournalEntry>(json))
    }

    @Test
    fun `unknown fields from newer app versions are ignored`() {
        val json = """{"type":"strength","weightG":1000,"reps":5,"addedLater":true}"""

        assertEquals(SetValues.Strength(1_000, 5), GymBuddyJson.decodeFromString<SetValues>(json))
    }

    @Test
    fun `backup survives a JSON round trip`() {
        val backup = Backup(
            exportedAt = 1_765_400_000_000,
            exercises = listOf(
                Exercise(id = "x1", customName = "Leg press", type = ExerciseType.STRENGTH,
                    defaultSettings = listOf(ExerciseSetting("Seat position", "6"))),
            ),
            plans = listOf(
                Plan(id = "p1", name = "Plan A", position = 0, items = listOf(
                    PlanItem(id = "i1", exerciseId = "x1", position = 0,
                        sets = listOf(PlanItemSet("ps1", 1, SetValues.Strength(30_000, 15)))),
                )),
            ),
            sessions = listOf(
                Session(id = "s1", planId = "p1", planName = "Plan A", startedOn = Device.PHONE,
                    startedAt = 1, endedAt = 2, exercises = listOf(
                        SessionExercise(id = "se1", exerciseId = "x1", planItemId = "i1", position = 0, sets = listOf(
                            SetLog(id = "sl1", planItemSetId = "ps1", setNumber = 1,
                                target = SetValues.Strength(30_000, 15), actual = SetValues.Strength(32_500, 12)),
                        )),
                    )),
            ),
        )

        val json = GymBuddyJson.encodeToString(backup)

        assertEquals(backup, GymBuddyJson.decodeFromString<Backup>(json))
    }

    companion object {
        @JvmStatic
        fun allSetValues(): List<SetValues> = listOf(
            SetValues.Strength(weightG = 32_500, reps = 10),
            SetValues.Timed(durationSec = 60),
            SetValues.Cardio(durationSec = 1_200, speedKmh = 6.5, inclinePercent = 8.0, distanceM = 2_000),
            SetValues.Cardio(durationSec = 600),
        )

        @JvmStatic
        fun allPayloads(): List<JournalEntryPayload> {
            val snapshot = WorkoutExerciseSnapshot(
                sessionExerciseId = "se1", planItemId = "i1", exerciseId = "x1", nameKey = "exercise_butterfly",
                type = ExerciseType.STRENGTH, weightStepG = 2_500,
                settings = listOf(ExerciseSetting("Seat", "3")),
                sets = listOf(WorkoutSetSnapshot("set1", "ps1", SetValues.Strength(35_000, 10))),
            )
            return listOf(
                JournalEntryPayload.WorkoutStarted("p1", "Plan A", 90, 120, PlanUpdateMode.ASK, listOf(snapshot)),
                JournalEntryPayload.SetValuesChanged("set1", SetValues.Strength(37_500, 10)),
                JournalEntryPayload.SetCompleted("set1", SetValues.Strength(37_500, 10), heartRate = 120),
                JournalEntryPayload.SetAdded("se1", "set2", SetValues.Strength(37_500, 10)),
                JournalEntryPayload.SetRemoved("set2"),
                JournalEntryPayload.ExerciseAdded(snapshot.copy(sessionExerciseId = "se2", planItemId = null), 1),
                JournalEntryPayload.RestExtended(30),
                JournalEntryPayload.RestSkipped,
                JournalEntryPayload.ExerciseSkipped("se1"),
                JournalEntryPayload.ExercisesReordered(listOf("se2", "se1")),
                JournalEntryPayload.WorkoutPaused,
                JournalEntryPayload.WorkoutResumed,
                JournalEntryPayload.WorkoutEnded(auto = true),
                JournalEntryPayload.PlanUpdateDecided("se1", apply = true, auto = false),
                JournalEntryPayload.WorkoutDiscarded,
            )
        }
    }
}
