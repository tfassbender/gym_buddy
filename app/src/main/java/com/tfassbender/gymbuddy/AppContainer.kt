package com.tfassbender.gymbuddy

import android.content.Context
import com.tfassbender.gymbuddy.data.db.GymBuddyDatabase

/**
 * Manual dependency wiring: creates the long-lived objects once per process.
 * ViewModels get their repositories from here (no DI framework, the app is small enough).
 */
class AppContainer(context: Context) {
    val database: GymBuddyDatabase by lazy { GymBuddyDatabase.create(context) }
}
