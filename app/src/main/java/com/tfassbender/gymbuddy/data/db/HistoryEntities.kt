package com.tfassbender.gymbuddy.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.tfassbender.gymbuddy.domain.Device
import com.tfassbender.gymbuddy.domain.ExerciseSetting

// History references plans, plan items and sets only loosely (no foreign keys): they may be deleted
// later, while the session must stay. Exercises are archived instead of deleted, so that key is enforced.

@Entity(tableName = "session", indices = [Index("startedAt")])
data class SessionEntity(
    @PrimaryKey val id: String,
    val planId: String?,
    val planName: String?,
    val startedOn: Device,
    val startedAt: Long,
    val endedAt: Long,
    val pausedDurationSec: Int,
    val avgHeartRate: Int?,
)

@Entity(
    tableName = "session_exercise",
    foreignKeys = [
        ForeignKey(entity = SessionEntity::class, parentColumns = ["id"], childColumns = ["sessionId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = ExerciseEntity::class, parentColumns = ["id"], childColumns = ["exerciseId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("sessionId"), Index("exerciseId")],
)
data class SessionExerciseEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val exerciseId: String,
    val planItemId: String?,
    val position: Int,
    val skipped: Boolean,
    val settings: List<ExerciseSetting>,
    val note: String?,
)

@Entity(
    tableName = "set_log",
    foreignKeys = [
        ForeignKey(entity = SessionExerciseEntity::class, parentColumns = ["id"], childColumns = ["sessionExerciseId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("sessionExerciseId")],
)
data class SetLogEntity(
    @PrimaryKey val id: String,
    val sessionExerciseId: String,
    val planItemSetId: String?,
    val setNumber: Int,
    @Embedded(prefix = "target_") val target: SetValuesColumns,
    /** All columns null = set not done. */
    @Embedded(prefix = "actual_") val actual: SetValuesColumns?,
    val completedAt: Long?,
    val heartRate: Int?,
)

/** The journal of a running workout. Deleted once the session is stored (data-model.md D11). */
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
