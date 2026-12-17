package com.tfassbender.gymbuddy.sync

import com.tfassbender.gymbuddy.domain.PlanCatalog
import com.tfassbender.gymbuddy.domain.WorkoutJournalEntry

/**
 * Sends the workout journal and the plan catalog to the other device. An interface so the journal
 * logic can be tested without a Wear OS connection ([NoSync]).
 * Implementations never throw: a missing watch must never break a workout.
 */
interface JournalSync {
    suspend fun publishEntries(entries: List<WorkoutJournalEntry>)

    /** Marks the session as stored by the phone; both devices then delete its journal. */
    suspend fun publishFinished(sessionId: String)

    /** True if the session was finished earlier (late entries for it must be ignored). */
    suspend fun isFinished(sessionId: String): Boolean

    /** Removes the synced journal items of a finished session. */
    suspend fun deleteSessionItems(sessionId: String)

    /** All journal entries currently in the Data Layer, for catching up after the app was not running. */
    suspend fun allEntries(): List<WorkoutJournalEntry>

    /** Called by the watch: whether it takes care of the rest alerts (vibration) of this workout. */
    suspend fun setWatchAlerts(sessionId: String, active: Boolean)

    /** Called by the phone: true if the watch takes care of the rest alerts and is connected right now. */
    suspend fun hasWatchAlerts(sessionId: String): Boolean

    suspend fun publishCatalog(catalog: PlanCatalog)

    suspend fun catalog(): PlanCatalog?
}

/** Sync that does nothing: for tests and devices without Wear OS support. */
object NoSync : JournalSync {
    override suspend fun publishEntries(entries: List<WorkoutJournalEntry>) = Unit
    override suspend fun publishFinished(sessionId: String) = Unit
    override suspend fun isFinished(sessionId: String) = false
    override suspend fun deleteSessionItems(sessionId: String) = Unit
    override suspend fun allEntries(): List<WorkoutJournalEntry> = emptyList()
    override suspend fun setWatchAlerts(sessionId: String, active: Boolean) = Unit
    override suspend fun hasWatchAlerts(sessionId: String) = false
    override suspend fun publishCatalog(catalog: PlanCatalog) = Unit
    override suspend fun catalog(): PlanCatalog? = null
}
