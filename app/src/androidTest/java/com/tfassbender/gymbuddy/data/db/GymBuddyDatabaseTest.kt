package com.tfassbender.gymbuddy.data.db

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tfassbender.gymbuddy.domain.Device
import com.tfassbender.gymbuddy.domain.Exercise
import com.tfassbender.gymbuddy.domain.ExerciseSetting
import com.tfassbender.gymbuddy.domain.ExerciseType
import com.tfassbender.gymbuddy.domain.HeartRateSample
import com.tfassbender.gymbuddy.domain.JournalEntryPayload
import com.tfassbender.gymbuddy.domain.Plan
import com.tfassbender.gymbuddy.domain.PlanItem
import com.tfassbender.gymbuddy.domain.PlanItemSet
import com.tfassbender.gymbuddy.domain.Session
import com.tfassbender.gymbuddy.domain.SessionExercise
import com.tfassbender.gymbuddy.domain.SetLog
import com.tfassbender.gymbuddy.domain.SetValues
import com.tfassbender.gymbuddy.domain.WorkoutJournalEntry
import com.tfassbender.gymbuddy.sync.journal.toDomain
import com.tfassbender.gymbuddy.sync.journal.toEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Round trips of the domain aggregates through Room (entities, embedded set values, converters, mappers). */
@RunWith(AndroidJUnit4::class)
class GymBuddyDatabaseTest {

    private lateinit var db: GymBuddyDatabase

    private val legPress = Exercise(
        id = "x1", nameKey = "exercise_leg_press", type = ExerciseType.STRENGTH,
        defaultSettings = listOf(ExerciseSetting("Seat position", "6")),
    )
    private val treadmill = Exercise(id = "x2", customName = "Treadmill", type = ExerciseType.CARDIO)

    @Before
    fun createDb() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, GymBuddyDatabase::class.java).build()
    }

    @After
    fun closeDb() = db.close()

    @Test
    fun planRoundTrip() = runTest {
        db.exerciseDao().upsert(legPress.toEntity())
        db.exerciseDao().upsert(treadmill.toEntity())
        val plan = Plan(
            id = "p1", name = "Plan A", position = 0, items = listOf(
                PlanItem(id = "i1", exerciseId = "x1", position = 0, settings = legPress.defaultSettings, sets = listOf(
                    PlanItemSet("s1", 1, SetValues.Strength(30_000, 15)),
                    PlanItemSet("s2", 2, SetValues.Strength(32_500, 12)),
                )),
                PlanItem(id = "i2", exerciseId = "x2", position = 1, note = "Hill, level 8", sets = listOf(
                    PlanItemSet("s3", 1, SetValues.Cardio(durationSec = 900, speedKmh = 6.0, inclinePercent = 8.0)),
                )),
            ),
        )

        val rows = plan.toRows()
        db.planDao().replace(rows.plan, rows.items, rows.sets)

        assertEquals(plan, db.planDao().getById("p1")?.toDomain())
    }

    @Test
    fun replacingAPlanRemovesDeletedItems() = runTest {
        db.exerciseDao().upsert(legPress.toEntity())
        val plan = Plan(id = "p1", name = "Plan A", position = 0, items = listOf(
            PlanItem(id = "i1", exerciseId = "x1", position = 0, sets = listOf(PlanItemSet("s1", 1, SetValues.Strength(30_000, 15)))),
        ))
        plan.toRows().let { db.planDao().replace(it.plan, it.items, it.sets) }

        val emptied = plan.copy(items = emptyList())
        emptied.toRows().let { db.planDao().replace(it.plan, it.items, it.sets) }

        assertEquals(emptied, db.planDao().getById("p1")?.toDomain())
    }

    @Test
    fun sessionRoundTripKeepsNotDoneSets() = runTest {
        db.exerciseDao().upsert(legPress.toEntity())
        val session = Session(
            id = "w1", planId = "p1", planName = "Plan A", startedOn = Device.WATCH, startedAt = 1_000, endedAt = 2_000,
            avgHeartRate = 110, heartRateSamples = listOf(HeartRateSample(1_000, 100), HeartRateSample(1_500, 120)),
            exercises = listOf(
                SessionExercise(id = "se1", exerciseId = "x1", planItemId = "i1", position = 0, sets = listOf(
                    SetLog(id = "l1", planItemSetId = "s1", setNumber = 1, target = SetValues.Strength(30_000, 15),
                        actual = SetValues.Strength(32_500, 15), completedAt = 1_500),
                    SetLog(id = "l2", planItemSetId = "s2", setNumber = 2, target = SetValues.Strength(30_000, 15)),
                )),
            ),
        )

        db.sessionDao().insert(session.toRows())

        val loaded = db.sessionDao().getById("w1")?.toDomain(db.sessionDao().heartRate("w1"))
        assertEquals(session, loaded)
        assertNull(loaded?.exercises?.single()?.sets?.get(1)?.actual)

        db.sessionDao().deleteById("w1")
        assertEquals(emptyList<HeartRateSampleEntity>(), db.sessionDao().heartRate("w1"))
    }

    @Test
    fun journalIgnoresDuplicatesAndKeepsOrder() = runTest {
        val started = WorkoutJournalEntry("e1", "w1", Device.WATCH, 1_000, JournalEntryPayload.WorkoutPaused)
        val resumed = WorkoutJournalEntry("e2", "w1", Device.PHONE, 2_000, JournalEntryPayload.WorkoutResumed)

        db.journalDao().insert(listOf(resumed.toEntity(), started.toEntity()))
        db.journalDao().insert(listOf(started.toEntity()))

        val entries = db.journalDao().getBySession("w1")
        assertEquals(listOf(started, resumed), entries.map { it.toDomain() })
        assertEquals("WorkoutPaused", entries.first().type)
    }
}
