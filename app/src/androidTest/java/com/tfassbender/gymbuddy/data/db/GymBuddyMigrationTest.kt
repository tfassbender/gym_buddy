package com.tfassbender.gymbuddy.data.db

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** An app update must keep the user's workouts. */
@RunWith(AndroidJUnit4::class)
class GymBuddyMigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), GymBuddyDatabase::class.java)

    @Test
    fun version1KeepsItsSessionsAndGetsHeartRateSamples() {
        helper.createDatabase(DB_NAME, 1).use { db ->
            db.execSQL("INSERT INTO session (id, planName, startedOn, startedAt, endedAt, pausedDurationSec) VALUES ('w1', 'Plan A', 'WATCH', 1000, 2000, 0)")
        }

        helper.runMigrationsAndValidate(DB_NAME, 2, true).use { db ->
            db.query("SELECT planName FROM session WHERE id = 'w1'").use { cursor ->
                cursor.moveToFirst()
                assertEquals("Plan A", cursor.getString(0))
            }
            db.execSQL("INSERT INTO heart_rate_sample (sessionId, time, bpm) VALUES ('w1', 1500, 120)")
        }
    }

    @Test
    fun version2KeepsItsSessionsWithoutCalories() {
        helper.createDatabase(DB_NAME, 2).use { db ->
            db.execSQL("INSERT INTO session (id, planName, startedOn, startedAt, endedAt, pausedDurationSec) VALUES ('w1', 'Plan A', 'WATCH', 1000, 2000, 0)")
        }

        helper.runMigrationsAndValidate(DB_NAME, 3, true).use { db ->
            db.query("SELECT planName, restingKcal, bodyWeightG FROM session WHERE id = 'w1'").use { cursor ->
                cursor.moveToFirst()
                assertEquals("Plan A", cursor.getString(0))
                assertTrue(cursor.isNull(1) && cursor.isNull(2))
            }
        }
    }

    private companion object {
        const val DB_NAME = "migration-test.db"
    }
}
