package com.tfassbender.gymbuddy.wear.data

import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.WearableListenerService
import com.tfassbender.gymbuddy.sync.DataLayerSync
import com.tfassbender.gymbuddy.wear.GymBuddyWearApp
import com.tfassbender.gymbuddy.wear.workout.WearWorkoutService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * Receives the plan catalog, the phone's journal entries and "session finished" notes, also while the
 * watch app is closed, so the watch can start workouts from current plans without the phone.
 */
class WatchSyncListenerService : WearableListenerService() {

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        // Decode before returning: the buffer is released afterwards.
        val batch = DataLayerSync.decode(dataEvents)
        val container = (application as GymBuddyWearApp).container
        // Listener callbacks run on a background thread, so blocking here is fine.
        runBlocking {
            container.catalogStore.load() // the vibration and heart rate settings, if the app was not running
            container.workoutRepository.receive(batch)
            // A workout started on the phone: without the service there are no vibrations and no heart rate.
            if (batch.entries.isNotEmpty() && container.workoutRepository.running.first() != null) {
                WearWorkoutService.startFromBackground(this@WatchSyncListenerService)
            }
        }
    }
}
