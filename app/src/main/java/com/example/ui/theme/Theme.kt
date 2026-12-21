package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val CloutColorScheme = darkColorScheme(
    primary = NeonLime,
    onPrimary = VoidObsidian,
    primaryContainer = Color(0xFF283800),
    onPrimaryContainer = NeonLime,
    secondary = ElectricMagenta,
    onSecondary = TextPrimary,
    secondaryContainer = Color(0xFF420A26),
    onSecondaryContainer = Color(0xFFFFB2D3),
    tertiary = CyberCyan,
    onTertiary = VoidObsidian,
    tertiaryContainer = Color(0xFF00323B),
    onTertiaryContainer = CyberCyan,
    background = VoidObsidian,
    onBackground = TextPrimary,
    surface = DeepMidnight,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = VoidObsidian,
    surfaceContainerLow = DeepMidnight,
    surfaceContainer = SurfaceCard,
    surfaceContainerHigh = SurfaceCardHigh,
    surfaceContainerHighest = Color(0xFF262C52),
    outline = SurfaceStroke,
    outlineVariant = Color(0xFF202546),
    error = DangerRed,
    onError = TextPrimary,
)

private val CloutShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun CloutFlapTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CloutColorScheme,
        typography = CloutTypography,
        shapes = CloutShapes,
        content = content,
    )
}
