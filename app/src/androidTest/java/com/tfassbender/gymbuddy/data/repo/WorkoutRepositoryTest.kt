package com.tfassbender.gymbuddy.data.repo

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tfassbender.gymbuddy.data.db.GymBuddyDatabase
import com.tfassbender.gymbuddy.data.db.toDomain
import com.tfassbender.gymbuddy.data.db.toEntity
import com.tfassbender.gymbuddy.data.db.toRows
import com.tfassbender.gymbuddy.domain.AppSettings
import com.tfassbender.gymbuddy.domain.BodyData
import com.tfassbender.gymbuddy.domain.Device
import com.tfassbender.gymbuddy.domain.Exercise
import com.tfassbender.gymbuddy.domain.ExerciseType
import com.tfassbender.gymbuddy.domain.HeartRateSample
import com.tfassbender.gymbuddy.domain.IdGenerator
import com.tfassbender.gymbuddy.domain.JournalEntryPayload
import com.tfassbender.gymbuddy.domain.Plan
import com.tfassbender.gymbuddy.domain.PlanItem
import com.tfassbender.gymbuddy.domain.PlanItemSet
import com.tfassbender.gymbuddy.domain.SetValues
import com.tfassbender.gymbuddy.domain.WorkoutJournalEntry
import com.tfassbender.gymbuddy.domain.workout.WorkoutStarter
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Start, record, end and auto-end against a real (in-memory) database. */
@RunWith(AndroidJUnit4::class)
class WorkoutRepositoryTest {

    private lateinit var db: GymBuddyDatabase
    private var now = 1_000_000L
    private lateinit var workouts: WorkoutRepository

