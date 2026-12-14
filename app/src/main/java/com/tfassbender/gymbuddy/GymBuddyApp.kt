package com.tfassbender.gymbuddy

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

class GymBuddyApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Lives as long as the process: keeps the watch's copy of the plans up to date.
        container.catalogPublisher.start(CoroutineScope(SupervisorJob()))
    }
}
