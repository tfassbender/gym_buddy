package com.tfassbender.gymbuddy.wear.data

import android.content.Context
import android.util.Log
import com.tfassbender.gymbuddy.domain.PlanCatalog
import com.tfassbender.gymbuddy.domain.sync.SyncProtocol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The watch's read-only copy of plans and exercises: one JSON file, replaced as a whole on every sync
 * (data-model.md D9). Lets the watch start workouts without the phone.
 */
class CatalogStore(context: Context) {
    private val file = File(context.filesDir, FILE_NAME)
    private val _catalog = MutableStateFlow<PlanCatalog?>(null)
    val catalog: StateFlow<PlanCatalog?> = _catalog.asStateFlow()

    suspend fun load() = withContext(Dispatchers.IO) {
        if (_catalog.value != null || !file.exists()) return@withContext
        _catalog.value = runCatching { SyncProtocol.decodeCatalog(file.readBytes()) }
            .onFailure { Log.w(TAG, "Stored catalog unreadable, waiting for the next sync", it) }
            .getOrNull()
    }

    /** Keeps the newer catalog; an older one (e.g. delivered late) is ignored. */
    suspend fun save(catalog: PlanCatalog) = withContext(Dispatchers.IO) {
        val current = _catalog.value
        if (current != null && current.createdAt > catalog.createdAt) return@withContext
        // Write to a temp file first, so a crash cannot leave a half-written catalog.
        val temp = File(file.parentFile, "$FILE_NAME.tmp")
        temp.writeBytes(SyncProtocol.encodeCatalog(catalog))
        temp.renameTo(file)
        _catalog.value = catalog
    }

    private companion object {
        const val FILE_NAME = "plan_catalog.json"
        const val TAG = "GymBuddyCatalog"
    }
}
