package com.tfassbender.gymbuddy.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDao {

    @Query("SELECT * FROM exercise WHERE archived = 0")
    fun observeActive(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercise")
    fun observeAll(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercise")
    suspend fun getAll(): List<ExerciseEntity>

    @Query("SELECT * FROM exercise WHERE id = :id")
    suspend fun getById(id: String): ExerciseEntity?

    @Upsert
    suspend fun upsert(exercise: ExerciseEntity)

    @Upsert
    suspend fun upsertAll(exercises: List<ExerciseEntity>)

    @Query("DELETE FROM exercise")
    suspend fun deleteAll()
}

@Dao
interface PlanDao {

    @Transaction
    @Query("SELECT * FROM plan WHERE archived = 0 ORDER BY position")
    fun observeActive(): Flow<List<PlanWithItems>>

    @Transaction
    @Query("SELECT * FROM plan ORDER BY position")
    suspend fun getAll(): List<PlanWithItems>

    @Transaction
    @Query("SELECT * FROM plan WHERE id = :id")
    suspend fun getById(id: String): PlanWithItems?

    @Upsert
    suspend fun upsertPlan(plan: PlanEntity)

    @Upsert
    suspend fun upsertItems(items: List<PlanItemEntity>)

    @Upsert
    suspend fun upsertSets(sets: List<PlanItemSetEntity>)

    @Query("UPDATE plan SET position = :position WHERE id = :planId")
    suspend fun setPosition(planId: String, position: Int)

    @Transaction
    suspend fun updatePositions(positions: List<Pair<String, Int>>) {
        positions.forEach { (planId, position) -> setPosition(planId, position) }
    }

    @Query("DELETE FROM plan")
    suspend fun deleteAll()

    @Query("DELETE FROM plan_item WHERE planId = :planId")
    suspend fun deleteItemsOfPlan(planId: String)

    /** Replaces a plan with all its items and sets (the aggregate is always saved as a whole). */
    @Transaction
    suspend fun replace(plan: PlanEntity, items: List<PlanItemEntity>, sets: List<PlanItemSetEntity>) {
        upsertPlan(plan)
        deleteItemsOfPlan(plan.id) // cascades to the sets
        upsertItems(items)
        upsertSets(sets)
    }
}

@Dao
interface SessionDao {

    @Transaction
    @Query("SELECT * FROM session ORDER BY startedAt DESC")
    fun observeAll(): Flow<List<SessionWithExercises>>

    @Transaction
    @Query("SELECT * FROM session ORDER BY startedAt")
    suspend fun getAll(): List<SessionWithExercises>

    /** Cascades to the exercises and sets of the sessions. */
    @Query("DELETE FROM session")
    suspend fun deleteAll()

    /** Removes one workout from the history; cascades to its exercises and sets. */
    @Query("DELETE FROM session WHERE id = :id")
    suspend fun deleteById(id: String)

    @Transaction
    @Query("SELECT * FROM session WHERE id = :id")
    suspend fun getById(id: String): SessionWithExercises?

    // History is written once and never changed: a second insert of the same session is a bug.
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSession(session: SessionEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertExercises(exercises: List<SessionExerciseEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSets(sets: List<SetLogEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertHeartRate(samples: List<HeartRateSampleEntity>)

    @Query("SELECT * FROM heart_rate_sample WHERE sessionId = :sessionId ORDER BY time")
    suspend fun heartRate(sessionId: String): List<HeartRateSampleEntity>

    /** The weight of the last done set of an exercise, for exercises added during a workout. */
    @Query(
        """SELECT sl.actual_weightG FROM set_log sl
           JOIN session_exercise se ON sl.sessionExerciseId = se.id
           JOIN session s ON se.sessionId = s.id
           WHERE se.exerciseId = :exerciseId AND sl.actual_weightG IS NOT NULL
           ORDER BY s.startedAt DESC, sl.setNumber DESC LIMIT 1""",
    )
    suspend fun lastWeightG(exerciseId: String): Int?

    @Transaction
    suspend fun insert(rows: SessionRows) {
        insertSession(rows.session)
        insertExercises(rows.exercises)
        insertSets(rows.sets)
        insertHeartRate(rows.heartRate)
    }
}
