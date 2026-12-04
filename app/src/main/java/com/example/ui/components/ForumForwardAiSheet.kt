package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ForwardToInbox
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AvatarPreset
import com.example.data.local.MessageRole
import com.example.data.local.NexoDatabase
import com.example.data.remote.FirestoreSyncManager
import com.example.ui.theme.NexoThemeTokens
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ForwardableAiMessage(
    val id: String,
    val chatKey: String,
    val chatTitle: String,
    val personaId: String,
    val personaName: String,
    val avatarType: String,
    val avatarPath: String?,
    val content: String,
    val timestamp: Long
)

private data class ForwardableChatSource(
    val key: String,
    val title: String,
    val subtitle: String,
    val isGroup: Boolean,
    val isSharedCloud: Boolean,
    val personaId: String,
    val avatarType: String,
    val avatarPath: String?,
    val updatedAt: Long,
    val messages: List<ForwardableAiMessage>,
    val sharedChatId: String? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForumForwardAiSheet(
    isOfflineNano: Boolean,
    onSelectMessage: (ForwardableAiMessage) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extended = NexoThemeTokens.colors

    var isLoadingChats by remember { mutableStateOf(true) }
    var isLoadingSharedMessages by remember { mutableStateOf(false) }
    var chatSources by remember { mutableStateOf<List<ForwardableChatSource>>(emptyList()) }
    var selectedChatKey by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(isOfflineNano) {
        isLoadingChats = true
        val loaded = withContext(Dispatchers.IO) {
            val dao = NexoDatabase.getInstance(context).chatDao()
            val profiles = dao.getAllAiProfilesOnce().associateBy { it.id }
            val conversations = dao.getAllConversationsOnce()
                .filter { !it.isOfflineOnly || isOfflineNano }
            val allMessages = dao.getAllMessagesOnce()
                .filter { it.role == MessageRole.ASSISTANT && it.content.isNotBlank() }
                .groupBy { it.conversationId }

            val localSources = conversations.mapNotNull { conv ->
                val convMessages = allMessages[conv.id].orEmpty()
                if (convMessages.isEmpty()) return@mapNotNull null
                val mainProfile = profiles[conv.personaId]
                val resolvedChatTitle = if (!conv.isGroup && !conv.isVisualNovel) {
                    mainProfile?.displayName()?.takeIf { it.isNotBlank() }
                        ?: conv.personaName.ifBlank { conv.title.ifBlank { "Chat IA" } }
                } else {
                    conv.title.ifBlank { mainProfile?.displayName() ?: conv.personaName.ifBlank { "Chat IA" } }
                }
                val mappedMessages = convMessages
                    .sortedWith(compareByDescending<com.example.data.local.MessageEntity> { it.timestamp }.thenByDescending { it.id })
                    .map { msg ->
                        val pid = msg.senderPersonaId?.takeIf { it.isNotBlank() } ?: conv.personaId
                        val profile = profiles[pid]
                        ForwardableAiMessage(
                            id = "local_${msg.id}",
                            chatKey = "local_${conv.id}",
                            chatTitle = resolvedChatTitle,
                            personaId = pid,
                            personaName = profile?.displayName()
                                ?: conv.personaName.ifBlank { "IA" },
                            avatarType = profile?.avatarType ?: defaultAvatarTypeForId(pid),
                            avatarPath = profile?.avatarPath,
                            content = msg.content.trim(),
                            timestamp = msg.timestamp
                        )
                    }
                val title = resolvedChatTitle
                val latestPreview = mappedMessages.firstOrNull()?.content.orEmpty()
                val subtitlePrefix = if (conv.isGroup) "Grupo • " else ""
                ForwardableChatSource(
                    key = "local_${conv.id}",
                    title = title,
                    subtitle = "${subtitlePrefix}${mappedMessages.size} mensaje(s) de IA" +
                        if (latestPreview.isNotBlank()) " • $latestPreview" else "",
                    isGroup = conv.isGroup,
                    isSharedCloud = false,
                    personaId = conv.personaId,
                    avatarType = mainProfile?.avatarType ?: defaultAvatarTypeForId(conv.personaId),
                    avatarPath = mainProfile?.avatarPath,
                    updatedAt = maxOf(conv.updatedAt, mappedMessages.firstOrNull()?.timestamp ?: 0L),
                    messages = mappedMessages
                )
            }

            val myUid = Firebase.auth.currentUser?.uid.orEmpty()
            val sharedRooms = if (myUid.isNotBlank()) {
                FirestoreSyncManager.fetchSharedChatsOnce(context)
                    .filter { it.aiParticipants.isNotEmpty() || it.isGroup }
            } else {
                emptyList()
            }

            val sharedSources = sharedRooms.mapNotNull { room ->
                val aiMsgs = if (room.aiParticipants.isNotEmpty()) {
                    FirestoreSyncManager.fetchSharedAiMessagesOnce(context, room.chatId)
                } else {
                    emptyList()
                }
                if (room.aiParticipants.isEmpty() && aiMsgs.isEmpty()) return@mapNotNull null
                val roomTitle = room.displayTitle(myUid)
                val aiMap = room.aiParticipants.associateBy { it.id }
                val mappedMessages = aiMsgs.map { msg ->
                    val aiParticipant = aiMap[msg.senderPersonaId]
                    val localProfile = profiles[msg.senderPersonaId]
                    ForwardableAiMessage(
                        id = "shared_${room.chatId}_${msg.id}",
                        chatKey = "shared_${room.chatId}",
                        chatTitle = roomTitle,
                        personaId = msg.senderPersonaId,
                        personaName = msg.senderName.ifBlank {
                            aiParticipant?.displayName() ?: localProfile?.displayName() ?: "IA"
                        },
                        avatarType = msg.senderAvatarType.ifBlank {
                            aiParticipant?.avatarType ?: localProfile?.avatarType ?: AvatarPreset.ORB
                        },
                        avatarPath = msg.senderAvatarUrl ?: aiParticipant?.avatarPath ?: localProfile?.avatarPath,
                        content = msg.content.trim(),
                        timestamp = msg.createdAt
                    )
                }
                val firstAi = room.aiParticipants.firstOrNull()
                ForwardableChatSource(
                    key = "shared_${room.chatId}",
                    title = roomTitle,
                    subtitle = if (mappedMessages.isNotEmpty()) {
                        "Chat compartido • ${mappedMessages.size} mensaje(s) de IA"
                    } else {
                        "Chat compartido con IA"
                    },
                    isGroup = room.isGroup,
                    isSharedCloud = true,
                    personaId = firstAi?.id ?: "nexo",
                    avatarType = firstAi?.avatarType ?: AvatarPreset.ORB,
                    avatarPath = firstAi?.avatarPath,
                    updatedAt = room.updatedAt,
                    messages = mappedMessages,
                    sharedChatId = room.chatId
                )
            }

            (localSources + sharedSources).sortedByDescending { it.updatedAt }
        }
        chatSources = loaded
        isLoadingChats = false
    }

    val selectedChat = remember(chatSources, selectedChatKey) {
        chatSources.firstOrNull { it.key == selectedChatKey }
    }

    val allMessagesFlat = remember(chatSources) {
        chatSources.flatMap { it.messages }.sortedByDescending { it.timestamp }
    }

    val filteredMessages = remember(selectedChat, allMessagesFlat, searchQuery) {
        val q = searchQuery.trim()
        val base = selectedChat?.messages ?: if (q.isNotBlank()) allMessagesFlat else emptyList()
        if (q.isBlank()) base
        else base.filter { msg ->
            msg.content.contains(q, ignoreCase = true) ||
                msg.personaName.contains(q, ignoreCase = true) ||
                msg.chatTitle.contains(q, ignoreCase = true)
        }
    }

    val filteredChats = remember(chatSources, searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) chatSources
        else chatSources.filter { chat ->
            chat.title.contains(q, ignoreCase = true) ||
                chat.subtitle.contains(q, ignoreCase = true)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier.fillMaxHeight(0.9f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (selectedChat != null) {
                    IconButton(
                        onClick = {
                            selectedChatKey = null
                            searchQuery = ""
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("forward_ai_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Volver a chats"
                        )
                    }
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ForwardToInbox,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = selectedChat?.title ?: "Reenviar mensaje de IA",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (selectedChat != null) {
                            "Toca el mensaje de IA que quieres compartir en el foro"
                        } else {
                            "Elige un chat y selecciona la respuesta de IA para reenviarla"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cerrar")
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        if (selectedChat != null) "Buscar en mensajes de este chat..."
                        else "Buscar chat o texto del mensaje..."
                    )
                },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Limpiar búsqueda")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("forward_ai_search_input")
            )

            when {
                isLoadingChats || isLoadingSharedMessages -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = "Cargando mensajes de tus chats...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                selectedChat != null -> {
                    if (filteredMessages.isEmpty()) {
                        EmptyForwardAiState(
                            title = "No hay mensajes de IA aquí",
                            subtitle = if (searchQuery.isNotBlank()) {
                                "Prueba con otra palabra clave."
                            } else {
                                "Esta conversación todavía no tiene respuestas de la IA para reenviar."
                            },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 20.dp)
                        ) {
                            items(filteredMessages, key = { it.id }) { msg ->
                                ForwardableAiMessageCard(
                                    message = msg,
                                    showChatTitle = false,
                                    onClick = { onSelectMessage(msg) }
                                )
                            }
                        }
                    }
                }
                searchQuery.isNotBlank() -> {
                    if (filteredMessages.isEmpty() && filteredChats.isEmpty()) {
                        EmptyForwardAiState(
                            title = "Sin resultados",
                            subtitle = "No se encontraron chats ni mensajes de IA que coincidan.",
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 20.dp)
                        ) {
                            if (filteredMessages.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "Mensajes encontrados (${filteredMessages.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                items(filteredMessages, key = { it.id }) { msg ->
                                    ForwardableAiMessageCard(
                                        message = msg,
                                        showChatTitle = true,
                                        onClick = { onSelectMessage(msg) }
                                    )
                                }
                            }
                        }
                    }
                }
                chatSources.isEmpty() -> {
                    EmptyForwardAiState(
                        title = "Aún no hay mensajes de IA",
                        subtitle = "Chatea con algún personaje IA y luego vuelve aquí para reenviar sus mensajes al foro.",
                        modifier = Modifier.weight(1f)
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 20.dp)
                    ) {
                        items(filteredChats, key = { it.key }) { chat ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                border = BorderStroke(1.dp, extended.subtleBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable {
                                        if (chat.isSharedCloud && chat.sharedChatId != null && chat.messages.isEmpty()) {
                                            isLoadingSharedMessages = true
                                            scope.launch {
                                                val fetched = FirestoreSyncManager.fetchSharedAiMessagesOnce(
                                                    context = context,
                                                    chatId = chat.sharedChatId
                                                )
                                                val mapped = fetched.map { msg ->
                                                    ForwardableAiMessage(
                                                        id = "shared_${chat.sharedChatId}_${msg.id}",
                                                        chatKey = chat.key,
                                                        chatTitle = chat.title,
                                                        personaId = msg.senderPersonaId,
                                                        personaName = msg.senderName.ifBlank { "IA" },
                                                        avatarType = msg.senderAvatarType.ifBlank { AvatarPreset.ORB },
                                                        avatarPath = msg.senderAvatarUrl,
                                                        content = msg.content.trim(),
                                                        timestamp = msg.createdAt
                                                    )
                                                }
                                                chatSources = chatSources.map { existing ->
                                                    if (existing.key == chat.key) {
                                                        existing.copy(messages = mapped)
                                                    } else existing
                                                }
                                                isLoadingSharedMessages = false
                                                selectedChatKey = chat.key
                                            }
                                        } else {
                                            selectedChatKey = chat.key
                                        }
                                    }
                                    .testTag("forward_ai_chat_${chat.key}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    PersonaAvatar(
                                        avatarType = chat.avatarType,
                                        avatarPath = chat.avatarPath,
                                        size = 46.dp,
                                        showOnlineDot = false
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = chat.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (chat.isGroup || chat.isSharedCloud) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = MaterialTheme.colorScheme.primaryContainer
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Group,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(11.dp)
                                                        )
                                                        Text(
                                                            text = if (chat.isSharedCloud) "Compartido" else "Grupo",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.primary
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Text(
                                            text = chat.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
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

@Composable
private fun ForwardableAiMessageCard(
    message: ForwardableAiMessage,
    showChatTitle: Boolean,
    onClick: () -> Unit
) {
    val extended = NexoThemeTokens.colors
    val formattedTime = remember(message.timestamp) {
        SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(message.timestamp))
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
        border = BorderStroke(1.dp, extended.subtleBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("forward_ai_message_${message.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PersonaAvatar(
                    avatarType = message.avatarType,
                    avatarPath = message.avatarPath,
                    size = 28.dp,
                    showOnlineDot = false
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = message.personaName,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (showChatTitle) {
                            Text(
                                text = "• ${message.chatTitle}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = formattedTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Reenviar",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }

            Text(
                text = message.content,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EmptyForwardAiState(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.ChatBubbleOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                modifier = Modifier.size(48.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
