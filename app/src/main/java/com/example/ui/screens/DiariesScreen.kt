package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.AiDiaryPageEntity
import com.example.data.local.AiProfileEntity
import com.example.data.local.CanvasPoint
import com.example.data.local.CanvasSticker
import com.example.data.local.CanvasStroke
import com.example.data.local.NotebookCoverStyle
import com.example.data.local.NotebookJsonCodec
import com.example.data.local.NotebookPaperStyle
import com.example.data.local.RelationshipStatsLogic
import com.example.data.local.UserNotebookPageEntity
import com.example.ui.components.PersonaAvatar
import com.example.ui.theme.NexoThemeTokens
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class DiariesSection {
    USER_NOTEBOOK,
    AI_DIARIES
}

private enum class CanvasToolMode {
    DRAW,
    STICKERS,
    WRITE
}

private enum class DrawSubTool {
    PEN,
    HIGHLIGHTER,
    ERASER
}

private val NotebookInkColors = listOf(
    0xFF1F2330L, // Ink Black
    0xFF1E3A8AL, // Deep Navy
    0xFFE84C88L, // Rose Pink
    0xFFB91C1CL, // Crimson
    0xFF6D28D9L, // Violet
    0xFF047857L, // Emerald
    0xFFD97706L, // Amber
    0xFFF8FAFFL  // Chalk White
)

private val NotebookStickerPalette = listOf(
    "✨", "❤️", "🌸", "☕", "🌙", "🦋", "📝", "🔥", "🎧", "⭐", "🎀", "💭"
)

