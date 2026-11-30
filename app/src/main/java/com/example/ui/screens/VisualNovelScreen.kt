package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.local.AiProfileEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.MessageEntity
import com.example.data.local.MessageRole
import com.example.data.local.VisualNovelJsonCodec
import com.example.data.preferences.ApiConfig
import com.example.data.repository.DefaultAiProfiles
import com.example.ui.components.PersonaAvatar
import com.example.ui.theme.NexoThemeTokens
import com.example.voice.VoiceCallEngine
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun VisualNovelScreen(
    conversation: ConversationEntity?,
    activeProfile: AiProfileEntity?,
    messages: List<MessageEntity>,
    isGenerating: Boolean,
    apiConfig: ApiConfig,
    showBackButton: Boolean,
    onBackClick: () -> Unit,
    onSelectChoice: (String) -> Unit,
    onTriggerOpening: () -> Unit,
    onRetryTurn: () -> Unit,
    onRestartNovel: () -> Unit,
    onRewindToMessage: (Long) -> Unit,
    onCustomizeAiClick: () -> Unit,
    onOpenUserProfile: () -> Unit,
    onOpenApiSettings: () -> Unit,
    onOpenThemeCustomizer: () -> Unit,
    onOpenAiConsole: () -> Unit = {},
    onDeleteChat: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val profile = activeProfile ?: DefaultAiProfiles.defaults.firstOrNull {
        it.id == conversation?.personaId
    } ?: DefaultAiProfiles.defaults.first()
    val extended = NexoThemeTokens.colors
    val context = LocalContext.current
    val vnVoiceEngine = remember {
        VoiceCallEngine(
            context = context,
            onTtsError = { err ->
                android.widget.Toast.makeText(context, err, android.widget.Toast.LENGTH_SHORT).show()
            }
        )
    }
    val speakingKey by vnVoiceEngine.speakingKey.collectAsState()

    var showHistoryDialog by remember { mutableStateOf(false) }
    var showRestartConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }

    LaunchedEffect(isGenerating) {
        if (isGenerating) {
            vnVoiceEngine.stopSpeaking()
        }
    }

    DisposableEffect(conversation?.id) {
        onDispose {
            vnVoiceEngine.stopSpeaking()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            vnVoiceEngine.release()
        }
    }

    BackHandler(enabled = showBackButton) {
        vnVoiceEngine.stopSpeaking()
        onBackClick()
    }

    val storyBeats = remember(messages) {
        messages.filter { it.role == MessageRole.ASSISTANT }
    }
    val latestBeat = storyBeats.lastOrNull()
    val lastAnyMessage = messages.lastOrNull()
    val lastUserChoice = remember(messages) {
        messages.lastOrNull { it.role == MessageRole.USER }
    }
    val hasTrailingError = lastAnyMessage?.role == MessageRole.ERROR

    val choices = remember(latestBeat?.id, latestBeat?.choicesJson) {
        latestBeat?.let { VisualNovelJsonCodec.decodeChoices(it.choicesJson) }.orEmpty()
    }
    val sceneMood = latestBeat?.sceneMood.orEmpty()
    val sceneLocation = latestBeat?.sceneLocation.orEmpty()

    val moodAccent = resolveNovelMoodAccent(sceneMood, MaterialTheme.colorScheme.primary)
    val moodSecondary = resolveNovelMoodSecondary(sceneMood, MaterialTheme.colorScheme.tertiary)

    val infiniteTransition = rememberInfiniteTransition(label = "vn_stage_ambient")
    val ambientPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "vn_ambient_phase"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        moodAccent.copy(alpha = 0.24f),
                        MaterialTheme.colorScheme.background,
                        moodSecondary.copy(alpha = 0.16f)
                    )
                )
            )
            .testTag("visual_novel_screen")
    ) {
        // Subtle atmospheric stage bokeh / starlight
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        moodAccent.copy(alpha = 0.20f),
                        Color.Transparent
                    ),
                    center = Offset(
                        x = w * (0.5f + 0.08f * cos(ambientPhase)),
                        y = h * 0.24f
                    ),
                    radius = w * 0.62f
                ),
                center = Offset(
                    x = w * (0.5f + 0.08f * cos(ambientPhase)),
                    y = h * 0.24f
                ),
                radius = w * 0.62f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        moodSecondary.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = Offset(
                        x = w * (0.25f + 0.10f * sin(ambientPhase)),
                        y = h * 0.68f
                    ),
                    radius = w * 0.50f
                ),
                center = Offset(
                    x = w * (0.25f + 0.10f * sin(ambientPhase)),
                    y = h * 0.68f
                ),
                radius = w * 0.50f
            )
            // Soft floating particles
            for (i in 0..7) {
                val px = w * (((i * 0.17f) + 0.05f * sin(ambientPhase + i)) % 1f).coerceIn(0.05f, 0.95f)
                val py = h * (((i * 0.13f + 0.08f) + 0.04f * cos(ambientPhase + i * 0.7f)) % 0.85f)
                drawCircle(
                    color = Color.White.copy(alpha = 0.16f),
                    radius = (2.5f + (i % 3) * 1.4f).dp.toPx(),
                    center = Offset(px, py)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter)
        ) {
            // Top Immersive HUD Bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (showBackButton) {
                        IconButton(
                            onClick = onBackClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
                                .testTag("vn_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.back),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, extended.subtleBorder.copy(alpha = 0.7f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoStories,
                                contentDescription = null,
                                tint = moodAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Column {
                                Text(
                                    text = conversation?.title ?: stringResource(R.string.vn_badge),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (sceneLocation.isNotBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.LocationOn,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Text(
                                            text = sceneLocation,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = { showHistoryDialog = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
                            .testTag("vn_history_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = stringResource(R.string.vn_history_title),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
                                .testTag("vn_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.settings),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.vn_restart_action)) },
                                leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    showRestartConfirm = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.vn_edit_character)) },
                                leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onCustomizeAiClick()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.profile_sheet_title)) },
                                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenUserProfile()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.customize_theme)) },
                                leadingIcon = { Icon(Icons.Rounded.Palette, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenThemeCustomizer()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.ai_console_menu_item)) },
                                leadingIcon = { Icon(Icons.Rounded.Terminal, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenAiConsole()
                                },
                                modifier = Modifier.testTag("vn_menu_ai_console")
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.api_settings_title)) },
                                leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onOpenApiSettings()
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.delete_chat),
                                        color = MaterialTheme.colorScheme.error
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    showDeleteConfirm = true
                                },
                                modifier = Modifier.testTag("vn_menu_delete_chat")
                            )
                        }
                    }
                }
            }

            // Character Portrait Stage
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(116.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        moodAccent.copy(alpha = 0.32f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Surface(
                        shape = CircleShape,
                        border = BorderStroke(2.5.dp, moodAccent.copy(alpha = 0.72f)),
                        shadowElevation = 6.dp
                    ) {
                        PersonaAvatar(
                            profile = profile,
                            size = 94.dp,
                            showOnlineDot = false
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = profile.displayName(),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (sceneMood.isNotBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = moodAccent.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, moodAccent.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = sceneMood,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = moodAccent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = moodAccent,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = stringResource(
                                    R.string.vn_scene_counter,
                                    storyBeats.size.coerceAtLeast(1)
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (apiConfig.userAboutForAi.isNotBlank() || apiConfig.userName.isNotBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onOpenUserProfile)
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.vn_user_context_pill,
                                    apiConfig.userName.ifBlank { stringResource(R.string.you_label) }
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Immersive Visual Novel Narration Box
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                border = BorderStroke(1.2.dp, moodAccent.copy(alpha = 0.30f)),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 16.dp)
                    .testTag("vn_dialogue_box")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    // Speaker / Chapter Header inside the story box
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = moodAccent.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = profile.displayName(),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = moodAccent,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                        if (lastUserChoice != null && !isGenerating) {
                            Text(
                                text = "“${lastUserChoice.content}”",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontStyle = FontStyle.Italic
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .padding(start = 10.dp)
                                    .weight(1f, fill = false)
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }

                        if (!isGenerating && latestBeat != null && latestBeat.content.isNotBlank()) {
                            val vnTtsKey = "vn_beat_${latestBeat.id}"
                            val isBeatSpeaking = speakingKey == vnTtsKey
                            Surface(
                                shape = CircleShape,
                                color = if (isBeatSpeaking) {
                                    moodAccent
                                } else {
                                    moodAccent.copy(alpha = 0.14f)
                                },
                                modifier = Modifier
                                    .padding(start = 8.dp)
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .clickable {
                                        vnVoiceEngine.toggleSpeakMessage(
                                            messageKey = vnTtsKey,
                                            text = latestBeat.content,
                                            profile = profile,
                                            fallbackPersonaId = profile.id
                                        )
                                    }
                                    .testTag("vn_listen_message_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isBeatSpeaking) {
                                            Icons.Rounded.Stop
                                        } else {
                                            Icons.AutoMirrored.Rounded.VolumeUp
                                        },
                                        contentDescription = stringResource(
                                            if (isBeatSpeaking) {
                                                R.string.ai_stop_listening_message_cd
                                            } else {
                                                R.string.ai_listen_message_cd
                                            }
                                        ),
                                        tint = if (isBeatSpeaking) Color.White else moodAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = stringResource(
                                            if (isBeatSpeaking) {
                                                R.string.ai_stop_listening_message
                                            } else {
                                                R.string.ai_listen_message
                                            }
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isBeatSpeaking) Color.White else moodAccent
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val storyScrollState = rememberScrollState()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(storyScrollState)
                    ) {
                        when {
                            isGenerating -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 28.dp)
                                ) {
                                    CircularProgressIndicator(
                                        color = moodAccent,
                                        strokeWidth = 3.dp,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Text(
                                        text = stringResource(
                                            R.string.vn_generating_scene,
                                            profile.displayName()
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                            latestBeat != null -> {
                                AnimatedContent(
                                    targetState = latestBeat,
                                    transitionSpec = {
                                        fadeIn(tween(260)) togetherWith fadeOut(tween(180))
                                    },
                                    label = "vn_scene_text"
                                ) { beat ->
                                    Text(
                                        text = beat.content,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            lineHeight = 25.sp,
                                            fontSize = 16.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("vn_narration_text")
                                    )
                                }
                            }
                            else -> {
                                // No beat generated yet (e.g. API wasn't configured yet)
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    val introPreview = profile.openingPrompt.trim().ifBlank {
                                        stringResource(R.string.vn_intro_placeholder, profile.displayName())
                                    }
                                    Text(
                                        text = introPreview,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            lineHeight = 25.sp,
                                            fontStyle = FontStyle.Italic
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!hasTrailingError) {
                                        Button(
                                            onClick = {
                                                if (apiConfig.isAiReady) onTriggerOpening()
                                                else onOpenApiSettings()
                                            },
                                            shape = RoundedCornerShape(16.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = moodAccent),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("vn_start_scene_button")
                                        ) {
                                            Text(
                                                text = if (apiConfig.isAiReady) {
                                                    stringResource(R.string.vn_begin_story_cta)
                                                } else {
                                                    stringResource(R.string.vn_configure_ai_cta)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = hasTrailingError && !isGenerating) {
                        lastAnyMessage?.let { err ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = err.content,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    TextButton(
                                        onClick = onRetryTurn,
                                        modifier = Modifier.testTag("vn_retry_button")
                                    ) {
                                        Text(stringResource(R.string.retry))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Interactive Choices Deck (Strictly NO free-text input field!)
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("vn_choices_deck")
            ) {
                if (!isGenerating && choices.isNotEmpty() && !hasTrailingError) {
                    choices.forEachIndexed { index, choice ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                            border = BorderStroke(1.2.dp, moodAccent.copy(alpha = 0.42f)),
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onSelectChoice(choice.text) }
                                .testTag("vn_choice_$index")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(moodAccent.copy(alpha = 0.16f))
                                ) {
                                    Text(
                                        text = "${index + 1}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = moodAccent
                                    )
                                }
                                Text(
                                    text = choice.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = moodAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                } else if (!isGenerating && hasTrailingError) {
                    OutlinedButton(
                        onClick = onRetryTurn,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.retry))
                    }
                }

                Text(
                    text = stringResource(R.string.vn_no_free_text_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp)
                        .testTag("vn_no_free_text_hint")
                )
            }
        }
    }

    if (showHistoryDialog) {
        VisualNovelHistoryDialog(
            personaName = profile.displayName(),
            messages = messages.filter { it.role == MessageRole.USER || it.role == MessageRole.ASSISTANT },
            moodAccent = moodAccent,
            onDismiss = { showHistoryDialog = false },
            onRewindToMessage = { msgId ->
                showHistoryDialog = false
                onRewindToMessage(msgId)
            }
        )
    }

    if (showRestartConfirm) {
        AlertDialog(
            onDismissRequest = { showRestartConfirm = false },
            modifier = Modifier.testTag("vn_restart_confirm_dialog"),
            icon = {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.errorContainer)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
            },
            title = { Text(stringResource(R.string.vn_restart_confirm_title)) },
            text = { Text(stringResource(R.string.vn_restart_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showRestartConfirm = false
                        onRestartNovel()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("vn_confirm_restart_button")
                ) {
                    Text(text = stringResource(R.string.vn_restart_action))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showRestartConfirm = false },
                    modifier = Modifier.testTag("vn_cancel_restart_button")
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.delete_chat_confirm_title)) },
            text = { Text(stringResource(R.string.delete_chat_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteChat()
                    },
                    modifier = Modifier.testTag("vn_confirm_delete_button")
                ) {
                    Text(
                        text = stringResource(R.string.delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun VisualNovelHistoryDialog(
    personaName: String,
    messages: List<MessageEntity>,
    moodAccent: Color,
    onDismiss: () -> Unit,
    onRewindToMessage: (Long) -> Unit
) {
    val extended = NexoThemeTokens.colors
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .heightIn(max = 560.dp)
                .testTag("vn_history_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = moodAccent
                        )
                        Text(
                            text = stringResource(R.string.vn_history_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cancel)
                        )
                    }
                }
                HorizontalDivider(
                    color = extended.subtleBorder.copy(alpha = 0.65f),
                    modifier = Modifier.padding(vertical = 8.dp)
                )

                if (messages.isEmpty()) {
                    Text(
                        text = stringResource(R.string.vn_history_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    val lastAssistantId = messages.lastOrNull { it.role == MessageRole.ASSISTANT }?.id
                    LazyColumn(
                        contentPadding = PaddingValues(vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        itemsIndexed(messages, key = { _, msg -> msg.id }) { _, msg ->
                            val isUserChoice = msg.role == MessageRole.USER
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isUserChoice) {
                                    moodAccent.copy(alpha = 0.12f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isUserChoice) moodAccent.copy(alpha = 0.35f)
                                    else extended.subtleBorder.copy(alpha = 0.6f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = if (isUserChoice) {
                                                stringResource(R.string.vn_history_your_choice)
                                            } else {
                                                msg.sceneLocation.ifBlank { personaName }
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isUserChoice) moodAccent else MaterialTheme.colorScheme.primary
                                        )
                                        if (!isUserChoice && msg.id != lastAssistantId) {
                                            TextButton(
                                                onClick = { onRewindToMessage(msg.id) },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Replay,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = stringResource(R.string.vn_rewind_here),
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = msg.content,
                                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun resolveNovelMoodAccent(mood: String, defaultColor: Color): Color {
    val lower = mood.lowercase()
    return when {
        lower.contains("román") || lower.contains("roman") || lower.contains("amor") || lower.contains("pasión") ->
            Color(0xFFE05780)
        lower.contains("mister") || lower.contains("oscur") || lower.contains("intrig") ->
            Color(0xFF6B5CE7)
        lower.contains("tens") || lower.contains("peligr") || lower.contains("drama") ->
            Color(0xFFD94F4F)
        lower.contains("alegr") || lower.contains("feliz") || lower.contains("cálid") || lower.contains("calid") ->
            Color(0xFFE58A3C)
        lower.contains("nostál") || lower.contains("nostal") || lower.contains("melanc") ->
            Color(0xFF7B83C6)
        else -> defaultColor
    }
}

private fun resolveNovelMoodSecondary(mood: String, defaultColor: Color): Color {
    val lower = mood.lowercase()
    return when {
        lower.contains("román") || lower.contains("roman") -> Color(0xFFFF9A8B)
        lower.contains("mister") -> Color(0xFF3E7CB1)
        lower.contains("tens") -> Color(0xFF6D3B5E)
        lower.contains("alegr") || lower.contains("cálid") || lower.contains("calid") -> Color(0xFFF6C26B)
        lower.contains("nostál") || lower.contains("nostal") -> Color(0xFF9F86C0)
        else -> defaultColor
    }
}
