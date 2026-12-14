package com.tfassbender.gymbuddy.sync

import com.tfassbender.gymbuddy.domain.Device
import com.tfassbender.gymbuddy.domain.IdGenerator
import com.tfassbender.gymbuddy.domain.JournalEntryPayload
import com.tfassbender.gymbuddy.domain.WorkoutJournalEntry
import com.tfassbender.gymbuddy.domain.workout.WorkoutEngine
import com.tfassbender.gymbuddy.domain.workout.WorkoutState
import com.tfassbender.gymbuddy.sync.journal.JournalDao
import com.tfassbender.gymbuddy.sync.journal.toDomain
import com.tfassbender.gymbuddy.sync.journal.toEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * The workout journal of one device (phone or watch): local entries are stored and published to the
 * other device; entries from the other device are merged in. Both devices fold the same entries into
 * the same [WorkoutState] (data-model.md §6). What happens when a workout ends differs per device and
 * is handled by the app's repository.
 */
class WorkoutJournal(
    private val dao: JournalDao,
    private val sync: JournalSync,
    private val ids: IdGenerator,
    private val device: Device,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    /** The running (not ended) workout, or null. Recovery after an app restart is just this fold. */
    val running: Flow<WorkoutState?> = dao.observeAll()
        .map { entities -> runningOf(entities.map { it.toDomain() }) }
        .distinctUntilChanged()

    /** Starts a workout, unless one is already running; returns the id of the running workout. */
    suspend fun start(payload: JournalEntryPayload.WorkoutStarted): String {
        currentRunning()?.let { return it.sessionId }
        val sessionId = ids.newId()
        record(sessionId, payload)
        return sessionId
    }

    /** Records one user action on this device and sends it to the other device. */
    suspend fun record(sessionId: String, payload: JournalEntryPayload): WorkoutJournalEntry {
        val entry = WorkoutJournalEntry(ids.newId(), sessionId, device, clock(), payload)
        dao.insert(listOf(entry.toEntity()))
        sync.publishEntries(listOf(entry))
        return entry
    }

    /** Stores an entry that was created elsewhere (e.g. the automatic end) and sends it. */
    suspend fun add(entry: WorkoutJournalEntry) {
        dao.insert(listOf(entry.toEntity()))
        sync.publishEntries(listOf(entry))
    }

    /**
     * Merges entries from the other device. Entries of finished sessions are dropped, so a late
     * entry cannot bring a stored session back. Returns the ids of the sessions that changed.
     */
    suspend fun receive(entries: List<WorkoutJournalEntry>): Set<String> {
        val bySession = entries.groupBy { it.sessionId }.filterKeys { !sync.isFinished(it) }
        dao.insert(bySession.values.flatten().map { it.toEntity() })
        return bySession.keys
    }

    /** Catch-up: merges every journal entry that is in the Data Layer (e.g. after the app was not running). */
    suspend fun catchUp(): Set<String> = receive(sync.allEntries())

    suspend fun entries(sessionId: String): List<WorkoutJournalEntry> = dao.getBySession(sessionId).map { it.toDomain() }

    suspend fun state(sessionId: String): WorkoutState? = WorkoutEngine.fold(entries(sessionId))

    /** All sessions in the local journal with their state (ended ones included). */
    suspend fun allStates(): List<WorkoutState> =
        dao.getAll().map { it.toDomain() }.groupBy { it.sessionId }.values.mapNotNull { WorkoutEngine.fold(it) }

    /** Deletes the local journal of a finished session and its synced items. */
    suspend fun forget(sessionId: String) {
        dao.deleteSession(sessionId)
        sync.deleteSessionItems(sessionId)
    }

    private suspend fun currentRunning(): WorkoutState? = runningOf(dao.getAll().map { it.toDomain() })

    private fun runningOf(entries: List<WorkoutJournalEntry>): WorkoutState? = entries
        .groupBy { it.sessionId }
        .values
        .mapNotNull { WorkoutEngine.fold(it) }
        .filterNot { it.isEnded }
        .maxByOrNull { it.startedAt }
}
