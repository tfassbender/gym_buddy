package com.tfassbender.gymbuddy.data.sync

import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.WearableListenerService
import com.tfassbender.gymbuddy.GymBuddyApp
import com.tfassbender.gymbuddy.sync.DataLayerSync
import kotlinx.coroutines.runBlocking

/**
 * Receives the watch's journal entries, also while the phone app is closed: a workout started on the
 * watch shows up on the phone, and a workout ended on the watch is stored in the history.
 */
class PhoneSyncListenerService : WearableListenerService() {

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        // Decode before returning: the buffer is released afterwards.
        val batch = DataLayerSync.decode(dataEvents)
        if (batch.entries.isEmpty()) return
        val workouts = (application as GymBuddyApp).container.workoutRepository
        // Listener callbacks run on a background thread, so blocking here is fine.
        runBlocking { workouts.receive(batch.entries) }
    }
}
