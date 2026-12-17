package com.tfassbender.gymbuddy.wear

import android.content.Context
import com.tfassbender.gymbuddy.domain.IdGenerator
import com.tfassbender.gymbuddy.sync.DataLayerSync
import com.tfassbender.gymbuddy.sync.JournalSync
import com.tfassbender.gymbuddy.wear.data.CatalogStore
import com.tfassbender.gymbuddy.wear.data.WearDatabase
import com.tfassbender.gymbuddy.wear.data.WearWorkoutRepository
import com.tfassbender.gymbuddy.wear.workout.HeartRateTracker

/** Manual dependency wiring of the watch app (same approach as the phone's AppContainer). */
class WearContainer(context: Context) {
    private val database: WearDatabase by lazy { WearDatabase.create(context) }

    val ids: IdGenerator = IdGenerator.Random
    val sync: JournalSync by lazy { DataLayerSync(context) }
    val catalogStore: CatalogStore by lazy { CatalogStore(context) }
    val workoutRepository: WearWorkoutRepository by lazy { WearWorkoutRepository(database, catalogStore, sync, ids, heartRate::drain) }
    val heartRate: HeartRateTracker by lazy { HeartRateTracker(context) }
}
