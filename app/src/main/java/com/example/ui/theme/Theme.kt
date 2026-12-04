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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AppThemePalette
import com.example.data.preferences.BubbleShapeStyle
import com.example.data.preferences.ChatBackgroundStyle
import com.example.data.preferences.ChatWallpaperScaleMode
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
    val chatBackgroundStyle: ChatBackgroundStyle,
    val chatWallpaperPath: String? = null,
    val chatWallpaperOpacity: Float = 0.85f,
    val chatWallpaperDim: Float = 0.20f,
    val chatWallpaperBlurDp: Float = 0f,
    val chatWallpaperScaleMode: ChatWallpaperScaleMode = ChatWallpaperScaleMode.COVER,
    val chatBubbleOpacity: Float = 1.0f,
    val chatTextScale: Float = 1.0f,
    val customOutgoingBubbleColor: Color? = null,
    val customIncomingBubbleColor: Color? = null,
    val obsessiveAccent: Color = ObsessiveCrimson,
    val obsessiveContainer: Color = ObsessiveSurfaceLight,
    val obsessiveOnContainer: Color = ObsessiveCrimson
)

val LocalNexoColors = staticCompositionLocalOf {
    buildExtendedColors(
        isDark = false,
        isAmoled = false,
        palette = AppThemePalette.PASTEL_PINK,
        bubbleShapeStyle = BubbleShapeStyle.CLASSIC,
        chatBackgroundStyle = ChatBackgroundStyle.CLEAN,
        chatWallpaperPath = null,
        chatWallpaperOpacity = 0.85f,
        chatWallpaperDim = 0.20f,
        chatWallpaperBlurDp = 0f,
        chatWallpaperScaleMode = ChatWallpaperScaleMode.COVER,
        chatBubbleOpacity = 1.0f,
        chatTextScale = 1.0f,
        customOutgoingBubbleArgb = null,
        customIncomingBubbleArgb = null
    )
}

private fun darkenColor(color: Color, factor: Float = 0.84f): Color {
    return Color(
        red = (color.red * factor).coerceIn(0f, 1f),
        green = (color.green * factor).coerceIn(0f, 1f),
        blue = (color.blue * factor).coerceIn(0f, 1f),
        alpha = color.alpha
    )
}

private fun buildExtendedColors(
    isDark: Boolean,
    isAmoled: Boolean,
    palette: AppThemePalette,
    bubbleShapeStyle: BubbleShapeStyle,
    chatBackgroundStyle: ChatBackgroundStyle,
    chatWallpaperPath: String?,
    chatWallpaperOpacity: Float,
    chatWallpaperDim: Float,
    chatWallpaperBlurDp: Float,
    chatWallpaperScaleMode: ChatWallpaperScaleMode,
    chatBubbleOpacity: Float,
    chatTextScale: Float,
    customOutgoingBubbleArgb: Long?,
    customIncomingBubbleArgb: Long?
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

    val customOutgoing = customOutgoingBubbleArgb?.let { Color(it.toInt()) }
    val customIncoming = customIncomingBubbleArgb?.let { Color(it.toInt()) }

    val resolvedOutgoingStart = customOutgoing ?: spec.gradientStart
    val resolvedOutgoingEnd = customOutgoing?.let { darkenColor(it) } ?: spec.gradientEnd
    val resolvedOutgoingText = if (customOutgoing != null && customOutgoing.luminance() > 0.56f) {
        Color(0xFF14171A)
    } else {
        Color.White
    }

    val resolvedIncoming = customIncoming ?: incomingBg
    val resolvedIncomingText = if (customIncoming != null) {
        if (customIncoming.luminance() > 0.50f) LightTextPrimary else Color.White
    } else {
        if (isDark) DarkTextPrimary else LightTextPrimary
    }

    return NexoExtendedColors(
        bubbleOutgoingStart = resolvedOutgoingStart,
        bubbleOutgoingEnd = resolvedOutgoingEnd,
        bubbleIncoming = resolvedIncoming,
        bubbleIncomingText = resolvedIncomingText,
        bubbleOutgoingText = resolvedOutgoingText,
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
        chatBackgroundStyle = chatBackgroundStyle,
        chatWallpaperPath = chatWallpaperPath,
        chatWallpaperOpacity = chatWallpaperOpacity.coerceIn(0f, 1f),
        chatWallpaperDim = chatWallpaperDim.coerceIn(0f, 0.85f),
        chatWallpaperBlurDp = chatWallpaperBlurDp.coerceIn(0f, 24f),
        chatWallpaperScaleMode = chatWallpaperScaleMode,
        chatBubbleOpacity = chatBubbleOpacity.coerceIn(0.45f, 1f),
        chatTextScale = chatTextScale.coerceIn(0.85f, 1.30f),
        customOutgoingBubbleColor = customOutgoing,
        customIncomingBubbleColor = customIncoming,
        obsessiveAccent = if (isDark) ObsessiveCrimsonDark else ObsessiveCrimson,
        obsessiveContainer = if (isDark) ObsessiveSurfaceDark else ObsessiveSurfaceLight,
        obsessiveOnContainer = if (isDark) ObsessiveSurfaceLight else ObsessiveCrimson
    )
}

@Composable
fun NexoTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    themePalette: AppThemePalette = AppThemePalette.PASTEL_PINK,
    bubbleShapeStyle: BubbleShapeStyle = BubbleShapeStyle.CLASSIC,
    chatBackgroundStyle: ChatBackgroundStyle = ChatBackgroundStyle.CLEAN,
    chatWallpaperPath: String? = null,
    chatWallpaperOpacity: Float = 0.85f,
    chatWallpaperDim: Float = 0.20f,
    chatWallpaperBlurDp: Float = 0f,
    chatWallpaperScaleMode: ChatWallpaperScaleMode = ChatWallpaperScaleMode.COVER,
    chatBubbleOpacity: Float = 1.0f,
    chatTextScale: Float = 1.0f,
    customOutgoingBubbleArgb: Long? = null,
    customIncomingBubbleArgb: Long? = null,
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
        chatBackgroundStyle = chatBackgroundStyle,
        chatWallpaperPath = chatWallpaperPath,
        chatWallpaperOpacity = chatWallpaperOpacity,
        chatWallpaperDim = chatWallpaperDim,
        chatWallpaperBlurDp = chatWallpaperBlurDp,
        chatWallpaperScaleMode = chatWallpaperScaleMode,
        chatBubbleOpacity = chatBubbleOpacity,
        chatTextScale = chatTextScale,
        customOutgoingBubbleArgb = customOutgoingBubbleArgb,
        customIncomingBubbleArgb = customIncomingBubbleArgb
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
