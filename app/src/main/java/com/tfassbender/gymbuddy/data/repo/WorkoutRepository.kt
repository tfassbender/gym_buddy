package com.tfassbender.gymbuddy.data.repo

import androidx.room.withTransaction
import com.tfassbender.gymbuddy.data.db.GymBuddyDatabase
import com.tfassbender.gymbuddy.data.db.toDomain
import com.tfassbender.gymbuddy.data.db.toRows
import com.tfassbender.gymbuddy.domain.Device
import com.tfassbender.gymbuddy.domain.IdGenerator
import com.tfassbender.gymbuddy.domain.JournalEntryPayload
import com.tfassbender.gymbuddy.domain.Session
import com.tfassbender.gymbuddy.domain.WorkoutJournalEntry
import com.tfassbender.gymbuddy.domain.workout.SessionBuilder
import com.tfassbender.gymbuddy.domain.workout.WorkoutEngine
import com.tfassbender.gymbuddy.domain.workout.WorkoutState
import com.tfassbender.gymbuddy.sync.JournalSync
import com.tfassbender.gymbuddy.sync.NoSync
import com.tfassbender.gymbuddy.sync.WorkoutJournal
import com.tfassbender.gymbuddy.sync.journal.toDomain
import kotlinx.coroutines.flow.Flow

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
) {
    private val journalDao = database.journalDao()
    private val sessionDao = database.sessionDao()
    private val journal = WorkoutJournal(journalDao, sync, ids, Device.PHONE, clock)

    /** The running workout, started on the phone or on the watch. */
    val running: Flow<WorkoutState?> = journal.running

    suspend fun start(payload: JournalEntryPayload.WorkoutStarted): String = journal.start(payload)

    suspend fun record(sessionId: String, payload: JournalEntryPayload) {
        journal.record(sessionId, payload)
    }

    /** Ends the workout and stores it in the history. Returns the stored session (null if nothing was stored). */
    suspend fun end(sessionId: String): Session? {
        journal.record(sessionId, JournalEntryPayload.WorkoutEnded())
        return storeEnded(sessionId)
    }

    /** Ends the workout without storing anything (on both devices). */
    suspend fun discard(sessionId: String) {
        journal.record(sessionId, JournalEntryPayload.WorkoutDiscarded)
        storeEnded(sessionId)
    }

    /** Entries from the watch: merged into the journal; a workout ended on the watch is stored right away. */
    suspend fun receive(entries: List<WorkoutJournalEntry>) {
        journal.receive(entries).forEach { storeEnded(it) }
    }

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

    suspend fun session(id: String): Session? = sessionDao.getById(id)?.toDomain()

    suspend fun lastWeightG(exerciseId: String): Int? = sessionDao.lastWeightG(exerciseId)

    /** Stores an ended workout (or drops a discarded one) and tells the watch. Does nothing while it runs. */
    private suspend fun storeEnded(sessionId: String): Session? {
        val stored = database.withTransaction {
            val state = WorkoutEngine.fold(journalDao.getBySession(sessionId).map { it.toDomain() })
            if (state == null || !state.isEnded) return@withTransaction null
            val session = SessionBuilder.build(state)
            // A session that already exists was stored before (end pressed twice); only the journal is left over.
            if (session != null && sessionDao.getById(session.id) == null) {
                val rows = session.toRows()
                sessionDao.insert(rows.session, rows.exercises, rows.sets)
            }
            journalDao.deleteSession(sessionId)
            Result(session)
        } ?: return null
        sync.publishFinished(sessionId)
        sync.deleteSessionItems(sessionId)
        return stored.session
    }

    /** Wraps the nullable session, so "not ended" (null result) differs from "discarded" (null session). */
    private class Result(val session: Session?)
}
