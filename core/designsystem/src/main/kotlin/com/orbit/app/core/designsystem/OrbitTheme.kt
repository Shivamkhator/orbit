package com.orbit.app.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkScheme = darkColorScheme(
    primary = OrbitColors.Honey,
    onPrimary = OrbitColors.HoneyDarkText,
    background = OrbitColors.DarkBackground,
    onBackground = OrbitColors.DarkOnSurface,
    surface = OrbitColors.DarkSurfaceContainer,
    onSurface = OrbitColors.DarkOnSurface,
    surfaceVariant = OrbitColors.DarkSurfaceContainerHigh,
    onSurfaceVariant = OrbitColors.DarkOnSurfaceMuted,
    outline = OrbitColors.DarkOutline,
    outlineVariant = OrbitColors.DarkOutline,
    error = OrbitColors.Coral
)

private val LightScheme = lightColorScheme(
    primary = OrbitColors.HoneyLightAccent,
    onPrimary = OrbitColors.LightSurfaceContainer,
    background = OrbitColors.LightBackground,
    onBackground = OrbitColors.LightOnSurface,
    surface = OrbitColors.LightSurfaceContainer,
    onSurface = OrbitColors.LightOnSurface,
    surfaceVariant = OrbitColors.LightSurfaceContainerHigh,
    onSurfaceVariant = OrbitColors.LightOnSurfaceMuted,
    outline = OrbitColors.LightOutline,
    outlineVariant = OrbitColors.LightOutline,
    error = OrbitColors.Coral
)

@Composable
fun OrbitTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkScheme else LightScheme,
        typography = OrbitTypography,
        shapes = OrbitShapes,
        content = content
    )
}
