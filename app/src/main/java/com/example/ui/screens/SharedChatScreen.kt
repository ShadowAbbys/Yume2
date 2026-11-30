package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AiProfileEntity
import com.example.data.local.AvatarPreset
import com.example.data.local.SharedChatMessage
import com.example.data.local.SharedChatRoom
import com.example.data.local.UserProfileModel
import com.example.data.preferences.ApiConfig
import com.example.data.preferences.ChatBackgroundStyle
import com.example.ui.components.ChatThemeBackgroundLayer
import com.example.ui.components.FormattedMessageText
import com.example.ui.components.GroupAvatar
import com.example.ui.components.PersonaAvatar
import com.example.ui.components.UserAvatar
import com.example.ui.theme.NexoThemeTokens
import com.example.voice.VoiceCallEngine
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun SharedChatScreen(
    room: SharedChatRoom?,
    messages: List<SharedChatMessage>,
    myUid: String,
    localProfiles: List<AiProfileEntity>,
    mutualFriends: List<UserProfileModel> = emptyList(),
    isSendingAi: Boolean,
    typingPersonaId: String?,
    apiConfig: ApiConfig,
    showBackButton: Boolean,
    onBackClick: () -> Unit,
    onSendMessage: (String) -> Unit,
    onTriggerAiTurn: (String) -> Unit,
    onEditMessage: (String, String) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onEditGroupClick: () -> Unit,
    onOpenThemeCustomizer: () -> Unit,
    onOpenApiSettings: () -> Unit,
    onOpenAiConsole: () -> Unit = {},
    onDeleteChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = showBackButton) {
        onBackClick()
    }

    val extended = NexoThemeTokens.colors
    var draftText by rememberSaveable(room?.chatId) { mutableStateOf("") }
    var selectedMessageId by remember { mutableStateOf<String?>(null) }
    var editingMessage by remember { mutableStateOf<SharedChatMessage?>(null) }
    var editDraft by remember { mutableStateOf("") }
    var isSearchOpen by rememberSaveable(room?.chatId) { mutableStateOf(false) }
    var inChatQuery by rememberSaveable(room?.chatId) { mutableStateOf("") }
    var menuExpanded by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val copiedMessage = stringResource(R.string.copied_to_clipboard)
    val messageVoiceEngine = remember {
        VoiceCallEngine(
            context = context,
            onTtsError = { errMsg ->
                scope.launch { snackbarHostState.showSnackbar(errMsg) }
            }
        )
    }
    val speakingMessageKey by messageVoiceEngine.speakingKey.collectAsState()

    DisposableEffect(room?.chatId) {
        onDispose {
            messageVoiceEngine.stopSpeaking()
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            messageVoiceEngine.release()
        }
    }

    val localById = remember(localProfiles) { localProfiles.associateBy { it.id } }
    val roomAis = remember(room?.aiParticipants, localById) {
        room?.aiParticipants?.map { snap ->
            localById[snap.id] ?: snap.toAiProfileEntity()
        }.orEmpty()
    }
    val roomAisById = remember(roomAis) { roomAis.associateBy { it.id } }

    val isGroup = room?.isGroup == true
    val mutualFriendsById = remember(mutualFriends) { mutualFriends.associateBy { it.userId } }
    val otherMember = remember(room, myUid) { room?.otherMember(myUid) }
    val liveOtherFriend = remember(otherMember, mutualFriendsById) {
        otherMember?.uid?.let { mutualFriendsById[it] }
    }
    val resolvedOtherPhoto = liveOtherFriend?.photoUrl?.takeIf { it.isNotBlank() }
        ?: otherMember?.photoUrl
    val displayTitle = (
        if (!isGroup && liveOtherFriend != null && liveOtherFriend.displayName.isNotBlank()) {
            liveOtherFriend.displayName
        } else {
            room?.displayTitle(myUid).orEmpty()
        }
        ).ifBlank {
        stringResource(R.string.friend_badge)
    }

    val typingProfile = remember(typingPersonaId, roomAisById, localById) {
        typingPersonaId?.let { roomAisById[it] ?: localById[it] }
    }

    val displayedMessages = remember(messages, inChatQuery) {
        val q = inChatQuery.trim()
        if (q.isBlank()) messages
        else messages.filter {
            it.content.contains(q, ignoreCase = true) ||
                it.senderName.contains(q, ignoreCase = true)
        }
    }

    LaunchedEffect(displayedMessages.size, isSendingAi) {
        if (inChatQuery.isBlank()) {
            val totalItems = displayedMessages.size + if (isSendingAi) 1 else 0
            if (totalItems > 0) {
                listState.animateScrollToItem(totalItems - 1)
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

    val subtitleText = when {
        isSendingAi && typingProfile != null ->
            stringResource(R.string.group_typing_status, typingProfile.displayName())
        isSendingAi -> stringResource(R.string.typing_status)
        isGroup -> stringResource(
            R.string.shared_group_participants_summary,
            room?.memberUids?.size ?: 0,
            roomAis.size
        )
        else -> stringResource(R.string.mutual_friends_badge)
    }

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
                                .testTag("shared_chat_back_button")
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
                            .then(
                                if (isGroup) Modifier.clickable(onClick = onEditGroupClick)
                                else Modifier
                            )
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                            .testTag("shared_chat_header")
                    ) {
                        if (isGroup) {
                            if (roomAis.isNotEmpty()) {
                                GroupAvatar(participants = roomAis, size = 40.dp)
                            } else {
                                UserAvatar(
                                    avatarPath = resolvedOtherPhoto,
                                    photoUrl = resolvedOtherPhoto,
                                    userName = displayTitle,
                                    size = 40.dp
                                )
                            }
                        } else {
                            UserAvatar(
                                avatarPath = resolvedOtherPhoto,
                                photoUrl = resolvedOtherPhoto,
                                userName = displayTitle,
                                size = 40.dp
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtitleText,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSendingAi) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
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
                            .testTag("shared_chat_search_button")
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

                    if (isGroup) {
                        IconButton(
                            onClick = onEditGroupClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("shared_chat_edit_group_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Group,
                                contentDescription = stringResource(R.string.edit_group),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("shared_chat_more_button")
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
                            if (isGroup) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.edit_group)) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Group, contentDescription = null)
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onEditGroupClick()
                                    }
                                )
                            }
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
                            if (roomAis.isNotEmpty()) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.ai_console_menu_item)) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Terminal, contentDescription = null)
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenAiConsole()
                                    },
                                    modifier = Modifier.testTag("shared_menu_ai_console")
                                )
                            }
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
                                        text = stringResource(
                                            if (isGroup) R.string.shared_chat_leave_group
                                            else R.string.delete_chat
                                        ),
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
                                    showDeleteConfirm = true
                                },
                                modifier = Modifier.testTag("shared_chat_menu_delete")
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
                                        .testTag("shared_in_chat_search_input")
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
                AnimatedVisibility(visible = isGroup && roomAis.isNotEmpty() && !apiConfig.isAiReady) {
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
                            .testTag("shared_chat_missing_key_banner")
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

                if (isGroup && roomAis.isNotEmpty()) {
                    GroupNextSpeakerBar(
                        participants = roomAis,
                        isSending = isSendingAi,
                        typingPersonaId = typingPersonaId,
                        onSelectAi = onTriggerAiTurn
                    )
                }

                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(24.dp))
                            .background(extended.searchPillBg)
                            .padding(horizontal = 18.dp, vertical = 12.dp)
                    ) {
                        if (draftText.isEmpty()) {
                            Text(
                                text = stringResource(R.string.message_placeholder),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                .testTag("shared_message_input")
                        )
                    }

                    val canSend = draftText.isNotBlank()
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (canSend) {
                                    Brush.linearGradient(
                                        listOf(
                                            extended.bubbleOutgoingStart,
                                            extended.bubbleOutgoingEnd
                                        )
                                    )
                                } else {
                                    SolidColor(extended.searchPillBg)
                                }
                            )
                            .clickable(enabled = canSend) {
                                val text = draftText
                                draftText = ""
                                onSendMessage(text)
                            }
                            .testTag("shared_send_message_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = stringResource(R.string.send),
                            tint = if (canSend) {
                                Color.White
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            ChatThemeBackgroundLayer(modifier = Modifier.matchParentSize())
            if (displayedMessages.isEmpty() && !isSendingAi) {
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
                        if (isGroup && roomAis.isNotEmpty()) {
                            GroupAvatar(participants = roomAis, size = 76.dp)
                        } else {
                            UserAvatar(
                                avatarPath = resolvedOtherPhoto,
                                photoUrl = resolvedOtherPhoto,
                                userName = displayTitle,
                                size = 76.dp
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isGroup) displayTitle
                            else stringResource(R.string.shared_chat_empty_title, displayTitle),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = when {
                                inChatQuery.isNotBlank() -> stringResource(R.string.empty_history_search)
                                isGroup -> stringResource(R.string.shared_group_empty_subtitle)
                                else -> stringResource(R.string.shared_chat_empty_subtitle)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (isGroup && inChatQuery.isBlank()) {
                            TextButton(onClick = onEditGroupClick) {
                                Icon(
                                    imageVector = Icons.Rounded.Group,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.edit_group))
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

                        val showDateHeader = prev == null || !isSameSharedDay(prev.createdAt, msg.createdAt)
                        if (showDateHeader) {
                            SharedDateSeparatorPill(timestamp = msg.createdAt)
                        }

                        val isMineHuman = !msg.isAi && msg.senderUid == myUid
                        val prevIsSameSender = !showDateHeader &&
                            prev != null &&
                            prev.senderType == msg.senderType &&
                            if (msg.isAi) prev.senderPersonaId == msg.senderPersonaId
                            else prev.senderUid == msg.senderUid
                        val nextIsSameSender = next != null &&
                            isSameSharedDay(msg.createdAt, next.createdAt) &&
                            next.senderType == msg.senderType &&
                            if (msg.isAi) next.senderPersonaId == msg.senderPersonaId
                            else next.senderUid == msg.senderUid

                        Spacer(modifier = Modifier.height(if (prevIsSameSender) 3.dp else 10.dp))

                        if (isMineHuman) {
                            SharedOutgoingBubble(
                                message = msg,
                                sameAsPrev = prevIsSameSender,
                                sameAsNext = nextIsSameSender,
                                isSelected = selectedMessageId == msg.id,
                                onTap = {
                                    selectedMessageId = if (selectedMessageId == msg.id) null else msg.id
                                },
                                onCopy = {
                                    clipboard.setText(AnnotatedString(msg.content))
                                    scope.launch { snackbarHostState.showSnackbar(copiedMessage) }
                                },
                                onEdit = {
                                    selectedMessageId = null
                                    editingMessage = msg
                                    editDraft = msg.content
                                },
                                onDelete = {
                                    selectedMessageId = null
                                    onDeleteMessage(msg.id)
                                }
                            )
                        } else {
                            val aiProfile = if (msg.isAi) {
                                localById[msg.senderPersonaId]
                                    ?: roomAisById[msg.senderPersonaId]
                                    ?: AiProfileEntity(
                                        id = msg.senderPersonaId,
                                        name = msg.senderName.ifBlank { "IA" },
                                        tagline = "",
                                        appearance = "",
                                        personality = "",
                                        behaviorInstructions = "",
                                        avatarType = msg.senderAvatarType.ifBlank { AvatarPreset.ORB },
                                        avatarPath = msg.senderAvatarUrl
                                    )
                            } else {
                                null
                            }
                            val liveSenderProfile = if (!msg.isAi) mutualFriendsById[msg.senderUid] else null
                            val senderDisplayName = if (msg.isAi) {
                                aiProfile?.displayName() ?: msg.senderName.ifBlank { "IA" }
                            } else {
                                liveSenderProfile?.displayName?.takeIf { it.isNotBlank() }
                                    ?: room?.members?.get(msg.senderUid)?.displayName?.ifBlank { msg.senderName }
                                    ?: msg.senderName.ifBlank { displayTitle }
                            }
                            val memberPhoto = if (!msg.isAi) {
                                liveSenderProfile?.photoUrl?.takeIf { it.isNotBlank() }
                                    ?: room?.members?.get(msg.senderUid)?.photoUrl?.takeIf { it.isNotBlank() }
                                    ?: msg.senderAvatarUrl?.takeIf { it.isNotBlank() }
                            } else {
                                null
                            }
                            val canModify = msg.isAi || msg.senderUid == myUid
                            val sharedTtsKey = "shared_tts_${msg.id}"
                            val isSharedSpeaking = msg.isAi && speakingMessageKey == sharedTtsKey

                            SharedIncomingBubble(
                                message = msg,
                                aiProfile = aiProfile,
                                memberPhotoUrl = memberPhoto,
                                senderLabel = if (!prevIsSameSender && (isGroup || msg.isAi)) senderDisplayName else null,
                                senderNameForAvatar = senderDisplayName,
                                sameAsPrev = prevIsSameSender,
                                sameAsNext = nextIsSameSender,
                                showAvatar = !nextIsSameSender,
                                isSelected = selectedMessageId == msg.id,
                                canEditOrDelete = canModify,
                                isSpeakingTts = isSharedSpeaking,
                                onToggleSpeak = if (msg.isAi && msg.content.isNotBlank()) {
                                    {
                                        messageVoiceEngine.toggleSpeakMessage(
                                            messageKey = sharedTtsKey,
                                            text = msg.content,
                                            profile = aiProfile,
                                            fallbackPersonaId = msg.senderPersonaId.ifBlank { "nexo" }
                                        )
                                    }
                                } else null,
                                onTap = {
                                    selectedMessageId = if (selectedMessageId == msg.id) null else msg.id
                                },
                                onCopy = {
                                    clipboard.setText(AnnotatedString(msg.content))
                                    scope.launch { snackbarHostState.showSnackbar(copiedMessage) }
                                },
                                onEdit = {
                                    selectedMessageId = null
                                    editingMessage = msg
                                    editDraft = msg.content
                                },
                                onDelete = {
                                    selectedMessageId = null
                                    if (isSharedSpeaking) {
                                        messageVoiceEngine.stopSpeaking()
                                    }
                                    onDeleteMessage(msg.id)
                                }
                            )
                        }
                    }

                    if (isSendingAi) {
                        item(key = "shared_typing_indicator") {
                            Spacer(modifier = Modifier.height(10.dp))
                            SharedTypingIndicatorBubble(
                                activeProfile = typingProfile,
                                fallbackPersonaId = typingPersonaId ?: roomAis.firstOrNull()?.id ?: "nexo"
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
                        .testTag("shared_scroll_to_bottom_button")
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
                        .testTag("shared_edit_message_input")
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
                    enabled = editDraft.isNotBlank()
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { editingMessage = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = {
                Text(
                    stringResource(
                        if (isGroup) R.string.shared_chat_leave_confirm_title
                        else R.string.delete_chat_confirm_title
                    )
                )
            },
            text = {
                Text(
                    stringResource(
                        if (isGroup) R.string.shared_chat_leave_confirm_body
                        else R.string.delete_chat_confirm_body
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteChat()
                    },
                    modifier = Modifier.testTag("shared_confirm_delete_chat_button")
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
private fun SharedDateSeparatorPill(timestamp: Long) {
    val label = remember(timestamp) { formatSharedDateDivider(timestamp) }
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
private fun SharedOutgoingBubble(
    message: SharedChatMessage,
    sameAsPrev: Boolean,
    sameAsNext: Boolean,
    isSelected: Boolean,
    onTap: () -> Unit,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val extended = NexoThemeTokens.colors
    val shape = RoundedCornerShape(
        topStart = extended.bubbleOuterRadius,
        bottomStart = extended.bubbleOuterRadius,
        topEnd = if (sameAsPrev) extended.bubbleInnerRadius else extended.bubbleOuterRadius,
        bottomEnd = if (sameAsNext) extended.bubbleInnerRadius else extended.bubbleOuterRadius
    )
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
                .clickable(onClick = onTap)
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .testTag("shared_outgoing_bubble_${message.id}")
        ) {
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
        AnimatedVisibility(visible = isSelected) {
            SharedMessageMetadataBar(
                timestamp = message.createdAt,
                isEdited = message.edited,
                canEditOrDelete = true,
                onCopy = onCopy,
                onEdit = onEdit,
                onDelete = onDelete
            )
        }
    }
}

@Composable
private fun SharedIncomingBubble(
    message: SharedChatMessage,
    aiProfile: AiProfileEntity?,
    memberPhotoUrl: String?,
    senderLabel: String?,
    senderNameForAvatar: String,
    sameAsPrev: Boolean,
    sameAsNext: Boolean,
    showAvatar: Boolean,
    isSelected: Boolean,
    canEditOrDelete: Boolean,
    isSpeakingTts: Boolean = false,
    onToggleSpeak: (() -> Unit)? = null,
    onTap: () -> Unit,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val extended = NexoThemeTokens.colors
    val shape = RoundedCornerShape(
        topStart = if (sameAsPrev) extended.bubbleInnerRadius else extended.bubbleOuterRadius,
        bottomStart = if (sameAsNext) extended.bubbleInnerRadius else extended.bubbleOuterRadius,
        topEnd = extended.bubbleOuterRadius,
        bottomEnd = extended.bubbleOuterRadius
    )
    Column(
        horizontalAlignment = Alignment.Start,
        modifier = Modifier.fillMaxWidth()
    ) {
        if (!senderLabel.isNullOrBlank()) {
            Text(
                text = if (message.isAi) "$senderLabel · IA" else senderLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (message.isAi) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.secondary
                },
                modifier = Modifier.padding(start = 42.dp, bottom = 3.dp)
            )
        }
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (showAvatar) {
                if (message.isAi) {
                    PersonaAvatar(
                        profile = aiProfile,
                        fallbackPersonaId = message.senderPersonaId.ifBlank { "nexo" },
                        size = 28.dp,
                        showOnlineDot = false
                    )
                } else {
                    UserAvatar(
                        avatarPath = memberPhotoUrl,
                        photoUrl = memberPhotoUrl,
                        userName = senderNameForAvatar,
                        size = 28.dp
                    )
                }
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
                        if (isSpeakingTts) {
                            Modifier.border(1.4.dp, MaterialTheme.colorScheme.primary, shape)
                        } else if (!extended.chatWallpaperPath.isNullOrBlank() || extended.chatBubbleOpacity < 0.99f) {
                            Modifier.border(0.75.dp, extended.subtleBorder.copy(alpha = 0.5f), shape)
                        } else {
                            Modifier
                        }
                    )
                    .clickable(onClick = onTap)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .testTag("shared_incoming_bubble_${message.id}")
            ) {
                if (message.isAi) {
                    FormattedMessageText(
                        text = message.content,
                        textColor = extended.bubbleIncomingText,
                        isUserMessage = false,
                        onCodeCopied = onCopy
                    )
                } else {
                    val baseBodyStyle = MaterialTheme.typography.bodyLarge
                    Text(
                        text = message.content,
                        style = baseBodyStyle.copy(
                            fontSize = baseBodyStyle.fontSize * extended.chatTextScale,
                            lineHeight = baseBodyStyle.lineHeight * extended.chatTextScale
                        ),
                        color = extended.bubbleIncomingText
                    )
                }
            }

            if (message.isAi && message.content.isNotBlank() && onToggleSpeak != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onToggleSpeak)
                        .testTag("shared_listen_ai_message_${message.id}")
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
                SharedMessageMetadataBar(
                    timestamp = message.createdAt,
                    isEdited = message.edited,
                    canEditOrDelete = canEditOrDelete,
                    showListenAction = message.isAi && message.content.isNotBlank() && onToggleSpeak != null,
                    isListening = isSpeakingTts,
                    onListenToggle = onToggleSpeak,
                    onCopy = onCopy,
                    onEdit = onEdit,
                    onDelete = onDelete
                )
            }
        }
    }
}

@Composable
private fun SharedTypingIndicatorBubble(
    activeProfile: AiProfileEntity?,
    fallbackPersonaId: String
) {
    val extended = NexoThemeTokens.colors
    val infiniteTransition = rememberInfiniteTransition(label = "shared_typing")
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
            showOnlineDot = false
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(bubbleShape)
                .background(extended.bubbleIncoming)
                .border(
                    width = 1.dp,
                    color = extended.subtleBorder.copy(alpha = 0.45f),
                    shape = bubbleShape
                )
                .padding(horizontal = 16.dp, vertical = 14.dp)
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
                    label = "shared_dot_phase_$idx"
                )
                Box(
                    modifier = Modifier
                        .offset(y = (-4.5f * phase).dp)
                        .scale(0.85f + 0.2f * phase)
                        .alpha(0.42f + 0.58f * phase)
                        .size(7.5.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SharedMessageMetadataBar(
    timestamp: Long,
    isEdited: Boolean,
    canEditOrDelete: Boolean,
    showListenAction: Boolean = false,
    isListening: Boolean = false,
    onListenToggle: (() -> Unit)? = null,
    onCopy: () -> Unit,
    onEdit: () -> Unit,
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
        if (canEditOrDelete) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onEdit)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onDelete)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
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
}

private fun isSameSharedDay(ts1: Long, ts2: Long): Boolean {
    val c1 = Calendar.getInstance().apply { timeInMillis = ts1 }
    val c2 = Calendar.getInstance().apply { timeInMillis = ts2 }
    return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) &&
        c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR)
}

private fun formatSharedDateDivider(timestamp: Long): String {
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
