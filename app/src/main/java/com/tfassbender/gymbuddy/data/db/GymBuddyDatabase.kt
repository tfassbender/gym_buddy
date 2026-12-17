package com.tfassbender.gymbuddy.data.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.tfassbender.gymbuddy.sync.journal.JournalDao
import com.tfassbender.gymbuddy.sync.journal.JournalEntryEntity

@Database(
    entities = [
        ExerciseEntity::class,
        PlanEntity::class,
        PlanItemEntity::class,
        PlanItemSetEntity::class,
        SessionEntity::class,
        SessionExerciseEntity::class,
        SetLogEntity::class,
        HeartRateSampleEntity::class,
        JournalEntryEntity::class,
    ],
    version = 2,
    autoMigrations = [
        AutoMigration(from = 1, to = 2), // new table heart_rate_sample
    ],
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class GymBuddyDatabase : RoomDatabase() {
    abstract fun exerciseDao(): ExerciseDao
    abstract fun planDao(): PlanDao
    abstract fun sessionDao(): SessionDao
    abstract fun journalDao(): JournalDao

    companion object {
        private const val FILE_NAME = "gym_buddy.db"

        fun create(context: Context): GymBuddyDatabase =
            Room.databaseBuilder(context, GymBuddyDatabase::class.java, FILE_NAME).build()
    }
}
