package com.tfassbender.gymbuddy.wear.data

import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.WearableListenerService
import com.tfassbender.gymbuddy.sync.DataLayerSync
import com.tfassbender.gymbuddy.wear.GymBuddyWearApp
import kotlinx.coroutines.runBlocking

/**
 * Receives the plan catalog, the phone's journal entries and "session finished" notes, also while the
 * watch app is closed, so the watch can start workouts from current plans without the phone.
 */
class WatchSyncListenerService : WearableListenerService() {

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        // Decode before returning: the buffer is released afterwards.
        val batch = DataLayerSync.decode(dataEvents)
        val workouts = (application as GymBuddyWearApp).container.workoutRepository
        // Listener callbacks run on a background thread, so blocking here is fine.
        runBlocking { workouts.receive(batch) }
    }
}
