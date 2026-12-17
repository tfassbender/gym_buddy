package com.tfassbender.gymbuddy.data.backup

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tfassbender.gymbuddy.data.db.GymBuddyDatabase
import com.tfassbender.gymbuddy.data.db.toDomain
import com.tfassbender.gymbuddy.data.db.toRows
import com.tfassbender.gymbuddy.domain.Device
import com.tfassbender.gymbuddy.domain.HeartRateSample
import com.tfassbender.gymbuddy.domain.Session
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackupRepositoryTest {

    private fun database() =
        Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, GymBuddyDatabase::class.java).build()

    @Test
    fun aRestoredWorkoutHasItsHeartRate() = runTest {
        val session = Session(
            id = "w1", planName = "Plan A", startedOn = Device.WATCH, startedAt = 1_000, endedAt = 9_000,
            avgHeartRate = 110, heartRateSamples = listOf(HeartRateSample(1_000, 100), HeartRateSample(6_000, 120)),
        )
        val old = database()
        old.sessionDao().insert(session.toRows())
        val json = BackupRepository(old).export()
        old.close()

        val new = database()
        BackupRepository(new).restore(json, workoutRunning = false)

        assertEquals(session, new.sessionDao().getById("w1")?.toDomain(new.sessionDao().heartRate("w1")))
        new.close()
    }
}
