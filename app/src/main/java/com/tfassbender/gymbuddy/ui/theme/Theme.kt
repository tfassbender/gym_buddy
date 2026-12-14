package com.tfassbender.gymbuddy.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Colors from the mockups (doc/mockups): black background, orange accent.
object GymBuddyColors {
    val Orange = Color(0xFFFF7A1A)
    val OrangeDim = Color(0xFF2E1A0C)
    val Background = Color(0xFF0E0E10)
    val Surface = Color(0xFF1C1C1F)
    val SurfaceHigh = Color(0xFF26262A)
    val Outline = Color(0xFF34343A)
    val TextPrimary = Color(0xFFF5F5F7)
    val TextSecondary = Color(0xFFA1A1A8)
    val Error = Color(0xFFFF5A52)
}

// The app has only a dark theme (plan.md §5), so the system light/dark setting is ignored.
private val DarkColors = darkColorScheme(
    primary = GymBuddyColors.Orange,
    onPrimary = Color.Black,
    primaryContainer = GymBuddyColors.OrangeDim,
    onPrimaryContainer = GymBuddyColors.Orange,
    secondary = GymBuddyColors.Orange,
    onSecondary = Color.Black,
    // Tonal buttons (+/-, pause) are dark grey, not the default purple tint.
    secondaryContainer = GymBuddyColors.SurfaceHigh,
    onSecondaryContainer = GymBuddyColors.TextPrimary,
    background = GymBuddyColors.Background,
    onBackground = GymBuddyColors.TextPrimary,
    surface = GymBuddyColors.Background,
    onSurface = GymBuddyColors.TextPrimary,
    surfaceVariant = GymBuddyColors.Surface,
    onSurfaceVariant = GymBuddyColors.TextSecondary,
    surfaceContainer = GymBuddyColors.Surface,
    surfaceContainerHigh = GymBuddyColors.SurfaceHigh,
    outline = GymBuddyColors.Outline,
    error = GymBuddyColors.Error,
)

@Composable
fun GymBuddyTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DarkColors, content = content)
}
