package com.tfassbender.gymbuddy.data.repo

import androidx.room.withTransaction
import com.tfassbender.gymbuddy.data.db.GymBuddyDatabase
import com.tfassbender.gymbuddy.data.db.toDomain
import com.tfassbender.gymbuddy.data.db.toRows
import com.tfassbender.gymbuddy.domain.BodyData
import com.tfassbender.gymbuddy.domain.Device
import com.tfassbender.gymbuddy.domain.IdGenerator
import com.tfassbender.gymbuddy.domain.JournalEntryPayload
import com.tfassbender.gymbuddy.domain.Session
import com.tfassbender.gymbuddy.domain.WorkoutJournalEntry
import com.tfassbender.gymbuddy.domain.workout.PlanUpdates
import com.tfassbender.gymbuddy.domain.workout.SessionBuilder
import com.tfassbender.gymbuddy.domain.workout.WeightIncrease
import com.tfassbender.gymbuddy.domain.workout.WorkoutEngine
import com.tfassbender.gymbuddy.domain.workout.WorkoutState
import com.tfassbender.gymbuddy.sync.JournalSync
import com.tfassbender.gymbuddy.sync.NoSync
import com.tfassbender.gymbuddy.sync.WorkoutJournal
import com.tfassbender.gymbuddy.sync.journal.toDomain
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Workouts on the phone, the data owner: the shared journal plus the history. When a workout ends
 * (here or on the watch), the session is built and stored in the same transaction that deletes the
 * journal (data-model.md D11); then the watch is told to delete its copy.
 */
class WorkoutRepository(
    private val database: GymBuddyDatabase,
    private val ids: IdGenerator,
    private val sync: JournalSync = NoSync,
    private val clock: () -> Long = System::currentTimeMillis,
    /** The user's current body data, for the calories of a finished workout. */
    private val body: suspend () -> BodyData = { BodyData() },
) {
    private val journalDao = database.journalDao()
    private val sessionDao = database.sessionDao()
    private val planDao = database.planDao()
    private val journal = WorkoutJournal(journalDao, sync, ids, Device.PHONE, clock)

    /** The running workout, started on the phone or on the watch. */
    val running: Flow<WorkoutState?> = journal.running

    suspend fun start(payload: JournalEntryPayload.WorkoutStarted): String = journal.start(payload)

    suspend fun record(sessionId: String, payload: JournalEntryPayload) {
        journal.record(sessionId, payload)
    }

    /**
     * Ends the workout. It is stored by [save] after the end screen (open "Save to plan?" questions);
     * if the app is closed before, the next start stores it with the open questions answered "no".
     */
    suspend fun end(sessionId: String) {
        journal.record(sessionId, JournalEntryPayload.WorkoutEnded())
    }

    /** The state of an ended workout that is not stored yet, or null (stored already, or unknown). */
    suspend fun endedState(sessionId: String): WorkoutState? = journal.state(sessionId)?.takeIf { it.isEnded }

    /** The session as [save] will store it, for the end screen. */
    suspend fun preview(ended: WorkoutState): Session? = SessionBuilder.build(ended, body())

    /** Records the answers from the end screen, then stores the session and applies the accepted plan changes. */
    suspend fun save(sessionId: String, answers: Map<String, Boolean>): Session? {
        answers.forEach { (sessionExerciseId, apply) ->
            journal.record(sessionId, JournalEntryPayload.PlanUpdateDecided(sessionExerciseId, apply))
        }
        return storeEnded(sessionId)
    }

    /** All stored sessions, newest first (history), without their heart rate samples. */
    val sessions: Flow<List<Session>> = sessionDao.observeAll().map { list -> list.map { it.toDomain() } }

    /** Ends the workout without storing anything (on both devices). */
    suspend fun discard(sessionId: String) {
        journal.record(sessionId, JournalEntryPayload.WorkoutDiscarded)
        storeEnded(sessionId)
    }

    /**
     * Entries from the watch: merged into the journal; a workout ended on the watch is stored right away.
     * One ended here waits for [save], even if the watch still sends its last heart rate readings.
     */
    suspend fun receive(entries: List<WorkoutJournalEntry>) {
        journal.receive(entries).forEach { sessionId ->
            val state = journal.state(sessionId)
            if (state == null || !state.isEnded || (state.endedOn == Device.PHONE && !state.discarded)) return@forEach
            // After a reconnect the entries arrive in several batches; take all there are before the journal is deleted.
            journal.catchUp()
            storeEnded(sessionId)
        }
    }

    /** True if the watch vibrates at the end of a rest, so the phone does not have to. */
    suspend fun watchHandlesAlerts(sessionId: String): Boolean = sync.hasWatchAlerts(sessionId)

    /**
     * Housekeeping on app start and from the workout service: merges what the watch sent while the app
     * was not running, ends forgotten workouts (3 h without input) and stores ended ones.
     */
    suspend fun finishStaleWorkouts() {
        journal.catchUp()
        journal.allStates().forEach { state ->
            if (!state.isEnded) {
                val autoEnd = WorkoutEngine.autoEndEntry(state, clock(), ids.newId(), Device.PHONE) ?: return@forEach
                journal.add(autoEnd)
            }
            storeEnded(state.sessionId)
        }
    }

    /** One stored session with its heart rate. */
    suspend fun session(id: String): Session? = sessionDao.getById(id)?.toDomain(sessionDao.heartRate(id))

    /** Deletes a stored workout from the history. Plan changes it applied ("Save to plan") stay. */
    suspend fun deleteSession(id: String) = sessionDao.deleteById(id)

    suspend fun lastWeightG(exerciseId: String): Int? = sessionDao.lastWeightG(exerciseId)

    /** Stores an ended workout (or drops a discarded one) and tells the watch. Does nothing while it runs. */
    private suspend fun storeEnded(sessionId: String): Session? {
        val body = body()
        val stored = database.withTransaction {
            val state = WorkoutEngine.fold(journalDao.getBySession(sessionId).map { it.toDomain() })
            if (state == null || !state.isEnded) return@withTransaction null
            val session = SessionBuilder.build(state, body)
            // A session that already exists was stored before (end pressed twice); only the journal is left over.
            if (session != null && sessionDao.getById(session.id) == null) {
                sessionDao.insert(session.toRows())
                applyPlanUpdates(state)
            }
            journalDao.deleteSession(sessionId)
            Result(session)
        } ?: return null
        sync.publishFinished(sessionId)
        sync.deleteSessionItems(sessionId)
        return stored.session
    }

    /** "Save to plan?" and "More weight next time?": the phone owns the plan, so accepted changes are applied here (data-model.md §7). */
    private suspend fun applyPlanUpdates(state: WorkoutState) {
        val planId = state.planId ?: return
        val plan = planDao.getById(planId)?.toDomain() ?: return
        val updated = WeightIncrease.apply(PlanUpdates.apply(plan, state, ids), state)
        if (updated != plan) {
            val rows = updated.toRows()
            planDao.replace(rows.plan, rows.items, rows.sets)
        }
    }

    /** Wraps the nullable session, so "not ended" (null result) differs from "discarded" (null session). */
    private class Result(val session: Session?)
}
