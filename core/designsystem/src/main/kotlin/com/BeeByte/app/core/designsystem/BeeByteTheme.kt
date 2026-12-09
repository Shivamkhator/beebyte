package com.BeeByte.app.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkScheme = darkColorScheme(
    primary = BeeByteColors.Honey,
    onPrimary = BeeByteColors.HoneyDarkText,
    background = BeeByteColors.DarkBackground,
    onBackground = BeeByteColors.DarkOnSurface,
    surface = BeeByteColors.DarkSurfaceContainer,
    onSurface = BeeByteColors.DarkOnSurface,
    surfaceVariant = BeeByteColors.DarkSurfaceContainerHigh,
    onSurfaceVariant = BeeByteColors.DarkOnSurfaceMuted,
    outline = BeeByteColors.DarkOutline,
    outlineVariant = BeeByteColors.DarkOutline,
    error = BeeByteColors.Coral
)

private val LightScheme = lightColorScheme(
    primary = BeeByteColors.HoneyLightAccent,
    onPrimary = BeeByteColors.LightSurfaceContainer,
    background = BeeByteColors.LightBackground,
    onBackground = BeeByteColors.LightOnSurface,
    surface = BeeByteColors.LightSurfaceContainer,
    onSurface = BeeByteColors.LightOnSurface,
    surfaceVariant = BeeByteColors.LightSurfaceContainerHigh,
    onSurfaceVariant = BeeByteColors.LightOnSurfaceMuted,
    outline = BeeByteColors.LightOutline,
    outlineVariant = BeeByteColors.LightOutline,
    error = BeeByteColors.Coral
)

@Composable
fun BeeByteTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkScheme else LightScheme,
        typography = BeeByteTypography,
        shapes = BeeByteShapes,
        content = content
    )
}
