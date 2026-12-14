package com.tfassbender.gymbuddy.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.tfassbender.gymbuddy.wear.ui.WearRoot
import com.tfassbender.gymbuddy.wear.ui.theme.GymBuddyWearTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            GymBuddyWearTheme {
                WearRoot()
            }
        }
    }
}
