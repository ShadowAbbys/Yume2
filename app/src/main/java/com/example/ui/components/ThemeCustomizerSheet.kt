package com.example.ui.components

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.preferences.ApiConfig
import com.example.data.preferences.AppThemePalette
import com.example.data.preferences.BubbleShapeStyle
import com.example.data.preferences.ChatBackgroundStyle
import com.example.data.preferences.ChatWallpaperScaleMode
import com.example.data.preferences.ThemeMode
import com.example.ui.theme.NexoThemeTokens
import com.example.ui.theme.paletteSpecFor
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

private val customOutgoingSwatches = listOf(
    0xFFE84C88L,
    0xFF3B82F6L,
    0xFF8B5CF6L,
    0xFF10B981L,
    0xFFF97316L,
    0xFFEF4444L,
    0xFF14B8A6L,
    0xFF334155L
)

private val customIncomingSwatches = listOf(
    0xFFFFFFFFL,
    0xFFF8ECF4L,
    0xFFEFF6FFL,
    0xFFF3E8FFL,
    0xFFECFDF5L,
    0xFF232530L,
    0xFF161922L,
    0xFF0E1015L
)

@Composable
fun ChatThemeBackgroundLayer(
    modifier: Modifier = Modifier
) {
    val extended = NexoThemeTokens.colors
    val dotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    val bgColor = when (extended.chatBackgroundStyle) {
        ChatBackgroundStyle.CLEAN -> MaterialTheme.colorScheme.background
        ChatBackgroundStyle.TINTED, ChatBackgroundStyle.DOTS -> extended.chatTintBackground
    }
    val wallpaperFile = remember(extended.chatWallpaperPath) {
        extended.chatWallpaperPath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
    }

    Box(
        modifier = modifier
            .background(bgColor)
    ) {
        if (wallpaperFile != null) {
            val imageModifier = Modifier
                .fillMaxSize()
                .then(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && extended.chatWallpaperBlurDp > 0.5f) {
                        Modifier.blur(extended.chatWallpaperBlurDp.dp)
                    } else {
                        Modifier
                    }
                )
                .alpha(extended.chatWallpaperOpacity.coerceIn(0f, 1f))

            AsyncImage(
                model = wallpaperFile,
                contentDescription = null,
                contentScale = when (extended.chatWallpaperScaleMode) {
                    ChatWallpaperScaleMode.COVER -> ContentScale.Crop
                    ChatWallpaperScaleMode.CONTAIN -> ContentScale.Fit
                },
                modifier = imageModifier
            )

            if (extended.chatWallpaperDim > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = extended.chatWallpaperDim.coerceIn(0f, 0.85f)))
                )
            }
        }

        if (extended.chatBackgroundStyle == ChatBackgroundStyle.DOTS) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val step = 22.dp.toPx()
                        val radius = 1.4.dp.toPx()
                        var x = step / 2f
                        while (x < size.width) {
                            var y = step / 2f
                            while (y < size.height) {
                                drawCircle(
                                    color = dotColor,
                                    radius = radius,
                                    center = Offset(x, y)
                                )
                                y += step
                            }
                            x += step
                        }
                    }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeCustomizerSheet(
    apiConfig: ApiConfig,
    onDismiss: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onPaletteChange: (AppThemePalette) -> Unit,
    onBubbleStyleChange: (BubbleShapeStyle) -> Unit,
    onChatBackgroundStyleChange: (ChatBackgroundStyle) -> Unit,
    onPickWallpaper: suspend (Uri) -> String? = { null },
    onWallpaperPathChange: (String?) -> Unit = {},
    onWallpaperOpacityChange: (Float) -> Unit = {},
    onWallpaperDimChange: (Float) -> Unit = {},
    onWallpaperBlurChange: (Float) -> Unit = {},
    onWallpaperScaleModeChange: (ChatWallpaperScaleMode) -> Unit = {},
    onBubbleOpacityChange: (Float) -> Unit = {},
    onTextScaleChange: (Float) -> Unit = {},
    onCustomOutgoingBubbleColorChange: (Long?) -> Unit = {},
    onCustomIncomingBubbleColorChange: (Long?) -> Unit = {},
    onResetAllChatTheme: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extended = NexoThemeTokens.colors
    val scope = rememberCoroutineScope()
    var isImportingWallpaper by remember { mutableStateOf(false) }

    val wallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isImportingWallpaper = true
            scope.launch {
                val importedPath = onPickWallpaper(uri)
                isImportingWallpaper = false
                if (!importedPath.isNullOrBlank()) {
                    onWallpaperPathChange(importedPath)
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = stringResource(R.string.customize_theme),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Live Chat Theme Preview Card
            ThemeLivePreviewCard()

            // Custom Wallpaper Upload & Controls
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .border(1.dp, extended.subtleBorder, RoundedCornerShape(18.dp))
                    .padding(14.dp)
            ) {
                Text(
                    text = stringResource(R.string.theme_wallpaper_section),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                val hasWallpaper = !apiConfig.chatWallpaperPath.isNullOrBlank() &&
                    File(apiConfig.chatWallpaperPath).exists()

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = {
                            wallpaperPicker.launch(
                                PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                )
                            )
                        },
                        enabled = !isImportingWallpaper,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_upload_wallpaper_button")
                    ) {
                        if (isImportingWallpaper) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(
                                if (hasWallpaper) R.string.theme_wallpaper_change
                                else R.string.theme_wallpaper_upload
                            )
                        )
                    }

                    if (hasWallpaper) {
                        OutlinedButton(
                            onClick = { onWallpaperPathChange(null) },
                            modifier = Modifier.testTag("theme_remove_wallpaper_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.theme_wallpaper_remove),
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                if (hasWallpaper) {
                    // Fit / Crop selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.theme_wallpaper_scale_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ChatWallpaperScaleMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = apiConfig.chatWallpaperScaleMode == mode,
                                    onClick = { onWallpaperScaleModeChange(mode) },
                                    label = { Text(mode.label) },
                                    modifier = Modifier.testTag("wallpaper_scale_${mode.name.lowercase()}")
                                )
                            }
                        }
                    }

                    ThemeSliderRow(
                        label = stringResource(R.string.theme_wallpaper_opacity_label),
                        valueText = "${(apiConfig.chatWallpaperOpacity * 100).roundToInt()}%",
                        value = apiConfig.chatWallpaperOpacity,
                        valueRange = 0.1f..1f,
                        onValueChange = onWallpaperOpacityChange,
                        testTag = "wallpaper_opacity_slider"
                    )

                    ThemeSliderRow(
                        label = stringResource(R.string.theme_wallpaper_dim_label),
                        valueText = "${(apiConfig.chatWallpaperDim * 100).roundToInt()}%",
                        value = apiConfig.chatWallpaperDim,
                        valueRange = 0f..0.80f,
                        onValueChange = onWallpaperDimChange,
                        testTag = "wallpaper_dim_slider"
                    )

                    ThemeSliderRow(
                        label = stringResource(R.string.theme_wallpaper_blur_label),
                        valueText = "${apiConfig.chatWallpaperBlurDp.roundToInt()} dp",
                        value = apiConfig.chatWallpaperBlurDp,
                        valueRange = 0f..24f,
                        onValueChange = onWallpaperBlurChange,
                        testTag = "wallpaper_blur_slider"
                    )

                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                        Text(
                            text = stringResource(R.string.theme_wallpaper_blur_api_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Appearance Mode (System / Light / Dark / OLED)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.theme_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = apiConfig.themeMode == mode,
                            onClick = { onThemeModeChange(mode) },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}")
                        )
                    }
                }
            }

            // Accent & Bubble Palette
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.theme_palette_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    AppThemePalette.entries.forEach { palette ->
                        val spec = paletteSpecFor(palette)
                        val selected = apiConfig.themePalette == palette
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onPaletteChange(palette) }
                                .padding(4.dp)
                                .testTag("theme_palette_${palette.name.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .then(
                                        if (selected) {
                                            Modifier.border(
                                                width = 2.5.dp,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                shape = CircleShape
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .padding(3.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(spec.gradientStart, spec.gradientEnd)
                                        )
                                    )
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = palette.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }

            // Bubble Shape Style
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.theme_bubble_shape_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    BubbleShapeStyle.entries.forEach { style ->
                        FilterChip(
                            selected = apiConfig.bubbleShapeStyle == style,
                            onClick = { onBubbleStyleChange(style) },
                            label = { Text(style.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("bubble_style_${style.name.lowercase()}")
                        )
                    }
                }
            }

            // Chat Background Style
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.theme_chat_bg_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ChatBackgroundStyle.entries.forEach { bg ->
                        FilterChip(
                            selected = apiConfig.chatBackgroundStyle == bg,
                            onClick = { onChatBackgroundStyleChange(bg) },
                            label = { Text(bg.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("chat_bg_${bg.name.lowercase()}")
                        )
                    }
                }
            }

            HorizontalDivider(color = extended.subtleBorder.copy(alpha = 0.6f))

            // Bubbles & Reading Fine-tuning
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.theme_bubbles_section),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                BubbleColorSwatchRow(
                    label = stringResource(R.string.theme_custom_outgoing_label),
                    selectedArgb = apiConfig.customOutgoingBubbleColor,
                    swatches = customOutgoingSwatches,
                    onSelect = onCustomOutgoingBubbleColorChange,
                    tagPrefix = "outgoing_bubble_color"
                )

                BubbleColorSwatchRow(
                    label = stringResource(R.string.theme_custom_incoming_label),
                    selectedArgb = apiConfig.customIncomingBubbleColor,
                    swatches = customIncomingSwatches,
                    onSelect = onCustomIncomingBubbleColorChange,
                    tagPrefix = "incoming_bubble_color"
                )

                ThemeSliderRow(
                    label = stringResource(R.string.theme_bubble_opacity_label),
                    valueText = "${(apiConfig.chatBubbleOpacity * 100).roundToInt()}%",
                    value = apiConfig.chatBubbleOpacity,
                    valueRange = 0.45f..1.0f,
                    onValueChange = onBubbleOpacityChange,
                    testTag = "bubble_opacity_slider"
                )

                ThemeSliderRow(
                    label = stringResource(R.string.theme_text_scale_label),
                    valueText = "${(apiConfig.chatTextScale * 100).roundToInt()}%",
                    value = apiConfig.chatTextScale,
                    valueRange = 0.85f..1.30f,
                    onValueChange = onTextScaleChange,
                    testTag = "chat_text_scale_slider"
                )
            }

            OutlinedButton(
                onClick = onResetAllChatTheme,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("theme_reset_all_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.theme_reset_all))
            }
        }
    }
}

