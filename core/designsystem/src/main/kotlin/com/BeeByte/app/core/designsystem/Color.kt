package com.BeeByte.app.core.designsystem

import androidx.compose.ui.graphics.Color

/**
 * BeeByte OLED-first pure black color palette tokens.
 */
object BeeByteColors {
    // Floating Island surface tokens (pure OLED black with subtle hairline border)
    val IslandSurface = Color(0xFF000000)
    val IslandSurfaceElevated = Color(0xFF14161C)
    val IslandBorder = Color(0x26FFFFFF)
    val IslandOnSurface = Color(0xFFF5F7FA)
    val IslandOnSurfaceMuted = Color(0xFF9AA3B2)

    // Semantic accents (Teal theme accent)
    val Honey = Color(0xFF2DD4BF)
    val HoneyBright = Color(0xFF5EEAD4)
    val HoneyShadow = Color(0xFF0D9488)
    val HoneyDarkText = Color(0xFF032320)
    val HoneyLightAccent = Color(0xFF0F766E)
    val Mint = Color(0xFF2EE59D)
    val Coral = Color(0xFFFF5C6C)
    val Azure = Color(0xFF4DA6FF)

    // Companion App OLED Pure Black theme
    val DarkBackground = Color(0xFF000000)
    val DarkSurfaceContainer = Color(0xFF000000)
    val DarkSurfaceContainerHigh = Color(0xFF101216)
    val DarkOnSurface = Color(0xFFF5F7FA)
    val DarkOnSurfaceMuted = Color(0xFF8E96A4)
    val DarkOutline = Color(0xFF22252E)

    // Companion App Light theme fallback
    val LightBackground = Color(0xFFF8F9FC)
    val LightSurfaceContainer = Color(0xFFFFFFFF)
    val LightSurfaceContainerHigh = Color(0xFFEEF1F6)
    val LightOnSurface = Color(0xFF111318)
    val LightOnSurfaceMuted = Color(0xFF5A6270)
    val LightOutline = Color(0xFFDCE1EA)
}
