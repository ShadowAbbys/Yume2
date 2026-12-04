package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import com.example.data.preferences.AppThemePalette

// Status & Semantic Colors
val MessengerBlue = Color(0xFF0084FF)
val MessengerBlueDeep = Color(0xFF0066FF)
val MessengerSky = Color(0xFF33A3FF)
val OnlineGreen = Color(0xFF31A24C)
val WarningAmber = Color(0xFFF59E0B)
val ErrorRed = Color(0xFFE53935)
val ErrorRedDark = Color(0xFFFF6B6B)
val ObsessiveCrimson = Color(0xFFBE123C)
val ObsessiveCrimsonDark = Color(0xFFFB7185)
val ObsessiveSurfaceLight = Color(0xFFFFE4EA)
val ObsessiveSurfaceDark = Color(0xFF3A0D1B)

// Light Surface Palette
val LightBackground = Color(0xFFFFFFFF)
val LightSurface = Color(0xFFF7F8FA)
val LightSurfaceElevated = Color(0xFFF0F2F5)
val LightBubbleIncoming = Color(0xFFF0F2F5)
val LightBorder = Color(0xFFE4E6EB)
val LightTextPrimary = Color(0xFF050505)
val LightTextSecondary = Color(0xFF65676B)
val LightCodeBg = Color(0xFFE8ECF2)

// Dark Surface Palette
val DarkBackground = Color(0xFF0B0E14)
val DarkSurface = Color(0xFF141821)
val DarkSurfaceElevated = Color(0xFF1C2230)
val DarkBubbleIncoming = Color(0xFF222736)
val DarkBorder = Color(0xFF282F40)
val DarkTextPrimary = Color(0xFFF2F4F8)
val DarkTextSecondary = Color(0xFF9AA3B5)
val DarkCodeBg = Color(0xFF161B26)

// Pure OLED Black Surface Palette
val AmoledBackground = Color(0xFF000000)
val AmoledSurface = Color(0xFF0D0F14)
val AmoledSurfaceElevated = Color(0xFF171A22)
val AmoledBubbleIncoming = Color(0xFF1B1F2A)
val AmoledBorder = Color(0xFF232836)

data class PaletteSpec(
    val primary: Color,
    val gradientStart: Color,
    val gradientEnd: Color,
    val secondary: Color,
    val containerLight: Color,
    val containerDark: Color
)

fun paletteSpecFor(palette: AppThemePalette): PaletteSpec = when (palette) {
    AppThemePalette.PASTEL_PINK -> PaletteSpec(
        primary = Color(0xFFE86F9A),
        gradientStart = Color(0xFFF188AC),
        gradientEnd = Color(0xFFDF618E),
        secondary = Color(0xFFF7B2C9),
        containerLight = Color(0xFFFFEAF1),
        containerDark = Color(0xFF3D1A28)
    )
    AppThemePalette.MESSENGER_BLUE -> PaletteSpec(
        primary = Color(0xFF0084FF),
        gradientStart = Color(0xFF0084FF),
        gradientEnd = Color(0xFF0066FF),
        secondary = Color(0xFF33A3FF),
        containerLight = Color(0xFFE5F2FF),
        containerDark = Color(0xFF0A2A4A)
    )
    AppThemePalette.EMERALD -> PaletteSpec(
        primary = Color(0xFF0D9488),
        gradientStart = Color(0xFF14B8A6),
        gradientEnd = Color(0xFF059669),
        secondary = Color(0xFF2DD4BF),
        containerLight = Color(0xFFE0F7F4),
        containerDark = Color(0xFF09332E)
    )
    AppThemePalette.AMETHYST -> PaletteSpec(
        primary = Color(0xFF7C3AED),
        gradientStart = Color(0xFF8B5CF6),
        gradientEnd = Color(0xFF6D28D9),
        secondary = Color(0xFFA78BFA),
        containerLight = Color(0xFFF1EBFF),
        containerDark = Color(0xFF251647)
    )
    AppThemePalette.CORAL -> PaletteSpec(
        primary = Color(0xFFE11D48),
        gradientStart = Color(0xFFF43F5E),
        gradientEnd = Color(0xFFE11D48),
        secondary = Color(0xFFFB7185),
        containerLight = Color(0xFFFFEBEF),
        containerDark = Color(0xFF3E1220)
    )
    AppThemePalette.INDIGO -> PaletteSpec(
        primary = Color(0xFF3B5BDB),
        gradientStart = Color(0xFF4C6EF5),
        gradientEnd = Color(0xFF364FC7),
        secondary = Color(0xFF748FFC),
        containerLight = Color(0xFFEAF0FF),
        containerDark = Color(0xFF141E46)
    )
    AppThemePalette.AMBER -> PaletteSpec(
        primary = Color(0xFFD97706),
        gradientStart = Color(0xFFF59E0B),
        gradientEnd = Color(0xFFEA580C),
        secondary = Color(0xFFFBBF24),
        containerLight = Color(0xFFFEF3C7),
        containerDark = Color(0xFF3B2206)
    )
    AppThemePalette.GRAPHITE -> PaletteSpec(
        primary = Color(0xFF334155),
        gradientStart = Color(0xFF475569),
        gradientEnd = Color(0xFF1E293B),
        secondary = Color(0xFF94A3B8),
        containerLight = Color(0xFFE2E8F0),
        containerDark = Color(0xFF1E293B)
    )
}
