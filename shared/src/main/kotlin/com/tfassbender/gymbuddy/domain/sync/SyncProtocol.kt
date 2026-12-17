package com.tfassbender.gymbuddy.domain.sync

import com.tfassbender.gymbuddy.domain.GymBuddyJson
import com.tfassbender.gymbuddy.domain.PlanCatalog
import com.tfassbender.gymbuddy.domain.WorkoutJournalEntry

/**
 * Paths and payloads of the phone ↔ watch sync (Wearable Data Layer, see plan.md §5).
 *
 * - `/catalog`: the phone's [PlanCatalog], read by the watch.
 * - `/journal/<sessionId>/<entryId>`: one journal entry per data item, written by the device that recorded it.
 *   Urgent data items reach the other device immediately while connected (live mirroring) and are
 *   synced after a reconnect (catch-up); duplicates are ignored by entry id.
 * - `/finished/<sessionId>`: the phone has stored (or discarded) the session; both devices delete its journal.
 * - `/alerts/<sessionId>`: the watch runs this workout and vibrates when a rest ends, so the phone stays quiet.
 */
object SyncProtocol {
    const val CATALOG_PATH = "/catalog"
    const val JOURNAL_PREFIX = "/journal"
    const val FINISHED_PREFIX = "/finished"
    const val ALERTS_PREFIX = "/alerts"

    /** Key of the JSON payload in a data item's data map. */
    const val KEY_JSON = "json"

    fun journalPath(sessionId: String, entryId: String) = "$JOURNAL_PREFIX/$sessionId/$entryId"
    fun journalSessionPath(sessionId: String) = "$JOURNAL_PREFIX/$sessionId"
    fun alertsPath(sessionId: String) = "$ALERTS_PREFIX/$sessionId"
    fun finishedPath(sessionId: String) = "$FINISHED_PREFIX/$sessionId"

    /** The session id of a `/finished/<sessionId>` path, or null for other paths. */
    fun finishedSessionId(path: String): String? =
        path.removePrefix("$FINISHED_PREFIX/").takeIf { path.startsWith("$FINISHED_PREFIX/") && it.isNotEmpty() && '/' !in it }

    fun isJournalPath(path: String): Boolean = path.startsWith("$JOURNAL_PREFIX/")

    fun encodeEntry(entry: WorkoutJournalEntry): ByteArray =
        GymBuddyJson.encodeToString(WorkoutJournalEntry.serializer(), entry).encodeToByteArray()

    fun decodeEntry(bytes: ByteArray): WorkoutJournalEntry =
        GymBuddyJson.decodeFromString(WorkoutJournalEntry.serializer(), bytes.decodeToString())

    fun encodeCatalog(catalog: PlanCatalog): ByteArray =
        GymBuddyJson.encodeToString(PlanCatalog.serializer(), catalog).encodeToByteArray()

    fun decodeCatalog(bytes: ByteArray): PlanCatalog =
        GymBuddyJson.decodeFromString(PlanCatalog.serializer(), bytes.decodeToString())
}

/** What arrived in one batch of data changes, already decoded. */
data class SyncBatch(
    val entries: List<WorkoutJournalEntry> = emptyList(),
    val catalog: PlanCatalog? = null,
    val finishedSessionIds: Set<String> = emptySet(),
)
