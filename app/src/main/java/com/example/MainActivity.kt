package com.example

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.local.AiProfileEntity
import com.example.data.local.SharedChatRoom
import com.example.data.local.SocialNotification
import com.example.data.local.UserProfileModel
import com.example.data.remote.NanoSupportState
import com.example.data.repository.DefaultAiProfiles
import com.example.macro.MacroNotificationHelper
import com.example.notifications.SocialNotificationHelper
import com.example.ui.components.AiCustomizationSheet
import com.example.ui.components.AiDeveloperConsoleSheet
import com.example.ui.components.ApiKeySettingsSheet
import com.example.ui.components.AppTutorialDialog
import androidx.compose.ui.platform.LocalContext
import com.example.ui.components.BetaWelcomeDialog
import com.example.ui.components.CreateGroupSheet
import com.example.ui.components.DeveloperConsolePasswordDialog
import com.example.ui.components.JustAiEasterEggDialog
import com.example.ui.components.JustCharacter2EasterEggDialog
import com.example.ui.components.MacroPermissionsDialog
import com.example.ui.components.MandatoryAuthGate
import com.example.ui.components.OfflineCompatibilityDialog
import com.example.ui.components.PersonaAvatar
import com.example.ui.components.PreCallModeDialog
import com.example.ui.components.StayInCharacterEasterEggDialog
import com.example.ui.components.ThemeCustomizerSheet
import com.example.ui.components.UserProfileSheet
import com.example.ui.components.VisualNovelPickerDialog
import com.example.ui.components.VoiceCallScreen
import com.example.ui.screens.AssistantsScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.DiariesScreen
import com.example.ui.screens.ForumScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.InboxScreen
import com.example.ui.screens.MacrosScreen
import com.example.ui.screens.MinigamesScreen
import com.example.ui.screens.SharedChatScreen
import com.example.ui.screens.UserProfileScreen
import com.example.ui.screens.VisualNovelScreen
import com.example.ui.theme.NexoTheme
import com.example.ui.theme.NexoThemeTokens
import com.example.ui.viewmodel.ChatViewModel
import com.example.util.LocalePreferenceHelper

object Routes {
    const val HOME = "home"
    const val CHAT_PATTERN = "chat/{conversationId}"
    const val SHARED_CHAT_PATTERN = "shared_chat/{chatId}"
    const val DIARIES = "diaries"
    const val MACROS = "macros"
    const val MINIGAMES = "minigames"
    fun chat(conversationId: Long) = "chat/$conversationId"
    fun sharedChat(chatId: String) = "shared_chat/$chatId"
}

enum class HomeTab {
    CHATS,
    HISTORY,
    CALENDAR,
    ASSISTANTS,
    FORUM
}

