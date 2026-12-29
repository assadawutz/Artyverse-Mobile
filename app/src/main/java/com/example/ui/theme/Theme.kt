package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ArtyverseDarkScheme = darkColorScheme(
    primary = ArtyLime,
    onPrimary = ArtyBg,
    primaryContainer = ArtyLimeDim,
    onPrimaryContainer = ArtyLime,
    secondary = ArtyCyan,
    onSecondary = ArtyBg,
    secondaryContainer = ArtyCyanDim,
    onSecondaryContainer = ArtyCyan,
    tertiary = ArtyWarn,
    onTertiary = ArtyBg,
    background = ArtyBg,
    onBackground = ArtyText,
    surface = ArtySurface,
    onSurface = ArtyText,
    surfaceVariant = ArtySurfaceAlt,
    onSurfaceVariant = ArtyMuted,
    outline = ArtyHairline,
    outlineVariant = ArtyHairlineBright,
    error = ArtyError,
    onError = ArtyText,
    errorContainer = ArtyErrorDim,
    onErrorContainer = ArtyError,
)

// Modern Aurora Cyber-Glass rounded precision shapes
private val AuroraGlassShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(18.dp),
)

@Composable
fun ArtyverseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ArtyverseDarkScheme,
        typography = Typography,
        shapes = AuroraGlassShapes,
        content = content
    )
}
