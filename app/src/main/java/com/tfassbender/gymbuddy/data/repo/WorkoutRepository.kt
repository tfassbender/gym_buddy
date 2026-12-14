package com.tfassbender.gymbuddy.data.repo

import androidx.room.withTransaction
import com.tfassbender.gymbuddy.data.db.GymBuddyDatabase
import com.tfassbender.gymbuddy.data.db.toDomain
import com.tfassbender.gymbuddy.data.db.toEntity
import com.tfassbender.gymbuddy.data.db.toRows
import com.tfassbender.gymbuddy.domain.Device
import com.tfassbender.gymbuddy.domain.IdGenerator
import com.tfassbender.gymbuddy.domain.JournalEntryPayload
import com.tfassbender.gymbuddy.domain.Session
import com.tfassbender.gymbuddy.domain.WorkoutJournalEntry
import com.tfassbender.gymbuddy.domain.workout.SessionBuilder
import com.tfassbender.gymbuddy.domain.workout.WorkoutEngine
import com.tfassbender.gymbuddy.domain.workout.WorkoutState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * The running workout on the phone: an append-only journal in Room, folded into [WorkoutState].
 * When a workout ends, the session is built and stored in the same transaction that deletes the journal
 * (data-model.md D11), so a crash can never lose or duplicate it.
 */
class WorkoutRepository(
    private val database: GymBuddyDatabase,
    private val ids: IdGenerator,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val journalDao = database.journalDao()
    private val sessionDao = database.sessionDao()

    /** The running (not ended) workout, or null. Recovery after an app restart is just this fold. */
    val running: Flow<WorkoutState?> = journalDao.observeAll()
        .map { entities -> runningOf(entities.map { it.toDomain() }) }
        .distinctUntilChanged()

    /** Starts a workout, unless one is already running; returns the id of the running workout. */
    suspend fun start(payload: JournalEntryPayload.WorkoutStarted): String {
        currentRunning()?.let { return it.sessionId }
        val sessionId = ids.newId()
        append(sessionId, payload)
        return sessionId
    }

    /** Records one user action of the running workout. */
    suspend fun record(sessionId: String, payload: JournalEntryPayload) = append(sessionId, payload)

    /** Ends the workout and stores it in the history. Returns the stored session (null if nothing was stored). */
    suspend fun end(sessionId: String): Session? {
        append(sessionId, JournalEntryPayload.WorkoutEnded())
        return storeEnded(sessionId)
    }

    /** Ends the workout without storing anything. */
    suspend fun discard(sessionId: String) {
        journalDao.deleteSession(sessionId)
    }

    /**
     * Housekeeping on app start and from the workout service: ends forgotten workouts (3 h without input)
     * and stores workouts that ended but were not stored yet (e.g. the app was killed in between).
     */
    suspend fun finishStaleWorkouts() {
        val bySession = journalDao.getAll().map { it.toDomain() }.groupBy { it.sessionId }
        bySession.forEach { (sessionId, entries) ->
            val state = WorkoutEngine.fold(entries) ?: return@forEach
            if (!state.isEnded) {
                val autoEnd = WorkoutEngine.autoEndEntry(state, clock(), ids.newId(), Device.PHONE) ?: return@forEach
                journalDao.insert(listOf(autoEnd.toEntity()))
            }
            storeEnded(sessionId)
        }
    }

    suspend fun session(id: String): Session? = sessionDao.getById(id)?.toDomain()

    suspend fun lastWeightG(exerciseId: String): Int? = sessionDao.lastWeightG(exerciseId)

    private suspend fun currentRunning(): WorkoutState? = runningOf(journalDao.getAll().map { it.toDomain() })

    private suspend fun append(sessionId: String, payload: JournalEntryPayload) {
        val entry = WorkoutJournalEntry(ids.newId(), sessionId, Device.PHONE, clock(), payload)
        journalDao.insert(listOf(entry.toEntity()))
    }

    private suspend fun storeEnded(sessionId: String): Session? = database.withTransaction {
        val state = WorkoutEngine.fold(journalDao.getBySession(sessionId).map { it.toDomain() })
        if (state == null || !state.isEnded) return@withTransaction null
        val session = SessionBuilder.build(state)
        // A session that already exists was stored before (end pressed twice); only the journal is left over.
        if (session != null && sessionDao.getById(session.id) == null) {
            val rows = session.toRows()
            sessionDao.insert(rows.session, rows.exercises, rows.sets)
        }
        journalDao.deleteSession(sessionId)
        session
    }

    private fun runningOf(entries: List<WorkoutJournalEntry>): WorkoutState? = entries
        .groupBy { it.sessionId }
        .values
        .mapNotNull { WorkoutEngine.fold(it) }
        .filterNot { it.isEnded }
        .maxByOrNull { it.startedAt }
}
