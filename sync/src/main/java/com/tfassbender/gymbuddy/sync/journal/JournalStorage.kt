package com.tfassbender.gymbuddy.sync.journal

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import com.tfassbender.gymbuddy.domain.Device
import com.tfassbender.gymbuddy.domain.GymBuddyJson
import com.tfassbender.gymbuddy.domain.JournalEntryPayload
import com.tfassbender.gymbuddy.domain.WorkoutJournalEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

// The workout journal in Room. Used by the phone database and the watch database (each includes the
// entity and DAO in its own @Database), so both devices store the journal the same way.

/** One journal entry. Deleted once the phone has stored the session (data-model.md D11). */
@Entity(tableName = "workout_journal_entry", indices = [Index("sessionId")])
data class JournalEntryEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val device: Device,
    val timestamp: Long,
    /** Entry type (e.g. "SetCompleted"), also contained in [payload]; a column of its own for queries. */
    val type: String,
    /** The serialized JournalEntryPayload. */
    val payload: String,
)

@Dao
interface JournalDao {

    /** All entries of all sessions in the journal (normally only the running workout). */
    @Query("SELECT * FROM workout_journal_entry ORDER BY timestamp, id")
    fun observeAll(): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM workout_journal_entry ORDER BY timestamp, id")
    suspend fun getAll(): List<JournalEntryEntity>

    @Query("SELECT * FROM workout_journal_entry WHERE sessionId = :sessionId ORDER BY timestamp, id")
    suspend fun getBySession(sessionId: String): List<JournalEntryEntity>

    /** Duplicates (same id, e.g. received twice from the other device) are ignored. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entries: List<JournalEntryEntity>)

    @Query("DELETE FROM workout_journal_entry WHERE sessionId = :sessionId")
    suspend fun deleteSession(sessionId: String)
}

fun WorkoutJournalEntry.toEntity(): JournalEntryEntity {
    val payloadJson = GymBuddyJson.encodeToString(JournalEntryPayload.serializer(), payload)
    // The "type" discriminator written by kotlinx.serialization is the entry type (e.g. "SetCompleted").
    val type = GymBuddyJson.parseToJsonElement(payloadJson).jsonObject.getValue("type").jsonPrimitive.content
    return JournalEntryEntity(id, sessionId, device, timestamp, type, payloadJson)
}

fun JournalEntryEntity.toDomain() = WorkoutJournalEntry(
    id = id, sessionId = sessionId, device = device, timestamp = timestamp,
    payload = GymBuddyJson.decodeFromString(JournalEntryPayload.serializer(), payload),
)
