package com.tfassbender.gymbuddy.wear

import android.app.Application

class GymBuddyWearApp : Application() {
    lateinit var container: WearContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = WearContainer(this)
    }
}
