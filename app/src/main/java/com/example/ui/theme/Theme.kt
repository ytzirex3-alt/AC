package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ClarkLightColorScheme = lightColorScheme(
    primary = ClarkCobalt,
    onPrimary = Color.White,
    primaryContainer = ClarkCobaltSoft,
    onPrimaryContainer = ClarkOnCobaltSoft,
    secondary = ClarkMintShadow,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD9F9EA),
    onSecondaryContainer = ClarkMintInk,
    tertiary = ClarkYellowShadow,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFF2C2),
    onTertiaryContainer = ClarkYellowInk,
    error = ClarkCoralShadow,
    onError = Color.White,
    errorContainer = Color(0xFFFFE1E1),
    onErrorContainer = ClarkCoralInk,
    background = ClarkBgLight,
    onBackground = ClarkTextPrimaryLight,
    surface = ClarkSurfaceLight,
    onSurface = ClarkTextPrimaryLight,
    surfaceVariant = ClarkSurfaceSoftLight,
    onSurfaceVariant = ClarkTextSecondaryLight,
    surfaceContainerLowest = ClarkSurfaceLight,
    surfaceContainerLow = ClarkSurfaceSoftLight,
    surfaceContainer = ClarkSurfaceLight,
    surfaceContainerHighest = Color(0xFFE7EEFA),
    outline = ClarkBorderLight,
    outlineVariant = ClarkBorderStrongLight
)

private val ClarkDarkColorScheme = darkColorScheme(
    primary = ClarkCobaltHighlight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1D2D6E),
    onPrimaryContainer = Color(0xFFDCE5FF),
    secondary = ClarkMint,
    onSecondary = ClarkMintInk,
    secondaryContainer = Color(0xFF143C2B),
    onSecondaryContainer = Color(0xFFB5F7D7),
    tertiary = ClarkYellow,
    onTertiary = ClarkYellowInk,
    tertiaryContainer = Color(0xFF423206),
    onTertiaryContainer = Color(0xFFFFE99E),
    error = ClarkCoral,
    onError = ClarkCoralInk,
    errorContainer = Color(0xFF4B1616),
    onErrorContainer = Color(0xFFFFC5C5),
    background = ClarkBgDark,
    onBackground = ClarkTextPrimaryDark,
    surface = ClarkSurfaceDark,
    onSurface = ClarkTextPrimaryDark,
    surfaceVariant = ClarkSurfaceSoftDark,
    onSurfaceVariant = ClarkTextSecondaryDark,
    surfaceContainerLowest = Color(0xFF0D1120),
    surfaceContainerLow = ClarkSurfaceDark,
    surfaceContainer = ClarkSurfaceSoftDark,
    surfaceContainerHighest = Color(0xFF2B3556),
    outline = ClarkBorderDark,
    outlineVariant = ClarkBorderStrongDark
)

// Crisp flat pixel geometry
val AppShapes = Shapes(
    small = RoundedCornerShape(0.dp),
    medium = RoundedCornerShape(0.dp),
    large = RoundedCornerShape(0.dp),
    extraLarge = RoundedCornerShape(0.dp)
)

@Composable
fun FloatingAutoWriterTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) ClarkDarkColorScheme else ClarkLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
