package com.hoangbinhan.screenwrecker.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Ember = Color(0xFFFF6A2B)
val Spark = Color(0xFFFFD23F)
val Night = Color(0xFF121014)
val Panel = Color(0xFF1E1A22)
val PanelHigh = Color(0xFF2A2430)
val Ink = Color(0xFFF2EEF5)
val InkDim = Color(0xFFB4ADBB)

private val scheme = darkColorScheme(
    primary = Ember,
    onPrimary = Color(0xFF1A0A02),
    secondary = Spark,
    onSecondary = Color(0xFF1A1400),
    background = Night,
    onBackground = Ink,
    surface = Panel,
    onSurface = Ink,
    surfaceVariant = PanelHigh,
    onSurfaceVariant = InkDim,
    surfaceContainer = Panel,
    surfaceContainerHigh = PanelHigh,
    surfaceContainerHighest = PanelHigh,
)

@Composable
fun WreckTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, content = content)
}
