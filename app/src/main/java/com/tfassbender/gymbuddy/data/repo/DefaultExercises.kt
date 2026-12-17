package com.tfassbender.gymbuddy.data.repo

import com.tfassbender.gymbuddy.data.settings.SettingsRepository
import com.tfassbender.gymbuddy.domain.ExerciseFactory
import com.tfassbender.gymbuddy.domain.IdGenerator
import kotlinx.coroutines.flow.first

/** The common gym exercises a new user starts with, instead of an empty list. */
class DefaultExercises(
    private val exercises: ExerciseRepository,
    private val settings: SettingsRepository,
    private val ids: IdGenerator,
    private val language: () -> String,
) {
    /**
     * Once per installation, and only if there are no exercises: someone who already set up their own
     * exercises gets nothing added unasked, and deleted defaults do not come back.
     */
    suspend fun addOnFirstStart() {
        if (settings.areDefaultExercisesHandled()) return
        if (exercises.allExercises.first().isEmpty()) addMissing()
        settings.setDefaultExercisesHandled()
    }

    suspend fun addMissing() {
        val existing = exercises.allExercises.first()
        exercises.saveAll(ExerciseFactory.missingDefaults(existing, language(), settings.current(), ids))
    }
}
