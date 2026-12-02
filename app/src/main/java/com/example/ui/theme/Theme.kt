package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SoreviaColorScheme = darkColorScheme(
    primary = SoreviaAccent,
    onPrimary = SoreviaBlack,
    primaryContainer = SoreviaGlassSurface,
    onPrimaryContainer = SoreviaTextPrimary,
    secondary = SoreviaAccentMuted,
    onSecondary = SoreviaBlack,
    secondaryContainer = SoreviaSurfaceCard,
    onSecondaryContainer = SoreviaTextPrimary,
    tertiary = SoreviaTextSecondary,
    onTertiary = SoreviaBlack,
    background = SoreviaBlack,
    onBackground = SoreviaTextPrimary,
    surface = SoreviaSecondaryBg,
    onSurface = SoreviaTextPrimary,
    surfaceVariant = SoreviaSurfaceElevated,
    onSurfaceVariant = SoreviaTextSecondary,
    outline = SoreviaGlassBorder,
    outlineVariant = SoreviaBorderSubtle,
    error = SoreviaError,
    onError = SoreviaBlack
)

val SoreviaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SoreviaTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SoreviaColorScheme,
        typography = SoreviaTypography,
        shapes = SoreviaShapes,
        content = content
    )
}
