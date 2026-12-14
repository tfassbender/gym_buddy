package com.tfassbender.gymbuddy

import android.content.ContentResolver
import android.content.Context
import com.tfassbender.gymbuddy.data.backup.BackupRepository
import com.tfassbender.gymbuddy.data.db.GymBuddyDatabase
import com.tfassbender.gymbuddy.data.repo.ExerciseRepository
import com.tfassbender.gymbuddy.data.repo.PlanRepository
import com.tfassbender.gymbuddy.data.repo.WorkoutRepository
import com.tfassbender.gymbuddy.data.settings.SettingsRepository
import com.tfassbender.gymbuddy.data.sync.CatalogPublisher
import com.tfassbender.gymbuddy.sync.DataLayerSync
import com.tfassbender.gymbuddy.sync.JournalSync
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
    /** Phone <-> watch sync over the Wearable Data Layer. */
    val sync: JournalSync by lazy { DataLayerSync(context) }
    val workoutRepository: WorkoutRepository by lazy { WorkoutRepository(database, ids, sync) }
    val backupRepository: BackupRepository by lazy { BackupRepository(database) }
    /** For reading and writing backup files the user picked. */
    val contentResolver: ContentResolver = context.contentResolver
    val catalogPublisher: CatalogPublisher by lazy {
        CatalogPublisher(exerciseRepository, planRepository, settingsRepository, sync)
    }
}
