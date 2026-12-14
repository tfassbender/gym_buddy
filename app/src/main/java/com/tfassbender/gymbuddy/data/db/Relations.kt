package com.tfassbender.gymbuddy.data.db

import androidx.room.Embedded
import androidx.room.Relation

/** A plan with its items and their sets, loaded in one query. */
data class PlanWithItems(
    @Embedded val plan: PlanEntity,
    @Relation(entity = PlanItemEntity::class, parentColumn = "id", entityColumn = "planId")
    val items: List<PlanItemWithSets>,
)

data class PlanItemWithSets(
    @Embedded val item: PlanItemEntity,
    @Relation(parentColumn = "id", entityColumn = "planItemId")
    val sets: List<PlanItemSetEntity>,
)

/** A session with its exercises and their sets, loaded in one query. */
data class SessionWithExercises(
    @Embedded val session: SessionEntity,
    @Relation(entity = SessionExerciseEntity::class, parentColumn = "id", entityColumn = "sessionId")
    val exercises: List<SessionExerciseWithSets>,
)

data class SessionExerciseWithSets(
    @Embedded val exercise: SessionExerciseEntity,
    @Relation(parentColumn = "id", entityColumn = "sessionExerciseId")
    val sets: List<SetLogEntity>,
)
