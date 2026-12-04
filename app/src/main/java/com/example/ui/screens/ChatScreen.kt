package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import com.example.data.preferences.ChatBackgroundStyle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import androidx.compose.material.icons.rounded.NotificationsActive
import com.example.R
import com.example.data.local.AiMacroEntity
import com.example.data.local.AiProfileEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.MacroCategory
import com.example.data.local.MessageEntity
import com.example.data.local.MessageRole
import com.example.data.local.RelationshipStatsLogic
import com.example.data.preferences.ApiConfig
import com.example.data.preferences.OfflineChatStorageMode
import com.example.ui.components.ChatThemeBackgroundLayer
import com.example.ui.components.DraggableRelationshipStatsFab
import com.example.ui.components.FormattedMessageText
import com.example.ui.components.GlobalMacroPickerDialog
import com.example.ui.components.GroupAvatar
import com.example.ui.components.OfflineStorageModeDialog
import com.example.ui.components.PendingVoicePreviewBar
import com.example.ui.components.PersonaAvatar
import com.example.ui.components.RelationshipStatsSheet
import com.example.ui.components.VoiceMessageBubbleContent
import com.example.ui.components.VoiceRecordingComposerBar
import com.example.ui.theme.NexoThemeTokens
import com.example.voice.RecordedVoiceNote
import com.example.voice.VoiceCallEngine
import com.example.voice.VoiceNotePlayer
import com.example.voice.VoiceNoteRecorder
import com.example.voice.formatVoiceDuration
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun ChatScreen(
    conversation: ConversationEntity?,
    activeProfile: AiProfileEntity?,
    allProfiles: List<AiProfileEntity>,
    messages: List<MessageEntity>,
    targetScrollMessageId: Long?,
    isSending: Boolean,
    typingPersonaId: String?,
    apiConfig: ApiConfig,
    showBackButton: Boolean,
    onBackClick: () -> Unit,
    onTargetMessageConsumed: () -> Unit,
    onSendMessage: (String, String?, String?, Long, String) -> Unit,
    onPickChatImage: suspend (Uri) -> String? = { null },
    onTriggerGroupAiTurn: (String) -> Unit,
    onRetryLastTurn: () -> Unit,
    onEditMessage: (Long, String) -> Unit,
    onRewindToMessage: (Long) -> Unit,
    onDeleteMessage: (Long) -> Unit,
    onClearChat: () -> Unit,
    onCallClick: () -> Unit = {},
    onSaveMomentToCalendar: (String) -> Unit = {},
    onResetRelationshipStats: (String) -> Unit = {},
    onCustomizeAiClick: () -> Unit,
    onEditGroupClick: () -> Unit,
    onOpenThemeCustomizer: () -> Unit,
    onOpenApiSettings: () -> Unit,
    onOpenAiConsole: () -> Unit = {},
    allMacros: List<AiMacroEntity> = emptyList(),
    macroCategories: List<String> = MacroCategory.defaults,
    onToggleGlobalMacroLink: (Long, String, Boolean) -> Unit = { _, _, _ -> },
    onCloneGlobalMacroToPersona: (Long, String) -> Unit = { _, _ -> },
    onTestMacro: suspend (AiMacroEntity, String?) -> Result<String> = { _, _ ->
        Result.failure(IllegalStateException("Not configured"))
    },
    onOpenGlobalMacrosManager: () -> Unit = {},
    onChangeOfflineStorageMode: (OfflineChatStorageMode) -> Unit = {},
    onDiscardEphemeralChat: () -> Unit = {},
    onDeleteChat: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val extended = NexoThemeTokens.colors
    val context = LocalContext.current
    var draftText by rememberSaveable(conversation?.id) { mutableStateOf("") }
    var pendingImagePath by rememberSaveable(conversation?.id) { mutableStateOf<String?>(null) }
    var pendingVoiceNote by remember(conversation?.id) { mutableStateOf<RecordedVoiceNote?>(null) }
    var isPickingImage by remember { mutableStateOf(false) }
    var fullScreenImagePath by remember { mutableStateOf<String?>(null) }
    var selectedMessageId by remember { mutableStateOf<Long?>(null) }
    var highlightedMessageId by remember { mutableStateOf<Long?>(null) }
    var editingMessage by remember { mutableStateOf<MessageEntity?>(null) }
    var editDraft by remember { mutableStateOf("") }
    var rewindTargetMessage by remember { mutableStateOf<MessageEntity?>(null) }
    var isSearchOpen by rememberSaveable(conversation?.id) { mutableStateOf(false) }
    var inChatQuery by rememberSaveable(conversation?.id) { mutableStateOf("") }
    var menuExpanded by remember { mutableStateOf(false) }
    var showStatsSheet by remember { mutableStateOf(false) }
    var showMacroPickerDialog by remember { mutableStateOf(false) }
    var showOfflineStorageDialog by remember { mutableStateOf(false) }
    var showClearChatConfirm by remember { mutableStateOf(false) }
    var showDeleteChatConfirm by remember { mutableStateOf(false) }
    var showObsessiveDeleteBlock by remember { mutableStateOf(false) }
    var hasInitialScrolled by remember(conversation?.id) { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val micPermissionDeniedMsg = stringResource(R.string.voice_mic_permission_needed)
    val voiceTooShortMsg = stringResource(R.string.voice_too_short)
    val voiceMessageLabel = stringResource(R.string.voice_message_label)

    val voicePlayer = remember { VoiceNotePlayer() }
    val messageVoiceEngine = remember {
        VoiceCallEngine(
            context = context,
            onTtsError = { errMsg ->
                scope.launch { snackbarHostState.showSnackbar(errMsg) }
            }
        )
    }
    val speakingMessageKey by messageVoiceEngine.speakingKey.collectAsState()
    val playingVoiceNoteKey by voicePlayer.playingKey.collectAsState()
    val voiceRecorder = remember {
        VoiceNoteRecorder(
            context = context,
            onMaxDurationReached = { recorded ->
                pendingVoiceNote?.let { old -> runCatching { File(old.filePath).delete() } }
                pendingVoiceNote = recorded
            },
            onError = { errMsg ->
                scope.launch { snackbarHostState.showSnackbar(errMsg) }
            }
        )
    }
    val isRecordingVoice by voiceRecorder.isRecording.collectAsState()
    val recordingElapsedMs by voiceRecorder.elapsedMs.collectAsState()
    val recordingAmplitudes by voiceRecorder.amplitudes.collectAsState()

    LaunchedEffect(playingVoiceNoteKey) {
        if (playingVoiceNoteKey != null) {
            messageVoiceEngine.stopSpeaking()
        }
    }

    DisposableEffect(conversation?.id) {
        onDispose {
            voiceRecorder.cancelRecording()
            voicePlayer.stop()
            messageVoiceEngine.stopSpeaking()
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            voiceRecorder.release()
            voicePlayer.release()
            messageVoiceEngine.release()
        }
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voicePlayer.stop()
            pendingVoiceNote?.let { old -> runCatching { File(old.filePath).delete() } }
            pendingVoiceNote = null
            voiceRecorder.startRecording()
        } else {
            scope.launch { snackbarHostState.showSnackbar(micPermissionDeniedMsg) }
        }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isPickingImage = true
                val savedPath = onPickChatImage(uri)
                if (!savedPath.isNullOrBlank()) {
                    pendingImagePath = savedPath
                }
                isPickingImage = false
            }
        }
    }
    val clipboard = LocalClipboardManager.current
    val copiedMessage = stringResource(R.string.copied_to_clipboard)
    val historyExportedMessage = stringResource(R.string.history_exported)
    val calendarSavedMessage = stringResource(R.string.calendar_moment_saved)

    val displayedMessages = remember(messages, inChatQuery) {
        val q = inChatQuery.trim()
        if (q.isBlank()) {
            messages
        } else {
            messages.filter { it.content.contains(q, ignoreCase = true) }
        }
    }

    LaunchedEffect(targetScrollMessageId, displayedMessages.size) {
        if (targetScrollMessageId != null && displayedMessages.isNotEmpty()) {
            val idx = displayedMessages.indexOfFirst { it.id == targetScrollMessageId }
            if (idx >= 0) {
                hasInitialScrolled = true
                listState.animateScrollToItem(idx)
                highlightedMessageId = targetScrollMessageId
                onTargetMessageConsumed()
                delay(2_200)
                highlightedMessageId = null
            }
        }
    }

    LaunchedEffect(conversation?.id, displayedMessages.size, isSending, inChatQuery) {
        if (targetScrollMessageId == null && inChatQuery.isBlank() &&
            (hasInitialScrolled || highlightedMessageId == null)
        ) {
            val totalItems = displayedMessages.size + if (isSending) 1 else 0
            if (totalItems > 0) {
                withFrameNanos {}
                if (!hasInitialScrolled) {
                    listState.scrollToItem(totalItems - 1)
                    withFrameNanos {}
                    if (listState.canScrollForward) {
                        listState.scrollBy(100_000f)
                    }
                    hasInitialScrolled = true
                } else {
                    listState.animateScrollToItem(totalItems - 1)
                    if (listState.canScrollForward) {
                        listState.animateScrollBy(10_000f)
                    }
                }
            }
        }
    }

    val showScrollToBottom by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            if (totalItems == 0 || !listState.canScrollForward) {
                false
            } else {
                val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()
                val lastVisibleIndex = lastVisible?.index ?: -1
                lastVisibleIndex < totalItems - 1 ||
                    (lastVisible != null && lastVisible.offset + lastVisible.size > layoutInfo.viewportEndOffset + 120)
            }
        }
    }

    val isGroup = conversation?.isGroup == true
    val profilesById = remember(allProfiles) { allProfiles.associateBy { it.id } }
    val groupParticipants = remember(conversation?.participantIds, profilesById) {
        if (isGroup) {
            conversation?.parsedParticipantIds()?.mapNotNull { profilesById[it] }.orEmpty()
        } else {
            emptyList()
        }
    }
    val typingProfile = remember(typingPersonaId, activeProfile, profilesById) {
        typingPersonaId?.let { profilesById[it] } ?: activeProfile
    }

    val aiDisplayName = if (isGroup) {
        conversation?.title ?: stringResource(R.string.app_name)
    } else {
        activeProfile?.displayName()
            ?: conversation?.personaName
            ?: stringResource(R.string.app_name)
    }
    val aiTagline = if (isGroup) {
        groupParticipants.joinToString(", ") { it.displayName() }
            .ifBlank { conversation?.personaTagline.orEmpty() }
    } else {
        activeProfile?.tagline
            ?: conversation?.personaTagline
            ?: stringResource(R.string.chat_empty_greeting)
    }
    val personaId = conversation?.personaId ?: activeProfile?.id ?: "nexo"
    val activeStatsProfile = activeProfile ?: profilesById[personaId]
    val isObsessiveLove = !isGroup &&
        conversation?.isVisualNovel != true &&
        RelationshipStatsLogic.isObsessiveLoveActive(
            profile = activeStatsProfile,
            justCharacterEventEnabled = apiConfig.justCharacterEventEnabled
        )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    if (showBackButton) {
                        IconButton(
                            onClick = onBackClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("chat_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.back),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(
                                onClick = {
                                    if (isGroup) onEditGroupClick() else onCustomizeAiClick()
                                }
                            )
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                            .testTag("chat_header_customize_ai")
                    ) {
                        if (isGroup) {
                            GroupAvatar(
                                participants = groupParticipants,
                                size = 40.dp
                            )
                        } else {
                            PersonaAvatar(
                                profile = activeProfile,
                                fallbackPersonaId = personaId,
                                size = 40.dp,
                                showOnlineDot = true,
                                isObsessive = isObsessiveLove
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = aiDisplayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when {
                                    isSending && isGroup && typingProfile != null ->
                                        stringResource(R.string.group_typing_status, typingProfile.displayName())
                                    isSending -> stringResource(R.string.typing_status)
                                    isGroup && !apiConfig.isAiReady ->
                                        stringResource(R.string.api_key_missing)
                                    isGroup -> aiTagline.ifBlank {
                                        stringResource(
                                            R.string.group_participants_count,
                                            groupParticipants.size
                                        )
                                    }
                                    isObsessiveLove ->
                                        stringResource(R.string.chat_obsessive_online_status)
                                    apiConfig.isOfflineNano ->
                                        stringResource(R.string.nano_chat_subtitle)
                                    apiConfig.hasApiKey ->
                                        "${stringResource(R.string.online_status)} • ${apiConfig.model}"
                                    else -> stringResource(R.string.api_key_missing)
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = when {
                                    isSending -> MaterialTheme.colorScheme.primary
                                    isObsessiveLove -> extended.obsessiveAccent
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            isSearchOpen = !isSearchOpen
                            if (!isSearchOpen) inChatQuery = ""
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chat_search_toggle_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = stringResource(R.string.search_in_chat),
                            tint = if (isSearchOpen) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    if (!isGroup) {
                        IconButton(
                            onClick = onCallClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("chat_call_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Call,
                                contentDescription = stringResource(R.string.call_button_desc),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            if (isGroup) onEditGroupClick() else onCustomizeAiClick()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chat_customize_ai_button")
                    ) {
                        Icon(
                            imageVector = if (isGroup) Icons.Rounded.Group else Icons.Rounded.AutoAwesome,
                            contentDescription = stringResource(
                                if (isGroup) R.string.edit_group else R.string.customize_ai
                            ),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("chat_more_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.settings),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        stringResource(
                                            if (isGroup) R.string.edit_group else R.string.customize_ai
                                        )
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        if (isGroup) Icons.Rounded.Group else Icons.Rounded.AutoAwesome,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    if (isGroup) onEditGroupClick() else onCustomizeAiClick()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.stats_menu_item)) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Insights, contentDescription = null)
                                },
                                onClick = {
                                    menuExpanded = false
                                    showStatsSheet = true
                                },
                                modifier = Modifier.testTag("chat_menu_stats_item")
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.chat_menu_macros_item)) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null)
                                },
                                onClick = {
                                    menuExpanded = false
                                    showMacroPickerDialog = true
                                },
                                modifier = Modifier.testTag("chat_menu_macros_item")
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.customize_theme)) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Palette, contentDescription = null)
                                },
                                onClick = {
                                    menuExpanded = false
                                    onOpenThemeCustomizer()
                                }
                            )
                            if (messages.isNotEmpty()) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.copy_full_chat)) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        val transcript = messages
                                            .filter { it.role != MessageRole.ERROR }
                                            .joinToString("\n\n") { msg ->
                                                val who = when {
                                                    msg.role == MessageRole.USER -> "Tú"
                                                    isGroup -> profilesById[msg.senderPersonaId]?.name
                                                        ?: aiDisplayName
                                                    else -> aiDisplayName
                                                }
                                                val bodyText = when {
                                                    msg.content.isNotBlank() && !msg.audioPath.isNullOrBlank() ->
                                                        "🎤 $voiceMessageLabel (${formatVoiceDuration(msg.audioDurationMs)})\n${msg.content}"
                                                    !msg.audioPath.isNullOrBlank() ->
                                                        "🎤 $voiceMessageLabel (${formatVoiceDuration(msg.audioDurationMs)})"
                                                    else -> msg.content
                                                }
                                                "$who: $bodyText"
                                            }
                                        clipboard.setText(AnnotatedString(transcript))
                                        scope.launch {
                                            snackbarHostState.showSnackbar(historyExportedMessage)
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.clear_chat)) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.CleaningServices,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        showClearChatConfirm = true
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.ai_console_menu_item)) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Terminal, contentDescription = null)
                                },
                                onClick = {
                                    menuExpanded = false
                                    onOpenAiConsole()
                                },
                                modifier = Modifier.testTag("chat_menu_ai_console")
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.settings)) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Tune, contentDescription = null)
                                },
                                onClick = {
                                    menuExpanded = false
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
                                    menuExpanded = false
                                    if (isObsessiveLove) {
                                        showObsessiveDeleteBlock = true
                                    } else {
                                        showDeleteChatConfirm = true
                                    }
                                },
                                modifier = Modifier.testTag("chat_menu_delete_chat")
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = isSearchOpen) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                            .height(40.dp)
                            .clip(CircleShape)
                            .background(extended.searchPillBg)
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                if (inChatQuery.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.search_in_chat_placeholder),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                BasicTextField(
                                    value = inChatQuery,
                                    onValueChange = { inChatQuery = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onBackground
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("in_chat_search_input")
                                )
                            }
                            if (inChatQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { inChatQuery = "" },
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cancel),
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (apiConfig.isOfflineNano) {
                    val stripLabel = when {
                        conversation?.isOfflineOnly == true && conversation.id >= 0L ->
                            stringResource(R.string.offline_chat_strip_separate)
                        apiConfig.offlineChatStorageMode == OfflineChatStorageMode.DO_NOT_SAVE ||
                            (conversation?.id ?: 0L) < 0L ->
                            stringResource(R.string.offline_chat_strip_dont_save)
                        apiConfig.offlineChatStorageMode == OfflineChatStorageMode.SEPARATE_OFFLINE ->
                            stringResource(R.string.offline_chat_strip_separate)
                        else -> stringResource(R.string.offline_chat_strip_integrate)
                    }
                    val isTempMode = apiConfig.offlineChatStorageMode == OfflineChatStorageMode.DO_NOT_SAVE ||
                        (conversation?.id ?: 0L) < 0L
                    val hasEphemeralMsgs = messages.any { it.id < 0L }
                    val stripTint = if (isTempMode) extended.warningAccent else extended.onlineDot
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 14.dp, bottom = 8.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(stripTint.copy(alpha = 0.11f))
                            .clickable { showOfflineStorageDialog = true }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("chat_offline_storage_strip")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = stripTint,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = stripLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (isTempMode && hasEphemeralMsgs) {
                            Text(
                                text = stringResource(R.string.offline_chat_strip_discard),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(onClick = onDiscardEphemeralChat)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .testTag("chat_discard_ephemeral_button")
                            )
                        }
                        Text(
                            text = stringResource(R.string.offline_chat_strip_change),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }

                val activeStatsSnapshot = if (!isGroup && conversation?.isVisualNovel != true) {
                    (activeProfile ?: profilesById[personaId])?.let {
                        RelationshipStatsLogic.snapshotFromProfile(it)
                    }
                } else {
                    null
                }
                if (activeStatsSnapshot != null &&
                    (activeStatsSnapshot.hasReachedEternalDevotion || activeStatsSnapshot.hasSurpassed100)
                ) {
                    val isHighMilestone = activeStatsSnapshot.hasReachedEternalDevotion
                    val isObsessiveMilestone = activeStatsSnapshot.hasReached500 && apiConfig.justCharacterEventEnabled
                    val bannerText = when {
                        isObsessiveMilestone -> stringResource(R.string.chat_milestone_500_obsessive_banner, aiDisplayName)
                        activeStatsSnapshot.hasReached500 -> stringResource(R.string.chat_milestone_500_banner, aiDisplayName)
                        activeStatsSnapshot.hasReached400 -> stringResource(R.string.chat_milestone_400_banner, aiDisplayName)
                        activeStatsSnapshot.hasReached300 -> stringResource(R.string.chat_milestone_300_banner, aiDisplayName)
                        isHighMilestone -> stringResource(R.string.chat_milestone_200_banner, aiDisplayName)
                        else -> stringResource(
                            R.string.chat_milestone_100_plus_banner,
                            aiDisplayName,
                            activeStatsSnapshot.relationshipProgress
                        )
                    }
                    val bannerColor = when {
                        isObsessiveMilestone -> extended.obsessiveContainer
                        activeStatsSnapshot.hasReached500 -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f)
                        activeStatsSnapshot.hasReached400 -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                        activeStatsSnapshot.hasReached300 -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
                        isHighMilestone -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        else -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                    }
                    val bannerTint = when {
                        isObsessiveMilestone -> extended.obsessiveAccent
                        activeStatsSnapshot.hasReached500 -> MaterialTheme.colorScheme.tertiary
                        activeStatsSnapshot.hasReached400 || isHighMilestone -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.secondary
                    }
                    val bannerIcon = if (isHighMilestone) Icons.Rounded.Favorite else Icons.Rounded.AutoAwesome
                    val testTag = when {
                        isObsessiveMilestone -> "chat_milestone_500_obsessive_strip"
                        activeStatsSnapshot.hasReached500 -> "chat_milestone_500_strip"
                        activeStatsSnapshot.hasReached400 -> "chat_milestone_400_strip"
                        activeStatsSnapshot.hasReached300 -> "chat_milestone_300_strip"
                        isHighMilestone -> "chat_milestone_200_strip"
                        else -> "chat_milestone_100_plus_strip"
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 14.dp, bottom = 8.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(bannerColor)
                            .then(
                                if (isObsessiveMilestone) {
                                    Modifier.border(
                                        width = 1.dp,
                                        color = extended.obsessiveAccent.copy(alpha = 0.55f),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .clickable { showStatsSheet = true }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag(testTag)
                    ) {
                        Icon(
                            imageVector = bannerIcon,
                            contentDescription = null,
                            tint = bannerTint,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = bannerText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isObsessiveMilestone) extended.obsessiveOnContainer else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(extended.subtleBorder.copy(alpha = 0.65f))
                )
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                AnimatedVisibility(visible = !apiConfig.isAiReady) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                            .clickable(onClick = onOpenApiSettings)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("chat_missing_key_banner")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.api_key_banner_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = stringResource(R.string.configure),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Group Turn Selector: ONLY visible in group conversations
                if (isGroup && groupParticipants.isNotEmpty()) {
                    GroupNextSpeakerBar(
                        participants = groupParticipants,
                        isSending = isSending,
                        typingPersonaId = typingPersonaId,
                        onSelectAi = onTriggerGroupAiTurn
                    )
                }

                // Pending image attachment preview
                AnimatedVisibility(visible = !pendingImagePath.isNullOrBlank()) {
                    pendingImagePath?.let { path ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(extended.searchPillBg)
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("pending_image_preview_bar")
                        ) {
                            AsyncImage(
                                model = File(path),
                                contentDescription = stringResource(R.string.chat_image_preview),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { fullScreenImagePath = path }
                            )
                            Text(
                                text = stringResource(R.string.chat_image_attached),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { pendingImagePath = null },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("remove_pending_image_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.chat_image_remove),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Pending voice note preview
                AnimatedVisibility(visible = pendingVoiceNote != null && !isRecordingVoice) {
                    pendingVoiceNote?.let { note ->
                        PendingVoicePreviewBar(
                            voiceNote = note,
                            voicePlayer = voicePlayer,
                            onDiscard = {
                                voicePlayer.stop()
                                runCatching { File(note.filePath).delete() }
                                pendingVoiceNote = null
                            },
                            onError = { err ->
                                scope.launch { snackbarHostState.showSnackbar(err) }
                            }
                        )
                    }
                }

                if (isRecordingVoice) {
                    VoiceRecordingComposerBar(
                        elapsedMs = recordingElapsedMs,
                        amplitudes = recordingAmplitudes,
                        onCancel = {
                            voiceRecorder.cancelRecording()
                        },
                        onStopToPreview = {
                            val recorded = voiceRecorder.stopRecording()
                            if (recorded != null) {
                                pendingVoiceNote?.let { old -> runCatching { File(old.filePath).delete() } }
                                pendingVoiceNote = recorded
                            } else {
                                scope.launch { snackbarHostState.showSnackbar(voiceTooShortMsg) }
                            }
                        },
                        onSendImmediately = {
                            val recorded = voiceRecorder.stopRecording()
                            if (recorded != null) {
                                val messageToSend = draftText
                                val attachedImage = pendingImagePath
                                draftText = ""
                                pendingImagePath = null
                                pendingVoiceNote = null
                                onSendMessage(
                                    messageToSend,
                                    attachedImage,
                                    recorded.filePath,
                                    recorded.durationMs,
                                    recorded.waveformCsv
                                )
                            } else {
                                scope.launch { snackbarHostState.showSnackbar(voiceTooShortMsg) }
                            }
                        }
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        IconButton(
                            onClick = {
                                imagePickerLauncher.launch(
                                    PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.ImageOnly
                                    )
                                )
                            },
                            enabled = !isSending && !isPickingImage,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(extended.searchPillBg)
                                .testTag("attach_image_button")
                        ) {
                            if (isPickingImage) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AddPhotoAlternate,
                                    contentDescription = stringResource(R.string.chat_image_attach),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(24.dp))
                                .background(extended.searchPillBg)
                                .then(
                                    if (isObsessiveLove) {
                                        Modifier.border(
                                            width = 1.2.dp,
                                            color = extended.obsessiveAccent.copy(alpha = 0.65f),
                                            shape = RoundedCornerShape(24.dp)
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .padding(horizontal = 18.dp, vertical = 12.dp)
                        ) {
                            if (draftText.isEmpty()) {
                                Text(
                                    text = stringResource(
                                        if (isObsessiveLove) {
                                            R.string.chat_obsessive_composer_hint
                                        } else {
                                            R.string.message_placeholder
                                        }
                                    ),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (isObsessiveLove) {
                                        extended.obsessiveAccent.copy(alpha = 0.85f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            BasicTextField(
                                value = draftText,
                                onValueChange = { draftText = it },
                                maxLines = 5,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = MaterialTheme.colorScheme.onBackground
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("message_input")
                            )
                        }

                        val hasSendableContent =
                            draftText.isNotBlank() || !pendingImagePath.isNullOrBlank() || pendingVoiceNote != null
                        val canSend = hasSendableContent && !isSending
                        val showMicButton = !hasSendableContent && !isSending

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        canSend -> Brush.linearGradient(
                                            listOf(
                                                extended.bubbleOutgoingStart,
                                                extended.bubbleOutgoingEnd
                                            )
                                        )
                                        showMicButton -> SolidColor(MaterialTheme.colorScheme.primaryContainer)
                                        else -> SolidColor(extended.searchPillBg)
                                    }
                                )
                                .clickable(enabled = canSend || showMicButton) {
                                    if (showMicButton) {
                                        val hasMicPermission = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasMicPermission) {
                                            voicePlayer.stop()
                                            pendingVoiceNote?.let { old -> runCatching { File(old.filePath).delete() } }
                                            pendingVoiceNote = null
                                            voiceRecorder.startRecording()
                                        } else {
                                            recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    } else {
                                        val messageToSend = draftText
                                        val attachedImage = pendingImagePath
                                        val attachedVoice = pendingVoiceNote
                                        draftText = ""
                                        pendingImagePath = null
                                        pendingVoiceNote = null
                                        onSendMessage(
                                            messageToSend,
                                            attachedImage,
                                            attachedVoice?.filePath,
                                            attachedVoice?.durationMs ?: 0L,
                                            attachedVoice?.waveformCsv.orEmpty()
                                        )
                                    }
                                }
                                .testTag(if (showMicButton) "record_voice_button" else "send_message_button")
                        ) {
                            when {
                                isSending -> {
                                    CircularProgressIndicator(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .testTag("send_loading_indicator"),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                showMicButton -> {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = stringResource(R.string.voice_record_desc),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                else -> {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = stringResource(R.string.send),
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        val density = LocalDensity.current
        val topInsetPx = with(density) { innerPadding.calculateTopPadding().toPx() }
        val bottomInsetPx = with(density) { innerPadding.calculateBottomPadding().toPx() }
        val floatingStatsProfile = if (isGroup) {
            typingProfile ?: groupParticipants.firstOrNull() ?: activeProfile ?: profilesById[personaId]
        } else {
            activeProfile ?: profilesById[personaId]
        }

        BoxWithConstraints(
            modifier = Modifier.fillMaxSize()
        ) {
            ChatThemeBackgroundLayer(modifier = Modifier.matchParentSize())

            if (displayedMessages.isEmpty() && !isSending) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(32.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isGroup) {
                            GroupAvatar(
                                participants = groupParticipants,
                                size = 76.dp
                            )
                        } else {
                            PersonaAvatar(
                                profile = activeProfile,
                                fallbackPersonaId = personaId,
                                size = 76.dp,
                                showOnlineDot = true,
                                isObsessive = isObsessiveLove
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = aiDisplayName,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = when {
                                inChatQuery.isNotBlank() -> stringResource(R.string.empty_history_search)
                                isGroup -> stringResource(R.string.group_empty_subtitle)
                                else -> aiTagline
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (inChatQuery.isBlank()) {
                            TextButton(
                                onClick = {
                                    if (isGroup) onEditGroupClick() else onCustomizeAiClick()
                                }
                            ) {
                                Icon(
                                    imageVector = if (isGroup) Icons.Rounded.Group else Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    stringResource(
                                        if (isGroup) R.string.edit_group else R.string.customize_ai
                                    )
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(
                        top = innerPadding.calculateTopPadding() + 14.dp,
                        bottom = innerPadding.calculateBottomPadding() + 14.dp,
                        start = 12.dp,
                        end = 12.dp
                    ),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(displayedMessages, key = { _, msg -> msg.id }) { index, msg ->
                        val prev = displayedMessages.getOrNull(index - 1)
                        val next = displayedMessages.getOrNull(index + 1)

                        val showDateHeader = prev == null || !isSameDay(prev.timestamp, msg.timestamp)
                        if (showDateHeader) {
                            DateSeparatorPill(timestamp = msg.timestamp)
                        }

                        val sameAsPrev = !showDateHeader &&
                            prev?.role == msg.role &&
                            (!isGroup || prev?.senderPersonaId == msg.senderPersonaId)
                        val sameAsNext = next != null &&
                            isSameDay(msg.timestamp, next.timestamp) &&
                            next.role == msg.role &&
                            (!isGroup || next.senderPersonaId == msg.senderPersonaId)

                        val topGap = if (sameAsPrev) 3.dp else 10.dp
                        Spacer(modifier = Modifier.height(topGap))

                        val isHighlighted = highlightedMessageId == msg.id
                        val hasMessagesAfter = messages.any {
                            it.id != msg.id &&
                                (it.timestamp > msg.timestamp ||
                                    (it.timestamp == msg.timestamp && it.id > msg.id))
                        }

                        when (msg.role) {
                            MessageRole.USER -> {
                                OutgoingMessengerBubble(
                                    message = msg,
                                    sameAsPrev = sameAsPrev,
                                    sameAsNext = sameAsNext,
                                    isSelected = selectedMessageId == msg.id,
                                    isHighlighted = isHighlighted,
                                    hasMessagesAfter = hasMessagesAfter,
                                    showSaveToCalendar = !isGroup,
                                    voicePlayer = voicePlayer,
                                    onVoiceError = { err ->
                                        scope.launch { snackbarHostState.showSnackbar(err) }
                                    },
                                    onTap = {
                                        selectedMessageId =
                                            if (selectedMessageId == msg.id) null else msg.id
                                    },
                                    onImageClick = { path -> fullScreenImagePath = path },
                                    onCopy = {
                                        val copyText = msg.content.ifBlank {
                                            if (!msg.audioPath.isNullOrBlank()) {
                                                "🎤 $voiceMessageLabel (${formatVoiceDuration(msg.audioDurationMs)})"
                                            } else {
                                                ""
                                            }
                                        }
                                        clipboard.setText(AnnotatedString(copyText))
                                        scope.launch { snackbarHostState.showSnackbar(copiedMessage) }
                                    },
                                    onEdit = {
                                        selectedMessageId = null
                                        editingMessage = msg
                                        editDraft = msg.content
                                    },
                                    onRewind = {
                                        selectedMessageId = null
                                        rewindTargetMessage = msg
                                    },
                                    onSaveToCalendar = {
                                        selectedMessageId = null
                                        val momentContent = msg.content.ifBlank {
                                            "🎤 $voiceMessageLabel (${formatVoiceDuration(msg.audioDurationMs)})"
                                        }
                                        onSaveMomentToCalendar(momentContent)
                                        scope.launch { snackbarHostState.showSnackbar(calendarSavedMessage) }
                                    },
                                    onDelete = {
                                        selectedMessageId = null
                                        onDeleteMessage(msg.id)
                                    }
                                )
                            }
                            MessageRole.ASSISTANT -> {
                                val senderProfile = if (isGroup) {
                                    profilesById[msg.senderPersonaId] ?: activeProfile
                                } else {
                                    activeProfile
                                }
                                val senderFallbackId = msg.senderPersonaId ?: personaId
                                val senderLabel = if (isGroup && !sameAsPrev) {
                                    senderProfile?.displayName() ?: stringResource(R.string.app_name)
                                } else {
                                    null
                                }
                                val ttsKey = "tts_msg_${msg.id}"
                                val isThisMessageSpeaking = speakingMessageKey == ttsKey
                                val isObsessiveBubble = !isGroup &&
                                    conversation?.isVisualNovel != true &&
                                    RelationshipStatsLogic.isObsessiveLoveActive(
                                        profile = senderProfile,
                                        justCharacterEventEnabled = apiConfig.justCharacterEventEnabled
                                    )
                                IncomingMessengerBubble(
                                    message = msg,
                                    activeProfile = senderProfile,
                                    fallbackPersonaId = senderFallbackId,
                                    senderLabel = senderLabel,
                                    sameAsPrev = sameAsPrev,
                                    sameAsNext = sameAsNext,
                                    showAvatar = !sameAsNext && (!isSending || isGroup),
                                    isObsessive = isObsessiveBubble,
                                    isSelected = selectedMessageId == msg.id,
                                    isHighlighted = isHighlighted,
                                    hasMessagesAfter = hasMessagesAfter,
                                    showSaveToCalendar = !isGroup,
                                    isSpeakingTts = isThisMessageSpeaking,
                                    onToggleSpeak = {
                                        voicePlayer.stop()
                                        messageVoiceEngine.toggleSpeakMessage(
                                            messageKey = ttsKey,
                                            text = msg.content,
                                            profile = senderProfile,
                                            fallbackPersonaId = senderFallbackId
                                        )
                                    },
                                    voicePlayer = voicePlayer,
                                    onVoiceError = { err ->
                                        scope.launch { snackbarHostState.showSnackbar(err) }
                                    },
                                    onTap = {
                                        selectedMessageId =
                                            if (selectedMessageId == msg.id) null else msg.id
                                    },
                                    onImageClick = { path -> fullScreenImagePath = path },
                                    onCopy = {
                                        clipboard.setText(AnnotatedString(msg.content))
                                        scope.launch { snackbarHostState.showSnackbar(copiedMessage) }
                                    },
                                    onEdit = {
                                        selectedMessageId = null
                                        editingMessage = msg
                                        editDraft = msg.content
                                    },
                                    onRewind = {
                                        selectedMessageId = null
                                        rewindTargetMessage = msg
                                    },
                                    onSaveToCalendar = {
                                        selectedMessageId = null
                                        onSaveMomentToCalendar(msg.content)
                                        scope.launch { snackbarHostState.showSnackbar(calendarSavedMessage) }
                                    },
                                    onDelete = {
                                        selectedMessageId = null
                                        if (isThisMessageSpeaking) {
                                            messageVoiceEngine.stopSpeaking()
                                        }
                                        onDeleteMessage(msg.id)
                                    }
                                )
                            }
                            else -> {
                                ErrorMessengerBubble(
                                    message = msg,
                                    onRetry = onRetryLastTurn,
                                    onOpenSettings = onOpenApiSettings
                                )
                            }
                        }
                    }

                    if (isSending) {
                        item(key = "typing_indicator") {
                            Spacer(modifier = Modifier.height(10.dp))
                            TypingIndicatorBubble(
                                activeProfile = typingProfile,
                                fallbackPersonaId = typingPersonaId ?: personaId,
                                isObsessive = !isGroup && isObsessiveLove
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = showScrollToBottom,
                enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.85f, animationSpec = tween(180)),
                exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.85f, animationSpec = tween(150)),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        bottom = innerPadding.calculateBottomPadding() + 14.dp,
                        end = 16.dp
                    )
            ) {
                Surface(
                    onClick = {
                        val totalItems = listState.layoutInfo.totalItemsCount
                        if (totalItems > 0) {
                            scope.launch {
                                listState.animateScrollToItem(totalItems - 1)
                            }
                        }
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tonalElevation = 4.dp,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, extended.subtleBorder.copy(alpha = 0.85f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .testTag("chat_scroll_to_bottom_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.scroll_to_latest_cd),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            DraggableRelationshipStatsFab(
                profile = floatingStatsProfile,
                containerWidthPx = constraints.maxWidth.toFloat(),
                containerHeightPx = constraints.maxHeight.toFloat(),
                topPaddingPx = topInsetPx,
                bottomPaddingPx = bottomInsetPx,
                justCharacterEventEnabled = apiConfig.justCharacterEventEnabled,
                onClick = { showStatsSheet = true }
            )
        }
    }

    if (showStatsSheet) {
        val statsProfiles = if (isGroup && groupParticipants.isNotEmpty()) {
            groupParticipants
        } else {
            listOfNotNull(activeProfile ?: profilesById[personaId])
        }
        RelationshipStatsSheet(
            profiles = statsProfiles,
            initialPersonaId = personaId,
            justCharacterEventEnabled = apiConfig.justCharacterEventEnabled,
            onResetStats = onResetRelationshipStats,
            onDismiss = { showStatsSheet = false }
        )
    }

    if (showMacroPickerDialog) {
        val targetPersona = if (isGroup) {
            groupParticipants.firstOrNull() ?: activeProfile ?: profilesById[personaId]
        } else {
            activeProfile ?: profilesById[personaId]
        }
        if (targetPersona != null) {
            GlobalMacroPickerDialog(
                targetPersona = targetPersona,
                allMacros = allMacros,
                categories = macroCategories,
                onToggleLinkGlobal = onToggleGlobalMacroLink,
                onCloneToPersona = onCloneGlobalMacroToPersona,
                onTestMacro = { macro, pid -> onTestMacro(macro, pid) },
                onOpenGlobalManager = onOpenGlobalMacrosManager,
                onDismiss = { showMacroPickerDialog = false }
            )
        }
    }

    editingMessage?.let { target ->
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            title = { Text(stringResource(R.string.edit_message_title)) },
            text = {
                OutlinedTextField(
                    value = editDraft,
                    onValueChange = { editDraft = it },
                    placeholder = { Text(stringResource(R.string.edit_message_hint)) },
                    minLines = 3,
                    maxLines = 8,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = extended.subtleBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_message_dialog_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = editDraft.trim()
                        if (trimmed.isNotEmpty()) {
                            onEditMessage(target.id, trimmed)
                        }
                        editingMessage = null
                    },
                    enabled = editDraft.isNotBlank(),
                    modifier = Modifier.testTag("confirm_edit_message_button")
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { editingMessage = null },
                    modifier = Modifier.testTag("dismiss_edit_message_button")
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    rewindTargetMessage?.let { target ->
        AlertDialog(
            onDismissRequest = { rewindTargetMessage = null },
            title = { Text(stringResource(R.string.rewind_confirm_title)) },
            text = { Text(stringResource(R.string.rewind_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        onRewindToMessage(target.id)
                        rewindTargetMessage = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("confirm_rewind_button")
                ) {
                    Text(stringResource(R.string.rewind_here))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { rewindTargetMessage = null },
                    modifier = Modifier.testTag("dismiss_rewind_button")
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showOfflineStorageDialog) {
        OfflineStorageModeDialog(
            currentMode = apiConfig.offlineChatStorageMode,
            onSelectMode = onChangeOfflineStorageMode,
            onDismiss = { showOfflineStorageDialog = false }
        )
    }

    if (showClearChatConfirm) {
        AlertDialog(
            onDismissRequest = { showClearChatConfirm = false },
            modifier = Modifier.testTag("clear_chat_confirm_dialog"),
            icon = {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.errorContainer)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CleaningServices,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
            },
            title = { Text(stringResource(R.string.clear_chat_confirm_title)) },
            text = { Text(stringResource(R.string.clear_chat_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showClearChatConfirm = false
                        onClearChat()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_clear_chat_button")
                ) {
                    Text(text = stringResource(R.string.clear_chat_confirm_cta))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearChatConfirm = false },
                    modifier = Modifier.testTag("cancel_clear_chat_button")
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showDeleteChatConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteChatConfirm = false },
            title = { Text(stringResource(R.string.delete_chat_confirm_title)) },
            text = { Text(stringResource(R.string.delete_chat_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteChatConfirm = false
                        onDeleteChat()
                    },
                    modifier = Modifier.testTag("confirm_delete_chat_from_screen_button")
                ) {
                    Text(
                        text = stringResource(R.string.delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteChatConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showObsessiveDeleteBlock) {
        AlertDialog(
            onDismissRequest = { showObsessiveDeleteBlock = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = extended.obsessiveAccent
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.obsessive_block_delete_chat_title, aiDisplayName),
                    color = extended.obsessiveOnContainer
                )
            },
            text = {
                Text(stringResource(R.string.obsessive_block_delete_chat_body, aiDisplayName))
            },
            confirmButton = {
                TextButton(
                    onClick = { showObsessiveDeleteBlock = false },
                    modifier = Modifier.testTag("dismiss_obsessive_delete_chat_from_screen_button")
                ) {
                    Text(
                        text = stringResource(R.string.obsessive_block_cta),
                        color = extended.obsessiveAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        )
    }

    fullScreenImagePath?.let { path ->
        Dialog(onDismissRequest = { fullScreenImagePath = null }) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black)
                    .testTag("chat_fullscreen_image_dialog")
            ) {
                AsyncImage(
                    model = File(path),
                    contentDescription = stringResource(R.string.chat_image_preview),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 540.dp)
                )
                IconButton(
                    onClick = { fullScreenImagePath = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.offline_dialog_close),
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun DateSeparatorPill(timestamp: Long) {
    val label = remember(timestamp) { formatChatDateDivider(timestamp) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .clip(CircleShape)
                .background(NexoThemeTokens.colors.searchPillBg)
                .padding(horizontal = 12.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun OutgoingMessengerBubble(
    message: MessageEntity,
    sameAsPrev: Boolean,
    sameAsNext: Boolean,
    isSelected: Boolean,
    isHighlighted: Boolean,
    hasMessagesAfter: Boolean,
    showSaveToCalendar: Boolean,
    voicePlayer: VoiceNotePlayer,
    onVoiceError: (String) -> Unit,
    onTap: () -> Unit,
    onImageClick: (String) -> Unit,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onRewind: () -> Unit,
    onSaveToCalendar: () -> Unit,
    onDelete: () -> Unit
) {
    val extended = NexoThemeTokens.colors
    val shape = RoundedCornerShape(
        topStart = extended.bubbleOuterRadius,
        bottomStart = extended.bubbleOuterRadius,
        topEnd = if (sameAsPrev) extended.bubbleInnerRadius else extended.bubbleOuterRadius,
        bottomEnd = if (sameAsNext) extended.bubbleInnerRadius else extended.bubbleOuterRadius
    )
    val itemCount = (if (!message.imagePath.isNullOrBlank()) 1 else 0) +
        (if (!message.audioPath.isNullOrBlank()) 1 else 0) +
        (if (message.content.isNotBlank()) 1 else 0)

    Column(
        horizontalAlignment = Alignment.End,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        listOf(
                            extended.bubbleOutgoingStart.copy(alpha = extended.chatBubbleOpacity),
                            extended.bubbleOutgoingEnd.copy(alpha = extended.chatBubbleOpacity)
                        )
                    )
                )
                .then(
                    if (isHighlighted) {
                        Modifier.border(2.dp, MaterialTheme.colorScheme.secondary, shape)
                    } else {
                        Modifier
                    }
                )
                .clickable(onClick = onTap)
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .testTag("user_message_bubble_${message.id}")
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(if (itemCount > 1) 8.dp else 0.dp)
            ) {
                if (!message.imagePath.isNullOrBlank()) {
                    AsyncImage(
                        model = File(message.imagePath),
                        contentDescription = stringResource(R.string.chat_image_preview),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onImageClick(message.imagePath) }
                            .testTag("message_image_${message.id}")
                    )
                }
                if (!message.audioPath.isNullOrBlank()) {
                    VoiceMessageBubbleContent(
                        messageKey = "msg_${message.id}",
                        audioPath = message.audioPath,
                        audioDurationMs = message.audioDurationMs,
                        audioWaveform = message.audioWaveform,
                        isOutgoing = true,
                        textColor = extended.bubbleOutgoingText,
                        voicePlayer = voicePlayer,
                        onError = onVoiceError
                    )
                }
                if (message.content.isNotBlank()) {
                    val baseBodyStyle = MaterialTheme.typography.bodyLarge
                    Text(
                        text = message.content,
                        style = baseBodyStyle.copy(
                            fontSize = baseBodyStyle.fontSize * extended.chatTextScale,
                            lineHeight = baseBodyStyle.lineHeight * extended.chatTextScale
                        ),
                        color = extended.bubbleOutgoingText
                    )
                }
            }
        }

        AnimatedVisibility(visible = isSelected) {
            MessageMetadataBar(
                timestamp = message.timestamp,
                isEdited = message.isEdited,
                showRewind = hasMessagesAfter,
                showSaveToCalendar = showSaveToCalendar,
                onCopy = onCopy,
                onEdit = onEdit,
                onRewind = onRewind,
                onSaveToCalendar = onSaveToCalendar,
                onDelete = onDelete
            )
        }
    }
}

@Composable
internal fun GroupNextSpeakerBar(
    participants: List<AiProfileEntity>,
    isSending: Boolean,
    typingPersonaId: String?,
    onSelectAi: (String) -> Unit
) {
    val extended = NexoThemeTokens.colors
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .padding(top = 8.dp, bottom = 6.dp)
            .testTag("group_next_speaker_bar")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(extended.subtleBorder.copy(alpha = 0.5f))
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
        ) {
            Text(
                text = stringResource(R.string.group_who_speaks_next),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stringResource(R.string.group_tap_ai_or_type),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp)
        ) {
            participants.forEach { profile ->
                val isThisTyping = isSending && typingPersonaId == profile.id
                Surface(
                    shape = CircleShape,
                    color = if (isThisTyping) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.background
                    },
                    modifier = Modifier
                        .border(
                            width = 1.dp,
                            color = if (isThisTyping) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                extended.subtleBorder
                            },
                            shape = CircleShape
                        )
                        .clip(CircleShape)
                        .clickable(enabled = !isSending) {
                            onSelectAi(profile.id)
                        }
                        .testTag("group_speaker_chip_${profile.id}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp)
                    ) {
                        PersonaAvatar(
                            profile = profile,
                            size = 26.dp,
                            showOnlineDot = false
                        )
                        Text(
                            text = profile.displayName(),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSending && !isThisTyping) {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            } else {
                                MaterialTheme.colorScheme.onBackground
                            },
                            maxLines = 1
                        )
                        if (isThisTyping) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = profile.displayName(),
                                tint = if (isSending) {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IncomingMessengerBubble(
    message: MessageEntity,
    activeProfile: AiProfileEntity?,
    fallbackPersonaId: String,
    senderLabel: String?,
    sameAsPrev: Boolean,
    sameAsNext: Boolean,
    showAvatar: Boolean,
    isObsessive: Boolean = false,
    isSelected: Boolean,
    isHighlighted: Boolean,
    hasMessagesAfter: Boolean,
    showSaveToCalendar: Boolean,
    isSpeakingTts: Boolean,
    onToggleSpeak: () -> Unit,
    voicePlayer: VoiceNotePlayer,
    onVoiceError: (String) -> Unit,
    onTap: () -> Unit,
    onImageClick: (String) -> Unit,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onRewind: () -> Unit,
    onSaveToCalendar: () -> Unit,
    onDelete: () -> Unit
) {
    val extended = NexoThemeTokens.colors
    val shape = RoundedCornerShape(
        topStart = if (sameAsPrev) extended.bubbleInnerRadius else extended.bubbleOuterRadius,
        bottomStart = if (sameAsNext) extended.bubbleInnerRadius else extended.bubbleOuterRadius,
        topEnd = extended.bubbleOuterRadius,
        bottomEnd = extended.bubbleOuterRadius
    )
    val itemCount = (if (!message.imagePath.isNullOrBlank()) 1 else 0) +
        (if (!message.audioPath.isNullOrBlank()) 1 else 0) +
        (if (message.content.isNotBlank()) 1 else 0)

    Column(
        horizontalAlignment = Alignment.Start,
        modifier = Modifier.fillMaxWidth()
    ) {
        if (!senderLabel.isNullOrBlank()) {
            Text(
                text = senderLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 42.dp, bottom = 3.dp)
            )
        }

        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (showAvatar) {
                PersonaAvatar(
                    profile = activeProfile,
                    fallbackPersonaId = fallbackPersonaId,
                    size = 28.dp,
                    showOnlineDot = false,
                    isObsessive = isObsessive
                )
            } else {
                Spacer(modifier = Modifier.width(28.dp))
            }

            Box(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .widthIn(max = 304.dp)
                    .clip(shape)
                    .background(extended.bubbleIncoming.copy(alpha = extended.chatBubbleOpacity))
                    .then(
                        if (isHighlighted || isSpeakingTts) {
                            Modifier.border(
                                width = if (isHighlighted) 2.dp else 1.4.dp,
                                color = if (isObsessive) extended.obsessiveAccent else MaterialTheme.colorScheme.primary,
                                shape = shape
                            )
                        } else if (isObsessive) {
                            Modifier.border(
                                width = 0.9.dp,
                                color = extended.obsessiveAccent.copy(alpha = 0.45f),
                                shape = shape
                            )
                        } else if (!extended.chatWallpaperPath.isNullOrBlank() || extended.chatBubbleOpacity < 0.99f) {
                            Modifier.border(0.75.dp, extended.subtleBorder.copy(alpha = 0.5f), shape)
                        } else {
                            Modifier
                        }
                    )
                    .clickable(onClick = onTap)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .testTag("assistant_message_bubble_${message.id}")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(if (itemCount > 1) 8.dp else 0.dp)
                ) {
                    if (!message.imagePath.isNullOrBlank()) {
                        AsyncImage(
                            model = File(message.imagePath),
                            contentDescription = stringResource(R.string.chat_image_preview),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onImageClick(message.imagePath) }
                                .testTag("message_image_${message.id}")
                        )
                    }
                    if (!message.audioPath.isNullOrBlank()) {
                        VoiceMessageBubbleContent(
                            messageKey = "msg_${message.id}",
                            audioPath = message.audioPath,
                            audioDurationMs = message.audioDurationMs,
                            audioWaveform = message.audioWaveform,
                            isOutgoing = false,
                            textColor = extended.bubbleIncomingText,
                            voicePlayer = voicePlayer,
                            onError = onVoiceError
                        )
                    }
                    if (message.content.isNotBlank()) {
                        FormattedMessageText(
                            text = message.content,
                            textColor = extended.bubbleIncomingText,
                            isUserMessage = false,
                            onCodeCopied = onCopy
                        )
                    }
                }
            }

            if (message.content.isNotBlank()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onToggleSpeak)
                        .testTag("listen_ai_message_button_${message.id}")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isSpeakingTts) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                        },
                        border = BorderStroke(
                            0.8.dp,
                            if (isSpeakingTts) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                extended.subtleBorder.copy(alpha = 0.7f)
                            }
                        ),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isSpeakingTts) {
                                    Icons.Rounded.Stop
                                } else {
                                    Icons.AutoMirrored.Rounded.VolumeUp
                                },
                                contentDescription = stringResource(
                                    if (isSpeakingTts) {
                                        R.string.ai_stop_listening_message_cd
                                    } else {
                                        R.string.ai_listen_message_cd
                                    }
                                ),
                                tint = if (isSpeakingTts) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = isSelected) {
            Box(modifier = Modifier.padding(start = 36.dp)) {
                MessageMetadataBar(
                    timestamp = message.timestamp,
                    isEdited = message.isEdited,
                    showRewind = hasMessagesAfter,
                    showSaveToCalendar = showSaveToCalendar,
                    showListenAction = message.content.isNotBlank(),
                    isListening = isSpeakingTts,
                    onListenToggle = onToggleSpeak,
                    onCopy = onCopy,
                    onEdit = onEdit,
                    onRewind = onRewind,
                    onSaveToCalendar = onSaveToCalendar,
                    onDelete = onDelete
                )
            }
        }
    }
}

@Composable
private fun ErrorMessengerBubble(
    message: MessageEntity,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val extended = NexoThemeTokens.colors
    Row(
        horizontalArrangement = Arrangement.Start,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 36.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = extended.errorBubbleBg,
            modifier = Modifier
                .widthIn(max = 320.dp)
                .border(
                    width = 1.dp,
                    color = extended.errorBubbleText.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(16.dp)
                )
                .testTag("error_message_bubble_${message.id}")
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = extended.errorBubbleText,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = extended.errorBubbleText
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = onRetry,
                        modifier = Modifier.testTag("retry_message_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.retry))
                    }
                    TextButton(onClick = onOpenSettings) {
                        Text(stringResource(R.string.configure))
                    }
                }
            }
        }
    }
}

@Composable
private fun TypingIndicatorBubble(
    activeProfile: AiProfileEntity?,
    fallbackPersonaId: String,
    isObsessive: Boolean = false
) {
    val extended = NexoThemeTokens.colors
    val infiniteTransition = rememberInfiniteTransition(label = "typing")
    val bubbleShape = RoundedCornerShape(
        topStart = extended.bubbleOuterRadius,
        bottomStart = extended.bubbleInnerRadius,
        topEnd = extended.bubbleOuterRadius,
        bottomEnd = extended.bubbleOuterRadius
    )

    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        PersonaAvatar(
            profile = activeProfile,
            fallbackPersonaId = fallbackPersonaId,
            size = 28.dp,
            showOnlineDot = false,
            isObsessive = isObsessive
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(bubbleShape)
                .background(extended.bubbleIncoming)
                .border(
                    width = 1.dp,
                    color = if (isObsessive) {
                        extended.obsessiveAccent.copy(alpha = 0.5f)
                    } else {
                        extended.subtleBorder.copy(alpha = 0.45f)
                    },
                    shape = bubbleShape
                )
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .testTag("typing_indicator_bubble")
        ) {
            repeat(3) { idx ->
                val phase by infiniteTransition.animateFloat(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(
                            durationMillis = 520,
                            delayMillis = idx * 140,
                            easing = FastOutSlowInEasing
                        ),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "dot_phase_$idx"
                )
                val offsetY = -4.5f * phase
                val dotAlpha = 0.42f + 0.58f * phase
                val dotScale = 0.85f + 0.2f * phase
                Box(
                    modifier = Modifier
                        .offset(y = offsetY.dp)
                        .scale(dotScale)
                        .alpha(dotAlpha)
                        .size(7.5.dp)
                        .clip(CircleShape)
                        .background(if (isObsessive) extended.obsessiveAccent else MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MessageMetadataBar(
    timestamp: Long,
    isEdited: Boolean,
    showRewind: Boolean,
    showSaveToCalendar: Boolean,
    showListenAction: Boolean = false,
    isListening: Boolean = false,
    onListenToggle: (() -> Unit)? = null,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onRewind: () -> Unit,
    onSaveToCalendar: () -> Unit,
    onDelete: () -> Unit
) {
    val formatted = remember(timestamp) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))
    }
    val editedLabel = stringResource(R.string.edited_badge)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp)
    ) {
        Text(
            text = if (isEdited) "$formatted • $editedLabel" else formatted,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .align(Alignment.CenterVertically)
                .padding(end = 2.dp)
        )
        if (showListenAction && onListenToggle != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onListenToggle)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("listen_message_action")
            ) {
                Icon(
                    imageVector = if (isListening) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = stringResource(
                        if (isListening) R.string.ai_stop_listening_message_cd else R.string.ai_listen_message_cd
                    ),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = stringResource(
                        if (isListening) R.string.ai_stop_listening_message else R.string.ai_listen_message
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onCopy)
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .testTag("copy_message_action")
        ) {
            Icon(
                imageVector = Icons.Rounded.ContentCopy,
                contentDescription = stringResource(R.string.copy),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = stringResource(R.string.copy),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onEdit)
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .testTag("edit_message_action")
        ) {
            Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = stringResource(R.string.edit),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = stringResource(R.string.edit),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (showSaveToCalendar) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onSaveToCalendar)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("save_to_calendar_action")
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = stringResource(R.string.calendar_save_moment_action),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = stringResource(R.string.calendar_save_moment_action),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        if (showRewind) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onRewind)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("rewind_message_action")
            ) {
                Icon(
                    imageVector = Icons.Rounded.FastRewind,
                    contentDescription = stringResource(R.string.rewind_here),
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = stringResource(R.string.rewind_here),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onDelete)
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .testTag("delete_message_action")
        ) {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = stringResource(R.string.delete),
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = stringResource(R.string.delete),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private fun isSameDay(ts1: Long, ts2: Long): Boolean {
    val c1 = Calendar.getInstance().apply { timeInMillis = ts1 }
    val c2 = Calendar.getInstance().apply { timeInMillis = ts2 }
    return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) &&
        c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR)
}

private fun formatChatDateDivider(timestamp: Long): String {
    val now = Calendar.getInstance()
    val target = Calendar.getInstance().apply { timeInMillis = timestamp }
    val sameYear = now.get(Calendar.YEAR) == target.get(Calendar.YEAR)
    val dayDiff = now.get(Calendar.DAY_OF_YEAR) - target.get(Calendar.DAY_OF_YEAR)

    return when {
        sameYear && dayDiff == 0 -> "Hoy"
        sameYear && dayDiff == 1 -> "Ayer"
        else -> SimpleDateFormat("d MMM yyyy", Locale.forLanguageTag("es")).format(Date(timestamp))
    }
}
