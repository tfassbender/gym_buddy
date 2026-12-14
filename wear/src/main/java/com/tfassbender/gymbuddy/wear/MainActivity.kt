package com.tfassbender.gymbuddy.wear

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.wear.ambient.AmbientLifecycleObserver
import com.tfassbender.gymbuddy.wear.ui.WearRoot
import com.tfassbender.gymbuddy.wear.workout.HeartRateTracker
import com.tfassbender.gymbuddy.wear.ui.theme.GymBuddyWearTheme

class MainActivity : ComponentActivity() {

    private val isAmbient = mutableStateOf(false)

    /**
     * Ambient mode support: when the screen dims (wrist down, timeout) the app stays visible with a
     * reduced screen instead of disappearing (plan.md §3). Together with the Ongoing Activity of the
     * workout service, waking the watch shows the app again, not the watch face.
     */
    private val ambientCallback = object : AmbientLifecycleObserver.AmbientLifecycleCallback {
        override fun onEnterAmbient(ambientDetails: AmbientLifecycleObserver.AmbientDetails) {
            isAmbient.value = true
        }

        override fun onExitAmbient() {
            isAmbient.value = false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycle.addObserver(AmbientLifecycleObserver(this, ambientCallback))
        requestNotificationPermission()
        setContent {
            GymBuddyWearTheme {
                WearRoot(isAmbient = isAmbient.value)
            }
        }
    }

    /**
     * The workout notification carries the Ongoing Activity, which keeps the app in front when the
     * screen turns off. Without this permission (Android 13+) the notification is hidden, the Ongoing
     * Activity with it, and the watch returns to the watch face. So ask on the first start.
     */
    private fun requestNotificationPermission() {
        // Asked together with the heart rate permission (Health Services exercise during a workout).
        val missing = listOf(Manifest.permission.POST_NOTIFICATIONS, HeartRateTracker.permission())
            .filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) requestPermissions(missing.toTypedArray(), REQUEST_NOTIFICATIONS)
    }

    private companion object {
        const val REQUEST_NOTIFICATIONS = 1
    }
}
