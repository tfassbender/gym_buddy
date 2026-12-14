package com.tfassbender.gymbuddy.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.tfassbender.gymbuddy.domain.ExerciseSetting
import com.tfassbender.gymbuddy.domain.ExerciseType

@Entity(tableName = "exercise")
data class ExerciseEntity(
    @PrimaryKey val id: String,
    val nameKey: String?,
    val customName: String?,
    val type: ExerciseType,
    val weightStepG: Int,
    val defaultSettings: List<ExerciseSetting>,
    val info: String?,
    val location: String?,
    val photoUri: String?,
    val archived: Boolean,
)

@Entity(tableName = "plan")
data class PlanEntity(
    @PrimaryKey val id: String,
    val name: String,
    val position: Int,
    val restBetweenSetsSec: Int,
    val restBetweenExercisesSec: Int,
    val archived: Boolean,
)

// Deleting a plan deletes its items; an exercise in use cannot be deleted (it is archived instead).
@Entity(
    tableName = "plan_item",
    foreignKeys = [
        ForeignKey(entity = PlanEntity::class, parentColumns = ["id"], childColumns = ["planId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = ExerciseEntity::class, parentColumns = ["id"], childColumns = ["exerciseId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("planId"), Index("exerciseId")],
)
data class PlanItemEntity(
    @PrimaryKey val id: String,
    val planId: String,
    val exerciseId: String,
    val position: Int,
    val settings: List<ExerciseSetting>,
    val restBetweenSetsSec: Int?,
    val restAfterExerciseSec: Int?,
    val note: String?,
)

@Entity(
    tableName = "plan_item_set",
    foreignKeys = [
        ForeignKey(entity = PlanItemEntity::class, parentColumns = ["id"], childColumns = ["planItemId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("planItemId")],
)
data class PlanItemSetEntity(
    @PrimaryKey val id: String,
    val planItemId: String,
    val setNumber: Int,
    @Embedded(prefix = "target_") val target: SetValuesColumns,
)
