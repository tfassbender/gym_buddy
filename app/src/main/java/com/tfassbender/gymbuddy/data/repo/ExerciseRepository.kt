package com.tfassbender.gymbuddy.data.repo

import com.tfassbender.gymbuddy.data.db.ExerciseDao
import com.tfassbender.gymbuddy.data.db.toDomain
import com.tfassbender.gymbuddy.data.db.toEntity
import com.tfassbender.gymbuddy.domain.Exercise
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ExerciseRepository(private val dao: ExerciseDao) {

    /** Exercises that are not archived, for lists and pickers. */
    val activeExercises: Flow<List<Exercise>> = dao.observeActive().map { list -> list.map { it.toDomain() } }

    /** All exercises including archived ones: plans and history may still refer to archived exercises. */
    val allExercises: Flow<List<Exercise>> = dao.observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun get(id: String): Exercise? = dao.getById(id)?.toDomain()

    suspend fun save(exercise: Exercise) {
        // Blank keys would show up as empty rows on the watch; values may be empty (filled in later).
        val cleaned = exercise.copy(defaultSettings = exercise.defaultSettings.filter { it.key.isNotBlank() })
        dao.upsert(cleaned.toEntity())
    }

    suspend fun saveAll(exercises: List<Exercise>) = dao.upsertAll(exercises.map { it.toEntity() })

    /** Exercises are archived instead of deleted, so plans and history keep their references. */
    suspend fun archive(id: String) {
        val exercise = get(id) ?: return
        dao.upsert(exercise.copy(archived = true).toEntity())
    }
}