    private val legPress = Exercise(id = "x1", nameKey = "leg_press", type = ExerciseType.STRENGTH)

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, GymBuddyDatabase::class.java).build()
        // The clock ticks with every entry: entries of the same millisecond would be ordered by their random ids.
        workouts = WorkoutRepository(db, IdGenerator { UUID.randomUUID().toString() }, clock = { now++ }, body = { BodyData(weightG = 80_000) })
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun endingStoresTheSessionAndClearsTheJournal() = runTest {
        db.exerciseDao().upsert(legPress.toEntity())
        val sessionId = workouts.start(WorkoutStarter.freeWorkout(AppSettings()))
        val added = WorkoutStarter.addExercise(legPress, 0, AppSettings(defaultSets = 2), 40_000, IdGenerator { UUID.randomUUID().toString() })
        workouts.record(sessionId, added)
        now += 60_000
        workouts.record(sessionId, JournalEntryPayload.SetCompleted(added.exercise.sets[0].setId, SetValues.Strength(40_000, 12)))

        now += 60_000
        workouts.end(sessionId)
        assertNotNull(workouts.endedState(sessionId))
        val session = workouts.save(sessionId, emptyMap())

        assertNotNull(session)
        assertNull(workouts.running.first())
        assertTrue(db.journalDao().getAll().isEmpty())
        assertEquals(40_000, workouts.lastWeightG("x1"))
        assertEquals(1, workouts.session(sessionId)?.exercises?.single()?.sets?.count { it.actual != null })
        assertEquals(6.67, workouts.session(sessionId)?.exercises?.single()?.sets?.first()?.activeKcal ?: 0.0, 0.01)
    }

    @Test
    fun acceptedChangesAreAppliedToThePlanWhenSaving() = runTest {
        db.exerciseDao().upsert(legPress.toEntity())
        val plan = Plan(id = "p1", name = "A", position = 0, items = listOf(
            PlanItem("i1", "x1", 0, sets = listOf(PlanItemSet("ps1", 1, SetValues.Strength(30_000, 10)))),
        ))
        plan.toRows().let { db.planDao().replace(it.plan, it.items, it.sets) }
        val start = WorkoutStarter.fromPlan(plan, mapOf("x1" to legPress), AppSettings(), IdGenerator { UUID.randomUUID().toString() })
        val sessionId = workouts.start(start)
        val exercise = start.exercises.single()
        workouts.record(sessionId, JournalEntryPayload.SetCompleted(exercise.sets.single().setId, SetValues.Strength(32_500, 10)))
        workouts.end(sessionId)

        workouts.save(sessionId, mapOf(exercise.sessionExerciseId to true))

        val target = db.planDao().getById("p1")?.toDomain()?.items?.single()?.sets?.single()?.target
        assertEquals(SetValues.Strength(32_500, 10), target)
    }

    @Test
    fun aSecondStartContinuesTheRunningWorkout() = runTest {
        val first = workouts.start(WorkoutStarter.freeWorkout(AppSettings()))
        val second = workouts.start(WorkoutStarter.freeWorkout(AppSettings()))

        assertEquals(first, second)
    }

    @Test
    fun aForgottenWorkoutIsEndedAndStored() = runTest {
        val sessionId = workouts.start(WorkoutStarter.freeWorkout(AppSettings()))

        now += 3 * 60 * 60 * 1000L
        workouts.finishStaleWorkouts()

        assertNull(workouts.running.first())
        assertEquals(1_000_001L, workouts.session(sessionId)?.endedAt)
    }

    private fun watchEntry(sessionId: String, payload: JournalEntryPayload) =
        WorkoutJournalEntry(UUID.randomUUID().toString(), sessionId, Device.WATCH, now, payload)

    private val heartRate = JournalEntryPayload.HeartRateRecorded(listOf(HeartRateSample(1_000_000, 100), HeartRateSample(1_005_000, 120)))

    @Test
    fun aWorkoutEndedOnTheWatchIsStoredWithItsHeartRate() = runTest {
        val sessionId = workouts.start(WorkoutStarter.freeWorkout(AppSettings()))
        workouts.receive(listOf(watchEntry(sessionId, heartRate)))
        now += 60_000

        workouts.receive(listOf(watchEntry(sessionId, JournalEntryPayload.WorkoutEnded())))

        val session = workouts.session(sessionId)
        assertEquals(heartRate.samples, session?.heartRateSamples)
        assertEquals(110, session?.avgHeartRate)
    }

    @Test
    fun lateHeartRateDoesNotStoreAWorkoutWhoseEndScreenIsOpen() = runTest {
        val sessionId = workouts.start(WorkoutStarter.freeWorkout(AppSettings()))
        now += 60_000
        workouts.end(sessionId)

        workouts.receive(listOf(watchEntry(sessionId, heartRate)))
        assertNull(workouts.session(sessionId))

        workouts.save(sessionId, emptyMap())
        assertEquals(heartRate.samples, workouts.session(sessionId)?.heartRateSamples)
    }

    @Test
    fun anAcceptedWeightIncreaseChangesThePlanButNotTheWorkout() = runTest {
        db.exerciseDao().upsert(legPress.toEntity())
        val plan = Plan(id = "p1", name = "A", position = 0, items = listOf(
            PlanItem("i1", "x1", 0, sets = listOf(PlanItemSet("ps1", 1, SetValues.Strength(30_000, 10)))),
        ))
        db.planDao().run { plan.toRows().let { replace(it.plan, it.items, it.sets) } }
        val start = WorkoutStarter.fromPlan(plan, mapOf("x1" to legPress), AppSettings(defaultSets = 1, defaultReps = 10), IdGenerator { UUID.randomUUID().toString() })
        val sessionId = workouts.start(start)
        val exercise = start.exercises.single()
        workouts.record(sessionId, JournalEntryPayload.SetCompleted(exercise.sets.single().setId, SetValues.Strength(30_000, 10)))
        workouts.record(sessionId, JournalEntryPayload.WeightIncreaseDecided(exercise.sessionExerciseId, true))
        workouts.end(sessionId)

        val session = workouts.save(sessionId, emptyMap())

        assertEquals(SetValues.Strength(32_500, 10), db.planDao().getById("p1")?.toDomain()?.items?.single()?.sets?.single()?.target)
        assertEquals(SetValues.Strength(30_000, 10), session?.exercises?.single()?.sets?.single()?.actual)
    }
}
