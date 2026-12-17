package com.tfassbender.gymbuddy

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class GymBuddyApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Lives as long as the process: keeps the watch's copy of the plans up to date.
        val scope = CoroutineScope(SupervisorJob())
        container.catalogPublisher.start(scope)
        scope.launch { container.defaultExercises.addOnFirstStart() }
    }
}
