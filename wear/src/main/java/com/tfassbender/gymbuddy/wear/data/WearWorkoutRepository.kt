package com.tfassbender.gymbuddy.wear.data

import com.tfassbender.gymbuddy.domain.Device
import com.tfassbender.gymbuddy.domain.HeartRateSample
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
    /** The heart rate readings that are not in the journal yet, see HeartRateTracker.drain. */
    private val drainHeartRate: suspend (all: Boolean) -> List<HeartRateSample>,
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
    suspend fun end(sessionId: String) {
        // Before the end: the phone builds the history entry as soon as it gets WorkoutEnded.
        recordHeartRate(sessionId, all = true)
        record(sessionId, JournalEntryPayload.WorkoutEnded())
    }

    /** Stores the heart rate measured since the last call in the journal, which also sends it to the phone. */
    suspend fun recordHeartRate(sessionId: String, all: Boolean = false) {
        val samples = drainHeartRate(all)
        if (samples.isNotEmpty()) record(sessionId, JournalEntryPayload.HeartRateRecorded(samples))
    }

    /** The workout was ended on the phone: send the last readings, unless the phone has stored it already. */
    suspend fun onEndedElsewhere(sessionId: String) {
        val state = journal.state(sessionId) ?: return
        if (state.isEnded && !state.discarded && !sync.isFinished(sessionId)) recordHeartRate(sessionId, all = true)
    }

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
