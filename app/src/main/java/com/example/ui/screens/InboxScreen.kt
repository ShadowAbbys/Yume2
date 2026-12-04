package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.local.AiProfileEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.RelationshipStatsLogic
import com.example.data.local.SharedChatRoom
import com.example.data.local.UserProfileModel
import com.example.data.preferences.ApiConfig
import com.example.data.remote.CloudSyncState
import com.example.data.remote.NanoSupportState
import com.example.data.repository.DefaultAiProfiles
import com.example.ui.components.GroupAvatar
import com.example.ui.components.PersonaAvatar
import com.example.ui.components.UserAvatar
import com.example.ui.theme.NexoThemeTokens
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun InboxScreen(
    conversations: List<ConversationEntity>,
    aiProfiles: List<AiProfileEntity>,
    mutualFriends: List<UserProfileModel> = emptyList(),
    sharedChats: List<SharedChatRoom> = emptyList(),
    selectedConversationId: Long?,
    selectedSharedChatId: String? = null,
    sendingConversationIds: Set<Long>,
    sendingTargetPersonaByConvId: Map<Long, String>,
    sendingSharedChatIds: Set<String> = emptySet(),
    sendingTargetPersonaBySharedChatId: Map<String, String> = emptyMap(),
    myUid: String = "",
    searchQuery: String,
    apiConfig: ApiConfig,
    isOffline: Boolean = false,
    nanoSupportState: NanoSupportState = NanoSupportState.Checking,
    cloudSyncState: CloudSyncState = CloudSyncState.Idle,
    onRetryCloudSync: () -> Unit = {},
    onSearchQueryChange: (String) -> Unit,
    onConversationClick: (Long) -> Unit,
    onFriendClick: (UserProfileModel) -> Unit = {},
    onSharedChatClick: (String) -> Unit = {},
    onNewChatClick: (AiProfileEntity) -> Unit,
    onCreateGroupClick: () -> Unit,
    onOpenNovelsClick: () -> Unit = {},
    onOpenMinigamesClick: () -> Unit = {},
    onCustomizeProfileClick: (AiProfileEntity?) -> Unit,
    onDeleteConversation: (Long) -> Unit,
    onDeleteSharedChat: (String) -> Unit = {},
    onOpenApiSettings: () -> Unit,
    onOpenThemeCustomizer: () -> Unit,
    onOpenUserProfile: () -> Unit,
    onUseOfflineNano: () -> Unit = {},
    onSaveAiNicknames: (Map<String, String>) -> Unit = {},
    isDiariesSelected: Boolean = false,
    diariesSubtitle: String = "",
    onOpenDiaries: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val extended = NexoThemeTokens.colors
    var conversationToDelete by remember { mutableStateOf<ConversationEntity?>(null) }
    var obsessiveBlockChatProfileName by remember { mutableStateOf<String?>(null) }
    var sharedChatToDelete by remember { mutableStateOf<SharedChatRoom?>(null) }
    var showNicknamesDialog by remember { mutableStateOf(false) }
    val profilesById = remember(aiProfiles) { aiProfiles.associateBy { it.id } }
    val mutualFriendsById = remember(mutualFriends) { mutualFriends.associateBy { it.userId } }
    val defaultProfile = aiProfiles.firstOrNull() ?: DefaultAiProfiles.defaults.first()
    val obsessivePrimaryProfile = remember(aiProfiles, apiConfig.justCharacterEventEnabled) {
        aiProfiles.firstOrNull {
            RelationshipStatsLogic.isObsessiveLoveActive(
                profile = it,
                justCharacterEventEnabled = apiConfig.justCharacterEventEnabled
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // Minimalist Messenger Top Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable(onClick = onOpenUserProfile)
                        .testTag("inbox_user_profile_button")
                ) {
                    UserAvatar(
                        avatarPath = apiConfig.userAvatarPath,
                        photoUrl = apiConfig.accountPhotoUrl.takeIf { it.isNotBlank() },
                        userName = apiConfig.userName,
                        size = 34.dp
                    )
                }

                Text(
                    text = stringResource(R.string.inbox_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )

                val statusReady = when {
                    apiConfig.isOfflineNano -> nanoSupportState.isReadyOffline
                    apiConfig.hasApiKey -> true
                    isOffline && nanoSupportState.isReadyOffline -> true
                    else -> false
                }
                val statusColor = if (statusReady) {
                    extended.onlineDot
                } else {
                    extended.warningAccent
                }
                val statusLabel = when {
                    apiConfig.isOfflineNano -> stringResource(R.string.nano_inbox_ready_pill)
                    apiConfig.hasApiKey -> stringResource(R.string.api_key_ready)
                    isOffline && nanoSupportState.isReadyOffline ->
                        stringResource(R.string.nano_inbox_ready_pill)
                    else -> stringResource(R.string.api_key_missing)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(statusColor.copy(alpha = 0.12f))
                        .clickable(onClick = onOpenApiSettings)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("api_status_pill")
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = statusColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onOpenThemeCustomizer,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("theme_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = stringResource(R.string.customize_theme),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                IconButton(
                    onClick = onOpenApiSettings,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = stringResource(R.string.settings),
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }

                IconButton(
                    onClick = { showNicknamesDialog = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(extended.searchPillBg)
                        .testTag("ai_nicknames_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.ai_nicknames_title),
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Messenger Search Pill
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp)
                .height(44.dp)
                .clip(CircleShape)
                .background(extended.searchPillBg)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_chats_placeholder),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onBackground
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_chats_input")
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cancel),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Active AI Personas Strip (Tap to start chat, long-press to customize, plus Create AI)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "create_new_ai_tile") {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onCustomizeProfileClick(null) }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("inbox_create_ai_tile")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(extended.searchPillBg)
                            .border(
                                width = 1.dp,
                                color = extended.subtleBorder,
                                shape = CircleShape
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.create_ai),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.create_ai),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1
                    )
                }
            }

            item(key = "create_group_tile") {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onCreateGroupClick)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("inbox_create_group_tile")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                                shape = CircleShape
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GroupAdd,
                            contentDescription = stringResource(R.string.new_group),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.new_group),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1
                    )
                }
            }

            item(key = "create_novel_tile") {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenNovelsClick)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("inbox_create_novel_tile")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f))
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f),
                                shape = CircleShape
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoStories,
                            contentDescription = stringResource(R.string.novels_tile),
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.novels_tile),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1
                    )
                }
            }

            item(key = "minigames_tile") {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenMinigamesClick)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("inbox_minigames_tile")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.78f))
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f),
                                shape = CircleShape
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SportsEsports,
                            contentDescription = stringResource(R.string.minigames_tile),
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.minigames_tile),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1
                    )
                }
            }

            items(mutualFriends, key = { "friend_${it.userId}" }) { friend ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onFriendClick(friend) }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("friend_quick_start_${friend.userId}")
                ) {
                    Box {
                        UserAvatar(
                            avatarPath = friend.photoUrl,
                            photoUrl = friend.photoUrl,
                            userName = friend.displayName,
                            size = 54.dp
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(13.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .border(
                                    width = 2.dp,
                                    color = MaterialTheme.colorScheme.background,
                                    shape = CircleShape
                                )
                        )
                    }
                    Text(
                        text = friend.displayName.ifBlank { stringResource(R.string.friend_badge) },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            items(aiProfiles, key = { it.id }) { profile ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .combinedClickable(
                            onClick = { onNewChatClick(profile) },
                            onLongClick = { onCustomizeProfileClick(profile) }
                        )
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("persona_quick_start_${profile.id}")
                ) {
                    PersonaAvatar(
                        profile = profile,
                        size = 54.dp,
                        showOnlineDot = true,
                        isObsessive = RelationshipStatsLogic.isObsessiveLoveActive(
                            profile = profile,
                            justCharacterEventEnabled = apiConfig.justCharacterEventEnabled
                        )
                    )
                    Text(
                        text = profile.displayName(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Cloud Sync Feedback Banner (Syncing / Error with Retry)
        val showCloudSyncBanner = !isOffline &&
            myUid.isNotBlank() &&
            (cloudSyncState is CloudSyncState.Syncing || cloudSyncState is CloudSyncState.Error)
        AnimatedVisibility(visible = showCloudSyncBanner) {
            val isError = cloudSyncState is CloudSyncState.Error
            val bannerBg = if (isError) {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
            }
            val bannerBorder = if (isError) {
                MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = bannerBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp)
                    .border(width = 1.dp, color = bannerBorder, shape = RoundedCornerShape(16.dp))
                    .testTag("inbox_cloud_sync_banner")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    if (isError) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = (cloudSyncState as CloudSyncState.Error).message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onRetryCloudSync,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("inbox_cloud_sync_retry_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.inbox_cloud_sync_retry),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.inbox_cloud_syncing),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Offline compatibility or API Key Prompt Card
        val showSetupOrOfflineCard = !apiConfig.isAiReady ||
            (isOffline && !apiConfig.isOfflineNano) ||
            (apiConfig.isOfflineNano && !nanoSupportState.isReadyOffline)
        AnimatedVisibility(visible = showSetupOrOfflineCard) {
            val isOfflineCompatReady = isOffline && nanoSupportState.isReadyOffline
            val cardTitle = when {
                isOffline && nanoSupportState == NanoSupportState.Available ->
                    stringResource(R.string.offline_banner_compatible_title)
                isOffline && nanoSupportState == NanoSupportState.Downloadable ->
                    stringResource(R.string.offline_dialog_title_needs_download)
                isOffline && nanoSupportState is NanoSupportState.Unavailable ->
                    stringResource(R.string.offline_banner_incompatible_title)
                isOffline && nanoSupportState == NanoSupportState.Checking ->
                    stringResource(R.string.offline_dialog_title_checking)
                apiConfig.isOfflineNano && nanoSupportState is NanoSupportState.Unavailable ->
                    stringResource(R.string.offline_dialog_title_incompatible)
                apiConfig.isOfflineNano && nanoSupportState == NanoSupportState.Downloadable ->
                    stringResource(R.string.offline_dialog_title_needs_download)
                else -> stringResource(R.string.api_key_banner_title)
            }
            val cardSubtitle = when {
                isOffline && nanoSupportState == NanoSupportState.Available ->
                    stringResource(R.string.offline_banner_compatible_sub)
                isOffline && nanoSupportState == NanoSupportState.Downloadable ->
                    stringResource(R.string.nano_state_downloadable)
                isOffline && nanoSupportState is NanoSupportState.Unavailable ->
                    stringResource(R.string.offline_banner_incompatible_sub)
                isOffline && nanoSupportState == NanoSupportState.Checking ->
                    stringResource(R.string.nano_state_checking)
                apiConfig.isOfflineNano && nanoSupportState is NanoSupportState.Unavailable ->
                    nanoSupportState.reason ?: stringResource(R.string.nano_state_unavailable)
                apiConfig.isOfflineNano && nanoSupportState == NanoSupportState.Downloadable ->
                    stringResource(R.string.nano_state_downloadable)
                else -> stringResource(R.string.api_key_banner_subtitle)
            }
            val onCardClick = if (isOfflineCompatReady && !apiConfig.isOfflineNano) {
                onUseOfflineNano
            } else {
                onOpenApiSettings
            }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(18.dp)
                    )
                    .clickable(onClick = onCardClick)
                    .testTag("api_key_setup_card")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = cardTitle,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = cardSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = if (isOfflineCompatReady && !apiConfig.isOfflineNano) {
                            stringResource(R.string.offline_use_nano_cta)
                        } else {
                            stringResource(R.string.configure)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Conversation List (with pinned "Diarios" chat) or Empty State
        val diariesTitle = stringResource(R.string.diaries_chat_title)
        val diariesPreviewText = diariesSubtitle.ifBlank {
            stringResource(R.string.diaries_chat_preview)
        }
        val trimmedSearch = searchQuery.trim()
        val showDiariesEntry = trimmedSearch.isBlank() ||
            diariesTitle.contains(trimmedSearch, ignoreCase = true) ||
            diariesPreviewText.contains(trimmedSearch, ignoreCase = true)
        val activeDirectChatIds = remember(sharedChats) {
            sharedChats.filter { !it.isGroup }.map { it.chatId }.toSet()
        }
        val friendsWithoutActiveChat = remember(mutualFriends, activeDirectChatIds, myUid, trimmedSearch) {
            if (myUid.isBlank()) emptyList()
            else mutualFriends.filter { friend ->
                val dmId = SharedChatRoom.directChatIdFor(myUid, friend.userId)
                !activeDirectChatIds.contains(dmId) && (
                    trimmedSearch.isBlank() ||
                        friend.displayName.contains(trimmedSearch, ignoreCase = true)
                )
            }
        }
        val unifiedRows = remember(conversations, sharedChats) {
            (conversations.map { InboxRowItem.LocalChat(it) } +
                sharedChats.map { InboxRowItem.SharedRoom(it) })
                .sortedByDescending { it.updatedAt }
        }

        if (conversations.isEmpty() && sharedChats.isEmpty() && friendsWithoutActiveChat.isEmpty() && !showDiariesEntry) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PersonaAvatar(
                        profile = defaultProfile,
                        size = 68.dp,
                        showOnlineDot = true
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.empty_inbox_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.empty_inbox_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = { onNewChatClick(defaultProfile) },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("empty_start_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.start_first_chat))
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(vertical = 6.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (showDiariesEntry) {
                    val isObsessiveDiaries = obsessivePrimaryProfile != null
                    item(key = "pinned_diaries_chat") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 2.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    when {
                                        isDiariesSelected && isObsessiveDiaries -> extended.obsessiveContainer
                                        isDiariesSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                        isObsessiveDiaries -> extended.obsessiveContainer.copy(alpha = 0.65f)
                                        else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
                                    }
                                )
                                .border(
                                    width = if (isObsessiveDiaries) 1.2.dp else 1.dp,
                                    color = if (isObsessiveDiaries) {
                                        extended.obsessiveAccent.copy(alpha = 0.55f)
                                    } else {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                    },
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clickable(onClick = onOpenDiaries)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("conversation_item_diaries")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isObsessiveDiaries) {
                                            extended.obsessiveAccent.copy(alpha = 0.16f)
                                        } else {
                                            MaterialTheme.colorScheme.primaryContainer
                                        }
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                    contentDescription = diariesTitle,
                                    tint = if (isObsessiveDiaries) extended.obsessiveAccent else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }

                            Column(
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = diariesTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = stringResource(R.string.diaries_chat_badge),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (obsessivePrimaryProfile != null) {
                                        Surface(
                                            shape = CircleShape,
                                            color = extended.obsessiveContainer,
                                            border = BorderStroke(0.8.dp, extended.obsessiveAccent.copy(alpha = 0.6f)),
                                            modifier = Modifier.testTag("inbox_diaries_obsessive_badge")
                                        ) {
                                            Text(
                                                text = stringResource(R.string.inbox_diaries_obsessive_badge),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = extended.obsessiveOnContainer,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = if (obsessivePrimaryProfile != null) {
                                        stringResource(
                                            R.string.inbox_diaries_obsessive_subtitle,
                                            obsessivePrimaryProfile.displayName()
                                        )
                                    } else {
                                        diariesPreviewText
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (obsessivePrimaryProfile != null) {
                                        extended.obsessiveAccent
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (conversations.isEmpty() && sharedChats.isEmpty() && friendsWithoutActiveChat.isEmpty()) {
                    item(key = "empty_conversations_callout") {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 32.dp, vertical = 28.dp)
                        ) {
                            PersonaAvatar(
                                profile = defaultProfile,
                                size = 60.dp,
                                showOnlineDot = true,
                                isObsessive = RelationshipStatsLogic.isObsessiveLoveActive(
                                    profile = defaultProfile,
                                    justCharacterEventEnabled = apiConfig.justCharacterEventEnabled
                                )
                            )
                            Text(
                                text = stringResource(R.string.empty_inbox_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = stringResource(R.string.empty_inbox_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = { onNewChatClick(defaultProfile) },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("empty_start_chat_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.start_first_chat))
                            }
                        }
                    }
                }

                items(friendsWithoutActiveChat, key = { "friend_dm_${it.userId}" }) { friend ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 2.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.background)
                            .clickable { onFriendClick(friend) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("friend_inbox_item_${friend.userId}")
                    ) {
                        UserAvatar(
                            avatarPath = friend.photoUrl,
                            photoUrl = friend.photoUrl,
                            userName = friend.displayName,
                            size = 54.dp
                        )
                        Column(
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = friend.displayName.ifBlank { stringResource(R.string.friend_badge) },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = stringResource(R.string.mutual_friends_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.friend_chat_start_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                items(unifiedRows, key = { it.rowKey }) { rowItem ->
                    when (rowItem) {
                        is InboxRowItem.SharedRoom -> {
                            val room = rowItem.room
                            val isSelected = selectedSharedChatId == room.chatId
                            val otherMember = remember(room, myUid) { room.otherMember(myUid) }
                            val liveFriend = remember(otherMember, mutualFriendsById) {
                                otherMember?.uid?.let { mutualFriendsById[it] }
                            }
                            val resolvedOtherPhoto = liveFriend?.photoUrl?.takeIf { it.isNotBlank() }
                                ?: otherMember?.photoUrl
                            val title = remember(room, myUid, liveFriend) {
                                if (!room.isGroup && liveFriend != null && liveFriend.displayName.isNotBlank()) {
                                    liveFriend.displayName
                                } else {
                                    room.displayTitle(myUid)
                                }
                            }
                            val roomAis = remember(room.aiParticipants, profilesById) {
                                room.aiParticipants.map { snap ->
                                    profilesById[snap.id] ?: snap.toAiProfileEntity()
                                }
                            }
                            val friendGroupAvatars = remember(room.isGroup, room.memberUids, room.members, mutualFriendsById, myUid) {
                                if (!room.isGroup) emptyList()
                                else room.memberUids.filter { it != myUid }.map { uid ->
                                    val live = mutualFriendsById[uid]
                                    if (live != null) {
                                        live.toFriendAiProfile()
                                    } else {
                                        val member = room.members[uid]
                                        UserProfileModel(
                                            userId = uid,
                                            displayName = member?.displayName ?: "Amigo",
                                            photoUrl = member?.photoUrl
                                        ).toFriendAiProfile()
                                    }
                                }
                            }
                            val isTypingAi = sendingSharedChatIds.contains(room.chatId)
                            val typingAiName = sendingTargetPersonaBySharedChatId[room.chatId]?.let { tid ->
                                roomAis.firstOrNull { it.id == tid }?.displayName()
                                    ?: profilesById[tid]?.displayName()
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 2.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (isSelected) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                        } else {
                                            MaterialTheme.colorScheme.background
                                        }
                                    )
                                    .combinedClickable(
                                        onClick = { onSharedChatClick(room.chatId) },
                                        onLongClick = { sharedChatToDelete = room }
                                    )
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("shared_chat_item_${room.chatId}")
                            ) {
                                if (room.isGroup && roomAis.isNotEmpty()) {
                                    GroupAvatar(participants = roomAis, size = 54.dp)
                                } else if (room.isGroup && friendGroupAvatars.size >= 2) {
                                    GroupAvatar(participants = friendGroupAvatars, size = 54.dp)
                                } else {
                                    UserAvatar(
                                        avatarPath = resolvedOtherPhoto,
                                        photoUrl = resolvedOtherPhoto,
                                        userName = title,
                                        size = 54.dp
                                    )
                                }

                                Column(
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onBackground,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Surface(
                                                shape = CircleShape,
                                                color = if (room.isGroup) {
                                                    MaterialTheme.colorScheme.primaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.secondaryContainer
                                                }
                                            ) {
                                                Text(
                                                    text = stringResource(
                                                        if (room.isGroup) R.string.shared_group_badge
                                                        else R.string.mutual_friends_badge
                                                    ),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (room.isGroup) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSecondaryContainer
                                                    },
                                                    modifier = Modifier.padding(
                                                        horizontal = 7.dp,
                                                        vertical = 2.dp
                                                    )
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = formatRelativeTimestamp(room.updatedAt),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Text(
                                        text = when {
                                            isTypingAi && !typingAiName.isNullOrBlank() ->
                                                stringResource(R.string.group_typing_status, typingAiName)
                                            isTypingAi -> stringResource(R.string.typing_status)
                                            room.lastMessagePreview.isNotBlank() -> room.lastMessagePreview
                                            room.isGroup -> stringResource(
                                                R.string.shared_group_participants_summary,
                                                room.memberUids.size,
                                                roomAis.size
                                            )
                                            else -> stringResource(R.string.friend_chat_start_hint)
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isTypingAi) FontWeight.Medium else FontWeight.Normal,
                                        color = if (isTypingAi) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                IconButton(
                                    onClick = { sharedChatToDelete = room },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("delete_shared_chat_${room.chatId}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.delete_chat),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }

                        is InboxRowItem.LocalChat -> {
                            val conversation = rowItem.conversation
                            val isSelected = selectedConversationId == conversation.id
                            val profile = profilesById[conversation.personaId]
                            val isObsessiveRow = !conversation.isGroup &&
                                !conversation.isVisualNovel &&
                                RelationshipStatsLogic.isObsessiveLoveActive(
                                    profile = profile,
                                    justCharacterEventEnabled = apiConfig.justCharacterEventEnabled
                                )
                            val groupParticipants = remember(conversation.participantIds, profilesById) {
                                if (conversation.isGroup) {
                                    conversation.parsedParticipantIds().mapNotNull { profilesById[it] }
                                } else {
                                    emptyList()
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 2.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        when {
                                            isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                            isObsessiveRow -> extended.obsessiveContainer.copy(alpha = 0.4f)
                                            else -> MaterialTheme.colorScheme.background
                                        }
                                    )
                                    .then(
                                        if (isObsessiveRow && !isSelected) {
                                            Modifier.border(
                                                width = 1.dp,
                                                color = extended.obsessiveAccent.copy(alpha = 0.42f),
                                                shape = RoundedCornerShape(16.dp)
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .combinedClickable(
                                        onClick = { onConversationClick(conversation.id) },
                                        onLongClick = {
                                            if (isObsessiveRow) {
                                                obsessiveBlockChatProfileName = profile?.displayName()
                                                    ?: conversation.personaName.ifBlank { conversation.title }
                                            } else {
                                                conversationToDelete = conversation
                                            }
                                        }
                                    )
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("conversation_item_${conversation.id}")
                            ) {
                                if (conversation.isGroup) {
                                    GroupAvatar(
                                        participants = groupParticipants,
                                        size = 54.dp
                                    )
                                } else {
                                    PersonaAvatar(
                                        profile = profile,
                                        fallbackPersonaId = conversation.personaId,
                                        size = 54.dp,
                                        showOnlineDot = true,
                                        isObsessive = isObsessiveRow
                                    )
                                }

                                val resolvedRowTitle = if (!conversation.isGroup && !conversation.isVisualNovel) {
                                    profile?.displayName()?.takeIf { it.isNotBlank() }
                                        ?: conversation.personaName.takeIf { it.isNotBlank() }
                                        ?: conversation.title
                                } else {
                                    conversation.title
                                }

                                Column(
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = resolvedRowTitle,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onBackground,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (!conversation.isGroup && profile != null &&
                                                profile.nickname.isNotBlank() &&
                                                resolvedRowTitle != profile.displayName()
                                            ) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                                ) {
                                                    Text(
                                                        text = profile.displayName(),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.padding(
                                                            horizontal = 7.dp,
                                                            vertical = 2.dp
                                                        )
                                                    )
                                                }
                                            }
                                            if (conversation.isGroup) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = MaterialTheme.colorScheme.primaryContainer
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.group_badge),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.padding(
                                                            horizontal = 7.dp,
                                                            vertical = 2.dp
                                                        )
                                                    )
                                                }
                                            }
                                            if (conversation.isVisualNovel) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = MaterialTheme.colorScheme.tertiaryContainer
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.vn_badge),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.tertiary,
                                                        modifier = Modifier.padding(
                                                            horizontal = 7.dp,
                                                            vertical = 2.dp
                                                        )
                                                    )
                                                }
                                            }
                                            if (conversation.isOfflineOnly) {
                                                val isTemp = conversation.id < 0L
                                                Surface(
                                                    shape = CircleShape,
                                                    color = if (isTemp) {
                                                        extended.warningAccent.copy(alpha = 0.14f)
                                                    } else {
                                                        extended.onlineDot.copy(alpha = 0.14f)
                                                    }
                                                ) {
                                                    Text(
                                                        text = stringResource(
                                                            if (isTemp) {
                                                                R.string.offline_temp_badge
                                                            } else {
                                                                R.string.offline_only_badge
                                                            }
                                                        ),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (isTemp) {
                                                            extended.warningAccent
                                                        } else {
                                                            extended.onlineDot
                                                        },
                                                        modifier = Modifier.padding(
                                                            horizontal = 7.dp,
                                                            vertical = 2.dp
                                                        )
                                                    )
                                                }
                                            }
                                            if (isObsessiveRow) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = extended.obsessiveContainer,
                                                    border = BorderStroke(
                                                        0.8.dp,
                                                        extended.obsessiveAccent.copy(alpha = 0.55f)
                                                    ),
                                                    modifier = Modifier.testTag("inbox_obsessive_badge_${conversation.id}")
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.inbox_obsessive_badge),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = extended.obsessiveOnContainer,
                                                        modifier = Modifier.padding(
                                                            horizontal = 7.dp,
                                                            vertical = 2.dp
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = formatRelativeTimestamp(conversation.updatedAt),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    val isTyping = sendingConversationIds.contains(conversation.id)
                                    val typingAiName = sendingTargetPersonaByConvId[conversation.id]?.let {
                                        profilesById[it]?.displayName()
                                    }
                                    Text(
                                        text = when {
                                            isTyping && !typingAiName.isNullOrBlank() ->
                                                stringResource(R.string.group_typing_status, typingAiName)
                                            isTyping -> stringResource(R.string.typing_status)
                                            else -> conversation.lastMessagePreview.ifBlank {
                                                profile?.tagline ?: conversation.personaTagline
                                            }
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isTyping) FontWeight.Medium else FontWeight.Normal,
                                        color = if (isTyping) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        if (isObsessiveRow) {
                                            obsessiveBlockChatProfileName = profile?.displayName()
                                                ?: conversation.personaName.ifBlank { conversation.title }
                                        } else {
                                            conversationToDelete = conversation
                                        }
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("delete_conversation_${conversation.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.delete_chat),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    obsessiveBlockChatProfileName?.let { aiName ->
        AlertDialog(
            onDismissRequest = { obsessiveBlockChatProfileName = null },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = extended.obsessiveAccent
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.obsessive_block_delete_chat_title, aiName),
                    color = extended.obsessiveOnContainer
                )
            },
            text = {
                Text(stringResource(R.string.obsessive_block_delete_chat_body, aiName))
            },
            confirmButton = {
                TextButton(
                    onClick = { obsessiveBlockChatProfileName = null },
                    modifier = Modifier.testTag("dismiss_obsessive_delete_chat_block_button")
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

    conversationToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { conversationToDelete = null },
            title = { Text(stringResource(R.string.delete_chat_confirm_title)) },
            text = { Text(stringResource(R.string.delete_chat_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteConversation(target.id)
                        conversationToDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_chat_button")
                ) {
                    Text(
                        text = stringResource(R.string.delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { conversationToDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    sharedChatToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { sharedChatToDelete = null },
            title = {
                Text(
                    stringResource(
                        if (target.isGroup) R.string.shared_chat_leave_confirm_title
                        else R.string.delete_chat_confirm_title
                    )
                )
            },
            text = {
                Text(
                    stringResource(
                        if (target.isGroup) R.string.shared_chat_leave_confirm_body
                        else R.string.delete_chat_confirm_body
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteSharedChat(target.chatId)
                        sharedChatToDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_shared_chat_button")
                ) {
                    Text(
                        text = stringResource(R.string.delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { sharedChatToDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showNicknamesDialog) {
        AiNicknamesDialog(
            aiProfiles = aiProfiles,
            onDismiss = { showNicknamesDialog = false },
            onSave = { drafts ->
                onSaveAiNicknames(drafts)
                showNicknamesDialog = false
            }
        )
    }
}

@Composable
private fun AiNicknamesDialog(
    aiProfiles: List<AiProfileEntity>,
    onDismiss: () -> Unit,
    onSave: (Map<String, String>) -> Unit
) {
    val extended = NexoThemeTokens.colors
    val drafts = remember(aiProfiles) {
        mutableStateMapOf<String, String>().apply {
            aiProfiles.forEach { put(it.id, it.nickname) }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .testTag("ai_nicknames_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Text(
                    text = stringResource(R.string.ai_nicknames_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.ai_nicknames_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    aiProfiles.forEach { profile ->
                        val currentNick = drafts[profile.id] ?: ""
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                PersonaAvatar(
                                    profile = profile,
                                    size = 38.dp,
                                    showOnlineDot = false
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = profile.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = profile.tagline,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = currentNick,
                                onValueChange = { drafts[profile.id] = it },
                                label = { Text(stringResource(R.string.ai_nickname_field_label)) },
                                placeholder = { Text(profile.name) },
                                singleLine = true,
                                trailingIcon = {
                                    if (currentNick.isNotEmpty()) {
                                        IconButton(onClick = { drafts[profile.id] = "" }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = stringResource(R.string.ai_nickname_clear),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = extended.subtleBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("nickname_input_${profile.id}")
                            )
                        }
                        if (profile.id != aiProfiles.lastOrNull()?.id) {
                            HorizontalDivider(
                                color = extended.subtleBorder.copy(alpha = 0.55f),
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.cancel))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onSave(drafts.toMap()) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("save_nicknames_button")
                    ) {
                        Text(stringResource(R.string.save))
                    }
                }
            }
        }
    }
}

private fun formatRelativeTimestamp(timestamp: Long): String {
    val now = Calendar.getInstance()
    val target = Calendar.getInstance().apply { timeInMillis = timestamp }
    val diffMillis = (now.timeInMillis - timestamp).coerceAtLeast(0L)

    return when {
        diffMillis < 60_000L -> "Ahora"
        now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR) -> {
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))
        }
        now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) - target.get(Calendar.DAY_OF_YEAR) == 1 -> "Ayer"
        else -> SimpleDateFormat("dd/MM", Locale.getDefault()).format(Date(timestamp))
    }
}

private sealed interface InboxRowItem {
    val rowKey: String
    val updatedAt: Long

    data class LocalChat(val conversation: ConversationEntity) : InboxRowItem {
        override val rowKey: String = "local_${conversation.id}"
        override val updatedAt: Long = conversation.updatedAt
    }

    data class SharedRoom(val room: SharedChatRoom) : InboxRowItem {
        override val rowKey: String = "shared_${room.chatId}"
        override val updatedAt: Long = room.updatedAt
    }
}
