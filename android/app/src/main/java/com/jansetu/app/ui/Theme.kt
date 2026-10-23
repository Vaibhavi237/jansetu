package com.jansetu.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Palette taken from the UI screen album.
val Teal = Color(0xFF0D5C50)
val TealDark = Color(0xFF0A4138)
val Amber = Color(0xFFE3A93C)
val Ink = Color(0xFF16241F)
val Muted = Color(0xFF6B7773)
val Tile = Color(0xFFF1F3F2)
val Line = Color(0xFFE3E7E5)
val Danger = Color(0xFFB3261E)
val Success = Color(0xFF1E7A46)

private val colors = lightColorScheme(
    primary = Teal,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEFE9),
    onPrimaryContainer = TealDark,
    secondary = Amber,
    onSecondary = TealDark,
    secondaryContainer = Color(0xFFDCEFE9),
    onSecondaryContainer = TealDark,
    background = Color.White,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Tile,
    onSurfaceVariant = Muted,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerLow = Color.White,
    outline = Color(0xFFC9D0CD),
    outlineVariant = Line,
    error = Danger,
)

private val serif = FontFamily.Serif
private val typography = Typography().run {
    copy(
        headlineMedium = TextStyle(fontFamily = serif, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp, color = Ink),
        headlineSmall = TextStyle(fontFamily = serif, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp, color = Ink),
        titleLarge = TextStyle(fontFamily = serif, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.Bold),
    )
}

@Composable
fun JanSetuTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = typography, content = content)
}
