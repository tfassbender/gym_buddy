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
    @Query("SELECT * FROM session WHERE id = :id")
    suspend fun getById(id: String): SessionWithExercises?

    // History is written once and never changed: a second insert of the same session is a bug.
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSession(session: SessionEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertExercises(exercises: List<SessionExerciseEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSets(sets: List<SetLogEntity>)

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
    suspend fun insert(session: SessionEntity, exercises: List<SessionExerciseEntity>, sets: List<SetLogEntity>) {
        insertSession(session)
        insertExercises(exercises)
        insertSets(sets)
    }
}

@Dao
interface JournalDao {

    @Query("SELECT * FROM workout_journal_entry WHERE sessionId = :sessionId ORDER BY timestamp, id")
    fun observe(sessionId: String): Flow<List<JournalEntryEntity>>

    /** All entries of all sessions in the journal (normally only the running workout). */
    @Query("SELECT * FROM workout_journal_entry ORDER BY timestamp, id")
    fun observeAll(): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM workout_journal_entry ORDER BY timestamp, id")
    suspend fun getAll(): List<JournalEntryEntity>

    @Query("SELECT * FROM workout_journal_entry WHERE sessionId = :sessionId ORDER BY timestamp, id")
    suspend fun getBySession(sessionId: String): List<JournalEntryEntity>

    @Query("SELECT DISTINCT sessionId FROM workout_journal_entry")
    suspend fun getSessionIds(): List<String>

    /** Duplicates (same id, e.g. received twice from the watch) are ignored. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entries: List<JournalEntryEntity>)

    @Query("DELETE FROM workout_journal_entry WHERE sessionId = :sessionId")
    suspend fun deleteSession(sessionId: String)
}
