package com.tfassbender.gymbuddy.wear.data

import com.tfassbender.gymbuddy.domain.Device
import com.tfassbender.gymbuddy.domain.IdGenerator
import com.tfassbender.gymbuddy.domain.JournalEntryPayload
import com.tfassbender.gymbuddy.domain.sync.SyncBatch
import com.tfassbender.gymbuddy.domain.workout.WorkoutEngine
import com.tfassbender.gymbuddy.domain.workout.WorkoutState
import com.tfassbender.gymbuddy.sync.JournalSync
import com.tfassbender.gymbuddy.sync.WorkoutJournal
import kotlinx.coroutines.flow.Flow

/**
 * Workouts on the watch. The watch never builds history: it records its entries, mirrors the phone's,
 * and keeps the journal until the phone reports the session as finished (data-model.md §8).
 */
class WearWorkoutRepository(
    database: WearDatabase,
    private val catalogStore: CatalogStore,
    private val sync: JournalSync,
    private val ids: IdGenerator,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val journal = WorkoutJournal(database.journalDao(), sync, ids, Device.WATCH, clock)

    /** The running workout, started on the watch or on the phone. */
    val running: Flow<WorkoutState?> = journal.running

    suspend fun start(payload: JournalEntryPayload.WorkoutStarted): String = journal.start(payload)

    suspend fun record(sessionId: String, payload: JournalEntryPayload) {
        journal.record(sessionId, payload)
    }

    /** Ends the workout; the phone stores it (now or after reconnecting) and then reports it as finished. */
    suspend fun end(sessionId: String) = record(sessionId, JournalEntryPayload.WorkoutEnded())

    /** Tells the phone whether this watch vibrates at the end of a rest. */
    suspend fun setAlertsActive(sessionId: String, active: Boolean) = sync.setWatchAlerts(sessionId, active)

    suspend fun discard(sessionId: String) = record(sessionId, JournalEntryPayload.WorkoutDiscarded)

    /** Applies what arrived from the phone: plan catalog, mirrored entries and finished sessions. */
    suspend fun receive(batch: SyncBatch) {
        batch.catalog?.let { catalogStore.save(it) }
        journal.receive(batch.entries)
        batch.finishedSessionIds.forEach { journal.forget(it) }
    }

    /**
     * On app start: load the plan copy, merge what the Data Layer holds (missed while the app was closed),
     * drop sessions the phone has finished, and end forgotten workouts (3 h without input).
     */
    suspend fun catchUp() {
        catalogStore.load()
        sync.catalog()?.let { catalogStore.save(it) }
        journal.catchUp()
        journal.allStates().forEach { state ->
            when {
                sync.isFinished(state.sessionId) -> journal.forget(state.sessionId)
                !state.isEnded -> WorkoutEngine.autoEndEntry(state, clock(), ids.newId(), Device.WATCH)?.let { journal.add(it) }
            }
        }
    }
}
