package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val KineticDarkColorScheme = darkColorScheme(
    primary = NeonGreen,
    onPrimary = OnNeonDark,
    primaryContainer = ColorMix.neonContainer,
    onPrimaryContainer = NeonGreen,
    secondary = LimePulse,
    onSecondary = OnNeonDark,
    secondaryContainer = StudioSurfaceHigh,
    onSecondaryContainer = TextPrimary,
    tertiary = SelectionCyan,
    onTertiary = OnNeonDark,
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = StudioSurface,
    onSurface = TextPrimary,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = ObsidianBg,
    surfaceContainer = StudioSurface,
    surfaceContainerHigh = StudioSurfaceElevated,
    surfaceContainerHighest = StudioSurfaceHigh,
    outline = StudioHairline,
    outlineVariant = ColorMix.subtleOutline,
    error = DangerRose,
    onError = ObsidianVoid
)

private object ColorMix {
    val neonContainer = androidx.compose.ui.graphics.Color(0xFF0C3320)
    val subtleOutline = androidx.compose.ui.graphics.Color(0xFF1E2D25)
}

private val KineticShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KineticLabTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = KineticDarkColorScheme,
        typography = KineticTypography,
        shapes = KineticShapes,
        content = content
    )
}
