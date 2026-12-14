package com.tfassbender.gymbuddy.wear.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.tfassbender.gymbuddy.sync.journal.JournalDao
import com.tfassbender.gymbuddy.sync.journal.JournalEntryEntity

/**
 * The watch only stores the journal of its workouts until the phone has stored them (data-model.md §8).
 * Plans and exercises are a read-only JSON copy ([CatalogStore]), not Room tables (D9).
 */
@Database(entities = [JournalEntryEntity::class], version = 1, exportSchema = true)
abstract class WearDatabase : RoomDatabase() {
    abstract fun journalDao(): JournalDao

    companion object {
        fun create(context: Context): WearDatabase =
            Room.databaseBuilder(context, WearDatabase::class.java, "gym_buddy_wear.db").build()
    }
}
