package com.tfassbender.gymbuddy.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.wear.ambient.AmbientLifecycleObserver
import com.tfassbender.gymbuddy.wear.ui.WearRoot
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
        setContent {
            GymBuddyWearTheme {
                WearRoot(isAmbient = isAmbient.value)
            }
        }
    }
}
