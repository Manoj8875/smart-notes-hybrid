package com.manoj.smartnotes.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Material 3 theme mirroring the web app's palette (styles.css) so both
 * platforms feel like one product:
 * indigo/violet brand, soft grey-blue background, green = on-device,
 * blue = cloud.
 */
object SmartNotesColors {
    val Bg = Color(0xFFF6F7FB)
    val Card = Color(0xFFFFFFFF)
    val Ink = Color(0xFF1C2333)
    val Muted = Color(0xFF68738A)
    val Line = Color(0xFFE3E7F0)
    val Accent = Color(0xFF4F46E5)
    val Accent2 = Color(0xFF7C3AED)
    val AccentDark = Color(0xFF312E81)
    val Device = Color(0xFF0E7A3D)
    val DeviceBg = Color(0xFFE5F6EC)
    val Cloud = Color(0xFF1D4ED8)
    val CloudBg = Color(0xFFE7EEFC)
    val WaitBg = Color(0xFFFFF3D6)
    val WaitInk = Color(0xFF8A6100)
    val Amber = Color(0xFFFBBF24)
    val Danger = Color(0xFFB3261E)
    val DangerBg = Color(0xFFFDECEB)
    val DangerLine = Color(0xFFF3B8B3)

    /** The header gradient, same stops as the web topbar. */
    val HeaderGradient = Brush.horizontalGradient(
        colors = listOf(AccentDark, Accent, Accent2)
    )
}

private val LightColors = lightColorScheme(
    primary = SmartNotesColors.Accent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEEF0FE),
    onPrimaryContainer = SmartNotesColors.AccentDark,
    secondary = SmartNotesColors.Accent2,
    background = SmartNotesColors.Bg,
    onBackground = SmartNotesColors.Ink,
    surface = SmartNotesColors.Card,
    onSurface = SmartNotesColors.Ink,
    onSurfaceVariant = SmartNotesColors.Muted,
    outline = SmartNotesColors.Line,
    error = SmartNotesColors.Danger,
    errorContainer = SmartNotesColors.DangerBg,
    onErrorContainer = SmartNotesColors.Danger,
)

@Composable
fun SmartNotesTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        content = content,
    )
}
