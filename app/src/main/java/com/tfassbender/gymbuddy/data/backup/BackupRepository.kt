package com.tfassbender.gymbuddy.data.backup

import androidx.room.withTransaction
import com.tfassbender.gymbuddy.data.db.GymBuddyDatabase
import com.tfassbender.gymbuddy.data.db.toDomain
import com.tfassbender.gymbuddy.data.db.toEntity
import com.tfassbender.gymbuddy.data.db.toRows
import com.tfassbender.gymbuddy.domain.Backup
import com.tfassbender.gymbuddy.domain.BodyData
import com.tfassbender.gymbuddy.domain.GymBuddyJson

/** Why a restore was refused. */
enum class RestoreError { UNREADABLE, NEWER_VERSION, WORKOUT_RUNNING }

class RestoreException(val error: RestoreError, cause: Throwable? = null) : Exception(error.name, cause)

/**
 * Backup and restore of all data as one JSON file (plan.md §2 "Data"). The database is deleted when the
 * app is uninstalled, so this is the way to keep the data. Journal entries and settings are not included,
 * except the body data.
 */
class BackupRepository(
    private val database: GymBuddyDatabase,
    private val clock: () -> Long = System::currentTimeMillis,
    private val readBody: suspend () -> BodyData? = { null },
    private val writeBody: suspend (BodyData) -> Unit = {},
) {

    suspend fun export(): String {
        val backup = Backup(
            exportedAt = clock(),
            exercises = database.exerciseDao().getAll().map { it.toDomain() },
            plans = database.planDao().getAll().map { it.toDomain() },
            sessions = database.sessionDao().let { dao -> dao.getAll().map { it.toDomain(dao.heartRate(it.session.id)) } },
            body = readBody(),
        )
        return GymBuddyJson.encodeToString(Backup.serializer(), backup)
    }

    /**
     * Replaces all exercises, plans and sessions with the backup's, in one transaction (all or nothing).
     * Body data is only replaced if the backup has some.
     * Refused while a workout runs, because the running workout refers to the current data.
     */
    suspend fun restore(json: String, workoutRunning: Boolean) {
        if (workoutRunning) throw RestoreException(RestoreError.WORKOUT_RUNNING)
        val backup = try {
            GymBuddyJson.decodeFromString(Backup.serializer(), json)
        } catch (e: Exception) {
            throw RestoreException(RestoreError.UNREADABLE, e)
        }
        if (backup.schemaVersion > Backup.CURRENT_SCHEMA_VERSION) throw RestoreException(RestoreError.NEWER_VERSION)
        database.withTransaction {
            // Sessions and plans first: they refer to the exercises.
            database.sessionDao().deleteAll()
            database.planDao().deleteAll()
            database.exerciseDao().deleteAll()
            database.exerciseDao().upsertAll(backup.exercises.map { it.toEntity() })
            backup.plans.forEach { plan -> plan.toRows().let { database.planDao().replace(it.plan, it.items, it.sets) } }
            backup.sessions.forEach { session -> database.sessionDao().insert(session.toRows()) }
        }
        backup.body?.takeIf { it != BodyData() }?.let { writeBody(it) }
    }
}