@Composable
fun DiariesScreen(
    notebookPages: List<UserNotebookPageEntity>,
    conversedProfiles: List<AiProfileEntity>,
    allAiDiaryPages: List<AiDiaryPageEntity>,
    isUpdatingAiDiary: Boolean,
    diaryFeedback: String?,
    showBackButton: Boolean,
    onBackClick: () -> Unit,
    onOpened: () -> Unit,
    onCreateNotebookPage: (coverColorId: String, paperStyle: String) -> Unit,
    onSaveNotebookPage: (UserNotebookPageEntity) -> Unit,
    onDeleteNotebookPage: (Long) -> Unit,
    onSelectAiPersona: (String) -> Unit,
    onRefreshTodayAiDiary: (String) -> Unit,
    onRewriteOriginAiDiary: (String) -> Unit,
    onClearDiaryFeedback: () -> Unit,
    onGoToChatsToStart: () -> Unit,
    justCharacterEventEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val extended = NexoThemeTokens.colors
    var activeSection by rememberSaveable { mutableStateOf(DiariesSection.USER_NOTEBOOK) }
    var selectedNotebookPageId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedAiPersonaId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        onOpened()
    }

    LaunchedEffect(notebookPages) {
        if (notebookPages.isNotEmpty() && notebookPages.none { it.id == selectedNotebookPageId }) {
            selectedNotebookPageId = notebookPages.first().id
        }
    }

    LaunchedEffect(conversedProfiles) {
        if (conversedProfiles.isNotEmpty() && conversedProfiles.none { it.id == selectedAiPersonaId }) {
            val firstId = conversedProfiles.first().id
            selectedAiPersonaId = firstId
            onSelectAiPersona(firstId)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Header (consistent with Messenger chat header)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            if (showBackButton) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("diaries_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(21.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.diaries_chat_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (activeSection == DiariesSection.USER_NOTEBOOK) {
                        stringResource(R.string.diaries_subtitle_notebook)
                    } else {
                        stringResource(R.string.diaries_subtitle_ai)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Section Switcher (Mi cuaderno / Diarios de las IA)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            SectionPillButton(
                label = stringResource(R.string.diaries_tab_notebook),
                icon = Icons.Rounded.Brush,
                selected = activeSection == DiariesSection.USER_NOTEBOOK,
                onClick = { activeSection = DiariesSection.USER_NOTEBOOK },
                modifier = Modifier
                    .weight(1f)
                    .testTag("diaries_tab_notebook")
            )
            SectionPillButton(
                label = stringResource(R.string.diaries_tab_ai),
                icon = Icons.Rounded.AutoStories,
                selected = activeSection == DiariesSection.AI_DIARIES,
                onClick = {
                    activeSection = DiariesSection.AI_DIARIES
                    selectedAiPersonaId?.let { onSelectAiPersona(it) }
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("diaries_tab_ai")
            )
        }

        HorizontalDivider(
            color = extended.subtleBorder.copy(alpha = 0.65f),
            modifier = Modifier.padding(top = 8.dp)
        )

        if (activeSection == DiariesSection.USER_NOTEBOOK) {
            val activePage = notebookPages.firstOrNull { it.id == selectedNotebookPageId }
                ?: notebookPages.firstOrNull()
            if (activePage != null) {
                UserNotebookCanvasTab(
                    pages = notebookPages,
                    activePage = activePage,
                    onSelectPage = { selectedNotebookPageId = it },
                    onCreatePage = { cover, paper ->
                        onCreateNotebookPage(cover, paper)
                    },
                    onSavePage = onSaveNotebookPage,
                    onDeletePage = { pageId ->
                        val fallbackId = notebookPages.firstOrNull { it.id != pageId }?.id
                        onDeleteNotebookPage(pageId)
                        selectedNotebookPageId = fallbackId
                    },
                    modifier = Modifier.weight(1f)
                )
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
        } else {
            AiDiariesReaderTab(
                conversedProfiles = conversedProfiles,
                selectedPersonaId = selectedAiPersonaId,
                allAiDiaryPages = allAiDiaryPages,
                isUpdatingAiDiary = isUpdatingAiDiary,
                diaryFeedback = diaryFeedback,
                justCharacterEventEnabled = justCharacterEventEnabled,
                onSelectPersona = { pid ->
                    selectedAiPersonaId = pid
                    onSelectAiPersona(pid)
                },
                onRefreshToday = onRefreshTodayAiDiary,
                onRewriteOrigin = onRewriteOriginAiDiary,
                onClearFeedback = onClearDiaryFeedback,
                onGoToChats = onGoToChatsToStart,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SectionPillButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = NexoThemeTokens.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            extended.searchPillBg
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                extended.subtleBorder.copy(alpha = 0.6f)
            }
        ),
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun UserNotebookCanvasTab(
    pages: List<UserNotebookPageEntity>,
    activePage: UserNotebookPageEntity,
    onSelectPage: (Long) -> Unit,
    onCreatePage: (coverColorId: String, paperStyle: String) -> Unit,
    onSavePage: (UserNotebookPageEntity) -> Unit,
    onDeletePage: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = NexoThemeTokens.colors

    var toolMode by rememberSaveable { mutableStateOf(CanvasToolMode.DRAW) }
    var drawSubTool by rememberSaveable { mutableStateOf(DrawSubTool.PEN) }
    var selectedInkArgb by rememberSaveable { mutableStateOf(NotebookInkColors.first()) }
    var strokeThicknessIndex by rememberSaveable { mutableIntStateOf(1) } // 0=fine, 1=med, 2=thick
    var showConfirmClearStrokes by remember { mutableStateOf(false) }

    // Local editing state keyed to activePage.id so switching pages swaps cleanly
    var draftTitle by remember(activePage.id) { mutableStateOf(activePage.title) }
    var draftNote by remember(activePage.id) { mutableStateOf(activePage.noteText) }
    var coverColorId by remember(activePage.id) { mutableStateOf(activePage.coverColorId) }
    var paperStyle by remember(activePage.id) { mutableStateOf(activePage.paperStyle) }

    val strokes = remember(activePage.id) {
        mutableStateListOf<CanvasStroke>().apply {
            addAll(NotebookJsonCodec.decodeStrokes(activePage.strokesJson))
        }
    }
    val stickers = remember(activePage.id) {
        mutableStateListOf<CanvasSticker>().apply {
            addAll(NotebookJsonCodec.decodeStickers(activePage.stickersJson))
        }
    }
    var activeStrokePoints by remember(activePage.id) { mutableStateOf<List<CanvasPoint>>(emptyList()) }

    fun persistCurrentState(
        updatedStrokes: List<CanvasStroke> = strokes.toList(),
        updatedStickers: List<CanvasSticker> = stickers.toList(),
        updatedTitle: String = draftTitle,
        updatedNote: String = draftNote,
        updatedCover: String = coverColorId,
        updatedPaper: String = paperStyle
    ) {
        onSavePage(
            activePage.copy(
                title = updatedTitle,
                noteText = updatedNote,
                coverColorId = updatedCover,
                paperStyle = updatedPaper,
                strokesJson = NotebookJsonCodec.encodeStrokes(updatedStrokes),
                stickersJson = NotebookJsonCodec.encodeStickers(updatedStickers)
            )
        )
    }

    // Debounce auto-save when typing title or notes
    LaunchedEffect(activePage.id, draftTitle, draftNote) {
        if (draftTitle != activePage.title || draftNote != activePage.noteText) {
            delay(450L)
            persistCurrentState()
        }
    }

    val strokeWidthRatio = when (drawSubTool) {
        DrawSubTool.HIGHLIGHTER -> when (strokeThicknessIndex) {
            0 -> 0.028f
            2 -> 0.056f
            else -> 0.042f
        }
        else -> when (strokeThicknessIndex) {
            0 -> 0.0055f
            2 -> 0.017f
            else -> 0.0105f
        }
    }

    val coverColor = coverColorForId(coverColorId)
    val paperPalette = paperColorsForStyle(paperStyle)

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Page Switcher Strip
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                itemsIndexed(pages, key = { _, p -> p.id }) { index, page ->
                    val isSelected = page.id == activePage.id
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectPage(page.id) },
                        label = {
                            Text(
                                text = stringResource(R.string.notebook_page_label, index + 1),
                                maxLines = 1
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("notebook_page_chip_$index")
                    )
                }

                item(key = "add_page_chip") {
                    OutlinedButton(
                        onClick = { onCreatePage(coverColorId, paperStyle) },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(36.dp)
                            .testTag("notebook_add_page_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.notebook_new_page),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            if (pages.size > 1) {
                IconButton(
                    onClick = { onDeletePage(activePage.id) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("notebook_delete_page_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.notebook_delete_page),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        // Notebook Cover & Paper Customization Strip
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = extended.searchPillBg,
            border = BorderStroke(1.dp, extended.subtleBorder.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    Text(
                        text = stringResource(R.string.notebook_cover_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                    NotebookCoverStyle.all.forEach { coverId ->
                        val swatchColor = coverColorForId(coverId)
                        val isChosen = coverColorId == coverId
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(
                                    width = if (isChosen) 2.5.dp else 1.dp,
                                    color = if (isChosen) {
                                        MaterialTheme.colorScheme.onBackground
                                    } else {
                                        Color.White.copy(alpha = 0.4f)
                                    },
                                    shape = CircleShape
                                )
                                .clickable {
                                    coverColorId = coverId
                                    persistCurrentState(updatedCover = coverId)
                                }
                                .testTag("notebook_cover_$coverId")
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    Text(
                        text = stringResource(R.string.notebook_paper_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                    NotebookPaperStyle.all.forEach { styleId ->
                        val isChosen = paperStyle == styleId
                        Surface(
                            shape = CircleShape,
                            color = if (isChosen) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isChosen) MaterialTheme.colorScheme.primary else extended.subtleBorder
                            ),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    paperStyle = styleId
                                    persistCurrentState(updatedPaper = styleId)
                                    if (styleId == NotebookPaperStyle.NIGHT && selectedInkArgb == NotebookInkColors.first()) {
                                        selectedInkArgb = NotebookInkColors.last()
                                    } else if (styleId != NotebookPaperStyle.NIGHT && selectedInkArgb == NotebookInkColors.last()) {
                                        selectedInkArgb = NotebookInkColors.first()
                                    }
                                }
                                .testTag("notebook_paper_$styleId")
                        ) {
                            Text(
                                text = paperStyleLabel(styleId),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isChosen) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }

        // Tool Mode Selector (Dibujar / Stickers / Escribir)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            ToolModeChip(
                label = stringResource(R.string.notebook_tool_draw),
                icon = Icons.Rounded.Draw,
                selected = toolMode == CanvasToolMode.DRAW,
                onClick = { toolMode = CanvasToolMode.DRAW },
                modifier = Modifier
                    .weight(1f)
                    .testTag("canvas_mode_draw")
            )
            ToolModeChip(
                label = stringResource(R.string.notebook_tool_stickers),
                icon = Icons.Rounded.EmojiEmotions,
                selected = toolMode == CanvasToolMode.STICKERS,
                onClick = { toolMode = CanvasToolMode.STICKERS },
                modifier = Modifier
                    .weight(1f)
                    .testTag("canvas_mode_stickers")
            )
            ToolModeChip(
                label = stringResource(R.string.notebook_tool_write),
                icon = Icons.Rounded.EditNote,
                selected = toolMode == CanvasToolMode.WRITE,
                onClick = { toolMode = CanvasToolMode.WRITE },
                modifier = Modifier
                    .weight(1f)
                    .testTag("canvas_mode_write")
            )
        }

        // Contextual Toolbar for Active Mode
        when (toolMode) {
            CanvasToolMode.DRAW -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, extended.subtleBorder.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            SmallToolPill(
                                label = stringResource(R.string.notebook_brush_pen),
                                icon = Icons.Rounded.Edit,
                                selected = drawSubTool == DrawSubTool.PEN,
                                onClick = { drawSubTool = DrawSubTool.PEN }
                            )
                            SmallToolPill(
                                label = stringResource(R.string.notebook_brush_highlighter),
                                icon = Icons.Rounded.Highlight,
                                selected = drawSubTool == DrawSubTool.HIGHLIGHTER,
                                onClick = { drawSubTool = DrawSubTool.HIGHLIGHTER }
                            )
                            SmallToolPill(
                                label = stringResource(R.string.notebook_brush_eraser),
                                icon = Icons.Rounded.DeleteOutline,
                                selected = drawSubTool == DrawSubTool.ERASER,
                                onClick = { drawSubTool = DrawSubTool.ERASER }
                            )

                            Spacer(modifier = Modifier.width(4.dp))

                            IconButton(
                                onClick = {
                                    if (strokes.isNotEmpty()) {
                                        strokes.removeAt(strokes.lastIndex)
                                        persistCurrentState()
                                    }
                                },
                                enabled = strokes.isNotEmpty(),
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("canvas_undo_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Undo,
                                    contentDescription = stringResource(R.string.notebook_undo),
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            IconButton(
                                onClick = { showConfirmClearStrokes = true },
                                enabled = strokes.isNotEmpty(),
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("canvas_clear_strokes_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = stringResource(R.string.notebook_clear_strokes),
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            NotebookInkColors.forEach { argb ->
                                val isInkSelected = drawSubTool != DrawSubTool.ERASER && selectedInkArgb == argb
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(Color(argb))
                                        .border(
                                            width = if (isInkSelected) 2.5.dp else 1.dp,
                                            color = if (isInkSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                extended.subtleBorder
                                            },
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            selectedInkArgb = argb
                                            if (drawSubTool == DrawSubTool.ERASER) {
                                                drawSubTool = DrawSubTool.PEN
                                            }
                                        }
                                )
                            }

                            Spacer(modifier = Modifier.width(4.dp))

                            listOf(0 to "S", 1 to "M", 2 to "L").forEach { (idx, sizeLabel) ->
                                val chosen = strokeThicknessIndex == idx
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (chosen) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.surface
                                        )
                                        .border(1.dp, extended.subtleBorder, CircleShape)
                                        .clickable { strokeThicknessIndex = idx }
                                ) {
                                    Text(
                                        text = sizeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (chosen) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            CanvasToolMode.STICKERS -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, extended.subtleBorder.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.notebook_stickers_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            NotebookStickerPalette.forEach { emoji ->
                                val offsetIdx = stickers.size % 5
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, extended.subtleBorder),
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            stickers.add(
                                                CanvasSticker(
                                                    id = UUID.randomUUID().toString(),
                                                    emoji = emoji,
                                                    xNorm = (0.35f + offsetIdx * 0.08f).coerceIn(0.12f, 0.82f),
                                                    yNorm = (0.32f + offsetIdx * 0.07f).coerceIn(0.14f, 0.80f)
                                                )
                                            )
                                            persistCurrentState()
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(text = emoji, fontSize = 20.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            CanvasToolMode.WRITE -> {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.notebook_write_hint),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Tactile Physical Notebook Canvas Frame
        Surface(
            shape = RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp, topEnd = 24.dp, bottomEnd = 24.dp),
            color = coverColor,
            shadowElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally)
                .testTag("user_notebook_canvas_book")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, top = 8.dp, end = 8.dp, bottom = 10.dp)
            ) {
                // Binding spine & spiral rings
                Canvas(
                    modifier = Modifier
                        .width(18.dp)
                        .height(430.dp)
                ) {
                    val ringCount = 9
                    val step = size.height / (ringCount + 1)
                    for (i in 1..ringCount) {
                        val cy = step * i
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.28f),
                            radius = 4.dp.toPx(),
                            center = Offset(size.width * 0.55f, cy)
                        )
                        drawLine(
                            color = Color(0xFFE5E7EB),
                            start = Offset(1.dp.toPx(), cy),
                            end = Offset(size.width * 0.72f, cy),
                            strokeWidth = 2.6.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }

                // Inner Customizable Paper Sheet
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .height(430.dp)
                        .clip(RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 18.dp, bottomEnd = 18.dp))
                        .background(paperPalette.background)
                        .border(
                            width = 1.dp,
                            color = paperPalette.patternColor.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 18.dp, bottomEnd = 18.dp)
                        )
                ) {
                    val density = LocalDensity.current
                    val canvasWidthPx = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
                    val canvasHeightPx = with(density) { maxHeight.toPx().coerceAtLeast(1f) }

                    // 1. Paper Pattern & Strokes Layer
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (toolMode == CanvasToolMode.DRAW) {
                                    Modifier
                                        .pointerInput(toolMode, drawSubTool, selectedInkArgb, strokeThicknessIndex) {
                                            detectTapGestures { offset ->
                                                val nx = (offset.x / size.width).coerceIn(0f, 1f)
                                                val ny = (offset.y / size.height).coerceIn(0f, 1f)
                                                if (drawSubTool == DrawSubTool.ERASER) {
                                                    val erased = eraseNearPoint(strokes, nx, ny)
                                                    if (erased) persistCurrentState()
                                                } else {
                                                    strokes.add(
                                                        CanvasStroke(
                                                            id = UUID.randomUUID().toString(),
                                                            colorArgb = selectedInkArgb,
                                                            widthRatio = strokeWidthRatio,
                                                            isHighlighter = drawSubTool == DrawSubTool.HIGHLIGHTER,
                                                            points = listOf(CanvasPoint(nx, ny), CanvasPoint(nx + 0.001f, ny + 0.001f))
                                                        )
                                                    )
                                                    persistCurrentState()
                                                }
                                            }
                                        }
                                        .pointerInput(toolMode, drawSubTool, selectedInkArgb, strokeThicknessIndex) {
                                            detectDragGestures(
                                                onDragStart = { start ->
                                                    val nx = (start.x / size.width).coerceIn(0f, 1f)
                                                    val ny = (start.y / size.height).coerceIn(0f, 1f)
                                                    if (drawSubTool == DrawSubTool.ERASER) {
                                                        eraseNearPoint(strokes, nx, ny)
                                                    } else {
                                                        activeStrokePoints = listOf(CanvasPoint(nx, ny))
                                                    }
                                                },
                                                onDrag = { change, _ ->
                                                    change.consume()
                                                    val nx = (change.position.x / size.width).coerceIn(0f, 1f)
                                                    val ny = (change.position.y / size.height).coerceIn(0f, 1f)
                                                    if (drawSubTool == DrawSubTool.ERASER) {
                                                        eraseNearPoint(strokes, nx, ny)
                                                    } else {
                                                        activeStrokePoints = activeStrokePoints + CanvasPoint(nx, ny)
                                                    }
                                                },
                                                onDragEnd = {
                                                    if (drawSubTool == DrawSubTool.ERASER) {
                                                        persistCurrentState()
                                                    } else if (activeStrokePoints.isNotEmpty()) {
                                                        strokes.add(
                                                            CanvasStroke(
                                                                id = UUID.randomUUID().toString(),
                                                                colorArgb = selectedInkArgb,
                                                                widthRatio = strokeWidthRatio,
                                                                isHighlighter = drawSubTool == DrawSubTool.HIGHLIGHTER,
                                                                points = activeStrokePoints
                                                            )
                                                        )
                                                        activeStrokePoints = emptyList()
                                                        persistCurrentState()
                                                    }
                                                },
                                                onDragCancel = {
                                                    activeStrokePoints = emptyList()
                                                }
                                            )
                                        }
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                        // Draw paper pattern
                        when (paperStyle) {
                            NotebookPaperStyle.LINED, NotebookPaperStyle.PARCHMENT -> {
                                val step = 28.dp.toPx()
                                val marginX = 30.dp.toPx()
                                drawLine(
                                    color = paperPalette.marginColor.copy(alpha = 0.5f),
                                    start = Offset(marginX, 0f),
                                    end = Offset(marginX, size.height),
                                    strokeWidth = 1.2.dp.toPx()
                                )
                                var y = 58.dp.toPx()
                                while (y < size.height) {
                                    drawLine(
                                        color = paperPalette.patternColor,
                                        start = Offset(0f, y),
                                        end = Offset(size.width, y),
                                        strokeWidth = 1.dp.toPx()
                                    )
                                    y += step
                                }
                            }
                            NotebookPaperStyle.GRID -> {
                                val step = 24.dp.toPx()
                                var x = step
                                while (x < size.width) {
                                    drawLine(
                                        color = paperPalette.patternColor,
                                        start = Offset(x, 0f),
                                        end = Offset(x, size.height),
                                        strokeWidth = 0.8.dp.toPx()
                                    )
                                    x += step
                                }
                                var y = step
                                while (y < size.height) {
                                    drawLine(
                                        color = paperPalette.patternColor,
                                        start = Offset(0f, y),
                                        end = Offset(size.width, y),
                                        strokeWidth = 0.8.dp.toPx()
                                    )
                                    y += step
                                }
                            }
                            NotebookPaperStyle.DOTTED, NotebookPaperStyle.NIGHT -> {
                                val step = 22.dp.toPx()
                                val dotRadius = 1.3.dp.toPx()
                                var y = step
                                while (y < size.height) {
                                    var x = step
                                    while (x < size.width) {
                                        drawCircle(
                                            color = paperPalette.patternColor,
                                            radius = dotRadius,
                                            center = Offset(x, y)
                                        )
                                        x += step
                                    }
                                    y += step
                                }
                            }
                            else -> Unit
                        }

                        // Draw persisted strokes
                        strokes.forEach { stroke ->
                            drawCanvasStroke(
                                points = stroke.points,
                                color = Color(stroke.colorArgb).copy(
                                    alpha = if (stroke.isHighlighter) 0.34f else 1f
                                ),
                                strokeWidthPx = (stroke.widthRatio * size.width).coerceAtLeast(2f)
                            )
                        }

                        // Draw live active stroke
                        if (activeStrokePoints.isNotEmpty()) {
                            drawCanvasStroke(
                                points = activeStrokePoints,
                                color = Color(selectedInkArgb).copy(
                                    alpha = if (drawSubTool == DrawSubTool.HIGHLIGHTER) 0.34f else 1f
                                ),
                                strokeWidthPx = (strokeWidthRatio * size.width).coerceAtLeast(2f)
                            )
                        }
                    }

                    // 2. Title & Handwritten Note Layer
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 38.dp, end = 16.dp, top = 16.dp, bottom = 16.dp)
                    ) {
                        if (toolMode == CanvasToolMode.WRITE) {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                if (draftTitle.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.notebook_title_placeholder),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = FontFamily.Serif,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = paperPalette.inkText.copy(alpha = 0.42f)
                                    )
                                }
                                BasicTextField(
                                    value = draftTitle,
                                    onValueChange = { draftTitle = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = FontFamily.Serif,
                                        fontWeight = FontWeight.Bold,
                                        color = paperPalette.inkText
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("notebook_title_input")
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) {
                                if (draftNote.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.notebook_note_placeholder),
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = FontFamily.Serif,
                                            lineHeight = 26.sp
                                        ),
                                        color = paperPalette.inkText.copy(alpha = 0.42f)
                                    )
                                }
                                BasicTextField(
                                    value = draftNote,
                                    onValueChange = { draftNote = it },
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = FontFamily.Serif,
                                        lineHeight = 26.sp,
                                        color = paperPalette.inkText
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("notebook_note_input")
                                )
                            }
                        } else {
                            if (draftTitle.isNotBlank()) {
                                Text(
                                    text = draftTitle,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = FontFamily.Serif,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = paperPalette.inkText
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                            if (draftNote.isNotBlank()) {
                                Text(
                                    text = draftNote,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = FontFamily.Serif,
                                        lineHeight = 26.sp
                                    ),
                                    color = paperPalette.inkText.copy(alpha = 0.92f)
                                )
                            } else if (strokes.isEmpty() && stickers.isEmpty() && draftTitle.isBlank()) {
                                Text(
                                    text = stringResource(R.string.notebook_canvas_empty_hint),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontStyle = FontStyle.Italic
                                    ),
                                    color = paperPalette.inkText.copy(alpha = 0.42f)
                                )
                            }
                        }
                    }

                    // 3. Draggable Stickers Layer
                    stickers.forEachIndexed { idx, sticker ->
                        var dragX by remember(sticker.id, sticker.xNorm) { mutableFloatStateOf(sticker.xNorm) }
                        var dragY by remember(sticker.id, sticker.yNorm) { mutableFloatStateOf(sticker.yNorm) }

                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        x = (dragX * canvasWidthPx).roundToInt() - 22,
                                        y = (dragY * canvasHeightPx).roundToInt() - 22
                                    )
                                }
                                .then(
                                    if (toolMode == CanvasToolMode.STICKERS) {
                                        Modifier.pointerInput(sticker.id, canvasWidthPx, canvasHeightPx) {
                                            detectDragGestures(
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragX = (dragX + dragAmount.x / canvasWidthPx).coerceIn(0.06f, 0.92f)
                                                    dragY = (dragY + dragAmount.y / canvasHeightPx).coerceIn(0.06f, 0.92f)
                                                },
                                                onDragEnd = {
                                                    if (idx in stickers.indices) {
                                                        stickers[idx] = sticker.copy(xNorm = dragX, yNorm = dragY)
                                                        persistCurrentState()
                                                    }
                                                }
                                            )
                                        }
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                            Text(
                                text = sticker.emoji,
                                fontSize = 30.sp,
                                modifier = Modifier.padding(4.dp)
                            )
                            if (toolMode == CanvasToolMode.STICKERS) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.error)
                                        .clickable {
                                            stickers.removeAll { it.id == sticker.id }
                                            persistCurrentState()
                                        }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.delete),
                                        tint = Color.White,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showConfirmClearStrokes) {
        AlertDialog(
            onDismissRequest = { showConfirmClearStrokes = false },
            title = { Text(stringResource(R.string.notebook_clear_strokes_title)) },
            text = { Text(stringResource(R.string.notebook_clear_strokes_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        strokes.clear()
                        persistCurrentState(updatedStrokes = emptyList())
                        showConfirmClearStrokes = false
                    }
                ) {
                    Text(
                        text = stringResource(R.string.delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmClearStrokes = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCanvasStroke(
    points: List<CanvasPoint>,
    color: Color,
    strokeWidthPx: Float
) {
    if (points.isEmpty()) return
    if (points.size == 1) {
        drawCircle(
            color = color,
            radius = strokeWidthPx / 2f,
            center = Offset(points.first().x * size.width, points.first().y * size.height)
        )
        return
    }
    val path = Path().apply {
        val first = points.first()
        moveTo(first.x * size.width, first.y * size.height)
        for (i in 1 until points.size) {
            val prev = points[i - 1]
            val curr = points[i]
            val midX = ((prev.x + curr.x) * 0.5f) * size.width
            val midY = ((prev.y + curr.y) * 0.5f) * size.height
            quadraticTo(prev.x * size.width, prev.y * size.height, midX, midY)
        }
        val last = points.last()
        lineTo(last.x * size.width, last.y * size.height)
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(
            width = strokeWidthPx,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
}

private fun eraseNearPoint(
    strokes: MutableList<CanvasStroke>,
    nx: Float,
    ny: Float
): Boolean {
    val threshold = 0.045f
    val toRemove = strokes.filter { stroke ->
        stroke.points.any { pt ->
            hypot((pt.x - nx).toDouble(), (pt.y - ny).toDouble()) <= threshold
        }
    }
    if (toRemove.isEmpty()) return false
    strokes.removeAll(toRemove.toSet())
    return true
}

@Composable
private fun ToolModeChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = NexoThemeTokens.colors
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else extended.searchPillBg,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else extended.subtleBorder.copy(alpha = 0.7f)
        ),
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SmallToolPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val extended = NexoThemeTokens.colors
    Surface(
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else extended.subtleBorder
        ),
        modifier = Modifier
            .height(34.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun AiDiariesReaderTab(
    conversedProfiles: List<AiProfileEntity>,
    selectedPersonaId: String?,
    allAiDiaryPages: List<AiDiaryPageEntity>,
    isUpdatingAiDiary: Boolean,
    diaryFeedback: String?,
    justCharacterEventEnabled: Boolean = true,
    onSelectPersona: (String) -> Unit,
    onRefreshToday: (String) -> Unit,
    onRewriteOrigin: (String) -> Unit,
    onClearFeedback: () -> Unit,
    onGoToChats: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = NexoThemeTokens.colors

    if (conversedProfiles.isEmpty()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .fillMaxSize()
                .padding(32.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoStories,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Text(
                    text = stringResource(R.string.ai_diaries_empty_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.ai_diaries_empty_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onGoToChats,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(stringResource(R.string.ai_diaries_go_chat_cta))
                }
            }
        }
        return
    }

    val selectedProfile = conversedProfiles.firstOrNull { it.id == selectedPersonaId }
        ?: conversedProfiles.first()
    val isSelectedObsessive = RelationshipStatsLogic.isObsessiveLoveActive(
        profile = selectedProfile,
        justCharacterEventEnabled = justCharacterEventEnabled
    )
    val pagesForPersona = remember(allAiDiaryPages, selectedProfile.id) {
        allAiDiaryPages.filter { it.personaId == selectedProfile.id }
    }
    var selectedPageIndex by remember(selectedProfile.id, pagesForPersona.size) {
        mutableIntStateOf((pagesForPersona.size - 1).coerceAtLeast(0))
    }
    val currentPage = pagesForPersona.getOrNull(
        selectedPageIndex.coerceIn(0, (pagesForPersona.size - 1).coerceAtLeast(0))
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Horizontal Selector of Conversed AIs
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(conversedProfiles, key = { it.id }) { profile ->
                val isSelected = profile.id == selectedProfile.id
                val isItemObsessive = RelationshipStatsLogic.isObsessiveLoveActive(
                    profile = profile,
                    justCharacterEventEnabled = justCharacterEventEnabled
                )
                val pageCount = allAiDiaryPages.count { it.personaId == profile.id }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = when {
                        isSelected && isItemObsessive -> extended.obsessiveContainer
                        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                        isItemObsessive -> extended.obsessiveContainer.copy(alpha = 0.45f)
                        else -> extended.searchPillBg
                    },
                    border = BorderStroke(
                        width = if (isSelected || isItemObsessive) 1.5.dp else 1.dp,
                        color = when {
                            isItemObsessive -> extended.obsessiveAccent
                            isSelected -> MaterialTheme.colorScheme.primary
                            else -> extended.subtleBorder.copy(alpha = 0.6f)
                        }
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelectPersona(profile.id) }
                        .testTag("ai_diary_selector_${profile.id}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        PersonaAvatar(
                            profile = profile,
                            size = 34.dp,
                            showOnlineDot = false,
                            isObsessive = isItemObsessive
                        )
                        Column {
                            Text(
                                text = profile.displayName(),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1
                            )
                            Text(
                                text = stringResource(R.string.ai_diary_pages_count, maxOf(1, pageCount)),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isItemObsessive) extended.obsessiveAccent else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (isSelectedObsessive) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = extended.obsessiveContainer,
                border = BorderStroke(1.2.dp, extended.obsessiveAccent.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_diary_obsessive_banner")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = extended.obsessiveAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(
                                R.string.ai_diary_obsessive_banner_title,
                                selectedProfile.displayName()
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = extended.obsessiveOnContainer
                        )
                        Text(
                            text = stringResource(R.string.ai_diary_obsessive_banner_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.obsessiveOnContainer
                        )
                    }
                }
            }
        }

        // Diary Rules Banner + Update Today Button
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = extended.searchPillBg,
            border = BorderStroke(1.dp, extended.subtleBorder.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                Text(
                    text = stringResource(R.string.ai_diary_rules_banner, selectedProfile.displayName()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Button(
                    onClick = { onRefreshToday(selectedProfile.id) },
                    enabled = !isUpdatingAiDiary,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("ai_diary_update_today_button")
                ) {
                    if (isUpdatingAiDiary) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.ai_diary_updating))
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoFixHigh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.ai_diary_edit_today_cta, selectedProfile.displayName()))
                    }
                }
            }
        }

        AnimatedVisibility(visible = !diaryFeedback.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = extended.errorBubbleBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = diaryFeedback.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.errorBubbleText,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onClearFeedback,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cancel),
                            tint = extended.errorBubbleText,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Page Flipper Strip
        if (pagesForPersona.isNotEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = {
                        if (selectedPageIndex > 0) selectedPageIndex -= 1
                    },
                    enabled = selectedPageIndex > 0,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("ai_diary_prev_page")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = stringResource(R.string.ai_diary_prev_page)
                    )
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    itemsIndexed(pagesForPersona, key = { _, p -> p.id }) { idx, page ->
                        val isChosen = idx == selectedPageIndex
                        FilterChip(
                            selected = isChosen,
                            onClick = { selectedPageIndex = idx },
                            label = {
                                Text(
                                    text = if (page.isOriginPage) {
                                        stringResource(R.string.ai_diary_origin_chip, page.pageNumber)
                                    } else {
                                        stringResource(R.string.ai_diary_day_chip, page.pageNumber, formatShortDiaryDate(page.dateKey))
                                    },
                                    maxLines = 1
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("ai_diary_page_chip_$idx")
                        )
                    }
                }

                IconButton(
                    onClick = {
                        if (selectedPageIndex < pagesForPersona.lastIndex) selectedPageIndex += 1
                    },
                    enabled = selectedPageIndex < pagesForPersona.lastIndex,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("ai_diary_next_page")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = stringResource(R.string.ai_diary_next_page)
                    )
                }
            }
        }

        // Diary Book Page Card
        if (currentPage != null) {
            val formattedDate = remember(currentPage.dateKey) {
                formatFullDiaryDate(currentPage.dateKey)
            }
            val formattedTime = remember(currentPage.updatedAt) {
                SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(currentPage.updatedAt))
            }

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f),
                border = BorderStroke(
                    width = if (isSelectedObsessive) 1.4.dp else 1.dp,
                    color = if (isSelectedObsessive) {
                        extended.obsessiveAccent.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                    }
                ),
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .align(Alignment.CenterHorizontally)
                    .testTag("ai_diary_page_card")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(18.dp)
                ) {
                    // Header Badges: Origin/Day + Date + Mood
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (isSelectedObsessive) extended.obsessiveContainer else MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = if (currentPage.isOriginPage) {
                                        stringResource(R.string.ai_diary_origin_badge)
                                    } else {
                                        stringResource(R.string.ai_diary_page_badge, currentPage.pageNumber)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelectedObsessive) extended.obsessiveOnContainer else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }

                            Text(
                                text = formattedDate,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isSelectedObsessive) {
                                Surface(
                                    shape = CircleShape,
                                    color = extended.obsessiveContainer,
                                    border = BorderStroke(0.8.dp, extended.obsessiveAccent.copy(alpha = 0.6f)),
                                    modifier = Modifier.testTag("ai_diary_obsessive_pill")
                                ) {
                                    Text(
                                        text = stringResource(R.string.ai_diary_obsessive_pill),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = extended.obsessiveOnContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (currentPage.moodTag.isNotBlank()) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surface
                                ) {
                                    Text(
                                        text = currentPage.moodTag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (currentPage.isOriginPage) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = if (selectedProfile.openingPrompt.isNotBlank()) {
                                        stringResource(
                                            R.string.ai_diary_origin_source_quote,
                                            selectedProfile.openingPrompt.take(75)
                                        )
                                    } else {
                                        stringResource(R.string.ai_diary_origin_source_default)
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontStyle = FontStyle.Italic
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { onRewriteOrigin(selectedProfile.id) },
                                    enabled = !isUpdatingAiDiary,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .height(34.dp)
                                        .testTag("ai_diary_rewrite_origin_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.ai_diary_rewrite_origin),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = currentPage.title,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    HorizontalDivider(color = extended.subtleBorder.copy(alpha = 0.55f))

                    Text(
                        text = currentPage.content,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = FontFamily.Serif,
                            lineHeight = 25.sp
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    HorizontalDivider(color = extended.subtleBorder.copy(alpha = 0.45f))

                    Text(
                        text = if (currentPage.revisionCount == 0) {
                            stringResource(R.string.ai_diary_draft_footer, selectedProfile.displayName())
                        } else {
                            stringResource(
                                R.string.ai_diary_edited_footer,
                                selectedProfile.displayName(),
                                currentPage.revisionCount,
                                formattedTime
                            )
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isSelectedObsessive) {
                        Text(
                            text = stringResource(R.string.ai_diary_obsessive_whisper),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontStyle = FontStyle.Italic
                            ),
                            color = extended.obsessiveAccent,
                            modifier = Modifier.testTag("ai_diary_obsessive_whisper")
                        )
                    }
                }
            }
        }
    }
}

private data class PaperPalette(
    val background: Color,
    val patternColor: Color,
    val marginColor: Color,
    val inkText: Color
)

private fun coverColorForId(coverId: String): Color = when (coverId) {
    NotebookCoverStyle.LAVENDER -> Color(0xFF8B7FD6)
    NotebookCoverStyle.MIDNIGHT -> Color(0xFF28344B)
    NotebookCoverStyle.SAGE -> Color(0xFF6B8E76)
    NotebookCoverStyle.AMBER -> Color(0xFFD08949)
    NotebookCoverStyle.COCOA -> Color(0xFF6F4E42)
    else -> Color(0xFFD96A93)
}

private fun paperColorsForStyle(styleId: String): PaperPalette = when (styleId) {
    NotebookPaperStyle.PARCHMENT -> PaperPalette(
        background = Color(0xFFF7ECD6),
        patternColor = Color(0xFFDDC9A3),
        marginColor = Color(0xFFC56B5B),
        inkText = Color(0xFF3E2C1E)
    )
    NotebookPaperStyle.NIGHT -> PaperPalette(
        background = Color(0xFF1A202E),
        patternColor = Color(0xFF334155),
        marginColor = Color(0xFF64748B),
        inkText = Color(0xFFF1F5F9)
    )
    NotebookPaperStyle.GRID -> PaperPalette(
        background = Color(0xFFFAFBFD),
        patternColor = Color(0xFFDCE5F2),
        marginColor = Color(0xFFF09EB4),
        inkText = Color(0xFF1F2330)
    )
    NotebookPaperStyle.DOTTED -> PaperPalette(
        background = Color(0xFFFFFCF7),
        patternColor = Color(0xFFC6C2B8),
        marginColor = Color(0xFFF09EB4),
        inkText = Color(0xFF1F2330)
    )
    NotebookPaperStyle.BLANK -> PaperPalette(
        background = Color(0xFFFFFDF9),
        patternColor = Color(0xFFE5DFD3),
        marginColor = Color(0xFFE5DFD3),
        inkText = Color(0xFF1F2330)
    )
    else -> PaperPalette(
        background = Color(0xFFFFFCF6),
        patternColor = Color(0xFFDDE5F2),
        marginColor = Color(0xFFE88AA8),
        inkText = Color(0xFF1F2330)
    )
}

@Composable
private fun paperStyleLabel(styleId: String): String = when (styleId) {
    NotebookPaperStyle.GRID -> stringResource(R.string.notebook_paper_grid)
    NotebookPaperStyle.DOTTED -> stringResource(R.string.notebook_paper_dotted)
    NotebookPaperStyle.BLANK -> stringResource(R.string.notebook_paper_blank)
    NotebookPaperStyle.PARCHMENT -> stringResource(R.string.notebook_paper_parchment)
    NotebookPaperStyle.NIGHT -> stringResource(R.string.notebook_paper_night)
    else -> stringResource(R.string.notebook_paper_lined)
}

private fun formatShortDiaryDate(dateKey: String): String {
    return runCatching {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey)
        if (parsed != null) {
            SimpleDateFormat("dd MMM", Locale.getDefault()).format(parsed)
        } else {
            dateKey
        }
    }.getOrDefault(dateKey)
}

private fun formatFullDiaryDate(dateKey: String): String {
    return runCatching {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey)
        if (parsed != null) {
            SimpleDateFormat("dd 'de' MMM, yyyy", Locale.getDefault()).format(parsed)
        } else {
            dateKey
        }
    }.getOrDefault(dateKey)
}
