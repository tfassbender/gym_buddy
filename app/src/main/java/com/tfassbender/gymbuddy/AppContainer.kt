package com.tfassbender.gymbuddy

import android.content.Context
import com.tfassbender.gymbuddy.data.db.GymBuddyDatabase
import com.tfassbender.gymbuddy.data.repo.ExerciseRepository
import com.tfassbender.gymbuddy.data.repo.PlanRepository
import com.tfassbender.gymbuddy.data.repo.WorkoutRepository
import com.tfassbender.gymbuddy.data.settings.SettingsRepository
import com.tfassbender.gymbuddy.domain.IdGenerator

/**
 * Manual dependency wiring: creates the long-lived objects once per process.
 * ViewModels get their repositories from here (no DI framework, the app is small enough).
 */
class AppContainer(context: Context) {
    private val database: GymBuddyDatabase by lazy { GymBuddyDatabase.create(context) }

    val ids: IdGenerator = IdGenerator.Random
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(context) }
    val exerciseRepository: ExerciseRepository by lazy { ExerciseRepository(database.exerciseDao()) }
    val planRepository: PlanRepository by lazy { PlanRepository(database.planDao()) }
    val workoutRepository: WorkoutRepository by lazy { WorkoutRepository(database, ids) }
}