@Composable
private fun ThemeSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}

@Composable
private fun BubbleColorSwatchRow(
    label: String,
    selectedArgb: Long?,
    swatches: List<Long>,
    onSelect: (Long?) -> Unit,
    tagPrefix: String
) {
    val extended = NexoThemeTokens.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            FilterChip(
                selected = selectedArgb == null,
                onClick = { onSelect(null) },
                label = { Text(stringResource(R.string.theme_use_palette_default)) },
                modifier = Modifier.testTag("${tagPrefix}_default")
            )
            swatches.forEachIndexed { idx, argb ->
                val color = Color(argb.toInt())
                val isSelected = selectedArgb == argb
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                extended.subtleBorder
                            },
                            shape = CircleShape
                        )
                        .clickable { onSelect(argb) }
                        .testTag("${tagPrefix}_$idx")
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = if (color.red * 0.299f + color.green * 0.587f + color.blue * 0.114f > 0.6f) {
                                Color.Black
                            } else {
                                Color.White
                            },
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeLivePreviewCard() {
    val extended = NexoThemeTokens.colors
    val baseBodyStyle = MaterialTheme.typography.bodyMedium
    val scaledPreviewStyle = baseBodyStyle.copy(
        fontSize = baseBodyStyle.fontSize * extended.chatTextScale,
        lineHeight = baseBodyStyle.lineHeight * extended.chatTextScale
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .border(
                width = 1.dp,
                color = extended.subtleBorder,
                shape = RoundedCornerShape(20.dp)
            )
    ) {
        ChatThemeBackgroundLayer(modifier = Modifier.matchParentSize())

        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            // Outgoing preview bubble
            Box(
                modifier = Modifier
                    .align(Alignment.End)
                    .clip(
                        RoundedCornerShape(
                            topStart = extended.bubbleOuterRadius,
                            bottomStart = extended.bubbleOuterRadius,
                            topEnd = extended.bubbleOuterRadius,
                            bottomEnd = extended.bubbleInnerRadius
                        )
                    )
                    .background(
                        Brush.linearGradient(
                            listOf(
                                extended.bubbleOutgoingStart.copy(alpha = extended.chatBubbleOpacity),
                                extended.bubbleOutgoingEnd.copy(alpha = extended.chatBubbleOpacity)
                            )
                        )
                    )
                    .padding(horizontal = 13.dp, vertical = 9.dp)
            ) {
                Text(
                    text = stringResource(R.string.theme_preview_user),
                    style = scaledPreviewStyle,
                    color = extended.bubbleOutgoingText
                )
            }

            // Incoming preview bubble
            Box(
                modifier = Modifier
                    .align(Alignment.Start)
                    .clip(
                        RoundedCornerShape(
                            topStart = extended.bubbleOuterRadius,
                            bottomStart = extended.bubbleInnerRadius,
                            topEnd = extended.bubbleOuterRadius,
                            bottomEnd = extended.bubbleOuterRadius
                        )
                    )
                    .background(extended.bubbleIncoming.copy(alpha = extended.chatBubbleOpacity))
                    .then(
                        if (!extended.chatWallpaperPath.isNullOrBlank() || extended.chatBubbleOpacity < 0.99f) {
                            Modifier.border(
                                width = 0.75.dp,
                                color = extended.subtleBorder.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(
                                    topStart = extended.bubbleOuterRadius,
                                    bottomStart = extended.bubbleInnerRadius,
                                    topEnd = extended.bubbleOuterRadius,
                                    bottomEnd = extended.bubbleOuterRadius
                                )
                            )
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = 13.dp, vertical = 9.dp)
            ) {
                Text(
                    text = stringResource(R.string.theme_preview_ai),
                    style = scaledPreviewStyle,
                    color = extended.bubbleIncomingText
                )
            }
        }
    }
}
