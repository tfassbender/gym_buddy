package com.tfassbender.gymbuddy.domain.sync

import com.tfassbender.gymbuddy.domain.Device
import com.tfassbender.gymbuddy.domain.Exercise
import com.tfassbender.gymbuddy.domain.ExerciseType
import com.tfassbender.gymbuddy.domain.JournalEntryPayload
import com.tfassbender.gymbuddy.domain.PlanCatalog
import com.tfassbender.gymbuddy.domain.PlanUpdateMode
import com.tfassbender.gymbuddy.domain.SetValues
import com.tfassbender.gymbuddy.domain.WorkoutJournalEntry
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SyncProtocolTest {

    @Test
    fun `paths identify journal entries and finished sessions`() {
        assertEquals("/journal/s1/e1", SyncProtocol.journalPath("s1", "e1"))
        assertTrue(SyncProtocol.isJournalPath("/journal/s1/e1"))
        assertFalse(SyncProtocol.isJournalPath("/catalog"))
        assertEquals("s1", SyncProtocol.finishedSessionId("/finished/s1"))
        assertNull(SyncProtocol.finishedSessionId("/finished/"))
        assertNull(SyncProtocol.finishedSessionId("/journal/s1/e1"))
    }

    @Test
    fun `entries and the catalog survive encoding`() {
        val entry = WorkoutJournalEntry("e1", "s1", Device.WATCH, 42, JournalEntryPayload.SetCompleted("set", SetValues.Strength(10_000, 8)))
        val catalog = PlanCatalog(
            exercises = listOf(Exercise(id = "x", nameKey = "plank", type = ExerciseType.TIMED)),
            plans = emptyList(),
            planUpdateMode = PlanUpdateMode.NEVER,
            createdAt = 7,
        )

        assertEquals(entry, SyncProtocol.decodeEntry(SyncProtocol.encodeEntry(entry)))
        assertEquals(catalog, SyncProtocol.decodeCatalog(SyncProtocol.encodeCatalog(catalog)))
    }
}
