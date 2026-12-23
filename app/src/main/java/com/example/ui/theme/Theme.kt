package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val MomoLightColorScheme = lightColorScheme(
    primary = MomoViolet,
    onPrimary = Color.White,
    primaryContainer = MomoSoftViolet,
    onPrimaryContainer = MomoDeepViolet,
    secondary = MomoPink,
    onSecondary = Color.White,
    secondaryContainer = MomoSoftPink,
    onSecondaryContainer = MomoBerry,
    tertiary = MomoPlum,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFAE8FF),
    onTertiaryContainer = Color(0xFF4A044E),
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnBackground,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFDF8FF),
    surfaceContainer = LightSurfaceVariant,
    surfaceContainerHigh = Color(0xFFEDE0FF),
    surfaceContainerHighest = LightSurfaceHighest,
    outline = LightOutline,
    outlineVariant = Color(0xFFE9D5FF),
    error = ErrorRose,
    onError = Color.White,
)

private val MomoDarkColorScheme = darkColorScheme(
    primary = Color(0xFFC4B5FD),
    onPrimary = MomoDarkViolet,
    primaryContainer = MomoDeepViolet,
    onPrimaryContainer = MomoSoftViolet,
    secondary = Color(0xFFF9A8D4),
    onSecondary = MomoBerry,
    secondaryContainer = Color(0xFF9D174D),
    onSecondaryContainer = MomoSoftPink,
    tertiary = Color(0xFFF0ABFC),
    onTertiary = Color(0xFF4A044E),
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnBackground,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFF0D0518),
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceVariant,
    surfaceContainerHigh = DarkSurfaceHighest,
    surfaceContainerHighest = Color(0xFF472A7A),
    outline = DarkOutline,
    outlineVariant = Color(0xFF3E2668),
    error = ErrorRoseDark,
    onError = Color(0xFF450A0A),
)

val MomoShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun MomoStudioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    // Keep our intentional purple & pink brand identity rather than dynamic OS colors
    val colorScheme = if (darkTheme) MomoDarkColorScheme else MomoLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MomoTypography,
        shapes = MomoShapes,
        content = content,
    )
}
