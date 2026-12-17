package com.tfassbender.gymbuddy.sync

import android.content.Context
import android.net.Uri
import android.util.Log
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataItem
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.NodeClient
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.tfassbender.gymbuddy.domain.PlanCatalog
import com.tfassbender.gymbuddy.domain.WorkoutJournalEntry
import com.tfassbender.gymbuddy.domain.sync.SyncBatch
import com.tfassbender.gymbuddy.domain.sync.SyncProtocol
import kotlinx.coroutines.tasks.await

/** [JournalSync] over the Wearable Data Layer (paths and payloads: [SyncProtocol]). */
class DataLayerSync(context: Context) : JournalSync {

    private val dataClient: DataClient = Wearable.getDataClient(context.applicationContext)
    private val nodeClient: NodeClient = Wearable.getNodeClient(context.applicationContext)

    override suspend fun publishEntries(entries: List<WorkoutJournalEntry>) = entries.forEach { entry ->
        put(SyncProtocol.journalPath(entry.sessionId, entry.id), SyncProtocol.encodeEntry(entry))
    }

    override suspend fun publishFinished(sessionId: String) =
        put(SyncProtocol.finishedPath(sessionId), ByteArray(0))

    override suspend fun isFinished(sessionId: String): Boolean = safely(false) {
        val items = dataClient.getDataItems(anyNode(SyncProtocol.finishedPath(sessionId))).await()
        try { items.count > 0 } finally { items.release() }
    }

    override suspend fun deleteSessionItems(sessionId: String) {
        safely(Unit) {
            dataClient.deleteDataItems(anyNode(SyncProtocol.journalSessionPath(sessionId)), DataClient.FILTER_PREFIX).await()
        }
        setWatchAlerts(sessionId, active = false)
    }

    override suspend fun setWatchAlerts(sessionId: String, active: Boolean) {
        val path = SyncProtocol.alertsPath(sessionId)
        if (active) put(path, ByteArray(0)) else safely(Unit) { dataClient.deleteDataItems(anyNode(path)).await() }
    }

    override suspend fun hasWatchAlerts(sessionId: String): Boolean = safely(false) {
        // The item stays readable after the watch is gone (out of range, switched off), so check the connection too.
        if (nodeClient.connectedNodes.await().isEmpty()) return@safely false
        val items = dataClient.getDataItems(anyNode(SyncProtocol.alertsPath(sessionId))).await()
        try { items.count > 0 } finally { items.release() }
    }

    override suspend fun allEntries(): List<WorkoutJournalEntry> = safely(emptyList()) {
        val items = dataClient.getDataItems(anyNode(SyncProtocol.JOURNAL_PREFIX), DataClient.FILTER_PREFIX).await()
        try { items.mapNotNull { decodeEntry(it) } } finally { items.release() }
    }

    override suspend fun publishCatalog(catalog: PlanCatalog) =
        put(SyncProtocol.CATALOG_PATH, SyncProtocol.encodeCatalog(catalog))

    override suspend fun catalog(): PlanCatalog? = safely(null) {
        val items = dataClient.getDataItems(anyNode(SyncProtocol.CATALOG_PATH)).await()
        try { items.firstNotNullOfOrNull { item -> json(item)?.let(SyncProtocol::decodeCatalog) } } finally { items.release() }
    }

    private suspend fun put(path: String, json: ByteArray) {
        safely(Unit) {
            val request = PutDataMapRequest.create(path).apply { dataMap.putByteArray(SyncProtocol.KEY_JSON, json) }
            // Urgent: delivered right away while connected (live mirroring), not batched.
            dataClient.putDataItem(request.asPutDataRequest().setUrgent()).await()
        }
    }

    /** Data Layer errors (no Wear OS app, no Play services) are logged, never thrown. */
    private suspend fun <T> safely(fallback: T, block: suspend () -> T): T = try {
        block()
    } catch (e: Exception) {
        Log.w(TAG, "Data Layer call failed", e)
        fallback
    }

    companion object {
        private const val TAG = "GymBuddySync"

        /** `wear:<path>` without a node: matches the items of all nodes (own and the other device's). */
        private fun anyNode(path: String): Uri = Uri.Builder().scheme("wear").path(path).build()

        /**
         * Decodes a batch of changed data items, e.g. from a WearableListenerService. Must be called
         * before the buffer is released. Deleted items are ignored (deletion only cleans up).
         */
        fun decode(events: DataEventBuffer): SyncBatch {
            val changed = events.filter { it.type == DataEvent.TYPE_CHANGED }.map { it.dataItem }
            val paths = changed.map { it.uri.path.orEmpty() }
            return SyncBatch(
                entries = changed.mapNotNull { decodeEntry(it) },
                catalog = changed.firstOrNull { it.uri.path == SyncProtocol.CATALOG_PATH }
                    ?.let { json(it) }?.let(SyncProtocol::decodeCatalog),
                finishedSessionIds = paths.mapNotNull(SyncProtocol::finishedSessionId).toSet(),
            )
        }

        private fun decodeEntry(item: DataItem): WorkoutJournalEntry? {
            if (!SyncProtocol.isJournalPath(item.uri.path.orEmpty())) return null
            return json(item)?.let { runCatching { SyncProtocol.decodeEntry(it) }.getOrNull() }
        }

        private fun json(item: DataItem): ByteArray? =
            DataMapItem.fromDataItem(item).dataMap.getByteArray(SyncProtocol.KEY_JSON)
    }
}
