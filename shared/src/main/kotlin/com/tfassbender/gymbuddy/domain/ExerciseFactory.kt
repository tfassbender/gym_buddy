package com.tfassbender.gymbuddy.domain

import com.tfassbender.gymbuddy.domain.catalog.ExerciseCatalog
import com.tfassbender.gymbuddy.domain.catalog.PredefinedExercise

/** Creates exercises from the catalog or from free text. */
object ExerciseFactory {

    /**
     * The setting keys are written in the current [language] and are plain user data afterwards
     * (doc/exercise-catalog.md, open point 3).
     */
    fun fromCatalog(entry: PredefinedExercise, language: String, settings: AppSettings, ids: IdGenerator) = Exercise(
        id = ids.newId(),
        nameKey = entry.key,
        type = entry.type,
        weightStepG = settings.weightStepG,
        defaultSettings = entry.settingKeys.map { ExerciseSetting(key = it.get(language), value = "") },
    )

    fun custom(name: String, type: ExerciseType, settings: AppSettings, ids: IdGenerator) = Exercise(
        id = ids.newId(),
        customName = name.trim(),
        type = type,
        weightStepG = settings.weightStepG,
    )
}

/** The name shown in the UI: the translated catalog name, or the free-text name. */
fun Exercise.displayName(language: String): String = exerciseDisplayName(nameKey, customName, language)

/** Also used for the exercise snapshots of a running workout, which carry the same two name fields. */
fun exerciseDisplayName(nameKey: String?, customName: String?, language: String): String =
    customName ?: nameKey?.let { ExerciseCatalog.find(it)?.name?.get(language) } ?: nameKey.orEmpty()
