package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = GrassPrimary,
    onPrimary = Color.White,
    primaryContainer = GrassContainer,
    onPrimaryContainer = OnGrassContainer,
    secondary = DiamondCyan,
    onSecondary = Color(0xFF072229),
    secondaryContainer = DiamondContainer,
    onSecondaryContainer = OnDiamondContainer,
    tertiary = GoldAccent,
    onTertiary = Color(0xFF2B1C00),
    tertiaryContainer = GoldContainer,
    onTertiaryContainer = OnGoldContainer,
    error = RedstoneError,
    onError = Color.White,
    errorContainer = RedstoneContainer,
    onErrorContainer = OnRedstoneContainer,
    background = BlockBg,
    onBackground = BoneTextPrimary,
    surface = BlockSurface,
    onSurface = BoneTextPrimary,
    surfaceVariant = BlockSurfaceElevated,
    onSurfaceVariant = AshTextSecondary,
    surfaceContainerLowest = BlockSurfaceWell,
    surfaceContainerLow = BlockSurface,
    surfaceContainer = BlockSurfaceElevated,
    outline = BlockBorder,
    outlineVariant = BlockBorderBright
)

private val LightColorScheme = lightColorScheme(
    primary = DayGreenPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6F2C9),
    onPrimaryContainer = Color(0xFF163D0B),
    secondary = Color(0xFF0E7490),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFFAFE),
    onSecondaryContainer = Color(0xFF083344),
    tertiary = Color(0xFFB45309),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF451A03),
    error = Color(0xFFB91C1C),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = DayBg,
    onBackground = DayTextPrimary,
    surface = DaySurface,
    onSurface = DayTextPrimary,
    surfaceVariant = DaySurfaceElevated,
    onSurfaceVariant = DayTextSecondary,
    surfaceContainerLowest = Color(0xFFE5E2DA),
    surfaceContainerLow = DaySurface,
    surfaceContainer = DaySurfaceElevated,
    outline = DayBorder,
    outlineVariant = Color(0xFF9F998E)
)

// Crisp blocky Minecraft.net corners
val AppShapes = Shapes(
    small = RoundedCornerShape(2.dp),
    medium = RoundedCornerShape(4.dp),
    large = RoundedCornerShape(4.dp),
    extraLarge = RoundedCornerShape(6.dp)
)

@Composable
fun FloatingAutoWriterTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
