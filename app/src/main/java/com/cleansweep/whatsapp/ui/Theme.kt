package com.cleansweep.whatsapp.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * ChatSweep's own palette.
 *
 * Deliberately not Material You dynamic colour: the app's job is to show sizes
 * and destructive actions, so the accent is a calm mint that reads as "space
 * recovered", and red is reserved for the one irreversible button.
 */
object Palette {
    val Background = Color(0xFF0F1113)
    val Surface = Color(0xFF171A1C)
    val SurfaceVariant = Color(0xFF23282B)
    val Primary = Color(0xFF9BE3B8)
    val OnPrimary = Color(0xFF06251A)
    val Secondary = Color(0xFF8FD3E8)
    val Error = Color(0xFFE05252)
    val DangerText = Color(0xFFFF8A80)
    val OnSurface = Color(0xFFE6EAE8)
    val OnSurfaceVariant = Color(0xFFA7B0AC)
    val Warning = Color(0xFFF0C674)
}

@Composable
fun ChatSweepTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Palette.Background,
            surface = Palette.Surface,
            surfaceVariant = Palette.SurfaceVariant,
            primary = Palette.Primary,
            onPrimary = Palette.OnPrimary,
            secondary = Palette.Secondary,
            error = Palette.Error,
            onSurface = Palette.OnSurface,
            onSurfaceVariant = Palette.OnSurfaceVariant
        ),
        content = content
    )
}
