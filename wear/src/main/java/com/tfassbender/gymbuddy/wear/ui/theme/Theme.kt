package com.tfassbender.gymbuddy.wear.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme

// Same palette as the phone (mockups), on pure black: black pixels are off on OLED watch screens.
object GymBuddyWearColors {
    val Orange = Color(0xFFFF7A1A)
    val OrangeDim = Color(0xFF2E1A0C)
    val Surface = Color(0xFF1C1C1F)
    val SurfaceHigh = Color(0xFF2A2A2E)
    val TextPrimary = Color(0xFFF5F5F7)
    val TextSecondary = Color(0xFFA1A1A8)
}

private val WearColors = ColorScheme(
    primary = GymBuddyWearColors.Orange,
    onPrimary = Color.Black,
    primaryContainer = GymBuddyWearColors.OrangeDim,
    onPrimaryContainer = GymBuddyWearColors.Orange,
    background = Color.Black,
    onBackground = GymBuddyWearColors.TextPrimary,
    surfaceContainer = GymBuddyWearColors.Surface,
    surfaceContainerHigh = GymBuddyWearColors.SurfaceHigh,
    onSurface = GymBuddyWearColors.TextPrimary,
    onSurfaceVariant = GymBuddyWearColors.TextSecondary,
)

@Composable
fun GymBuddyWearTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = WearColors, content = content)
}