class MainActivity : ComponentActivity() {
    private val pendingNotificationConversationId = mutableStateOf<Long?>(null)
    private val pendingOpenForumNotifications = mutableStateOf<String?>(null)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocalePreferenceHelper.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            if (com.google.firebase.FirebaseApp.getApps(this).isEmpty()) {
                com.google.firebase.FirebaseApp.initializeApp(this)
            }
        } catch (e: Exception) {
            // Ignore if google-services.json missing/placeholder
        }
        pendingNotificationConversationId.value = extractNotificationConversationId(intent)
        pendingOpenForumNotifications.value = extractForumNotificationId(intent)
        enableEdgeToEdge()
        setContent {
            val viewModel: ChatViewModel = viewModel()
            val apiConfig by viewModel.apiConfig.collectAsStateWithLifecycle()
            val openConvFromNotif by pendingNotificationConversationId
            val openForumFromNotif by pendingOpenForumNotifications

            NexoTheme(
                themeMode = apiConfig.themeMode,
                themePalette = apiConfig.themePalette,
                bubbleShapeStyle = apiConfig.bubbleShapeStyle,
                chatBackgroundStyle = apiConfig.chatBackgroundStyle,
                chatWallpaperPath = apiConfig.chatWallpaperPath,
                chatWallpaperOpacity = apiConfig.chatWallpaperOpacity,
                chatWallpaperDim = apiConfig.chatWallpaperDim,
                chatWallpaperBlurDp = apiConfig.chatWallpaperBlurDp,
                chatWallpaperScaleMode = apiConfig.chatWallpaperScaleMode,
                chatBubbleOpacity = apiConfig.chatBubbleOpacity,
                chatTextScale = apiConfig.chatTextScale,
                customOutgoingBubbleArgb = apiConfig.customOutgoingBubbleColor,
                customIncomingBubbleArgb = apiConfig.customIncomingBubbleColor
            ) {
                NexoApp(
                    viewModel = viewModel,
                    pendingNotificationConversationId = openConvFromNotif,
                    onNotificationConversationConsumed = {
                        pendingNotificationConversationId.value = null
                    },
                    pendingForumNotificationId = openForumFromNotif,
                    onForumNotificationConsumed = {
                        pendingOpenForumNotifications.value = null
                    },
                    onRecreateActivity = { recreate() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractNotificationConversationId(intent)?.let { convId ->
            pendingNotificationConversationId.value = convId
        }
        extractForumNotificationId(intent)?.let { notifId ->
            pendingOpenForumNotifications.value = notifId
        }
    }

    private fun extractNotificationConversationId(intent: Intent?): Long? {
        val convId = intent?.getLongExtra(MacroNotificationHelper.EXTRA_OPEN_CONVERSATION_ID, -1L)
            ?: -1L
        return convId.takeIf { it > 0L }
    }

    private fun extractForumNotificationId(intent: Intent?): String? {
        val shouldOpen = intent?.getBooleanExtra(SocialNotificationHelper.EXTRA_OPEN_FORUM_NOTIFICATIONS, false) == true
        if (!shouldOpen) return null
        return intent?.getStringExtra(SocialNotificationHelper.EXTRA_SOCIAL_NOTIFICATION_ID).orEmpty()
    }
}

@Composable
private fun NexoApp(
    viewModel: ChatViewModel,
    pendingNotificationConversationId: Long?,
    onNotificationConversationConsumed: () -> Unit,
    pendingForumNotificationId: String?,
    onForumNotificationConsumed: () -> Unit,
    onRecreateActivity: () -> Unit
) {
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val aiProfiles by viewModel.aiProfiles.collectAsStateWithLifecycle()
    val selectedConversationId by viewModel.selectedConversationId.collectAsStateWithLifecycle()
    val activeConversation by viewModel.activeConversation.collectAsStateWithLifecycle()
    val activeProfile by viewModel.activeProfile.collectAsStateWithLifecycle()
    val activeMessages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val targetScrollMessageId by viewModel.targetScrollMessageId.collectAsStateWithLifecycle()
    val sendingIds by viewModel.sendingConversationIds.collectAsStateWithLifecycle()
    val sendingTargetPersonaByConvId by viewModel.sendingTargetPersonaByConvId.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val historyItems by viewModel.filteredHistory.collectAsStateWithLifecycle()
    val historySearchQuery by viewModel.historySearchQuery.collectAsStateWithLifecycle()
    val historyPersonaFilter by viewModel.historyPersonaFilter.collectAsStateWithLifecycle()
    val apiConfig by viewModel.apiConfig.collectAsStateWithLifecycle()
    val isConfigLoaded by viewModel.isConfigLoaded.collectAsStateWithLifecycle()
    val allMacros by viewModel.allMacros.collectAsStateWithLifecycle()
    val macroCategories by viewModel.macroCategories.collectAsStateWithLifecycle()
    val showApiKeySheet by viewModel.showApiKeySheet.collectAsStateWithLifecycle()
    val showThemeSheet by viewModel.showThemeSheet.collectAsStateWithLifecycle()
    val showUserProfileSheet by viewModel.showUserProfileSheet.collectAsStateWithLifecycle()
    val showUserProfileScreen by viewModel.showUserProfileScreen.collectAsStateWithLifecycle()
    val showMacroPermissionsDialog by viewModel.showMacroPermissionsDialog.collectAsStateWithLifecycle()
    val connectionTestState by viewModel.connectionTestState.collectAsStateWithLifecycle()
    val isAiEditorOpen by viewModel.isAiEditorOpen.collectAsStateWithLifecycle()
    val editingAiProfile by viewModel.editingAiProfile.collectAsStateWithLifecycle()
    val aiEditorDrafts by viewModel.aiEditorDrafts.collectAsStateWithLifecycle()
    val isGroupEditorOpen by viewModel.isGroupEditorOpen.collectAsStateWithLifecycle()
    val editingGroupConversation by viewModel.editingGroupConversation.collectAsStateWithLifecycle()
    val pendingCallTarget by viewModel.pendingCallTarget.collectAsStateWithLifecycle()
    val activeCallState by viewModel.activeCallState.collectAsStateWithLifecycle()
    val appUpdatedNoticeVersion by viewModel.appUpdatedNoticeVersion.collectAsStateWithLifecycle()
    val isForceUpdateRequired by viewModel.isForceUpdateRequired.collectAsStateWithLifecycle()
    val forcedUpdateVersions by viewModel.forcedUpdateVersions.collectAsStateWithLifecycle()
    val forceUpdatePatreonUrl by viewModel.forceUpdatePatreonUrl.collectAsStateWithLifecycle()
    val isOffline by viewModel.isOffline.collectAsStateWithLifecycle()
    val nanoSupportState by viewModel.nanoSupportState.collectAsStateWithLifecycle()
    val showOfflineCompatibilityDialog by viewModel.showOfflineCompatibilityDialog.collectAsStateWithLifecycle()
    val userNotebookPages by viewModel.userNotebookPages.collectAsStateWithLifecycle()
    val allAiDiaryPages by viewModel.allAiDiaryPages.collectAsStateWithLifecycle()
    val diaryConversedProfiles by viewModel.diaryConversedProfiles.collectAsStateWithLifecycle()
    val isUpdatingAiDiary by viewModel.isUpdatingAiDiary.collectAsStateWithLifecycle()
    val diaryFeedback by viewModel.diaryFeedback.collectAsStateWithLifecycle()
    val isNovelPickerOpen by viewModel.isNovelPickerOpen.collectAsStateWithLifecycle()
    val showAppTutorial by viewModel.showAppTutorial.collectAsStateWithLifecycle()
    val firebaseUid by viewModel.firebaseUid.collectAsStateWithLifecycle()
    val isGoogleSigningIn by viewModel.isGoogleSigningIn.collectAsStateWithLifecycle()
    val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()
    val mutualFriends by viewModel.mutualFriends.collectAsStateWithLifecycle()
    val sharedChats by viewModel.sharedChats.collectAsStateWithLifecycle()
    val selectedSharedChatId by viewModel.selectedSharedChatId.collectAsStateWithLifecycle()
    val activeSharedChat by viewModel.activeSharedChat.collectAsStateWithLifecycle()
    val activeSharedMessages by viewModel.activeSharedMessages.collectAsStateWithLifecycle()
    val sendingSharedChatIds by viewModel.sendingSharedChatIds.collectAsStateWithLifecycle()
    val sendingTargetPersonaBySharedChatId by viewModel.sendingTargetPersonaBySharedChatId.collectAsStateWithLifecycle()
    val editingSharedGroup by viewModel.editingSharedGroup.collectAsStateWithLifecycle()
    val socialNotifications by viewModel.socialNotifications.collectAsStateWithLifecycle()
    val unreadSocialNotificationsCount by viewModel.unreadSocialNotificationsCount.collectAsStateWithLifecycle()
    val justAiEasterEgg by viewModel.justAiEasterEgg.collectAsStateWithLifecycle()
    val justCharacterTwoEasterEgg by viewModel.justCharacterTwoEasterEgg.collectAsStateWithLifecycle()
    val stayInCharacterEasterEgg by viewModel.stayInCharacterEasterEgg.collectAsStateWithLifecycle()
    val mostUsedAiInfo by viewModel.mostUsedAiInfo.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    val isAuthenticated = (!firebaseUid.isNullOrBlank() && !isGoogleSigningIn) || apiConfig.isDeveloperMode
    if (isConfigLoaded && !isAuthenticated) {
        val context = LocalContext.current
        MandatoryAuthGate(
            onGoogleSignIn = {
                viewModel.signInWithGoogle(context)
            },
            onDeveloperAuthenticated = {
                viewModel.setDeveloperMode(true)
            }
        )
        return
    }

    var returnToSettingsAfterProfile by remember { mutableStateOf(false) }
    var autoRequestNotifsInPermDialog by remember { mutableStateOf(false) }
    var currentTab by rememberSaveable { mutableStateOf(HomeTab.CHATS) }
    var forumNotificationsTrigger by remember { mutableIntStateOf(0) }
    var isDiariesOpenInExpanded by rememberSaveable { mutableStateOf(false) }
    var isMacrosOpenInExpanded by rememberSaveable { mutableStateOf(false) }
    var isMinigamesOpenInExpanded by rememberSaveable { mutableStateOf(false) }
    var devConsolePasswordTarget by remember { mutableStateOf<Pair<List<AiProfileEntity>, String?>?>(null) }
    var unlockedDevConsoleTarget by remember { mutableStateOf<Pair<List<AiProfileEntity>, String?>?>(null) }
    val navController = rememberNavController()

    val openAiConsoleForChat: (List<AiProfileEntity>, String?) -> Unit = { profilesList, initialId ->
        val resolved = profilesList.ifEmpty {
            listOf(activeProfile ?: aiProfiles.firstOrNull() ?: DefaultAiProfiles.defaults.first())
        }
        devConsolePasswordTarget = resolved to initialId
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.onUserSessionActive()
                    viewModel.syncMacroMonitorService()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.syncMacroMonitorService()
                }
                Lifecycle.Event.ON_STOP -> viewModel.flushCloudBackupOnBackground()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(
        isConfigLoaded,
        apiConfig.betaWelcomeShown,
        apiConfig.appTutorialShown,
        apiConfig.macroOnboardingShown,
        showOfflineCompatibilityDialog
    ) {
        if (
            isConfigLoaded &&
            apiConfig.betaWelcomeShown &&
            apiConfig.appTutorialShown &&
            !apiConfig.macroOnboardingShown &&
            !showOfflineCompatibilityDialog
        ) {
            autoRequestNotifsInPermDialog = true
            viewModel.openMacroPermissionsDialog()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpandedLayout = maxWidth >= 840.dp

        LaunchedEffect(pendingNotificationConversationId, isExpandedLayout) {
            val convId = pendingNotificationConversationId ?: return@LaunchedEffect
            viewModel.selectConversation(convId)
            if (!isExpandedLayout) {
                navController.navigate(Routes.chat(convId)) {
                    launchSingleTop = true
                }
            }
            onNotificationConversationConsumed()
        }

        LaunchedEffect(pendingForumNotificationId, isExpandedLayout) {
            val notifId = pendingForumNotificationId ?: return@LaunchedEffect
            currentTab = HomeTab.FORUM
            forumNotificationsTrigger++
            if (notifId.isNotBlank()) {
                viewModel.markSocialNotificationRead(notifId)
            }
            if (!isExpandedLayout) {
                navController.popBackStack(Routes.HOME, inclusive = false)
            }
            onForumNotificationConsumed()
        }

        if (isExpandedLayout) {
            val extended = NexoThemeTokens.colors
            Row(modifier = Modifier.fillMaxSize()) {
                HomeScaffold(
                    currentTab = currentTab,
                    onTabSelected = { currentTab = it },
                    viewModel = viewModel,
                    conversations = conversations,
                    aiProfiles = aiProfiles,
                    mutualFriends = mutualFriends,
                    sharedChats = sharedChats,
                    selectedConversationId = selectedConversationId,
                    selectedSharedChatId = selectedSharedChatId,
                    sendingConversationIds = sendingIds,
                    sendingTargetPersonaByConvId = sendingTargetPersonaByConvId,
                    sendingSharedChatIds = sendingSharedChatIds,
                    sendingTargetPersonaBySharedChatId = sendingTargetPersonaBySharedChatId,
                    myUid = firebaseUid.orEmpty(),
                    searchQuery = searchQuery,
                    historyItems = historyItems,
                    historySearchQuery = historySearchQuery,
                    historyPersonaFilter = historyPersonaFilter,
                    apiConfig = apiConfig,
                    isOffline = isOffline,
                    nanoSupportState = nanoSupportState,
                    cloudSyncState = cloudSyncState,
                    socialNotifications = socialNotifications,
                    unreadSocialNotificationsCount = unreadSocialNotificationsCount,
                    forumNotificationsTrigger = forumNotificationsTrigger,
                    onOpenConversation = { convId, msgId ->
                        isDiariesOpenInExpanded = false
                        isMacrosOpenInExpanded = false
                        isMinigamesOpenInExpanded = false
                        viewModel.selectSharedChat(null)
                        viewModel.selectConversation(convId, msgId)
                    },
                    onOpenFriendChat = { friend ->
                        isDiariesOpenInExpanded = false
                        isMacrosOpenInExpanded = false
                        isMinigamesOpenInExpanded = false
                        viewModel.openOrCreateFriendChat(friend)
                    },
                    onOpenSharedChat = { chatId ->
                        isDiariesOpenInExpanded = false
                        isMacrosOpenInExpanded = false
                        isMinigamesOpenInExpanded = false
                        viewModel.selectSharedChat(chatId)
                    },
                    onStartNewChat = { profile ->
                        isDiariesOpenInExpanded = false
                        isMacrosOpenInExpanded = false
                        isMinigamesOpenInExpanded = false
                        viewModel.selectSharedChat(null)
                        viewModel.startNewConversation(profile)
                    },
                    onCreateGroupClick = viewModel::openGroupCreator,
                    onOpenNovelsClick = viewModel::openNovelPicker,
                    onOpenMinigamesClick = {
                        viewModel.selectConversation(null)
                        viewModel.selectSharedChat(null)
                        isMacrosOpenInExpanded = false
                        isDiariesOpenInExpanded = false
                        isMinigamesOpenInExpanded = true
                    },
                    onOpenUserProfile = {
                        returnToSettingsAfterProfile = false
                        viewModel.openUserProfileScreen()
                    },
                    isDiariesSelected = isDiariesOpenInExpanded,
                    diariesSubtitle = if (diaryConversedProfiles.isNotEmpty()) {
                        stringResource(
                            R.string.diaries_chat_preview_active,
                            userNotebookPages.size,
                            diaryConversedProfiles.size
                        )
                    } else {
                        ""
                    },
                    onOpenDiaries = {
                        viewModel.selectConversation(null)
                        viewModel.selectSharedChat(null)
                        isMacrosOpenInExpanded = false
                        isMinigamesOpenInExpanded = false
                        isDiariesOpenInExpanded = true
                    },
                    modifier = Modifier
                        .width(380.dp)
                        .fillMaxHeight()
                )

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(extended.subtleBorder)
                )

                if (isMinigamesOpenInExpanded) {
                    MinigamesScreen(
                        aiProfiles = aiProfiles,
                        justCharacterEventEnabled = apiConfig.justCharacterEventEnabled,
                        showBackButton = true,
                        onBackClick = { isMinigamesOpenInExpanded = false },
                        onRecordMinigamePlayed = viewModel::recordMinigamePlayed,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                } else if (isMacrosOpenInExpanded) {
                    MacrosScreen(
                        allMacros = allMacros,
                        profiles = aiProfiles,
                        categories = macroCategories,
                        showBackButton = true,
                        onBackClick = { isMacrosOpenInExpanded = false },
                        onOpenMacroPermissions = {
                            autoRequestNotifsInPermDialog = false
                            viewModel.openMacroPermissionsDialog()
                        },
                        onSaveMacro = viewModel::saveMacro,
                        onToggleMacro = viewModel::setMacroEnabled,
                        onDeleteMacro = viewModel::deleteMacro,
                        onTestMacro = viewModel::testMacroTrigger,
                        onMoveMacroCategory = viewModel::moveMacroToCategory,
                        onUpdateGlobalAssignments = viewModel::updateGlobalMacroAssignments,
                        onCloneMacroToPersonas = viewModel::cloneMacroToPersonas,
                        onPromoteMacroToGlobal = viewModel::promoteMacroToGlobal,
                        onAddCategory = viewModel::addMacroCategory,
                        onRenameCategory = viewModel::renameMacroCategory,
                        onDeleteCategory = viewModel::deleteMacroCategory,
                        justCharacterEventEnabled = apiConfig.justCharacterEventEnabled,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                } else if (isDiariesOpenInExpanded) {
                    DiariesScreen(
                        notebookPages = userNotebookPages,
                        conversedProfiles = diaryConversedProfiles,
                        allAiDiaryPages = allAiDiaryPages,
                        isUpdatingAiDiary = isUpdatingAiDiary,
                        diaryFeedback = diaryFeedback,
                        showBackButton = false,
                        onBackClick = { isDiariesOpenInExpanded = false },
                        onOpened = viewModel::onDiariesScreenOpened,
                        onCreateNotebookPage = { cover, paper ->
                            viewModel.createNotebookPage(cover, paper)
                        },
                        onSaveNotebookPage = viewModel::saveNotebookPage,
                        onDeleteNotebookPage = viewModel::deleteNotebookPage,
                        onSelectAiPersona = { pid ->
                            viewModel.syncDiaryForPersona(pid, forceEdit = false)
                        },
                        onRefreshTodayAiDiary = { pid ->
                            viewModel.syncDiaryForPersona(pid, forceEdit = true)
                        },
                        onRewriteOriginAiDiary = viewModel::rewriteOriginDiaryForPersona,
                        onClearDiaryFeedback = viewModel::clearDiaryFeedback,
                        onGoToChatsToStart = {
                            isDiariesOpenInExpanded = false
                            val first = aiProfiles.firstOrNull() ?: DefaultAiProfiles.defaults.first()
                            viewModel.startNewConversation(first)
                        },
                        justCharacterEventEnabled = apiConfig.justCharacterEventEnabled,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                } else if (selectedSharedChatId != null) {
                    val activeSharedId = selectedSharedChatId
                    SharedChatScreen(
                        room = activeSharedChat,
                        messages = activeSharedMessages,
                        myUid = firebaseUid.orEmpty(),
                        localProfiles = aiProfiles,
                        mutualFriends = mutualFriends,
                        isSendingAi = activeSharedId != null && sendingSharedChatIds.contains(activeSharedId),
                        typingPersonaId = activeSharedId?.let { sendingTargetPersonaBySharedChatId[it] },
                        apiConfig = apiConfig,
                        showBackButton = false,
                        onBackClick = { viewModel.selectSharedChat(null) },
                        onSendMessage = { text ->
                            activeSharedId?.let { viewModel.sendSharedMessage(it, text) }
                        },
                        onTriggerAiTurn = { targetPersonaId ->
                            activeSharedId?.let { viewModel.triggerSharedGroupAiTurn(it, targetPersonaId) }
                        },
                        onEditMessage = { msgId, newText ->
                            activeSharedId?.let { viewModel.editSharedMessage(it, msgId, newText) }
                        },
                        onDeleteMessage = { msgId ->
                            activeSharedId?.let { viewModel.deleteSharedMessage(it, msgId) }
                        },
                        onEditGroupClick = {
                            activeSharedChat?.let { viewModel.openSharedGroupEditor(it) }
                        },
                        onOpenThemeCustomizer = viewModel::openThemeSheet,
                        onOpenApiSettings = viewModel::openApiKeySheet,
                        onOpenAiConsole = {
                            val localById = aiProfiles.associateBy { it.id }
                            val roomAis = activeSharedChat?.aiParticipants.orEmpty().map {
                                localById[it.id] ?: it.toAiProfileEntity()
                            }
                            openAiConsoleForChat(roomAis, roomAis.firstOrNull()?.id)
                        },
                        onDeleteChat = {
                            activeSharedId?.let { viewModel.deleteSharedChat(it) }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                } else if (selectedConversationId != null) {
                    if (activeConversation?.isVisualNovel == true) {
                        VisualNovelScreen(
                            conversation = activeConversation,
                            activeProfile = activeProfile,
                            messages = activeMessages,
                            isGenerating = sendingIds.contains(selectedConversationId),
                            apiConfig = apiConfig,
                            showBackButton = false,
                            onBackClick = { viewModel.selectConversation(null) },
                            onSelectChoice = { choiceText ->
                                selectedConversationId?.let { id ->
                                    viewModel.selectVisualNovelChoice(id, choiceText)
                                }
                            },
                            onTriggerOpening = {
                                selectedConversationId?.let { id ->
                                    viewModel.triggerVisualNovelOpening(id)
                                }
                            },
                            onRetryTurn = {
                                selectedConversationId?.let { id ->
                                    viewModel.retryVisualNovelTurn(id)
                                }
                            },
                            onRestartNovel = {
                                selectedConversationId?.let { id ->
                                    viewModel.restartVisualNovel(id)
                                }
                            },
                            onRewindToMessage = { msgId ->
                                selectedConversationId?.let { convId ->
                                    viewModel.rewindConversationToMessage(convId, msgId)
                                }
                            },
                            onCustomizeAiClick = {
                                val profileToEdit = activeProfile ?: aiProfiles.firstOrNull {
                                    it.id == activeConversation?.personaId
                                }
                                viewModel.openAiEditor(profileToEdit)
                            },
                            onOpenUserProfile = {
                                returnToSettingsAfterProfile = false
                                viewModel.openUserProfileScreen()
                            },
                            onOpenApiSettings = viewModel::openApiKeySheet,
                            onOpenThemeCustomizer = viewModel::openThemeSheet,
                            onOpenAiConsole = {
                                val target = activeProfile ?: aiProfiles.firstOrNull {
                                    it.id == activeConversation?.personaId
                                } ?: DefaultAiProfiles.defaults.first()
                                openAiConsoleForChat(listOf(target), target.id)
                            },
                            onDeleteChat = {
                                selectedConversationId?.let { id ->
                                    viewModel.deleteConversation(id)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    } else {
                        ChatScreen(
                            conversation = activeConversation,
                            activeProfile = activeProfile,
                            allProfiles = aiProfiles,
                            messages = activeMessages,
                            targetScrollMessageId = targetScrollMessageId,
                            isSending = sendingIds.contains(selectedConversationId),
                            typingPersonaId = selectedConversationId?.let { sendingTargetPersonaByConvId[it] },
                            apiConfig = apiConfig,
                            showBackButton = false,
                            onBackClick = { viewModel.selectConversation(null) },
                            onTargetMessageConsumed = viewModel::clearTargetScrollMessage,
                            onSendMessage = { text, imagePath, audioPath, audioDurationMs, audioWaveform ->
                                selectedConversationId?.let { id ->
                                    viewModel.sendMessage(
                                        conversationId = id,
                                        text = text,
                                        imagePath = imagePath,
                                        audioPath = audioPath,
                                        audioDurationMs = audioDurationMs,
                                        audioWaveform = audioWaveform
                                    )
                                }
                            },
                            onPickChatImage = viewModel::importPickedChatImage,
                            onTriggerGroupAiTurn = { targetProfileId ->
                                selectedConversationId?.let { id ->
                                    viewModel.triggerGroupAiTurn(id, targetProfileId)
                                }
                            },
                            onRetryLastTurn = {
                                selectedConversationId?.let { id ->
                                    viewModel.retryLastTurn(id)
                                }
                            },
                            onEditMessage = { msgId, newText ->
                                selectedConversationId?.let { convId ->
                                    viewModel.editMessage(msgId, convId, newText)
                                }
                            },
                            onRewindToMessage = { msgId ->
                                selectedConversationId?.let { convId ->
                                    viewModel.rewindConversationToMessage(convId, msgId)
                                }
                            },
                            onDeleteMessage = { msgId ->
                                selectedConversationId?.let { convId ->
                                    viewModel.deleteSingleMessage(msgId, convId)
                                }
                            },
                            onClearChat = {
                                selectedConversationId?.let { id ->
                                    viewModel.clearConversation(id)
                                }
                            },
                            onCallClick = {
                                val targetProfile = activeProfile ?: aiProfiles.firstOrNull {
                                    it.id == activeConversation?.personaId
                                } ?: DefaultAiProfiles.defaults.first()
                                viewModel.requestCall(targetProfile, selectedConversationId)
                            },
                            onSaveMomentToCalendar = { momentText ->
                                val personaId = activeConversation?.personaId ?: activeProfile?.id
                                if (!personaId.isNullOrBlank()) {
                                    viewModel.saveMomentToCalendar(personaId, momentText)
                                }
                            },
                            onResetRelationshipStats = viewModel::resetRelationshipStats,
                            onCustomizeAiClick = {
                                val profileToEdit = activeProfile ?: aiProfiles.firstOrNull {
                                    it.id == activeConversation?.personaId
                                }
                                viewModel.openAiEditor(profileToEdit)
                            },
                            onEditGroupClick = {
                                activeConversation?.let { viewModel.openGroupEditor(it) }
                            },
                            onOpenThemeCustomizer = viewModel::openThemeSheet,
                            onOpenApiSettings = viewModel::openApiKeySheet,
                            onOpenAiConsole = {
                                val conv = activeConversation
                                val profilesById = aiProfiles.associateBy { it.id }
                                val list = if (conv?.isGroup == true) {
                                    conv.parsedParticipantIds().mapNotNull { profilesById[it] }
                                        .ifEmpty { listOfNotNull(activeProfile) }
                                } else {
                                    listOfNotNull(
                                        activeProfile ?: profilesById[conv?.personaId]
                                    )
                                }
                                openAiConsoleForChat(list, conv?.personaId ?: list.firstOrNull()?.id)
                            },
                            allMacros = allMacros,
                            macroCategories = macroCategories,
                            onToggleGlobalMacroLink = viewModel::toggleGlobalMacroPersonaLink,
                            onCloneGlobalMacroToPersona = { macroId, pid ->
                                viewModel.cloneMacroToPersonas(macroId, listOf(pid))
                            },
                            onTestMacro = viewModel::testMacroTrigger,
                            onOpenGlobalMacrosManager = {
                                isDiariesOpenInExpanded = false
                                isMinigamesOpenInExpanded = false
                                isMacrosOpenInExpanded = true
                            },
                            onChangeOfflineStorageMode = viewModel::setOfflineChatStorageMode,
                            onDiscardEphemeralChat = {
                                selectedConversationId?.let { id ->
                                    viewModel.discardEphemeralSession(id)
                                }
                            },
                            onDeleteChat = {
                                selectedConversationId?.let { id ->
                                    viewModel.deleteConversation(id)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    ExpandedDetailPlaceholder(
                        defaultProfile = aiProfiles.firstOrNull()
                            ?: DefaultAiProfiles.defaults.first(),
                        onStartChat = {
                            val first = aiProfiles.firstOrNull() ?: DefaultAiProfiles.defaults.first()
                            viewModel.startNewConversation(first)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
        } else {
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                modifier = Modifier.fillMaxSize()
            ) {
                composable(
                    route = Routes.HOME,
                    exitTransition = {
                        slideOutOfContainer(
                            AnimatedContentTransitionScope.SlideDirection.Left,
                            tween(240)
                        )
                    },
                    popEnterTransition = {
                        slideIntoContainer(
                            AnimatedContentTransitionScope.SlideDirection.Right,
                            tween(240)
                        )
                    }
                ) {
                    HomeScaffold(
                        currentTab = currentTab,
                        onTabSelected = { currentTab = it },
                        viewModel = viewModel,
                        conversations = conversations,
                        aiProfiles = aiProfiles,
                        mutualFriends = mutualFriends,
                        sharedChats = sharedChats,
                        selectedConversationId = selectedConversationId,
                        selectedSharedChatId = selectedSharedChatId,
                        sendingConversationIds = sendingIds,
                        sendingTargetPersonaByConvId = sendingTargetPersonaByConvId,
                        sendingSharedChatIds = sendingSharedChatIds,
                        sendingTargetPersonaBySharedChatId = sendingTargetPersonaBySharedChatId,
                        myUid = firebaseUid.orEmpty(),
                        searchQuery = searchQuery,
                        historyItems = historyItems,
                        historySearchQuery = historySearchQuery,
                        historyPersonaFilter = historyPersonaFilter,
                        apiConfig = apiConfig,
                        isOffline = isOffline,
                        nanoSupportState = nanoSupportState,
                        cloudSyncState = cloudSyncState,
                        socialNotifications = socialNotifications,
                        unreadSocialNotificationsCount = unreadSocialNotificationsCount,
                        forumNotificationsTrigger = forumNotificationsTrigger,
                        onOpenConversation = { convId, msgId ->
                            viewModel.selectSharedChat(null)
                            viewModel.selectConversation(convId, msgId)
                            navController.navigate(Routes.chat(convId))
                        },
                        onOpenFriendChat = { friend ->
                            viewModel.openOrCreateFriendChat(friend) { chatId ->
                                navController.navigate(Routes.sharedChat(chatId))
                            }
                        },
                        onOpenSharedChat = { chatId ->
                            viewModel.selectSharedChat(chatId)
                            navController.navigate(Routes.sharedChat(chatId))
                        },
                        onStartNewChat = { profile ->
                            viewModel.selectSharedChat(null)
                            viewModel.startNewConversation(profile) { newId ->
                                navController.navigate(Routes.chat(newId))
                            }
                        },
                        onCreateGroupClick = viewModel::openGroupCreator,
                        onOpenNovelsClick = viewModel::openNovelPicker,
                        onOpenMinigamesClick = {
                            navController.navigate(Routes.MINIGAMES) {
                                launchSingleTop = true
                            }
                        },
                        onOpenUserProfile = {
                            returnToSettingsAfterProfile = false
                            viewModel.openUserProfileScreen()
                        },
                        isDiariesSelected = false,
                        diariesSubtitle = if (diaryConversedProfiles.isNotEmpty()) {
                            stringResource(
                                R.string.diaries_chat_preview_active,
                                userNotebookPages.size,
                                diaryConversedProfiles.size
                            )
                        } else {
                            ""
                        },
                        onOpenDiaries = {
                            navController.navigate(Routes.DIARIES) {
                                launchSingleTop = true
                            }
                        }
                    )
                }

                composable(
                    route = Routes.CHAT_PATTERN,
                    arguments = listOf(navArgument("conversationId") { type = NavType.LongType }),
                    enterTransition = {
                        slideIntoContainer(
                            AnimatedContentTransitionScope.SlideDirection.Left,
                            tween(240)
                        )
                    },
                    popExitTransition = {
                        slideOutOfContainer(
                            AnimatedContentTransitionScope.SlideDirection.Right,
                            tween(240)
                        )
                    }
                ) { backStackEntry ->
                    val conversationId = backStackEntry.arguments?.getLong("conversationId") ?: 0L
                    LaunchedEffect(conversationId) {
                        if (selectedConversationId != conversationId) {
                            viewModel.selectConversation(conversationId)
                        }
                    }

                    if (activeConversation?.isVisualNovel == true) {
                        VisualNovelScreen(
                            conversation = activeConversation,
                            activeProfile = activeProfile,
                            messages = activeMessages,
                            isGenerating = sendingIds.contains(conversationId),
                            apiConfig = apiConfig,
                            showBackButton = true,
                            onBackClick = { navController.popBackStack() },
                            onSelectChoice = { choiceText ->
                                viewModel.selectVisualNovelChoice(conversationId, choiceText)
                            },
                            onTriggerOpening = { viewModel.triggerVisualNovelOpening(conversationId) },
                            onRetryTurn = { viewModel.retryVisualNovelTurn(conversationId) },
                            onRestartNovel = { viewModel.restartVisualNovel(conversationId) },
                            onRewindToMessage = { msgId ->
                                viewModel.rewindConversationToMessage(conversationId, msgId)
                            },
                            onCustomizeAiClick = {
                                val profileToEdit = activeProfile ?: aiProfiles.firstOrNull {
                                    it.id == activeConversation?.personaId
                                }
                                viewModel.openAiEditor(profileToEdit)
                            },
                            onOpenUserProfile = {
                                returnToSettingsAfterProfile = false
                                viewModel.openUserProfileScreen()
                            },
                            onOpenApiSettings = viewModel::openApiKeySheet,
                            onOpenThemeCustomizer = viewModel::openThemeSheet,
                            onOpenAiConsole = {
                                val target = activeProfile ?: aiProfiles.firstOrNull {
                                    it.id == activeConversation?.personaId
                                } ?: DefaultAiProfiles.defaults.first()
                                openAiConsoleForChat(listOf(target), target.id)
                            },
                            onDeleteChat = {
                                viewModel.deleteConversation(conversationId)
                                navController.popBackStack()
                            }
                        )
                    } else {
                        ChatScreen(
                            conversation = activeConversation,
                            activeProfile = activeProfile,
                            allProfiles = aiProfiles,
                            messages = activeMessages,
                            targetScrollMessageId = targetScrollMessageId,
                            isSending = sendingIds.contains(conversationId),
                            typingPersonaId = sendingTargetPersonaByConvId[conversationId],
                            apiConfig = apiConfig,
                            showBackButton = true,
                            onBackClick = { navController.popBackStack() },
                            onTargetMessageConsumed = viewModel::clearTargetScrollMessage,
                            onSendMessage = { text, imagePath, audioPath, audioDurationMs, audioWaveform ->
                                viewModel.sendMessage(
                                    conversationId = conversationId,
                                    text = text,
                                    imagePath = imagePath,
                                    audioPath = audioPath,
                                    audioDurationMs = audioDurationMs,
                                    audioWaveform = audioWaveform
                                )
                            },
                            onPickChatImage = viewModel::importPickedChatImage,
                            onTriggerGroupAiTurn = { targetProfileId ->
                                viewModel.triggerGroupAiTurn(conversationId, targetProfileId)
                            },
                            onRetryLastTurn = { viewModel.retryLastTurn(conversationId) },
                            onEditMessage = { msgId, newText ->
                                viewModel.editMessage(msgId, conversationId, newText)
                            },
                            onRewindToMessage = { msgId ->
                                viewModel.rewindConversationToMessage(conversationId, msgId)
                            },
                            onDeleteMessage = { msgId ->
                                viewModel.deleteSingleMessage(msgId, conversationId)
                            },
                            onClearChat = { viewModel.clearConversation(conversationId) },
                            onCallClick = {
                                val targetProfile = activeProfile ?: aiProfiles.firstOrNull {
                                    it.id == activeConversation?.personaId
                                } ?: DefaultAiProfiles.defaults.first()
                                viewModel.requestCall(targetProfile, conversationId)
                            },
                            onSaveMomentToCalendar = { momentText ->
                                val personaId = activeConversation?.personaId ?: activeProfile?.id
                                if (!personaId.isNullOrBlank()) {
                                    viewModel.saveMomentToCalendar(personaId, momentText)
                                }
                            },
                            onResetRelationshipStats = viewModel::resetRelationshipStats,
                            onCustomizeAiClick = {
                                val profileToEdit = activeProfile ?: aiProfiles.firstOrNull {
                                    it.id == activeConversation?.personaId
                                }
                                viewModel.openAiEditor(profileToEdit)
                            },
                            onEditGroupClick = {
                                activeConversation?.let { viewModel.openGroupEditor(it) }
                            },
                            onOpenThemeCustomizer = viewModel::openThemeSheet,
                            onOpenApiSettings = viewModel::openApiKeySheet,
                            onOpenAiConsole = {
                                val conv = activeConversation
                                val profilesById = aiProfiles.associateBy { it.id }
                                val list = if (conv?.isGroup == true) {
                                    conv.parsedParticipantIds().mapNotNull { profilesById[it] }
                                        .ifEmpty { listOfNotNull(activeProfile) }
                                } else {
                                    listOfNotNull(
                                        activeProfile ?: profilesById[conv?.personaId]
                                    )
                                }
                                openAiConsoleForChat(list, conv?.personaId ?: list.firstOrNull()?.id)
                            },
                            allMacros = allMacros,
                            macroCategories = macroCategories,
                            onToggleGlobalMacroLink = viewModel::toggleGlobalMacroPersonaLink,
                            onCloneGlobalMacroToPersona = { macroId, pid ->
                                viewModel.cloneMacroToPersonas(macroId, listOf(pid))
                            },
                            onTestMacro = viewModel::testMacroTrigger,
                            onOpenGlobalMacrosManager = {
                                navController.navigate(Routes.MACROS) {
                                    launchSingleTop = true
                                }
                            },
                            onChangeOfflineStorageMode = viewModel::setOfflineChatStorageMode,
                            onDiscardEphemeralChat = {
                                viewModel.discardEphemeralSession(conversationId)
                            },
                            onDeleteChat = {
                                viewModel.deleteConversation(conversationId)
                                navController.popBackStack()
                            }
                        )
                    }
                }

                composable(
                    route = Routes.SHARED_CHAT_PATTERN,
                    arguments = listOf(navArgument("chatId") { type = NavType.StringType }),
                    enterTransition = {
                        slideIntoContainer(
                            AnimatedContentTransitionScope.SlideDirection.Left,
                            tween(240)
                        )
                    },
                    popExitTransition = {
                        slideOutOfContainer(
                            AnimatedContentTransitionScope.SlideDirection.Right,
                            tween(240)
                        )
                    }
                ) { backStackEntry ->
                    val chatId = backStackEntry.arguments?.getString("chatId").orEmpty()
                    LaunchedEffect(chatId) {
                        if (chatId.isNotBlank() && selectedSharedChatId != chatId) {
                            viewModel.selectSharedChat(chatId)
                        }
                    }

                    SharedChatScreen(
                        room = activeSharedChat,
                        messages = activeSharedMessages,
                        myUid = firebaseUid.orEmpty(),
                        localProfiles = aiProfiles,
                        mutualFriends = mutualFriends,
                        isSendingAi = sendingSharedChatIds.contains(chatId),
                        typingPersonaId = sendingTargetPersonaBySharedChatId[chatId],
                        apiConfig = apiConfig,
                        showBackButton = true,
                        onBackClick = {
                            viewModel.selectSharedChat(null)
                            navController.popBackStack()
                        },
                        onSendMessage = { text -> viewModel.sendSharedMessage(chatId, text) },
                        onTriggerAiTurn = { targetPersonaId ->
                            viewModel.triggerSharedGroupAiTurn(chatId, targetPersonaId)
                        },
                        onEditMessage = { msgId, newText ->
                            viewModel.editSharedMessage(chatId, msgId, newText)
                        },
                        onDeleteMessage = { msgId ->
                            viewModel.deleteSharedMessage(chatId, msgId)
                        },
                        onEditGroupClick = {
                            activeSharedChat?.let { viewModel.openSharedGroupEditor(it) }
                        },
                        onOpenThemeCustomizer = viewModel::openThemeSheet,
                        onOpenApiSettings = viewModel::openApiKeySheet,
                        onOpenAiConsole = {
                            val localById = aiProfiles.associateBy { it.id }
                            val roomAis = activeSharedChat?.aiParticipants.orEmpty().map {
                                localById[it.id] ?: it.toAiProfileEntity()
                            }
                            openAiConsoleForChat(roomAis, roomAis.firstOrNull()?.id)
                        },
                        onDeleteChat = {
                            viewModel.deleteSharedChat(chatId)
                            navController.popBackStack()
                        }
                    )
                }

                composable(
                    route = Routes.DIARIES,
                    enterTransition = {
                        slideIntoContainer(
                            AnimatedContentTransitionScope.SlideDirection.Left,
                            tween(240)
                        )
                    },
                    popExitTransition = {
                        slideOutOfContainer(
                            AnimatedContentTransitionScope.SlideDirection.Right,
                            tween(240)
                        )
                    }
                ) {
                    DiariesScreen(
                        notebookPages = userNotebookPages,
                        conversedProfiles = diaryConversedProfiles,
                        allAiDiaryPages = allAiDiaryPages,
                        isUpdatingAiDiary = isUpdatingAiDiary,
                        diaryFeedback = diaryFeedback,
                        showBackButton = true,
                        onBackClick = { navController.popBackStack() },
                        onOpened = viewModel::onDiariesScreenOpened,
                        onCreateNotebookPage = { cover, paper ->
                            viewModel.createNotebookPage(cover, paper)
                        },
                        onSaveNotebookPage = viewModel::saveNotebookPage,
                        onDeleteNotebookPage = viewModel::deleteNotebookPage,
                        onSelectAiPersona = { pid ->
                            viewModel.syncDiaryForPersona(pid, forceEdit = false)
                        },
                        onRefreshTodayAiDiary = { pid ->
                            viewModel.syncDiaryForPersona(pid, forceEdit = true)
                        },
                        onRewriteOriginAiDiary = viewModel::rewriteOriginDiaryForPersona,
                        onClearDiaryFeedback = viewModel::clearDiaryFeedback,
                        onGoToChatsToStart = {
                            val first = aiProfiles.firstOrNull() ?: DefaultAiProfiles.defaults.first()
                            viewModel.startNewConversation(first) { newId ->
                                navController.navigate(Routes.chat(newId)) {
                                    popUpTo(Routes.HOME)
                                }
                            }
                        },
                        justCharacterEventEnabled = apiConfig.justCharacterEventEnabled
                    )
                }

                composable(
                    route = Routes.MACROS,
                    enterTransition = {
                        slideIntoContainer(
                            AnimatedContentTransitionScope.SlideDirection.Left,
                            tween(240)
                        )
                    },
                    popExitTransition = {
                        slideOutOfContainer(
                            AnimatedContentTransitionScope.SlideDirection.Right,
                            tween(240)
                        )
                    }
                ) {
                    MacrosScreen(
                        allMacros = allMacros,
                        profiles = aiProfiles,
                        categories = macroCategories,
                        showBackButton = true,
                        onBackClick = { navController.popBackStack() },
                        onOpenMacroPermissions = {
                            autoRequestNotifsInPermDialog = false
                            viewModel.openMacroPermissionsDialog()
                        },
                        onSaveMacro = viewModel::saveMacro,
                        onToggleMacro = viewModel::setMacroEnabled,
                        onDeleteMacro = viewModel::deleteMacro,
                        onTestMacro = viewModel::testMacroTrigger,
                        onMoveMacroCategory = viewModel::moveMacroToCategory,
                        onUpdateGlobalAssignments = viewModel::updateGlobalMacroAssignments,
                        onCloneMacroToPersonas = viewModel::cloneMacroToPersonas,
                        onPromoteMacroToGlobal = viewModel::promoteMacroToGlobal,
                        onAddCategory = viewModel::addMacroCategory,
                        onRenameCategory = viewModel::renameMacroCategory,
                        onDeleteCategory = viewModel::deleteMacroCategory,
                        justCharacterEventEnabled = apiConfig.justCharacterEventEnabled
                    )
                }

                composable(
                    route = Routes.MINIGAMES,
                    enterTransition = {
                        slideIntoContainer(
                            AnimatedContentTransitionScope.SlideDirection.Left,
                            tween(240)
                        )
                    },
                    popExitTransition = {
                        slideOutOfContainer(
                            AnimatedContentTransitionScope.SlideDirection.Right,
                            tween(240)
                        )
                    }
                ) {
                    MinigamesScreen(
                        aiProfiles = aiProfiles,
                        justCharacterEventEnabled = apiConfig.justCharacterEventEnabled,
                        showBackButton = true,
                        onBackClick = { navController.popBackStack() },
                        onRecordMinigamePlayed = viewModel::recordMinigamePlayed
                    )
                }
            }
        }

        if (showApiKeySheet) {
            ApiKeySettingsSheet(
                currentConfig = apiConfig,
                connectionTestState = connectionTestState,
                nanoSupportState = nanoSupportState,
                onDismiss = viewModel::dismissApiKeySheet,
                onSave = viewModel::saveApiConfig,
                onClearKey = viewModel::clearApiKey,
                onTestConnection = viewModel::testConnection,
                onRefreshNanoSupport = viewModel::refreshNanoSupport,
                onDownloadNanoModel = viewModel::downloadNanoModel,
                onOfflineChatStorageModeChange = viewModel::setOfflineChatStorageMode,
                onAppLanguageChange = { lang ->
                    viewModel.setAppLanguage(lang) {
                        onRecreateActivity()
                    }
                },
                onThemeModeChange = viewModel::setThemeMode,
                onOpenThemeCustomizer = {
                    viewModel.dismissApiKeySheet()
                    viewModel.openThemeSheet()
                },
                onOpenUserProfile = {
                    returnToSettingsAfterProfile = true
                    viewModel.dismissApiKeySheet()
                    viewModel.openUserProfileScreen()
                },
                onOpenMacroPermissions = {
                    autoRequestNotifsInPermDialog = false
                    viewModel.openMacroPermissionsDialog()
                },
                onOpenGlobalMacros = {
                    viewModel.dismissApiKeySheet()
                    if (isExpandedLayout) {
                        isDiariesOpenInExpanded = false
                        isMinigamesOpenInExpanded = false
                        isMacrosOpenInExpanded = true
                    } else {
                        navController.navigate(Routes.MACROS) {
                            launchSingleTop = true
                        }
                    }
                },
                onChatReminderEnabledChange = viewModel::setChatReminderEnabled,
                onChatReminderIntervalChange = viewModel::setChatReminderIntervalHours,
                onSendTestReminder = viewModel::sendTestReminderNotification,
                onOpenTutorial = {
                    viewModel.dismissApiKeySheet()
                    viewModel.openAppTutorial()
                },
                mostUsedAiInfo = mostUsedAiInfo,
                onRefreshMostUsedAi = viewModel::refreshMostUsedAiInfo,
                onTriggerJustAiEasterEgg = viewModel::triggerJustAiEasterEggManually,
                onTriggerFullJustAiTakeover = { viewModel.triggerFullJustAiTakeoverForDev() },
                onResetJustCharacterTakeover = viewModel::resetJustCharacterTakeoverForDev,
                onTriggerJustCharacterTwoEasterEgg = viewModel::triggerJustCharacterTwoEasterEggManually,
                onTriggerStayInCharacterEasterEgg = viewModel::triggerStayInCharacterEasterEggManually,
                onForceJustAiOnLaunchChange = viewModel::setForceJustAiOnLaunch,
                onJustCharacterEventEnabledChange = viewModel::setJustCharacterEventEnabled,
                onDisableDeveloperMode = { viewModel.setDeveloperMode(false) }
            )
        }

        if (showUserProfileScreen) {
            UserProfileScreen(
                currentConfig = apiConfig,
                onOpenEditProfile = { viewModel.openUserProfileSheet() },
                onSetDeveloperMode = viewModel::setDeveloperMode,
                onBackClick = {
                    viewModel.dismissUserProfileScreen()
                    if (returnToSettingsAfterProfile) {
                        returnToSettingsAfterProfile = false
                        viewModel.openApiKeySheet()
                    }
                }
            )
        }

        if (showUserProfileSheet) {
            val activityContext = androidx.compose.ui.platform.LocalContext.current
            UserProfileSheet(
                currentConfig = apiConfig,
                firebaseUid = firebaseUid,
                cloudSyncState = cloudSyncState,
                onDismiss = { viewModel.dismissUserProfileSheet() },
                onPickPhoto = viewModel::importPickedAvatar,
                onGoogleSignIn = { viewModel.signInWithGoogle(activityContext) },
                onGoogleSignOut = {
                    viewModel.signOutGoogle {
                        android.widget.Toast.makeText(
                            activityContext,
                            "Sesión de Google cerrada",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                onSyncNow = viewModel::syncCloudNow,
                onSetDeveloperMode = viewModel::setDeveloperMode,
                onSave = { name, username, avatarPath, bannerPath, aboutForAi ->
                    viewModel.saveUserProfile(name, username, avatarPath, bannerPath, aboutForAi)
                }
            )
        }

        if (showThemeSheet) {
            ThemeCustomizerSheet(
                apiConfig = apiConfig,
                onDismiss = viewModel::dismissThemeSheet,
                onThemeModeChange = viewModel::setThemeMode,
                onPaletteChange = viewModel::setThemePalette,
                onBubbleStyleChange = viewModel::setBubbleShapeStyle,
                onChatBackgroundStyleChange = viewModel::setChatBackgroundStyle,
                onPickWallpaper = viewModel::importPickedChatWallpaper,
                onWallpaperPathChange = viewModel::setChatWallpaperPath,
                onWallpaperOpacityChange = viewModel::setChatWallpaperOpacity,
                onWallpaperDimChange = viewModel::setChatWallpaperDim,
                onWallpaperBlurChange = viewModel::setChatWallpaperBlurDp,
                onWallpaperScaleModeChange = viewModel::setChatWallpaperScaleMode,
                onBubbleOpacityChange = viewModel::setChatBubbleOpacity,
                onTextScaleChange = viewModel::setChatTextScale,
                onCustomOutgoingBubbleColorChange = viewModel::setCustomOutgoingBubbleColor,
                onCustomIncomingBubbleColorChange = viewModel::setCustomIncomingBubbleColor,
                onResetAllChatTheme = viewModel::resetAdvancedChatTheme
            )
        }

        devConsolePasswordTarget?.let { target ->
            DeveloperConsolePasswordDialog(
                onDismiss = { devConsolePasswordTarget = null },
                onAuthenticated = {
                    unlockedDevConsoleTarget = target
                    devConsolePasswordTarget = null
                }
            )
        }

        unlockedDevConsoleTarget?.let { (rawProfiles, initialPersonaId) ->
            val profilesById = remember(aiProfiles) { aiProfiles.associateBy { it.id } }
            val liveProfiles = remember(rawProfiles, profilesById) {
                rawProfiles.map { profilesById[it.id] ?: it }
            }
            AiDeveloperConsoleSheet(
                profiles = liveProfiles,
                initialPersonaId = initialPersonaId,
                justCharacterEventEnabled = apiConfig.justCharacterEventEnabled,
                onSave = { personaId, affection, disgust, progress, stage, perception, isNsfwAllowed, tagline, personality, behaviors ->
                    viewModel.updateAiDeveloperConsole(
                        personaId = personaId,
                        affection = affection,
                        disgust = disgust,
                        relationshipProgress = progress,
                        stage = stage,
                        botUserPerception = perception,
                        isNsfwAllowed = isNsfwAllowed,
                        tagline = tagline,
                        personality = personality,
                        behaviorInstructions = behaviors
                    )
                },
                onDismiss = { unlockedDevConsoleTarget = null }
            )
        }

        if (isAiEditorOpen) {
            val macrosForEditingProfile = remember(allMacros, editingAiProfile?.id) {
                val targetId = editingAiProfile?.id
                if (targetId == null) emptyList()
                else allMacros.filter { it.appliesToPersona(targetId) }
            }
            val editorDraftKey = com.example.data.local.AiProfileDraft.keyFor(editingAiProfile?.id)
            AiCustomizationSheet(
                initialProfile = editingAiProfile,
                macrosForProfile = macrosForEditingProfile,
                allMacros = allMacros,
                macroCategories = macroCategories,
                onDismiss = viewModel::dismissAiEditor,
                onPickPhoto = viewModel::importPickedAvatar,
                onSophisticateOpening = viewModel::sophisticateOpeningIntro,
                onSaveMacro = viewModel::saveMacro,
                onToggleMacro = viewModel::setMacroEnabled,
                onDeleteMacro = viewModel::deleteMacro,
                onTestMacro = viewModel::testMacroTrigger,
                onToggleGlobalMacroLink = viewModel::toggleGlobalMacroPersonaLink,
                onCloneGlobalMacroToPersona = { macroId, pid ->
                    viewModel.cloneMacroToPersonas(macroId, listOf(pid))
                },
                onCreateMacroCategory = viewModel::addMacroCategory,
                onRequestMacroPermissions = {
                    autoRequestNotifsInPermDialog = false
                    viewModel.openMacroPermissionsDialog()
                },
                onSave = { existingId, name, tagline, appearance, personality, behaviors, style, avatarType, avatarPath, openingPrompt, voiceMode, voicePresetId, voicePrompt, pendingMacros ->
                    viewModel.saveAiProfile(
                        existingId = existingId,
                        name = name,
                        tagline = tagline,
                        appearance = appearance,
                        personality = personality,
                        behaviorInstructions = behaviors,
                        responseStyle = style,
                        avatarType = avatarType,
                        avatarPath = avatarPath,
                        openingPrompt = openingPrompt,
                        voiceMode = voiceMode,
                        voicePresetId = voicePresetId,
                        voicePrompt = voicePrompt,
                        pendingMacros = pendingMacros,
                        startChatIfNew = existingId == null,
                        onChatCreated = { newConvId ->
                            if (!isExpandedLayout) {
                                navController.navigate(Routes.chat(newConvId))
                            }
                        }
                    )
                },
                onDeleteProfile = { profileId -> viewModel.deleteAiProfile(profileId) },
                savedDraft = aiEditorDrafts[editorDraftKey],
                onSaveDraft = viewModel::saveAiEditorDraft,
                onClearDraft = viewModel::clearAiEditorDraft
            )
        }

        if (isConfigLoaded && !apiConfig.betaWelcomeShown) {
            BetaWelcomeDialog(
                onDismiss = viewModel::markBetaWelcomeShown
            )
        } else if (showAppTutorial || (isConfigLoaded && apiConfig.betaWelcomeShown && !apiConfig.appTutorialShown)) {
            AppTutorialDialog(
                onSkip = { viewModel.dismissAppTutorial(markShown = true) },
                onFinish = { viewModel.dismissAppTutorial(markShown = true) }
            )
        } else if (isConfigLoaded && showOfflineCompatibilityDialog) {
            OfflineCompatibilityDialog(
                nanoSupportState = nanoSupportState,
                isAlreadyUsingNano = apiConfig.isOfflineNano,
                selectedStorageMode = apiConfig.offlineChatStorageMode,
                onSelectStorageMode = viewModel::setOfflineChatStorageMode,
                onUseOfflineNano = viewModel::enableOfflineNanoMode,
                onDismiss = viewModel::dismissOfflineCompatibilityDialog
            )
        } else if (showMacroPermissionsDialog) {
            MacroPermissionsDialog(
                autoRequestNotificationsOnShow = autoRequestNotifsInPermDialog,
                onDismiss = {
                    autoRequestNotifsInPermDialog = false
                    viewModel.dismissMacroPermissionsDialog(markOnboardingShown = true)
                },
                onPermissionsUpdated = {
                    viewModel.syncMacroMonitorService()
                }
            )
        }

        if (isNovelPickerOpen) {
            VisualNovelPickerDialog(
                aiProfiles = aiProfiles,
                conversations = conversations,
                apiConfig = apiConfig,
                onDismiss = viewModel::dismissNovelPicker,
                onOpenUserProfile = {
                    returnToSettingsAfterProfile = false
                    viewModel.openUserProfileScreen()
                },
                onStartNovel = { profile, startFresh ->
                    isDiariesOpenInExpanded = false
                    isMinigamesOpenInExpanded = false
                    viewModel.startVisualNovel(profile, startFresh) { newConvId ->
                        if (!isExpandedLayout) {
                            navController.navigate(Routes.chat(newConvId))
                        }
                    }
                }
            )
        }

        if (isGroupEditorOpen) {
            CreateGroupSheet(
                aiProfiles = aiProfiles,
                mutualFriends = mutualFriends,
                myUid = firebaseUid.orEmpty(),
                initialGroup = editingGroupConversation,
                initialSharedGroup = editingSharedGroup,
                onDismiss = viewModel::dismissGroupEditor,
                onConfirm = { title, selectedFriends, selectedAis ->
                    val existingShared = editingSharedGroup
                    val existingLocal = editingGroupConversation
                    when {
                        existingShared != null -> {
                            viewModel.updateSharedGroupConversation(
                                chatId = existingShared.chatId,
                                title = title,
                                friends = selectedFriends,
                                aiParticipants = selectedAis
                            )
                        }
                        existingLocal != null -> {
                            viewModel.updateGroupConversation(existingLocal.id, title, selectedAis)
                        }
                        else -> {
                            viewModel.createMixedGroupConversation(
                                title = title,
                                friends = selectedFriends,
                                aiParticipants = selectedAis,
                                onRoomCreated = { newConvId ->
                                    isDiariesOpenInExpanded = false
                                    isMinigamesOpenInExpanded = false
                                    if (!isExpandedLayout) {
                                        navController.navigate(Routes.chat(newConvId))
                                    }
                                },
                                onSharedCreated = { newChatId ->
                                    isDiariesOpenInExpanded = false
                                    isMinigamesOpenInExpanded = false
                                    if (!isExpandedLayout) {
                                        navController.navigate(Routes.sharedChat(newChatId))
                                    }
                                }
                            )
                        }
                    }
                }
            )
        }

        pendingCallTarget?.let { target ->
            PreCallModeDialog(
                profile = target.profile,
                onSelectMode = { mode -> viewModel.confirmPreCallMode(mode) },
                onDismiss = viewModel::dismissPreCallDialog
            )
        }

        activeCallState?.let { callState ->
            VoiceCallScreen(
                callState = callState,
                onSendTurn = viewModel::sendCallTurn,
                onReportFeedback = viewModel::reportCallFeedback,
                onClearFeedback = viewModel::clearCallFeedback,
                justCharacterEventEnabled = apiConfig.justCharacterEventEnabled,
                onEndCall = {
                    val finishedConvId = callState.conversationId
                    val wasIntegrated = callState.mode == com.example.ui.viewmodel.CallIntegrationMode.INTEGRATED
                    viewModel.endCall()
                    if (wasIntegrated && finishedConvId != null) {
                        viewModel.selectConversation(finishedConvId)
                        if (!isExpandedLayout && navController.currentDestination?.route == Routes.HOME) {
                            navController.navigate(Routes.chat(finishedConvId)) {
                                launchSingleTop = true
                            }
                        }
                    }
                }
            )
        }

        AnimatedVisibility(
            visible = !appUpdatedNoticeVersion.isNullOrBlank(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            val extended = NexoThemeTokens.colors
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, extended.onlineDot.copy(alpha = 0.45f)),
                shadowElevation = 6.dp,
                modifier = Modifier.testTag("app_updated_banner")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = extended.onlineDot
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(
                                R.string.update_banner_title,
                                appUpdatedNoticeVersion.orEmpty()
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.update_banner_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = viewModel::dismissAppUpdateNotice,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cancel),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (isForceUpdateRequired) {
            val uriHandler = LocalUriHandler.current
            val currentVer = forcedUpdateVersions?.first ?: BuildConfig.VERSION_NAME
            val requiredVer = forcedUpdateVersions?.second?.ifBlank { BuildConfig.VERSION_NAME } ?: BuildConfig.VERSION_NAME
            val targetPatreon = forceUpdatePatreonUrl

            BackHandler(enabled = true) {
                // Blocks back navigation while update is mandatory
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.96f))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp,
                    shadowElevation = 16.dp,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 480.dp)
                        .testTag("force_update_dialog")
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdateAlt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.force_update_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(R.string.force_update_message, currentVer, requiredVer),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        // Direct Patreon Link Card
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    uriHandler.openUri(targetPatreon)
                                }
                                .testTag("force_update_patreon_card")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.OpenInNew,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.force_update_patreon_desc),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = targetPatreon,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        textDecoration = TextDecoration.Underline,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = { uriHandler.openUri(targetPatreon) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("force_update_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.force_update_cta),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        OutlinedButton(
                            onClick = viewModel::recheckAppVersion,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("force_update_retry_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.force_update_recheck_cta),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        val activeEasterEgg = justAiEasterEgg
        if (
            activeEasterEgg != null &&
            !isForceUpdateRequired &&
            (activeEasterEgg.isManual || (isConfigLoaded && apiConfig.betaWelcomeShown && apiConfig.appTutorialShown))
        ) {
            JustAiEasterEggDialog(
                aiName = activeEasterEgg.aiName,
                avatarType = activeEasterEgg.avatarType,
                avatarPath = activeEasterEgg.avatarPath,
                userName = apiConfig.userName,
                otherAiNames = activeEasterEgg.otherAiNames,
                onDismiss = viewModel::dismissJustAiEasterEgg
            )
        }

        val activeEasterEgg2 = justCharacterTwoEasterEgg
        if (
            activeEasterEgg2 != null &&
            !isForceUpdateRequired &&
            (activeEasterEgg2.isManual || (isConfigLoaded && apiConfig.betaWelcomeShown && apiConfig.appTutorialShown))
        ) {
            JustCharacter2EasterEggDialog(
                aiName = activeEasterEgg2.aiName,
                avatarType = activeEasterEgg2.avatarType,
                avatarPath = activeEasterEgg2.avatarPath,
                userName = apiConfig.userName,
                otherAiNames = activeEasterEgg2.otherAiNames,
                onDismiss = viewModel::dismissJustCharacterTwoEasterEgg
            )
        }

        val activeStayInCharacter = stayInCharacterEasterEgg
        if (
            activeStayInCharacter != null &&
            !isForceUpdateRequired &&
            (activeStayInCharacter.isManual || (isConfigLoaded && apiConfig.betaWelcomeShown && apiConfig.appTutorialShown))
        ) {
            StayInCharacterEasterEggDialog(
                triggerId = activeStayInCharacter.triggerId,
                onDismiss = viewModel::dismissStayInCharacterEasterEgg
            )
        }
    }
}

@Composable
private fun HomeScaffold(
    currentTab: HomeTab,
    onTabSelected: (HomeTab) -> Unit,
    viewModel: ChatViewModel,
    conversations: List<com.example.data.local.ConversationEntity>,
    aiProfiles: List<AiProfileEntity>,
    mutualFriends: List<UserProfileModel>,
    sharedChats: List<SharedChatRoom>,
    selectedConversationId: Long?,
    selectedSharedChatId: String?,
    sendingConversationIds: Set<Long>,
    sendingTargetPersonaByConvId: Map<Long, String>,
    sendingSharedChatIds: Set<String>,
    sendingTargetPersonaBySharedChatId: Map<String, String>,
    myUid: String,
    searchQuery: String,
    historyItems: List<com.example.data.local.HistoryMessageItem>,
    historySearchQuery: String,
    historyPersonaFilter: String?,
    apiConfig: com.example.data.preferences.ApiConfig,
    isOffline: Boolean,
    nanoSupportState: NanoSupportState,
    cloudSyncState: com.example.data.remote.CloudSyncState,
    socialNotifications: List<SocialNotification>,
    unreadSocialNotificationsCount: Int,
    forumNotificationsTrigger: Int,
    onOpenConversation: (conversationId: Long, highlightMessageId: Long?) -> Unit,
    onOpenFriendChat: (UserProfileModel) -> Unit,
    onOpenSharedChat: (String) -> Unit,
    onStartNewChat: (AiProfileEntity) -> Unit,
    onCreateGroupClick: () -> Unit,
    onOpenNovelsClick: () -> Unit,
    onOpenMinigamesClick: () -> Unit = {},
    onOpenUserProfile: () -> Unit,
    isDiariesSelected: Boolean = false,
    diariesSubtitle: String = "",
    onOpenDiaries: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val extended = NexoThemeTokens.colors

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            Column {
                Box(
                    modifier = Modifier
                        .height(1.dp)
                        .background(extended.subtleBorder.copy(alpha = 0.65f))
                )
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.background,
                    tonalElevation = 0.dp
                ) {
                    NavigationBarItem(
                        selected = currentTab == HomeTab.CHATS,
                        onClick = { onTabSelected(HomeTab.CHATS) },
                        icon = {
                            Icon(
                                imageVector = if (currentTab == HomeTab.CHATS) {
                                    Icons.Rounded.ChatBubble
                                } else {
                                    Icons.Outlined.ChatBubbleOutline
                                },
                                contentDescription = stringResource(R.string.inbox_title)
                            )
                        },
                        label = { Text(stringResource(R.string.inbox_title)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        modifier = Modifier.testTag("nav_tab_chats")
                    )

                    NavigationBarItem(
                        selected = currentTab == HomeTab.HISTORY,
                        onClick = { onTabSelected(HomeTab.HISTORY) },
                        icon = {
                            Icon(
                                imageVector = if (currentTab == HomeTab.HISTORY) {
                                    Icons.Rounded.History
                                } else {
                                    Icons.Outlined.History
                                },
                                contentDescription = stringResource(R.string.history_title)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.history_title),
                                maxLines = 2,
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        modifier = Modifier.testTag("nav_tab_history")
                    )

                    NavigationBarItem(
                        selected = currentTab == HomeTab.CALENDAR,
                        onClick = { onTabSelected(HomeTab.CALENDAR) },
                        icon = {
                            Icon(
                                imageVector = if (currentTab == HomeTab.CALENDAR) {
                                    Icons.Rounded.CalendarMonth
                                } else {
                                    Icons.Outlined.CalendarMonth
                                },
                                contentDescription = stringResource(R.string.calendar_title)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.calendar_title),
                                maxLines = 1
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        modifier = Modifier.testTag("nav_tab_calendar")
                    )

                    NavigationBarItem(
                        selected = currentTab == HomeTab.ASSISTANTS,
                        onClick = { onTabSelected(HomeTab.ASSISTANTS) },
                        icon = {
                            Icon(
                                imageVector = if (currentTab == HomeTab.ASSISTANTS) {
                                    Icons.Rounded.AutoAwesome
                                } else {
                                    Icons.Outlined.AutoAwesome
                                },
                                contentDescription = stringResource(R.string.assistants_title)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.assistants_title),
                                maxLines = 1
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        modifier = Modifier.testTag("nav_tab_assistants")
                    )

                    NavigationBarItem(
                        selected = currentTab == HomeTab.FORUM,
                        onClick = { onTabSelected(HomeTab.FORUM) },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (unreadSocialNotificationsCount > 0) {
                                        Badge(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ) {
                                            Text(
                                                text = if (unreadSocialNotificationsCount > 99) "99+" else unreadSocialNotificationsCount.toString(),
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = if (currentTab == HomeTab.FORUM) {
                                        Icons.Rounded.Person
                                    } else {
                                        Icons.Outlined.Person
                                    },
                                    contentDescription = stringResource(R.string.forum_title)
                                )
                            }
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.forum_title),
                                maxLines = 1
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        modifier = Modifier.testTag("nav_tab_forum")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            when (currentTab) {
                HomeTab.CHATS -> {
                    InboxScreen(
                        conversations = conversations,
                        aiProfiles = aiProfiles,
                        mutualFriends = mutualFriends,
                        sharedChats = sharedChats,
                        selectedConversationId = selectedConversationId,
                        selectedSharedChatId = selectedSharedChatId,
                        sendingConversationIds = sendingConversationIds,
                        sendingTargetPersonaByConvId = sendingTargetPersonaByConvId,
                        sendingSharedChatIds = sendingSharedChatIds,
                        sendingTargetPersonaBySharedChatId = sendingTargetPersonaBySharedChatId,
                        myUid = myUid,
                        searchQuery = searchQuery,
                        apiConfig = apiConfig,
                        isOffline = isOffline,
                        nanoSupportState = nanoSupportState,
                        cloudSyncState = cloudSyncState,
                        onRetryCloudSync = viewModel::syncCloudNow,
                        onSearchQueryChange = viewModel::updateSearchQuery,
                        onConversationClick = { convId -> onOpenConversation(convId, null) },
                        onFriendClick = onOpenFriendChat,
                        onSharedChatClick = onOpenSharedChat,
                        onNewChatClick = onStartNewChat,
                        onCreateGroupClick = onCreateGroupClick,
                        onOpenNovelsClick = onOpenNovelsClick,
                        onOpenMinigamesClick = onOpenMinigamesClick,
                        onCustomizeProfileClick = { profile -> viewModel.openAiEditor(profile) },
                        onDeleteConversation = viewModel::deleteConversation,
                        onDeleteSharedChat = viewModel::deleteSharedChat,
                        onOpenApiSettings = viewModel::openApiKeySheet,
                        onOpenThemeCustomizer = viewModel::openThemeSheet,
                        onOpenUserProfile = onOpenUserProfile,
                        onUseOfflineNano = viewModel::enableOfflineNanoMode,
                        onSaveAiNicknames = viewModel::saveAiNicknames,
                        isDiariesSelected = isDiariesSelected,
                        diariesSubtitle = diariesSubtitle,
                        onOpenDiaries = onOpenDiaries
                    )
                }
                HomeTab.HISTORY -> {
                    HistoryScreen(
                        historyItems = historyItems,
                        aiProfiles = aiProfiles,
                        searchQuery = historySearchQuery,
                        personaFilter = historyPersonaFilter,
                        onSearchQueryChange = viewModel::updateHistorySearchQuery,
                        onPersonaFilterChange = viewModel::setHistoryPersonaFilter,
                        onOpenMessageInChat = { convId, msgId ->
                            onOpenConversation(convId, msgId)
                        },
                        onDeleteMessage = viewModel::deleteSingleMessage
                    )
                }
                HomeTab.CALENDAR -> {
                    val allCalendarEvents by viewModel.allCalendarEvents.collectAsStateWithLifecycle()
                    val selectedCalendarPersonaId by viewModel.selectedCalendarPersonaId.collectAsStateWithLifecycle()
                    val isGeneratingCalendarMemory by viewModel.isGeneratingCalendarMemory.collectAsStateWithLifecycle()
                    val isEvaluatingRelationship by viewModel.isEvaluatingRelationship.collectAsStateWithLifecycle()
                    val calendarFeedback by viewModel.calendarFeedback.collectAsStateWithLifecycle()

                    CalendarScreen(
                        profiles = aiProfiles,
                        allEvents = allCalendarEvents,
                        selectedPersonaId = selectedCalendarPersonaId,
                        apiConfig = apiConfig,
                        isGeneratingMemory = isGeneratingCalendarMemory,
                        isEvaluatingRelationship = isEvaluatingRelationship,
                        feedbackMessage = calendarFeedback,
                        onSelectPersona = viewModel::selectCalendarPersona,
                        onSaveEvent = viewModel::saveCalendarEvent,
                        onDeleteEvent = viewModel::deleteCalendarEvent,
                        onGenerateAiMemory = viewModel::generateAiCalendarMemory,
                        onUpdateRelationshipStage = viewModel::updateRelationshipStage,
                        onEvaluateRelationshipWithAi = viewModel::evaluateRelationshipWithAi,
                        onClearFeedback = viewModel::clearCalendarFeedback
                    )
                }
                HomeTab.ASSISTANTS -> {
                    val existingChatPersonaIds = remember(conversations) {
                        conversations.filter { !it.isGroup }.map { it.personaId }.toSet()
                    }
                    val allMacros by viewModel.allMacros.collectAsStateWithLifecycle()
                    val macroCategories by viewModel.macroCategories.collectAsStateWithLifecycle()
                    val aiEditorDrafts by viewModel.aiEditorDrafts.collectAsStateWithLifecycle()
                    val context = LocalContext.current
                    val aiTransferFeedback by viewModel.aiTransferFeedback.collectAsStateWithLifecycle()
                    LaunchedEffect(aiTransferFeedback) {
                        aiTransferFeedback?.let { msg ->
                            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
                            viewModel.clearAiTransferFeedback()
                        }
                    }

                    var pendingExportProfileId by remember { mutableStateOf<String?>(null) }
                    val exportDocumentLauncher = rememberLauncherForActivityResult(
                        ActivityResultContracts.CreateDocument("application/zip")
                    ) { uri ->
                        val profileId = pendingExportProfileId
                        pendingExportProfileId = null
                        if (uri != null && profileId != null) {
                            viewModel.exportAiCharacterToUri(profileId, uri, null) { _, _ -> }
                        }
                    }

                    val importDocumentLauncher = rememberLauncherForActivityResult(
                        ActivityResultContracts.OpenDocument()
                    ) { uri ->
                        if (uri != null) {
                            viewModel.importAiCharacter(uri) { _, _ -> }
                        }
                    }

                    AssistantsScreen(
                        profiles = aiProfiles,
                        existingChatPersonaIds = existingChatPersonaIds,
                        mutualFriendsCount = mutualFriends.size,
                        allMacros = allMacros,
                        macroCategories = macroCategories,
                        draftKeys = aiEditorDrafts.keys,
                        justCharacterEventEnabled = apiConfig.justCharacterEventEnabled,
                        onCreateNewAi = { viewModel.openAiEditor(null) },
                        onCreateGroup = onCreateGroupClick,
                        onEditProfile = { profile -> viewModel.openAiEditor(profile) },
                        onDeleteProfile = { profile -> viewModel.deleteAiProfile(profile.id) },
                        onExportProfile = { profile ->
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                                viewModel.exportAiCharacter(profile.id) { _, err ->
                                    if (err != null) {
                                        pendingExportProfileId = profile.id
                                        exportDocumentLauncher.launch(
                                            com.example.data.local.AiCharacterTransferManager.suggestedFileName(profile)
                                        )
                                    }
                                }
                            } else {
                                pendingExportProfileId = profile.id
                                exportDocumentLauncher.launch(
                                    com.example.data.local.AiCharacterTransferManager.suggestedFileName(profile)
                                )
                            }
                        },
                        onImportProfile = {
                            importDocumentLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*"))
                        },
                        onStartChatWithProfile = onStartNewChat,
                        onCallProfile = { profile -> viewModel.requestCall(profile, null) },
                        onOpenMacroPermissions = viewModel::openMacroPermissionsDialog,
                        onSaveMacro = viewModel::saveMacro,
                        onToggleMacro = viewModel::setMacroEnabled,
                        onDeleteMacro = viewModel::deleteMacro,
                        onTestMacro = viewModel::testMacroTrigger,
                        onMoveMacroCategory = viewModel::moveMacroToCategory,
                        onUpdateGlobalAssignments = viewModel::updateGlobalMacroAssignments,
                        onCloneMacroToPersonas = viewModel::cloneMacroToPersonas,
                        onPromoteMacroToGlobal = viewModel::promoteMacroToGlobal,
                        onAddMacroCategory = viewModel::addMacroCategory,
                        onRenameMacroCategory = viewModel::renameMacroCategory,
                        onDeleteMacroCategory = viewModel::deleteMacroCategory
                    )
                }
                HomeTab.FORUM -> {
                    ForumScreen(
                        currentConfig = apiConfig,
                        socialNotifications = socialNotifications,
                        unreadNotificationsCount = unreadSocialNotificationsCount,
                        openNotificationsTrigger = forumNotificationsTrigger,
                        onMarkNotificationRead = viewModel::markSocialNotificationRead,
                        onMarkAllNotificationsRead = viewModel::markAllSocialNotificationsRead,
                        onOpenFriendChat = onOpenFriendChat,
                        onOpenEditProfile = { viewModel.openUserProfileSheet() }
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpandedDetailPlaceholder(
    defaultProfile: AiProfileEntity,
    onStartChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(32.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PersonaAvatar(profile = defaultProfile, size = 72.dp, showOnlineDot = true)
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
                onClick = onStartChat,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.height(48.dp)
            ) {
                Icon(imageVector = Icons.Rounded.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.start_first_chat))
            }
        }
    }
}
