package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AppThemePalette
import com.example.data.preferences.BubbleShapeStyle
import com.example.data.preferences.ChatBackgroundStyle
import com.example.data.preferences.ThemeMode

@Immutable
data class NexoExtendedColors(
    val bubbleOutgoingStart: Color,
    val bubbleOutgoingEnd: Color,
    val bubbleIncoming: Color,
    val bubbleIncomingText: Color,
    val bubbleOutgoingText: Color,
    val subtleBorder: Color,
    val searchPillBg: Color,
    val onlineDot: Color,
    val warningAccent: Color,
    val codeBackground: Color,
    val errorBubbleBg: Color,
    val errorBubbleText: Color,
    val chatTintBackground: Color,
    val bubbleOuterRadius: Dp,
    val bubbleInnerRadius: Dp,
    val chatBackgroundStyle: ChatBackgroundStyle
)

val LocalNexoColors = staticCompositionLocalOf {
    buildExtendedColors(
        isDark = false,
        isAmoled = false,
        palette = AppThemePalette.PASTEL_PINK,
        bubbleShapeStyle = BubbleShapeStyle.CLASSIC,
        chatBackgroundStyle = ChatBackgroundStyle.CLEAN
    )
}

private fun buildExtendedColors(
    isDark: Boolean,
    isAmoled: Boolean,
    palette: AppThemePalette,
    bubbleShapeStyle: BubbleShapeStyle,
    chatBackgroundStyle: ChatBackgroundStyle
): NexoExtendedColors {
    val spec = paletteSpecFor(palette)
    val (outerRadius, innerRadius) = when (bubbleShapeStyle) {
        BubbleShapeStyle.CLASSIC -> 20.dp to 6.dp
        BubbleShapeStyle.ROUNDED -> 24.dp to 11.dp
        BubbleShapeStyle.EDITORIAL -> 12.dp to 4.dp
    }

    val incomingBg = when {
        isAmoled -> AmoledBubbleIncoming
        isDark -> DarkBubbleIncoming
        else -> LightBubbleIncoming
    }
    val border = when {
        isAmoled -> AmoledBorder
        isDark -> DarkBorder
        else -> LightBorder
    }
    val searchPill = when {
        isAmoled -> AmoledSurfaceElevated
        isDark -> DarkSurfaceElevated
        else -> LightSurfaceElevated
    }
    val baseBg = when {
        isAmoled -> AmoledBackground
        isDark -> DarkBackground
        else -> LightBackground
    }
    val tintedBg = if (isDark) {
        Color(
            red = (baseBg.red * 0.90f + spec.primary.red * 0.10f).coerceIn(0f, 1f),
            green = (baseBg.green * 0.90f + spec.primary.green * 0.10f).coerceIn(0f, 1f),
            blue = (baseBg.blue * 0.90f + spec.primary.blue * 0.10f).coerceIn(0f, 1f),
            alpha = 1f
        )
    } else {
        Color(
            red = (baseBg.red * 0.94f + spec.primary.red * 0.06f).coerceIn(0f, 1f),
            green = (baseBg.green * 0.94f + spec.primary.green * 0.06f).coerceIn(0f, 1f),
            blue = (baseBg.blue * 0.94f + spec.primary.blue * 0.06f).coerceIn(0f, 1f),
            alpha = 1f
        )
    }

    return NexoExtendedColors(
        bubbleOutgoingStart = spec.gradientStart,
        bubbleOutgoingEnd = spec.gradientEnd,
        bubbleIncoming = incomingBg,
        bubbleIncomingText = if (isDark) DarkTextPrimary else LightTextPrimary,
        bubbleOutgoingText = Color.White,
        subtleBorder = border,
        searchPillBg = searchPill,
        onlineDot = OnlineGreen,
        warningAccent = WarningAmber,
        codeBackground = if (isDark) DarkCodeBg else LightCodeBg,
        errorBubbleBg = if (isDark) Color(0xFF33181A) else Color(0xFFFDECEA),
        errorBubbleText = if (isDark) ErrorRedDark else ErrorRed,
        chatTintBackground = tintedBg,
        bubbleOuterRadius = outerRadius,
        bubbleInnerRadius = innerRadius,
        chatBackgroundStyle = chatBackgroundStyle
    )
}

@Composable
fun NexoTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    themePalette: AppThemePalette = AppThemePalette.PASTEL_PINK,
    bubbleShapeStyle: BubbleShapeStyle = BubbleShapeStyle.CLASSIC,
    chatBackgroundStyle: ChatBackgroundStyle = ChatBackgroundStyle.CLEAN,
    content: @Composable () -> Unit
) {
    val isAmoled = themeMode == ThemeMode.AMOLED
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }

    val spec = paletteSpecFor(themePalette)
    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = spec.primary,
            onPrimary = Color.White,
            primaryContainer = spec.containerDark,
            onPrimaryContainer = spec.secondary,
            secondary = spec.secondary,
            onSecondary = Color.Black,
            background = if (isAmoled) AmoledBackground else DarkBackground,
            onBackground = DarkTextPrimary,
            surface = if (isAmoled) AmoledBackground else DarkBackground,
            onSurface = DarkTextPrimary,
            surfaceVariant = if (isAmoled) AmoledSurface else DarkSurface,
            onSurfaceVariant = DarkTextSecondary,
            surfaceContainer = if (isAmoled) AmoledSurface else DarkSurface,
            surfaceContainerHigh = if (isAmoled) AmoledSurfaceElevated else DarkSurfaceElevated,
            outline = if (isAmoled) AmoledBorder else DarkBorder,
            error = ErrorRedDark,
            onError = Color.Black
        )
    } else {
        lightColorScheme(
            primary = spec.primary,
            onPrimary = Color.White,
            primaryContainer = spec.containerLight,
            onPrimaryContainer = spec.gradientEnd,
            secondary = spec.gradientEnd,
            onSecondary = Color.White,
            background = LightBackground,
            onBackground = LightTextPrimary,
            surface = LightBackground,
            onSurface = LightTextPrimary,
            surfaceVariant = LightSurface,
            onSurfaceVariant = LightTextSecondary,
            surfaceContainer = LightSurface,
            surfaceContainerHigh = LightSurfaceElevated,
            outline = LightBorder,
            error = ErrorRed,
            onError = Color.White
        )
    }

    val extendedColors = buildExtendedColors(
        isDark = isDark,
        isAmoled = isAmoled,
        palette = themePalette,
        bubbleShapeStyle = bubbleShapeStyle,
        chatBackgroundStyle = chatBackgroundStyle
    )

    CompositionLocalProvider(LocalNexoColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}

object NexoThemeTokens {
    val colors: NexoExtendedColors
        @Composable get() = LocalNexoColors.current
}
