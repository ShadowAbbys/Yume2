package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.local.AiDiaryPageEntity
import com.example.data.local.AiMacroEntity
import com.example.data.local.AiProfileEntity
import com.example.data.local.AvatarPreset
import com.example.data.local.AvatarStorage
import com.example.data.local.CalendarEventAuthor
import com.example.data.local.CalendarEventEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.EasterEggLogic
import com.example.data.local.HistoryMessageItem
import com.example.data.local.LaunchEasterEggType
import com.example.data.local.MacroCategory
import com.example.data.local.MessageEntity
import com.example.data.local.MessageRole
import com.example.data.local.MostUsedAiInfo
import com.example.data.local.NexoDatabase
import com.example.data.local.SharedChatMessage
import com.example.data.local.SharedChatRoom
import com.example.data.local.SocialNotification
import com.example.data.local.UserNotebookPageEntity
import com.example.data.local.UserProfileModel
import com.example.data.local.VirtualHomeCompanionEntity
import com.example.data.local.VirtualSpriteStyle
import com.example.data.local.VoiceConfigMode
import com.example.data.preferences.AiProvider
import com.example.data.preferences.ApiConfig
import com.example.data.preferences.ApiConfigStore
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.AppThemePalette
import com.example.data.preferences.BubbleShapeStyle
import com.example.data.preferences.ChatBackgroundStyle
import com.example.data.preferences.ChatWallpaperScaleMode
import com.example.data.preferences.OfflineChatStorageMode
import com.example.data.preferences.ThemeMode
import com.example.data.remote.AiChatService
import com.example.data.remote.AppVersionPolicy
import com.example.data.remote.CloudBackupManager
import com.example.data.remote.CloudSyncState
import com.example.data.remote.FirebaseRemoteConfigService
import com.example.data.remote.FirestoreSyncManager
import com.example.data.remote.LocalNanoAiService
import com.example.data.remote.NanoSupportState
import com.example.data.remote.NetworkStatusHelper
import com.example.data.repository.ChatRepository
import com.example.data.repository.DefaultAiProfiles
import com.example.macro.MacroMonitorService
import com.example.notifications.ChatReminderManager
import com.example.notifications.SocialNotificationHelper
import com.example.util.AuthManager
import com.example.voice.formatVoiceDuration
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

sealed interface ConnectionTestState {
    data object Idle : ConnectionTestState
    data object Testing : ConnectionTestState
    data class Success(val message: String) : ConnectionTestState
    data class Error(val message: String) : ConnectionTestState
}

enum class CallIntegrationMode {
    INDEPENDENT,
    INTEGRATED
}

data class PendingCallTarget(
    val profile: AiProfileEntity,
    val conversationId: Long? = null
)

data class CallTranscriptEntry(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class ActiveCallState(
    val profile: AiProfileEntity,
    val mode: CallIntegrationMode,
    val conversationId: Long? = null,
    val isConnecting: Boolean = true,
    val isThinking: Boolean = false,
    val transcript: List<CallTranscriptEntry> = emptyList(),
    val independentHistory: List<MessageEntity> = emptyList(),
    val latestAiSpeechText: String? = null,
    val latestAiSpeechId: Long = 0L,
    val errorMessage: String? = null,
    val startedAtMillis: Long = System.currentTimeMillis()
)

data class JustAiEasterEggState(
    val aiName: String,
    val avatarType: String = AvatarPreset.ORB,
    val avatarPath: String? = null,
    val isManual: Boolean = false,
    val otherAiNames: List<String> = emptyList()
)

data class StayInCharacterEasterEggState(
    val isManual: Boolean = false,
    val triggerId: Long = System.nanoTime()
)

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val database = NexoDatabase.getInstance(application)
    private val configStore = ApiConfigStore(application)
    private val localNanoAiService = LocalNanoAiService()
    private val aiChatService = AiChatService(localNanoAiService)
    private val remoteConfigService = FirebaseRemoteConfigService(application)
    private val repository = ChatRepository(
        chatDao = database.chatDao(),
        configStore = configStore,
        aiChatService = aiChatService,
        remoteConfigService = remoteConfigService
    )

    private val _firebaseUid = MutableStateFlow(
        runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
    )
    val firebaseUid: StateFlow<String?> = _firebaseUid.asStateFlow()

    private val _isGoogleSigningIn = MutableStateFlow(false)
    val isGoogleSigningIn: StateFlow<Boolean> = _isGoogleSigningIn.asStateFlow()

    private val _cloudSyncState = MutableStateFlow<CloudSyncState>(CloudSyncState.Idle)
    val cloudSyncState: StateFlow<CloudSyncState> = _cloudSyncState.asStateFlow()

    @Volatile
    private var restoredCloudUid: String? = null

    @Volatile
    private var isRestoringFromCloud: Boolean = false

    @Volatile
    private var isUploadingToCloud: Boolean = false

    @Volatile
    private var pendingUploadRequested: Boolean = false

    @Volatile
    private var lastCloudSyncAtMillis: Long = 0L

    private val dirtyFastSyncConvIds = java.util.concurrent.ConcurrentHashMap.newKeySet<Long>()

    private var cloudRestoreJob: Job? = null
    private var cloudSyncDebounceJob: Job? = null
    private var fastConvSyncJob: Job? = null

    private val authStateListener = FirebaseAuth.AuthStateListener { auth ->
        val newUid = auth.currentUser?.uid
        val previousUid = _firebaseUid.value
        if (previousUid != newUid) {
            _firebaseUid.value = newUid
        }
        if (newUid == null) {
            restoredCloudUid = null
            pendingUploadRequested = false
            dirtyFastSyncConvIds.clear()
            cloudRestoreJob?.cancel()
            cloudSyncDebounceJob?.cancel()
            fastConvSyncJob?.cancel()
            _selectedSharedChatId.value = null
            _cloudSyncState.value = CloudSyncState.Idle
            CloudBackupManager.resetSessionTracking()
        } else if (!_isGoogleSigningIn.value && restoredCloudUid != newUid && cloudRestoreJob?.isActive != true) {
            if (previousUid != null && previousUid != newUid) {
                dirtyFastSyncConvIds.clear()
            }
            triggerCloudRestoreSession()
        }
    }

    val allMacros: StateFlow<List<AiMacroEntity>> = repository.allMacrosFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    private val _appUpdatedNoticeVersion = MutableStateFlow<String?>(null)
    val appUpdatedNoticeVersion: StateFlow<String?> = _appUpdatedNoticeVersion.asStateFlow()

    private val _isForceUpdateRequired = MutableStateFlow(false)
    val isForceUpdateRequired: StateFlow<Boolean> = _isForceUpdateRequired.asStateFlow()

    private val _forcedUpdateVersions = MutableStateFlow<Pair<String, String>?>(null)
    val forcedUpdateVersions: StateFlow<Pair<String, String>?> = _forcedUpdateVersions.asStateFlow()

    private val _forceUpdatePatreonUrl = MutableStateFlow(AppVersionPolicy.DEFAULT_PATREON_URL)
    val forceUpdatePatreonUrl: StateFlow<String> = _forceUpdatePatreonUrl.asStateFlow()

    val isOffline: StateFlow<Boolean> = NetworkStatusHelper.observeIsOffline(application)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = NetworkStatusHelper.isOffline(application)
        )

    private val _nanoSupportState = MutableStateFlow<NanoSupportState>(NanoSupportState.Checking)
    val nanoSupportState: StateFlow<NanoSupportState> = _nanoSupportState.asStateFlow()

    private val _showOfflineCompatibilityDialog = MutableStateFlow(false)
    val showOfflineCompatibilityDialog: StateFlow<Boolean> = _showOfflineCompatibilityDialog.asStateFlow()

    private val _mostUsedAiInfo = MutableStateFlow(MostUsedAiInfo(personaId = "nexo", displayName = "Yume", messageCount = 0))
    val mostUsedAiInfo: StateFlow<MostUsedAiInfo> = _mostUsedAiInfo.asStateFlow()

    private val _justAiEasterEgg = MutableStateFlow<JustAiEasterEggState?>(null)
    val justAiEasterEgg: StateFlow<JustAiEasterEggState?> = _justAiEasterEgg.asStateFlow()

    private val _justCharacterTwoEasterEgg = MutableStateFlow<JustAiEasterEggState?>(null)
    val justCharacterTwoEasterEgg: StateFlow<JustAiEasterEggState?> = _justCharacterTwoEasterEgg.asStateFlow()

    private val _stayInCharacterEasterEgg = MutableStateFlow<StayInCharacterEasterEggState?>(null)
    val stayInCharacterEasterEgg: StateFlow<StayInCharacterEasterEggState?> = _stayInCharacterEasterEgg.asStateFlow()

    @Volatile
    private var launchEasterEggEvaluated: Boolean = false

    init {
        viewModelScope.launch {
            repository.justAiTakeoverFlow.collect { takeoverData ->
                _justAiEasterEgg.value = JustAiEasterEggState(
                    aiName = takeoverData.profile.displayName(),
                    avatarType = takeoverData.profile.avatarType,
                    avatarPath = takeoverData.profile.avatarPath,
                    isManual = takeoverData.isManual,
                    otherAiNames = takeoverData.otherAiNames
                )
            }
        }

        viewModelScope.launch {
            val initialConfig = repository.apiConfigFlow.first()
            repository.ensureDefaultProfiles()
            var takeoverTriggeredOnLaunch = false
            if (!launchEasterEggEvaluated) {
                launchEasterEggEvaluated = true
                if (initialConfig.justCharacterEventEnabled && !initialConfig.justCharacterTakeoverTriggered) {
                    val ready500Profile = repository.getAllAiProfilesOnce()
                        .filter { it.relationshipProgress >= 500 }
                        .sortedWith(
                            compareByDescending<AiProfileEntity> { it.relationshipProgress }
                                .thenByDescending { it.affection }
                        )
                        .firstOrNull()
                    if (ready500Profile != null) {
                        takeoverTriggeredOnLaunch = repository.checkAndTrigger500Takeover(ready500Profile)
                    }
                }
                if (!takeoverTriggeredOnLaunch) {
                    when (EasterEggLogic.resolveLaunchEasterEgg(forceJustAiOnLaunch = initialConfig.forceJustAiOnLaunch)) {
                        LaunchEasterEggType.JUST_AI -> {
                            val resolved = repository.resolveMostUsedAi()
                            val preview = repository.buildJustAiPreviewData(resolved.personaId)
                            _justAiEasterEgg.value = JustAiEasterEggState(
                                aiName = preview.profile.displayName(),
                                avatarType = preview.profile.avatarType,
                                avatarPath = preview.profile.avatarPath,
                                isManual = false,
                                otherAiNames = preview.otherAiNames
                            )
                        }
                        LaunchEasterEggType.JUST_CHARACTER_2 -> Unit
                        LaunchEasterEggType.STAY_IN_CHARACTER -> {
                            _stayInCharacterEasterEgg.value = StayInCharacterEasterEggState(
                                isManual = false,
                                triggerId = System.nanoTime()
                            )
                        }
                        LaunchEasterEggType.NONE -> Unit
                    }
                }
            }
            _mostUsedAiInfo.value = repository.resolveMostUsedAi()
            repository.ensureDefaultNotebookPage()
            if (Firebase.auth.currentUser != null) {
                triggerCloudRestoreSession()
            }
            val updateResult = repository.checkAppUpdateStatus(
                versionCode = BuildConfig.VERSION_CODE,
                versionName = BuildConfig.VERSION_NAME
            )
            when (updateResult.status) {
                ChatRepository.AppUpdateStatus.FORCE_UPDATE_REQUIRED -> {
                    _isForceUpdateRequired.value = true
                    _forcedUpdateVersions.value = updateResult.currentVersionName to updateResult.latestVersionName
                    _forceUpdatePatreonUrl.value = updateResult.patreonUrl
                }
                ChatRepository.AppUpdateStatus.NOTICE -> {
                    _appUpdatedNoticeVersion.value = updateResult.currentVersionName
                }
                ChatRepository.AppUpdateStatus.UP_TO_DATE -> {}
            }
            onUserSessionActive()
        }
        viewModelScope.launch {
            val startedOffline = NetworkStatusHelper.isOffline(getApplication())
            val support = localNanoAiService.checkAvailability()
            _nanoSupportState.value = support
            if (startedOffline) {
                _showOfflineCompatibilityDialog.value = true
            }
        }
        viewModelScope.launch {
            repository.allMacrosFlow.collect { macros ->
                val enabledCount = macros.count { it.isEnabled }
                MacroMonitorService.syncMonitorState(getApplication(), enabledCount)
            }
        }
        viewModelScope.launch {
            repository.aiProfilesFlow.collect { profiles ->
                val earnedIds = com.example.data.local.ProfileAchievements.evaluateEarnedIds(profiles)
                if (earnedIds.isNotEmpty()) {
                    val unlockedNow = configStore.unlockAchievements(earnedIds)
                    if (unlockedNow.isNotEmpty() && Firebase.auth.currentUser != null) {
                        val cfg = repository.apiConfigFlow.first()
                        FirestoreSyncManager.syncAchievements(
                            context = getApplication(),
                            unlockedAchievements = unlockedNow,
                            fallbackDisplayName = cfg.userName,
                            isDeveloper = cfg.isDeveloperMode
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            configStore.aiEditorDraftsFlow.collect { savedDrafts ->
                _aiEditorDrafts.value = savedDrafts
            }
        }
        startAutoCloudBackupObservers()
    }

    private val _isConfigLoaded = MutableStateFlow(false)
    val isConfigLoaded: StateFlow<Boolean> = _isConfigLoaded.asStateFlow()

    private val _ephemeralConversations = MutableStateFlow<Map<Long, ConversationEntity>>(emptyMap())
    private val _ephemeralMessages = MutableStateFlow<Map<Long, List<MessageEntity>>>(emptyMap())
    private var nextEphemeralConvId = -1L
    private var nextEphemeralMsgId = -1L

    val apiConfig: StateFlow<ApiConfig> = repository.apiConfigFlow
        .onEach { config ->
            _isConfigLoaded.value = true
            if (!config.isOfflineNano) {
                clearAllEphemeralState()
                val currentId = _selectedConversationId.value
                if (currentId != null && currentId > 0L) {
                    viewModelScope.launch {
                        if (repository.getConversationOnce(currentId)?.isOfflineOnly == true) {
                            _selectedConversationId.value = null
                        }
                    }
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = ApiConfig()
        )

    val macroCategories: StateFlow<List<String>> = combine(
        apiConfig,
        allMacros
    ) { config, macros ->
        buildList {
            addAll(MacroCategory.defaults)
            config.customMacroCategories.forEach { cat ->
                val clean = cat.trim()
                if (clean.isNotBlank() && none { it.equals(clean, ignoreCase = true) }) {
                    add(clean)
                }
            }
            macros.forEach { macro ->
                val clean = MacroCategory.normalize(macro.category)
                if (none { it.equals(clean, ignoreCase = true) }) {
                    add(clean)
                }
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MacroCategory.defaults
    )

    val aiProfiles: StateFlow<List<AiProfileEntity>> = repository.aiProfilesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DefaultAiProfiles.defaults
    )

    val allCalendarEvents: StateFlow<List<CalendarEventEntity>> = repository.allCalendarEventsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    private val _selectedCalendarPersonaId = MutableStateFlow<String?>(null)
    val selectedCalendarPersonaId: StateFlow<String?> = _selectedCalendarPersonaId.asStateFlow()

    private val _isGeneratingCalendarMemory = MutableStateFlow(false)
    val isGeneratingCalendarMemory: StateFlow<Boolean> = _isGeneratingCalendarMemory.asStateFlow()

    private val _isEvaluatingRelationship = MutableStateFlow(false)
    val isEvaluatingRelationship: StateFlow<Boolean> = _isEvaluatingRelationship.asStateFlow()

    private val _calendarFeedback = MutableStateFlow<String?>(null)
    val calendarFeedback: StateFlow<String?> = _calendarFeedback.asStateFlow()

    val userNotebookPages: StateFlow<List<UserNotebookPageEntity>> = repository.userNotebookPagesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val allAiDiaryPages: StateFlow<List<AiDiaryPageEntity>> = repository.allAiDiaryPagesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val _isUpdatingAiDiary = MutableStateFlow(false)
    val isUpdatingAiDiary: StateFlow<Boolean> = _isUpdatingAiDiary.asStateFlow()

    private val _diaryFeedback = MutableStateFlow<String?>(null)
    val diaryFeedback: StateFlow<String?> = _diaryFeedback.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val conversations: StateFlow<List<ConversationEntity>> = combine(
        repository.conversationsFlow,
        aiProfiles,
        apiConfig,
        _ephemeralConversations,
        _searchQuery
    ) { list, profiles, config, ephemeralMap, query ->
        val visibleRoom = if (config.isOfflineNano) {
            list
        } else {
            list.filter { !it.isOfflineOnly }
        }
        val visibleEphemeral = if (config.isOfflineNano &&
            config.offlineChatStorageMode == OfflineChatStorageMode.DO_NOT_SAVE
        ) {
            ephemeralMap.values.sortedByDescending { it.updatedAt }
        } else {
            emptyList()
        }
        val combined = visibleEphemeral + visibleRoom
        val trimmed = query.trim()
        if (trimmed.isBlank()) {
            combined
        } else {
            val profilesById = profiles.associateBy { it.id }
            combined.filter { conv ->
                val matchedProfile = profilesById[conv.personaId]
                conv.title.contains(trimmed, ignoreCase = true) ||
                    conv.lastMessagePreview.contains(trimmed, ignoreCase = true) ||
                    conv.personaName.contains(trimmed, ignoreCase = true) ||
                    (matchedProfile?.name?.contains(trimmed, ignoreCase = true) == true) ||
                    (matchedProfile?.nickname?.contains(trimmed, ignoreCase = true) == true)
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val diaryConversedProfiles: StateFlow<List<AiProfileEntity>> = combine(
        conversations,
        aiProfiles,
        allAiDiaryPages
    ) { convList, profiles, diaryPages ->
        val activityOrder = linkedMapOf<String, Long>()
        convList.sortedByDescending { it.updatedAt }.forEach { conv ->
            if (conv.isGroup) {
                conv.parsedParticipantIds().forEach { pid ->
                    if (!activityOrder.containsKey(pid)) {
                        activityOrder[pid] = conv.updatedAt
                    }
                }
            } else if (conv.personaId.isNotBlank()) {
                if (!activityOrder.containsKey(conv.personaId)) {
                    activityOrder[conv.personaId] = conv.updatedAt
                }
            }
        }
        diaryPages.forEach { page ->
            val current = activityOrder[page.personaId] ?: 0L
            if (page.updatedAt > current) {
                activityOrder[page.personaId] = page.updatedAt
            }
        }
        val profilesById = profiles.associateBy { it.id }
        activityOrder.entries
            .sortedByDescending { it.value }
            .mapNotNull { profilesById[it.key] }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    private val _historySearchQuery = MutableStateFlow("")
    val historySearchQuery: StateFlow<String> = _historySearchQuery.asStateFlow()

    private val _historyPersonaFilter = MutableStateFlow<String?>(null)
    val historyPersonaFilter: StateFlow<String?> = _historyPersonaFilter.asStateFlow()

    val filteredHistory: StateFlow<List<HistoryMessageItem>> = combine(
        repository.allHistoryMessagesFlow,
        apiConfig,
        _historySearchQuery,
        _historyPersonaFilter
    ) { items, config, query, personaId ->
        val trimmed = query.trim()
        items.filter { item ->
            val isUser = item.message.role == MessageRole.USER
            val offlineAllowed = !item.isOfflineOnly || config.isOfflineNano
            val matchesPersona = personaId == null || item.personaId == personaId
            val matchesQuery = trimmed.isBlank() ||
                item.message.content.contains(trimmed, ignoreCase = true) ||
                item.conversationTitle.contains(trimmed, ignoreCase = true) ||
                item.personaName.contains(trimmed, ignoreCase = true)
            isUser && offlineAllowed && matchesPersona && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    private val _selectedConversationId = MutableStateFlow<Long?>(null)
    val selectedConversationId: StateFlow<Long?> = _selectedConversationId.asStateFlow()

    private val _targetScrollMessageId = MutableStateFlow<Long?>(null)
    val targetScrollMessageId: StateFlow<Long?> = _targetScrollMessageId.asStateFlow()

    val activeConversation: StateFlow<ConversationEntity?> = _selectedConversationId
        .flatMapLatest { id ->
            when {
                id == null -> flowOf(null)
                id < 0L -> _ephemeralConversations.map { it[id] }
                else -> repository.observeConversation(id)
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )

    val activeProfile: StateFlow<AiProfileEntity?> = activeConversation
        .flatMapLatest { conv ->
            if (conv == null) flowOf(null) else repository.observeProfile(conv.personaId)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )

    val activeMessages: StateFlow<List<MessageEntity>> = _selectedConversationId
        .flatMapLatest { id ->
            when {
                id == null -> flowOf(emptyList())
                id < 0L -> _ephemeralMessages.map { it[id].orEmpty() }
                else -> combine(
                    repository.observeMessages(id),
                    _ephemeralMessages,
                    apiConfig
                ) { roomMsgs, ephMap, config ->
                    val ephMsgs = if (config.isOfflineNano &&
                        config.offlineChatStorageMode == OfflineChatStorageMode.DO_NOT_SAVE
                    ) {
                        ephMap[id].orEmpty()
                    } else {
                        emptyList()
                    }
                    roomMsgs + ephMsgs
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val _sendingConversationIds = MutableStateFlow<Set<Long>>(emptySet())
    val sendingConversationIds: StateFlow<Set<Long>> = _sendingConversationIds.asStateFlow()

    private val _sendingTargetPersonaByConvId = MutableStateFlow<Map<Long, String>>(emptyMap())
    val sendingTargetPersonaByConvId: StateFlow<Map<Long, String>> =
        _sendingTargetPersonaByConvId.asStateFlow()

    private val _showApiKeySheet = MutableStateFlow(false)
    val showApiKeySheet: StateFlow<Boolean> = _showApiKeySheet.asStateFlow()

    private val _showThemeSheet = MutableStateFlow(false)
    val showThemeSheet: StateFlow<Boolean> = _showThemeSheet.asStateFlow()

    private val _showUserProfileSheet = MutableStateFlow(false)
    val showUserProfileSheet: StateFlow<Boolean> = _showUserProfileSheet.asStateFlow()

    private val _isAiEditorOpen = MutableStateFlow(false)
    val isAiEditorOpen: StateFlow<Boolean> = _isAiEditorOpen.asStateFlow()

    private val _editingAiProfile = MutableStateFlow<AiProfileEntity?>(null)
    val editingAiProfile: StateFlow<AiProfileEntity?> = _editingAiProfile.asStateFlow()

    private val _aiEditorDrafts = MutableStateFlow<Map<String, com.example.data.local.AiProfileDraft>>(emptyMap())
    val aiEditorDrafts: StateFlow<Map<String, com.example.data.local.AiProfileDraft>> = _aiEditorDrafts.asStateFlow()

    private val _isGroupEditorOpen = MutableStateFlow(false)
    val isGroupEditorOpen: StateFlow<Boolean> = _isGroupEditorOpen.asStateFlow()

    private val _editingGroupConversation = MutableStateFlow<ConversationEntity?>(null)
    val editingGroupConversation: StateFlow<ConversationEntity?> =
        _editingGroupConversation.asStateFlow()

    private val _isNovelPickerOpen = MutableStateFlow(false)
    val isNovelPickerOpen: StateFlow<Boolean> = _isNovelPickerOpen.asStateFlow()

    private val _showAppTutorial = MutableStateFlow(false)
    val showAppTutorial: StateFlow<Boolean> = _showAppTutorial.asStateFlow()

    private val _selectedSharedChatId = MutableStateFlow<String?>(null)
    val selectedSharedChatId: StateFlow<String?> = _selectedSharedChatId.asStateFlow()

    val mutualFriends: StateFlow<List<UserProfileModel>> = _firebaseUid
        .flatMapLatest { uid ->
            if (uid.isNullOrBlank()) flowOf(emptyList())
            else FirestoreSyncManager.observeMutualFriends(getApplication())
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val allSharedChats: StateFlow<List<SharedChatRoom>> = _firebaseUid
        .flatMapLatest { uid ->
            if (uid.isNullOrBlank()) flowOf(emptyList())
            else FirestoreSyncManager.observeSharedChats(getApplication())
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val sharedChats: StateFlow<List<SharedChatRoom>> = combine(
        allSharedChats,
        _searchQuery,
        _firebaseUid
    ) { rooms, query, uid ->
        val trimmed = query.trim()
        if (trimmed.isBlank()) {
            rooms
        } else {
            val myId = uid.orEmpty()
            rooms.filter { room ->
                room.displayTitle(myId).contains(trimmed, ignoreCase = true) ||
                    room.lastMessagePreview.contains(trimmed, ignoreCase = true) ||
                    room.aiParticipants.any { it.displayName().contains(trimmed, ignoreCase = true) }
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val activeSharedChat: StateFlow<SharedChatRoom?> = combine(
        allSharedChats,
        _selectedSharedChatId
    ) { rooms, chatId ->
        if (chatId == null) null else rooms.firstOrNull { it.chatId == chatId }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null
    )

    val activeSharedMessages: StateFlow<List<SharedChatMessage>> = combine(
        _firebaseUid,
        _selectedSharedChatId
    ) { uid, chatId -> uid to chatId }
        .flatMapLatest { (uid, chatId) ->
            if (uid.isNullOrBlank() || chatId.isNullOrBlank()) flowOf(emptyList())
            else FirestoreSyncManager.observeSharedMessages(getApplication(), chatId)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val _sendingSharedChatIds = MutableStateFlow<Set<String>>(emptySet())
    val sendingSharedChatIds: StateFlow<Set<String>> = _sendingSharedChatIds.asStateFlow()

    val socialNotifications: StateFlow<List<SocialNotification>> = _firebaseUid
        .flatMapLatest { uid ->
            if (uid.isNullOrBlank()) flowOf(emptyList())
            else FirestoreSyncManager.observeSocialNotifications(getApplication())
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList()
        )

    val unreadSocialNotificationsCount: StateFlow<Int> = socialNotifications
        .map { list -> list.count { !it.read } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = 0
        )

    init {
        try {
            Firebase.auth.addAuthStateListener(authStateListener)
        } catch (e: Exception) {
            // Ignore if Firebase not initialized
        }
        viewModelScope.launch {
            var seededUid: String? = null
            val seenIds = linkedSetOf<String>()
            var initialSnapshotConsumed = false
            socialNotifications.collect { list ->
                val activeUid = _firebaseUid.value
                if (activeUid.isNullOrBlank()) {
                    seededUid = null
                    seenIds.clear()
                    initialSnapshotConsumed = false
                    return@collect
                }
                if (seededUid != activeUid) {
                    seededUid = activeUid
                    seenIds.clear()
                    seenIds.addAll(list.map { it.id })
                    initialSnapshotConsumed = true
                    return@collect
                }
                if (!initialSnapshotConsumed) {
                    seenIds.addAll(list.map { it.id })
                    initialSnapshotConsumed = true
                    return@collect
                }
                val newUnread = list.filter { !it.read && !seenIds.contains(it.id) }
                seenIds.addAll(list.map { it.id })
                newUnread.take(3).forEach { notif ->
                    SocialNotificationHelper.notifySocialEvent(getApplication(), notif)
                }
            }
        }
    }

    fun markSocialNotificationRead(notificationId: String) {
        viewModelScope.launch {
            FirestoreSyncManager.markSocialNotificationRead(getApplication(), notificationId)
        }
    }

    fun markAllSocialNotificationsRead() {
        val unreadIds = socialNotifications.value.filter { !it.read }.map { it.id }
        if (unreadIds.isEmpty()) return
        viewModelScope.launch {
            FirestoreSyncManager.markAllSocialNotificationsRead(getApplication(), unreadIds)
        }
    }

    private val _sendingTargetPersonaBySharedChatId = MutableStateFlow<Map<String, String>>(emptyMap())
    val sendingTargetPersonaBySharedChatId: StateFlow<Map<String, String>> =
        _sendingTargetPersonaBySharedChatId.asStateFlow()

    private val _editingSharedGroup = MutableStateFlow<SharedChatRoom?>(null)
    val editingSharedGroup: StateFlow<SharedChatRoom?> = _editingSharedGroup.asStateFlow()

    private val _pendingSharedGroupTurn = MutableStateFlow<Pair<String, String>?>(null)

    private data class PendingChatMessage(
        val conversationId: Long,
        val text: String,
        val imagePath: String?,
        val audioPath: String?,
        val audioDurationMs: Long,
        val audioWaveform: String
    )

    private val _pendingMessageToSend = MutableStateFlow<PendingChatMessage?>(null)
    private val _pendingGroupTurn = MutableStateFlow<Pair<Long, String>?>(null)
    private val _pendingCallAfterApiKey = MutableStateFlow<Pair<PendingCallTarget, CallIntegrationMode>?>(null)
    private val _pendingNovelChoice = MutableStateFlow<Pair<Long, String>?>(null)
    private val _pendingNovelOpeningConvId = MutableStateFlow<Long?>(null)

    private val _pendingCallTarget = MutableStateFlow<PendingCallTarget?>(null)
    val pendingCallTarget: StateFlow<PendingCallTarget?> = _pendingCallTarget.asStateFlow()

    private val _activeCallState = MutableStateFlow<ActiveCallState?>(null)
    val activeCallState: StateFlow<ActiveCallState?> = _activeCallState.asStateFlow()

    private val _showMacroPermissionsDialog = MutableStateFlow(false)
    val showMacroPermissionsDialog: StateFlow<Boolean> = _showMacroPermissionsDialog.asStateFlow()

    private val _connectionTestState = MutableStateFlow<ConnectionTestState>(ConnectionTestState.Idle)
    val connectionTestState: StateFlow<ConnectionTestState> = _connectionTestState.asStateFlow()

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateHistorySearchQuery(query: String) {
        _historySearchQuery.value = query
    }

    fun setHistoryPersonaFilter(personaId: String?) {
        _historyPersonaFilter.value = personaId
    }

    fun selectConversation(conversationId: Long?, highlightMessageId: Long? = null) {
        if (conversationId != null) {
            _selectedSharedChatId.value = null
        }
        _selectedConversationId.value = conversationId
        _targetScrollMessageId.value = highlightMessageId
    }

    fun selectSharedChat(chatId: String?) {
        if (chatId != null) {
            _selectedConversationId.value = null
            _targetScrollMessageId.value = null
        }
        _selectedSharedChatId.value = chatId
    }

    fun clearTargetScrollMessage() {
        _targetScrollMessageId.value = null
    }

    private fun isDoNotSaveOffline(config: ApiConfig = apiConfig.value): Boolean =
        config.isOfflineNano && config.offlineChatStorageMode == OfflineChatStorageMode.DO_NOT_SAVE

    private fun clearAllEphemeralState() {
        _ephemeralConversations.value = emptyMap()
        _ephemeralMessages.value = emptyMap()
        val currentId = _selectedConversationId.value
        if (currentId != null && currentId < 0L) {
            _selectedConversationId.value = null
        }
    }

    fun startNewConversation(
        profile: AiProfileEntity = aiProfiles.value.firstOrNull() ?: DefaultAiProfiles.defaults.first(),
        onCreated: (Long) -> Unit = {}
    ) {
        val config = apiConfig.value
        if (isDoNotSaveOffline(config)) {
            val existingVirtual = _ephemeralConversations.value.values.firstOrNull {
                !it.isGroup && it.personaId == profile.id
            }
            val virtualId = if (existingVirtual != null) {
                existingVirtual.id
            } else {
                val id = nextEphemeralConvId--
                val now = System.currentTimeMillis()
                val opening = profile.openingPrompt.trim()
                val displayName = profile.displayName()
                val virtualConv = ConversationEntity(
                    id = id,
                    title = displayName,
                    personaId = profile.id,
                    personaName = displayName,
                    personaTagline = profile.tagline,
                    lastMessagePreview = opening.ifBlank { profile.tagline }.replace('\n', ' '),
                    updatedAt = now,
                    createdAt = now,
                    isOfflineOnly = true
                )
                _ephemeralConversations.value = _ephemeralConversations.value + (id to virtualConv)
                if (opening.isNotBlank()) {
                    val openingMsg = MessageEntity(
                        id = nextEphemeralMsgId--,
                        conversationId = id,
                        role = MessageRole.ASSISTANT,
                        content = opening,
                        timestamp = now,
                        senderPersonaId = profile.id
                    )
                    _ephemeralMessages.value = _ephemeralMessages.value + (id to listOf(openingMsg))
                }
                id
            }
            _selectedConversationId.value = virtualId
            _targetScrollMessageId.value = null
            onCreated(virtualId)
            return
        }

        viewModelScope.launch {
            val isOfflineOnly = config.isOfflineNano &&
                config.offlineChatStorageMode == OfflineChatStorageMode.SEPARATE_OFFLINE
            val id = repository.createConversation(profile, isOfflineOnly = isOfflineOnly)
            _selectedConversationId.value = id
            _targetScrollMessageId.value = null
            pushConversationToCloudSoon(id)
            onCreated(id)
        }
    }

    fun openGroupCreator() {
        _editingGroupConversation.value = null
        _editingSharedGroup.value = null
        _isGroupEditorOpen.value = true
    }

    fun openGroupEditor(conversation: ConversationEntity) {
        _editingSharedGroup.value = null
        _editingGroupConversation.value = conversation
        _isGroupEditorOpen.value = true
    }

    fun openSharedGroupEditor(room: SharedChatRoom) {
        _editingGroupConversation.value = null
        _editingSharedGroup.value = room
        _isGroupEditorOpen.value = true
    }

    fun dismissGroupEditor() {
        _isGroupEditorOpen.value = false
        _editingGroupConversation.value = null
        _editingSharedGroup.value = null
    }

    fun openOrCreateFriendChat(
        friend: UserProfileModel,
        onOpened: (String) -> Unit = {}
    ) {
        val cfg = apiConfig.value
        val myName = cfg.userName.ifBlank { cfg.accountDisplayName }
        val myPhoto = cfg.userAvatarPath?.takeIf { it.isNotBlank() }
            ?: cfg.accountPhotoUrl.takeIf { it.isNotBlank() }
        viewModelScope.launch {
            val result = FirestoreSyncManager.openOrCreateDirectFriendChat(
                context = getApplication(),
                friend = friend,
                myName = myName,
                myPhotoUrl = myPhoto
            )
            result.onSuccess { chatId ->
                selectSharedChat(chatId)
                onOpened(chatId)
            }
        }
    }

    fun createMixedGroupConversation(
        title: String,
        friends: List<UserProfileModel>,
        aiParticipants: List<AiProfileEntity>,
        onRoomCreated: (Long) -> Unit = {},
        onSharedCreated: (String) -> Unit = {}
    ) {
        if (friends.isEmpty()) {
            createGroupConversation(title, aiParticipants, onRoomCreated)
            return
        }
        val cfg = apiConfig.value
        val myName = cfg.userName.ifBlank { cfg.accountDisplayName }
        val myPhoto = cfg.userAvatarPath?.takeIf { it.isNotBlank() }
            ?: cfg.accountPhotoUrl.takeIf { it.isNotBlank() }
        viewModelScope.launch {
            val result = FirestoreSyncManager.createSharedGroupChat(
                context = getApplication(),
                title = title,
                friends = friends,
                aiParticipants = aiParticipants,
                myName = myName,
                myPhotoUrl = myPhoto
            )
            _isGroupEditorOpen.value = false
            _editingGroupConversation.value = null
            _editingSharedGroup.value = null
            result.onSuccess { chatId ->
                selectSharedChat(chatId)
                onSharedCreated(chatId)
            }
        }
    }

    fun updateSharedGroupConversation(
        chatId: String,
        title: String,
        friends: List<UserProfileModel>,
        aiParticipants: List<AiProfileEntity>
    ) {
        val cfg = apiConfig.value
        val myName = cfg.userName.ifBlank { cfg.accountDisplayName }
        val myPhoto = cfg.userAvatarPath?.takeIf { it.isNotBlank() }
            ?: cfg.accountPhotoUrl.takeIf { it.isNotBlank() }
        viewModelScope.launch {
            FirestoreSyncManager.updateSharedGroupChat(
                context = getApplication(),
                chatId = chatId,
                title = title,
                friends = friends,
                aiParticipants = aiParticipants,
                myName = myName,
                myPhotoUrl = myPhoto
            )
            _isGroupEditorOpen.value = false
            _editingSharedGroup.value = null
        }
    }

    fun sendSharedMessage(chatId: String, text: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return
        val cfg = apiConfig.value
        val myName = cfg.userName.ifBlank { cfg.accountDisplayName }
        val myPhoto = cfg.userAvatarPath?.takeIf { it.isNotBlank() }
            ?: cfg.accountPhotoUrl.takeIf { it.isNotBlank() }
        viewModelScope.launch {
            FirestoreSyncManager.sendSharedUserMessage(
                context = getApplication(),
                chatId = chatId,
                content = trimmed,
                myName = myName,
                myPhotoUrl = myPhoto
            )
        }
    }

    fun triggerSharedGroupAiTurn(chatId: String, targetProfileId: String) {
        if (!apiConfig.value.isAiReady) {
            _pendingSharedGroupTurn.value = chatId to targetProfileId
            openApiKeySheet()
            return
        }
        launchSharedGroupAiTurn(chatId, targetProfileId)
    }

    private fun launchSharedGroupAiTurn(chatId: String, targetProfileId: String) {
        if (_sendingSharedChatIds.value.contains(chatId)) return
        val room = allSharedChats.value.firstOrNull { it.chatId == chatId } ?: return
        val localMap = aiProfiles.value.associateBy { it.id }
        val roomAis = room.aiParticipants.map { localMap[it.id] ?: it.toAiProfileEntity() }
        val targetProfile = roomAis.firstOrNull { it.id == targetProfileId } ?: return
        val humanNames = room.members.values.map { it.displayName.ifBlank { "Usuario" } }
        val history = activeSharedMessages.value

        viewModelScope.launch {
            _sendingSharedChatIds.value = _sendingSharedChatIds.value + chatId
            _sendingTargetPersonaBySharedChatId.value =
                _sendingTargetPersonaBySharedChatId.value + (chatId to targetProfileId)
            try {
                val replyResult = repository.generateSharedGroupAiTurn(
                    roomTitle = room.displayTitle(Firebase.auth.currentUser?.uid.orEmpty()),
                    targetProfile = targetProfile,
                    allAiParticipants = roomAis,
                    humanMemberNames = humanNames,
                    sharedHistory = history
                )
                replyResult.onSuccess { (reply, modelUsed) ->
                    FirestoreSyncManager.sendSharedAiMessage(
                        context = getApplication(),
                        chatId = chatId,
                        aiProfile = targetProfile,
                        content = reply,
                        modelUsed = modelUsed
                    )
                }
            } finally {
                _sendingSharedChatIds.value = _sendingSharedChatIds.value - chatId
                _sendingTargetPersonaBySharedChatId.value =
                    _sendingTargetPersonaBySharedChatId.value - chatId
            }
        }
    }

    fun editSharedMessage(chatId: String, messageId: String, newContent: String) {
        viewModelScope.launch {
            FirestoreSyncManager.editSharedMessage(getApplication(), chatId, messageId, newContent)
        }
    }

    fun deleteSharedMessage(chatId: String, messageId: String) {
        viewModelScope.launch {
            FirestoreSyncManager.deleteSharedMessage(getApplication(), chatId, messageId)
        }
    }

    fun deleteSharedChat(chatId: String) {
        viewModelScope.launch {
            if (_selectedSharedChatId.value == chatId) {
                _selectedSharedChatId.value = null
            }
            FirestoreSyncManager.deleteOrLeaveSharedChat(getApplication(), chatId)
        }
    }

    fun createGroupConversation(
        title: String,
        participants: List<AiProfileEntity>,
        onCreated: (Long) -> Unit = {}
    ) {
        if (participants.size < 2) return
        val config = apiConfig.value
        if (isDoNotSaveOffline(config)) {
            val id = nextEphemeralConvId--
            val now = System.currentTimeMillis()
            val cleanTitle = title.trim().ifBlank {
                participants.joinToString(", ") { it.displayName() }.take(42)
            }
            val namesSummary = participants.joinToString(" • ") { it.displayName() }
            val virtualConv = ConversationEntity(
                id = id,
                title = cleanTitle,
                personaId = participants.first().id,
                personaName = cleanTitle,
                personaTagline = namesSummary,
                lastMessagePreview = "Roleplay grupal • $namesSummary",
                updatedAt = now,
                createdAt = now,
                isGroup = true,
                participantIds = participants.joinToString(",") { it.id },
                isOfflineOnly = true
            )
            _ephemeralConversations.value = _ephemeralConversations.value + (id to virtualConv)
            _isGroupEditorOpen.value = false
            _editingGroupConversation.value = null
            _editingSharedGroup.value = null
            _selectedSharedChatId.value = null
            _selectedConversationId.value = id
            _targetScrollMessageId.value = null
            onCreated(id)
            return
        }

        viewModelScope.launch {
            val isOfflineOnly = config.isOfflineNano &&
                config.offlineChatStorageMode == OfflineChatStorageMode.SEPARATE_OFFLINE
            val id = repository.createGroupConversation(
                title = title,
                participants = participants,
                isOfflineOnly = isOfflineOnly
            )
            _isGroupEditorOpen.value = false
            _editingGroupConversation.value = null
            _editingSharedGroup.value = null
            _selectedSharedChatId.value = null
            _selectedConversationId.value = id
            _targetScrollMessageId.value = null
            pushConversationToCloudSoon(id)
            onCreated(id)
        }
    }

    fun updateGroupConversation(
        conversationId: Long,
        title: String,
        participants: List<AiProfileEntity>
    ) {
        if (participants.size < 2) return
        if (conversationId < 0L) {
            val existing = _ephemeralConversations.value[conversationId] ?: return
            val cleanTitle = title.trim().ifBlank {
                participants.joinToString(", ") { it.displayName() }.take(42)
            }
            val namesSummary = participants.joinToString(" • ") { it.displayName() }
            _ephemeralConversations.value = _ephemeralConversations.value + (
                conversationId to existing.copy(
                    title = cleanTitle,
                    personaId = participants.first().id,
                    personaName = cleanTitle,
                    personaTagline = namesSummary,
                    participantIds = participants.joinToString(",") { it.id }
                )
                )
            _isGroupEditorOpen.value = false
            _editingGroupConversation.value = null
            return
        }
        viewModelScope.launch {
            repository.updateGroupConversation(conversationId, title, participants)
            _isGroupEditorOpen.value = false
            _editingGroupConversation.value = null
            pushConversationToCloudSoon(conversationId)
        }
    }

    fun sendMessage(
        conversationId: Long,
        text: String,
        imagePath: String? = null,
        audioPath: String? = null,
        audioDurationMs: Long = 0L,
        audioWaveform: String = ""
    ) {
        val cleanText = text.trim()
        val cleanImage = imagePath?.takeIf { it.isNotBlank() }
        val cleanAudio = audioPath?.takeIf { it.isNotBlank() }
        if (cleanText.isBlank() && cleanImage == null && cleanAudio == null) return

        onUserSessionActive()

        val isGroup = (_ephemeralConversations.value[conversationId]
            ?: conversations.value.firstOrNull { it.id == conversationId })?.isGroup == true
        if (!isGroup && !apiConfig.value.isAiReady) {
            _pendingMessageToSend.value = PendingChatMessage(
                conversationId = conversationId,
                text = cleanText,
                imagePath = cleanImage,
                audioPath = cleanAudio,
                audioDurationMs = audioDurationMs,
                audioWaveform = audioWaveform
            )
            openApiKeySheet()
            return
        }

        launchSend(conversationId, cleanText, cleanImage, cleanAudio, audioDurationMs, audioWaveform)
    }

    private fun launchSend(
        conversationId: Long,
        text: String,
        imagePath: String? = null,
        audioPath: String? = null,
        audioDurationMs: Long = 0L,
        audioWaveform: String = ""
    ) {
        if (_sendingConversationIds.value.contains(conversationId)) return
        val useEphemeral = conversationId < 0L || isDoNotSaveOffline()
        if (useEphemeral) {
            launchEphemeralSend(conversationId, text, imagePath, audioPath, audioDurationMs, audioWaveform)
            return
        }
        viewModelScope.launch {
            _sendingConversationIds.value = _sendingConversationIds.value + conversationId
            try {
                val res = repository.sendMessage(
                    conversationId = conversationId,
                    rawText = text,
                    imagePath = imagePath,
                    audioPath = audioPath,
                    audioDurationMs = audioDurationMs,
                    audioWaveform = audioWaveform
                )
                if (res.isSuccess) {
                    val conv = repository.getConversationOnce(conversationId)
                    if (conv != null && !conv.isGroup && !conv.isOfflineOnly) {
                        launch {
                            repository.syncTodayAiDiaryPage(
                                personaId = conv.personaId,
                                forceEdit = false,
                                isBackgroundAuto = true
                            )
                        }
                    }
                }
            } finally {
                _sendingConversationIds.value = _sendingConversationIds.value - conversationId
                pushConversationToCloudSoon(conversationId)
            }
        }
    }

    private fun launchEphemeralSend(
        conversationId: Long,
        text: String,
        imagePath: String? = null,
        audioPath: String? = null,
        audioDurationMs: Long = 0L,
        audioWaveform: String = ""
    ) {
        viewModelScope.launch {
            _sendingConversationIds.value = _sendingConversationIds.value + conversationId
            try {
                val conv = _ephemeralConversations.value[conversationId]
                    ?: repository.getConversationOnce(conversationId)
                    ?: return@launch
                val now = System.currentTimeMillis()
                val userMsg = MessageEntity(
                    id = nextEphemeralMsgId--,
                    conversationId = conversationId,
                    role = MessageRole.USER,
                    content = text,
                    timestamp = now,
                    imagePath = imagePath,
                    audioPath = audioPath,
                    audioDurationMs = audioDurationMs.coerceAtLeast(0L),
                    audioWaveform = audioWaveform
                )
                val currentEph = _ephemeralMessages.value[conversationId].orEmpty() + userMsg
                _ephemeralMessages.value = _ephemeralMessages.value + (conversationId to currentEph)

                if (conversationId < 0L) {
                    val previewSnippet = when {
                        !audioPath.isNullOrBlank() && text.isBlank() ->
                            "🎤 Mensaje de voz (${formatVoiceDuration(audioDurationMs)})"
                        !audioPath.isNullOrBlank() -> "🎤 ${text.replace('\n', ' ')}"
                        !imagePath.isNullOrBlank() && text.isBlank() -> "📷 Imagen"
                        !imagePath.isNullOrBlank() -> "📷 ${text.replace('\n', ' ')}"
                        else -> text.replace('\n', ' ')
                    }
                    val updatedTitle = if (!conv.isGroup && !conv.isVisualNovel) {
                        conv.personaName.ifBlank { conv.title }
                    } else {
                        conv.title
                    }
                    _ephemeralConversations.value = _ephemeralConversations.value + (
                        conversationId to conv.copy(
                            title = updatedTitle,
                            lastMessagePreview = "Tú: $previewSnippet",
                            updatedAt = now
                        )
                        )
                }

                if (conv.isGroup) return@launch

                val roomHistory = if (conversationId > 0L) {
                    repository.getMessagesOnce(conversationId)
                } else {
                    emptyList()
                }
                val fullHistory = roomHistory + currentEph
                val replyResult = repository.generateEphemeralSingleReply(
                    personaId = conv.personaId,
                    history = fullHistory
                )
                replyResult.fold(
                    onSuccess = { (reply, modelUsed) ->
                        val replyTime = System.currentTimeMillis()
                        val aiMsg = MessageEntity(
                            id = nextEphemeralMsgId--,
                            conversationId = conversationId,
                            role = MessageRole.ASSISTANT,
                            content = reply,
                            timestamp = replyTime,
                            modelUsed = modelUsed,
                            senderPersonaId = conv.personaId
                        )
                        val latestEph = _ephemeralMessages.value[conversationId].orEmpty() + aiMsg
                        _ephemeralMessages.value = _ephemeralMessages.value + (conversationId to latestEph)
                        if (conversationId < 0L) {
                            _ephemeralConversations.value[conversationId]?.let { latestConv ->
                                _ephemeralConversations.value = _ephemeralConversations.value + (
                                    conversationId to latestConv.copy(
                                        lastMessagePreview = reply.replace('\n', ' '),
                                        updatedAt = replyTime
                                    )
                                    )
                            }
                        }
                    },
                    onFailure = { error ->
                        val errMsg = MessageEntity(
                            id = nextEphemeralMsgId--,
                            conversationId = conversationId,
                            role = MessageRole.ERROR,
                            content = error.message ?: "No se pudo obtener respuesta.",
                            timestamp = System.currentTimeMillis()
                        )
                        val latestEph = _ephemeralMessages.value[conversationId].orEmpty() + errMsg
                        _ephemeralMessages.value = _ephemeralMessages.value + (conversationId to latestEph)
                    }
                )
            } finally {
                _sendingConversationIds.value = _sendingConversationIds.value - conversationId
            }
        }
    }

    fun triggerGroupAiTurn(conversationId: Long, targetProfileId: String) {
        if (!apiConfig.value.isAiReady) {
            _pendingGroupTurn.value = conversationId to targetProfileId
            openApiKeySheet()
            return
        }
        launchGroupAiTurn(conversationId, targetProfileId)
    }

    private fun launchGroupAiTurn(conversationId: Long, targetProfileId: String) {
        if (_sendingConversationIds.value.contains(conversationId)) return
        if (conversationId < 0L || isDoNotSaveOffline()) {
            launchEphemeralGroupAiTurn(conversationId, targetProfileId)
            return
        }
        viewModelScope.launch {
            _sendingConversationIds.value = _sendingConversationIds.value + conversationId
            _sendingTargetPersonaByConvId.value =
                _sendingTargetPersonaByConvId.value + (conversationId to targetProfileId)
            try {
                val res = repository.generateGroupAiTurn(conversationId, targetProfileId)
                if (res.isSuccess) {
                    val conv = repository.getConversationOnce(conversationId)
                    if (conv != null && !conv.isOfflineOnly) {
                        launch {
                            repository.syncTodayAiDiaryPage(
                                personaId = targetProfileId,
                                forceEdit = false,
                                isBackgroundAuto = true
                            )
                        }
                    }
                }
            } finally {
                _sendingConversationIds.value = _sendingConversationIds.value - conversationId
                _sendingTargetPersonaByConvId.value =
                    _sendingTargetPersonaByConvId.value - conversationId
                pushConversationToCloudSoon(conversationId)
            }
        }
    }

    private fun launchEphemeralGroupAiTurn(conversationId: Long, targetProfileId: String) {
        viewModelScope.launch {
            _sendingConversationIds.value = _sendingConversationIds.value + conversationId
            _sendingTargetPersonaByConvId.value =
                _sendingTargetPersonaByConvId.value + (conversationId to targetProfileId)
            try {
                val conv = _ephemeralConversations.value[conversationId]
                    ?: repository.getConversationOnce(conversationId)
                    ?: return@launch
                if (!conv.isGroup) return@launch
                val roomHistory = if (conversationId > 0L) {
                    repository.getMessagesOnce(conversationId)
                } else {
                    emptyList()
                }
                val combinedHistory = roomHistory + _ephemeralMessages.value[conversationId].orEmpty()
                val replyResult = repository.generateEphemeralGroupReply(
                    conversation = conv,
                    targetProfileId = targetProfileId,
                    rawHistory = combinedHistory
                )
                replyResult.fold(
                    onSuccess = { (reply, modelUsed) ->
                        val replyTime = System.currentTimeMillis()
                        val aiMsg = MessageEntity(
                            id = nextEphemeralMsgId--,
                            conversationId = conversationId,
                            role = MessageRole.ASSISTANT,
                            content = reply,
                            timestamp = replyTime,
                            modelUsed = modelUsed,
                            senderPersonaId = targetProfileId
                        )
                        val latestEph = _ephemeralMessages.value[conversationId].orEmpty() + aiMsg
                        _ephemeralMessages.value = _ephemeralMessages.value + (conversationId to latestEph)
                        if (conversationId < 0L) {
                            val speakerName = repository.getProfileOrDefault(targetProfileId).displayName()
                            _ephemeralConversations.value[conversationId]?.let { latestConv ->
                                _ephemeralConversations.value = _ephemeralConversations.value + (
                                    conversationId to latestConv.copy(
                                        lastMessagePreview = "$speakerName: ${reply.replace('\n', ' ')}",
                                        updatedAt = replyTime
                                    )
                                    )
                            }
                        }
                    },
                    onFailure = { error ->
                        val errMsg = MessageEntity(
                            id = nextEphemeralMsgId--,
                            conversationId = conversationId,
                            role = MessageRole.ERROR,
                            content = error.message ?: "No se pudo obtener respuesta.",
                            timestamp = System.currentTimeMillis(),
                            senderPersonaId = targetProfileId
                        )
                        val latestEph = _ephemeralMessages.value[conversationId].orEmpty() + errMsg
                        _ephemeralMessages.value = _ephemeralMessages.value + (conversationId to latestEph)
                    }
                )
            } finally {
                _sendingConversationIds.value = _sendingConversationIds.value - conversationId
                _sendingTargetPersonaByConvId.value =
                    _sendingTargetPersonaByConvId.value - conversationId
            }
        }
    }

    fun retryLastTurn(conversationId: Long) {
        if (!apiConfig.value.isAiReady) {
            openApiKeySheet()
            return
        }
        if (_sendingConversationIds.value.contains(conversationId)) return
        if (conversationId < 0L || isDoNotSaveOffline()) {
            retryEphemeralLastTurn(conversationId)
            return
        }
        viewModelScope.launch {
            _sendingConversationIds.value = _sendingConversationIds.value + conversationId
            try {
                repository.retryLastTurn(conversationId)
            } finally {
                _sendingConversationIds.value = _sendingConversationIds.value - conversationId
                pushConversationToCloudSoon(conversationId)
            }
        }
    }

    private fun retryEphemeralLastTurn(conversationId: Long) {
        val currentEph = _ephemeralMessages.value[conversationId].orEmpty()
        val last = currentEph.lastOrNull() ?: return
        val failedTargetId = last.senderPersonaId
        if (last.role == MessageRole.ERROR) {
            _ephemeralMessages.value = _ephemeralMessages.value + (
                conversationId to currentEph.dropLast(1)
                )
        }
        val conv = _ephemeralConversations.value[conversationId]
            ?: conversations.value.firstOrNull { it.id == conversationId }
            ?: return
        if (conv.isGroup) {
            val targetId = failedTargetId ?: conv.parsedParticipantIds().firstOrNull() ?: return
            launchEphemeralGroupAiTurn(conversationId, targetId)
            return
        }
        viewModelScope.launch {
            _sendingConversationIds.value = _sendingConversationIds.value + conversationId
            try {
                val roomHistory = if (conversationId > 0L) {
                    repository.getMessagesOnce(conversationId)
                } else {
                    emptyList()
                }
                val combined = roomHistory + _ephemeralMessages.value[conversationId].orEmpty()
                if (combined.none { it.role == MessageRole.USER }) return@launch
                val replyResult = repository.generateEphemeralSingleReply(conv.personaId, combined)
                replyResult.fold(
                    onSuccess = { (reply, modelUsed) ->
                        val aiMsg = MessageEntity(
                            id = nextEphemeralMsgId--,
                            conversationId = conversationId,
                            role = MessageRole.ASSISTANT,
                            content = reply,
                            timestamp = System.currentTimeMillis(),
                            modelUsed = modelUsed,
                            senderPersonaId = conv.personaId
                        )
                        val latestEph = _ephemeralMessages.value[conversationId].orEmpty() + aiMsg
                        _ephemeralMessages.value = _ephemeralMessages.value + (conversationId to latestEph)
                    },
                    onFailure = { error ->
                        val errMsg = MessageEntity(
                            id = nextEphemeralMsgId--,
                            conversationId = conversationId,
                            role = MessageRole.ERROR,
                            content = error.message ?: "No se pudo obtener respuesta.",
                            timestamp = System.currentTimeMillis()
                        )
                        val latestEph = _ephemeralMessages.value[conversationId].orEmpty() + errMsg
                        _ephemeralMessages.value = _ephemeralMessages.value + (conversationId to latestEph)
                    }
                )
            } finally {
                _sendingConversationIds.value = _sendingConversationIds.value - conversationId
            }
        }
    }

    fun editMessage(messageId: Long, conversationId: Long, newContent: String) {
        if (messageId < 0L || conversationId < 0L) {
            val clean = newContent.trim()
            if (clean.isBlank()) return
            val list = _ephemeralMessages.value[conversationId].orEmpty().map { msg ->
                if (msg.id == messageId) msg.copy(content = clean, isEdited = true) else msg
            }
            _ephemeralMessages.value = _ephemeralMessages.value + (conversationId to list)
            return
        }
        viewModelScope.launch {
            repository.editMessage(messageId, conversationId, newContent)
            pushConversationToCloudSoon(conversationId)
        }
    }

    fun rewindConversationToMessage(conversationId: Long, messageId: Long) {
        if (messageId < 0L || conversationId < 0L) {
            val list = _ephemeralMessages.value[conversationId].orEmpty()
            val idx = list.indexOfFirst { it.id == messageId }
            if (idx >= 0) {
                val removed = list.drop(idx + 1)
                removed.forEach { msg ->
                    if (!msg.audioPath.isNullOrBlank()) {
                        viewModelScope.launch { AvatarStorage.deleteChatAudioIfOwned(msg.audioPath) }
                    }
                }
                _ephemeralMessages.value = _ephemeralMessages.value + (
                    conversationId to list.take(idx + 1)
                    )
            }
            return
        }
        viewModelScope.launch {
            _ephemeralMessages.value = _ephemeralMessages.value - conversationId
            repository.rewindConversationToMessage(conversationId, messageId)
            pushConversationToCloudSoon(conversationId)
        }
    }

    fun deleteSingleMessage(messageId: Long, conversationId: Long) {
        if (messageId < 0L || conversationId < 0L) {
            val existing = _ephemeralMessages.value[conversationId].orEmpty()
            val target = existing.firstOrNull { it.id == messageId }
            if (target != null && !target.audioPath.isNullOrBlank()) {
                viewModelScope.launch { AvatarStorage.deleteChatAudioIfOwned(target.audioPath) }
            }
            val list = existing.filterNot { it.id == messageId }
            _ephemeralMessages.value = _ephemeralMessages.value + (conversationId to list)
            return
        }
        viewModelScope.launch {
            repository.deleteSingleMessage(messageId, conversationId)
            pushConversationToCloudSoon(conversationId)
        }
    }

    fun clearConversation(conversationId: Long) {
        if (conversationId < 0L || isDoNotSaveOffline()) {
            discardEphemeralSession(conversationId)
            return
        }
        viewModelScope.launch {
            repository.clearConversationMessages(conversationId)
            pushConversationToCloudSoon(conversationId)
        }
    }

    fun discardEphemeralSession(conversationId: Long) {
        _ephemeralMessages.value[conversationId].orEmpty().forEach { msg ->
            if (!msg.audioPath.isNullOrBlank()) {
                viewModelScope.launch { AvatarStorage.deleteChatAudioIfOwned(msg.audioPath) }
            }
        }
        if (conversationId < 0L) {
            val conv = _ephemeralConversations.value[conversationId]
            val profile = conv?.let { aiProfiles.value.firstOrNull { p -> p.id == it.personaId } }
            val opening = profile?.openingPrompt?.trim().orEmpty()
            if (conv != null && !conv.isGroup && !conv.isVisualNovel && opening.isNotBlank()) {
                val now = System.currentTimeMillis()
                _ephemeralMessages.value = _ephemeralMessages.value + (
                    conversationId to listOf(
                        MessageEntity(
                            id = nextEphemeralMsgId--,
                            conversationId = conversationId,
                            role = MessageRole.ASSISTANT,
                            content = opening,
                            timestamp = now,
                            senderPersonaId = conv.personaId
                        )
                    )
                    )
            } else {
                _ephemeralMessages.value = _ephemeralMessages.value - conversationId
            }
        } else {
            _ephemeralMessages.value = _ephemeralMessages.value - conversationId
        }
    }

    fun deleteConversation(conversationId: Long) {
        if (conversationId < 0L) {
            _ephemeralMessages.value[conversationId].orEmpty().forEach { msg ->
                if (!msg.audioPath.isNullOrBlank()) {
                    viewModelScope.launch { AvatarStorage.deleteChatAudioIfOwned(msg.audioPath) }
                }
            }
            if (_selectedConversationId.value == conversationId) {
                _selectedConversationId.value = null
            }
            _ephemeralConversations.value = _ephemeralConversations.value - conversationId
            _ephemeralMessages.value = _ephemeralMessages.value - conversationId
            return
        }
        viewModelScope.launch {
            dirtyFastSyncConvIds.remove(conversationId)
            val existingConv = repository.getConversationOnce(conversationId)
            if (_selectedConversationId.value == conversationId) {
                _selectedConversationId.value = null
            }
            _ephemeralMessages.value = _ephemeralMessages.value - conversationId
            repository.deleteConversation(conversationId)
            if (existingConv != null && Firebase.auth.currentUser != null) {
                CloudBackupManager.deleteConversationFromCloud(getApplication(), existingConv)
            }
        }
    }

    fun openAiEditor(profile: AiProfileEntity? = null) {
        _editingAiProfile.value = profile
        _isAiEditorOpen.value = true
    }

    fun dismissAiEditor() {
        _isAiEditorOpen.value = false
        _editingAiProfile.value = null
    }

    fun saveAiEditorDraft(draft: com.example.data.local.AiProfileDraft) {
        _aiEditorDrafts.value = _aiEditorDrafts.value + (draft.draftKey to draft)
        viewModelScope.launch {
            configStore.saveAiEditorDraft(draft)
        }
    }

    fun clearAiEditorDraft(draftKey: String) {
        if (_aiEditorDrafts.value.containsKey(draftKey)) {
            _aiEditorDrafts.value = _aiEditorDrafts.value - draftKey
        }
        viewModelScope.launch {
            configStore.clearAiEditorDraft(draftKey)
        }
    }

    suspend fun importPickedAvatar(uri: Uri): String? =
        AvatarStorage.copyPickedAvatarToInternal(getApplication(), uri)

    suspend fun importPickedChatImage(uri: Uri): String? =
        AvatarStorage.copyPickedChatImageToInternal(getApplication(), uri)

    suspend fun importPickedChatWallpaper(uri: Uri): String? =
        AvatarStorage.copyPickedChatWallpaperToInternal(getApplication(), uri)

    fun saveAiNicknames(nicknames: Map<String, String>) {
        viewModelScope.launch {
            repository.updateAiNicknames(nicknames)
            val profilesById = aiProfiles.value.associateBy { it.id }
            val updatedEph = _ephemeralConversations.value.mapValues { (_, conv) ->
                if (conv.isGroup) {
                    conv
                } else {
                    val rawNick = nicknames[conv.personaId]?.trim()
                    val baseProfile = profilesById[conv.personaId]
                    if (rawNick != null && baseProfile != null) {
                        val newDisplay = rawNick.ifBlank { baseProfile.name }
                        val newTitle = if (conv.title == conv.personaName || conv.title == baseProfile.name) {
                            newDisplay
                        } else {
                            conv.title
                        }
                        conv.copy(title = newTitle, personaName = newDisplay)
                    } else {
                        conv
                    }
                }
            }
            _ephemeralConversations.value = updatedEph
        }
    }

    suspend fun sophisticateOpeningIntro(
        aiName: String,
        personality: String,
        behaviors: String,
        draftIntro: String
    ): Result<String> = repository.sophisticateOpeningIntro(
        aiName = aiName,
        personality = personality,
        behaviors = behaviors,
        draftIntro = draftIntro
    )

    data class PendingMacroDraft(
        val title: String,
        val targetPackage: String,
        val targetAppName: String,
        val triggerContext: String,
        val cooldownMinutes: Int,
        val isEnabled: Boolean,
        val category: String = MacroCategory.GENERAL,
        val allowReply: Boolean = true,
        val maxReplyTurns: Int = 1
    )

    fun saveAiProfile(
        existingId: String?,
        name: String,
        tagline: String,
        appearance: String,
        personality: String,
        behaviorInstructions: String,
        responseStyle: String,
        avatarType: String,
        avatarPath: String?,
        openingPrompt: String,
        voiceMode: String = VoiceConfigMode.BANK,
        voicePresetId: String = "sweet_soft",
        voicePrompt: String = "",
        pendingMacros: List<PendingMacroDraft> = emptyList(),
        startChatIfNew: Boolean = false,
        onChatCreated: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            val saved = repository.saveAiProfile(
                existingId = existingId,
                name = name,
                tagline = tagline,
                appearance = appearance,
                personality = personality,
                behaviorInstructions = behaviorInstructions,
                responseStyle = responseStyle,
                avatarType = avatarType,
                avatarPath = avatarPath,
                openingPrompt = openingPrompt,
                voiceMode = voiceMode,
                voicePresetId = voicePresetId,
                voicePrompt = voicePrompt
            )
            _activeCallState.value?.let { call ->
                if (call.profile.id == saved.id) {
                    _activeCallState.value = call.copy(profile = saved)
                }
            }
            pendingMacros.forEach { draft ->
                repository.saveMacro(
                    existingId = null,
                    personaId = saved.id,
                    title = draft.title,
                    targetPackage = draft.targetPackage,
                    targetAppName = draft.targetAppName,
                    triggerContext = draft.triggerContext,
                    cooldownMinutes = draft.cooldownMinutes,
                    isEnabled = draft.isEnabled,
                    isGlobal = false,
                    category = draft.category,
                    allowReply = draft.allowReply,
                    maxReplyTurns = draft.maxReplyTurns
                )
            }
            clearAiEditorDraft(com.example.data.local.AiProfileDraft.keyFor(existingId))
            _isAiEditorOpen.value = false
            _editingAiProfile.value = null
            if (existingId == null && startChatIfNew) {
                val convId = repository.createConversation(saved)
                _selectedConversationId.value = convId
                pushConversationToCloudSoon(convId)
                onChatCreated(convId)
            }
        }
    }

    fun deleteAiProfile(profileId: String) {
        viewModelScope.launch {
            val singleConvs = database.chatDao().getSingleConversationsOnce()
                .filter { it.personaId == profileId }
            val currentConv = activeConversation.value
            if (currentConv != null && !currentConv.isGroup && currentConv.personaId == profileId) {
                _selectedConversationId.value = null
            }
            val removedEphemeralIds = _ephemeralConversations.value
                .filterValues { !it.isGroup && it.personaId == profileId }
                .keys
            if (removedEphemeralIds.isNotEmpty()) {
                _ephemeralConversations.value = _ephemeralConversations.value - removedEphemeralIds
                _ephemeralMessages.value = _ephemeralMessages.value - removedEphemeralIds
            }
            repository.deleteAiProfile(profileId)
            if (restoredCloudUid != null) {
                CloudBackupManager.deleteAiProfileFromCloud(getApplication(), profileId)
                singleConvs.forEach { conv ->
                    CloudBackupManager.deleteConversationFromCloud(getApplication(), conv)
                }
            }
            clearAiEditorDraft(com.example.data.local.AiProfileDraft.keyFor(profileId))
            _isAiEditorOpen.value = false
            _editingAiProfile.value = null
        }
    }

    fun deleteCustomAiProfile(profileId: String) {
        deleteAiProfile(profileId)
    }

    fun openApiKeySheet() {
        _connectionTestState.value = ConnectionTestState.Idle
        _showApiKeySheet.value = true
    }

    fun dismissApiKeySheet() {
        _showApiKeySheet.value = false
        _connectionTestState.value = ConnectionTestState.Idle
        _pendingMessageToSend.value = null
        _pendingGroupTurn.value = null
        _pendingSharedGroupTurn.value = null
        _pendingCallAfterApiKey.value = null
        _pendingNovelChoice.value = null
        _pendingNovelOpeningConvId.value = null
    }

    fun saveApiConfig(
        apiKey: String,
        provider: AiProvider,
        model: String,
        customBaseUrl: String
    ) {
        viewModelScope.launch {
            repository.saveApiConfig(apiKey, provider, model, customBaseUrl)
            _showApiKeySheet.value = false
            _connectionTestState.value = ConnectionTestState.Idle
            val pending = _pendingMessageToSend.value
            val pendingGroup = _pendingGroupTurn.value
            val pendingShared = _pendingSharedGroupTurn.value
            val pendingCall = _pendingCallAfterApiKey.value
            val pendingNovelChoice = _pendingNovelChoice.value
            val pendingNovelOpening = _pendingNovelOpeningConvId.value
            _pendingMessageToSend.value = null
            _pendingGroupTurn.value = null
            _pendingSharedGroupTurn.value = null
            _pendingCallAfterApiKey.value = null
            _pendingNovelChoice.value = null
            _pendingNovelOpeningConvId.value = null
            val ready = provider == AiProvider.GEMINI_NANO || apiKey.isNotBlank()
            if (pending != null && ready) {
                launchSend(
                    conversationId = pending.conversationId,
                    text = pending.text,
                    imagePath = pending.imagePath,
                    audioPath = pending.audioPath,
                    audioDurationMs = pending.audioDurationMs,
                    audioWaveform = pending.audioWaveform
                )
            } else if (pendingGroup != null && ready) {
                launchGroupAiTurn(pendingGroup.first, pendingGroup.second)
            } else if (pendingShared != null && ready) {
                launchSharedGroupAiTurn(pendingShared.first, pendingShared.second)
            } else if (pendingCall != null && ready) {
                launchCallSession(pendingCall.first, pendingCall.second)
            } else if (pendingNovelChoice != null && ready) {
                launchVisualNovelChoice(pendingNovelChoice.first, pendingNovelChoice.second)
            } else if (pendingNovelOpening != null && ready) {
                launchVisualNovelOpening(pendingNovelOpening)
            }
        }
    }

    fun clearApiKey() {
        viewModelScope.launch {
            repository.clearApiKey()
            _connectionTestState.value = ConnectionTestState.Idle
        }
    }

    fun openThemeSheet() {
        _showThemeSheet.value = true
    }

    fun dismissThemeSheet() {
        _showThemeSheet.value = false
    }

    private val _showUserProfileScreen = MutableStateFlow(false)
    val showUserProfileScreen: StateFlow<Boolean> = _showUserProfileScreen.asStateFlow()

    fun openUserProfileScreen() {
        _showUserProfileScreen.value = true
    }

    fun dismissUserProfileScreen() {
        _showUserProfileScreen.value = false
    }

    fun openUserProfileSheet() {
        _showUserProfileSheet.value = true
    }

    fun dismissUserProfileSheet() {
        _showUserProfileSheet.value = false
    }

    fun setDeveloperMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.setDeveloperMode(enabled)
            val config = repository.apiConfigFlow.first()
            FirestoreSyncManager.syncDeveloperBadge(
                context = getApplication(),
                isDeveloper = enabled,
                fallbackDisplayName = config.userName
            )
            if (enabled) {
                _mostUsedAiInfo.value = repository.resolveMostUsedAi()
            }
        }
    }

    fun setForceJustAiOnLaunch(enabled: Boolean) {
        viewModelScope.launch {
            repository.setForceJustAiOnLaunch(enabled)
        }
    }

    fun setJustCharacterEventEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setJustCharacterEventEnabled(enabled)
        }
    }

    fun refreshMostUsedAiInfo() {
        viewModelScope.launch {
            _mostUsedAiInfo.value = repository.resolveMostUsedAi()
        }
    }

    fun triggerJustAiEasterEggManually() {
        viewModelScope.launch {
            val resolved = repository.resolveMostUsedAi()
            _mostUsedAiInfo.value = resolved
            val preview = repository.buildJustAiPreviewData(resolved.personaId)
            _justAiEasterEgg.value = JustAiEasterEggState(
                aiName = preview.profile.displayName(),
                avatarType = preview.profile.avatarType,
                avatarPath = preview.profile.avatarPath,
                isManual = true,
                otherAiNames = preview.otherAiNames
            )
        }
    }

    fun triggerFullJustAiTakeoverForDev(personaId: String? = null) {
        viewModelScope.launch {
            val targetId = personaId ?: repository.resolveMostUsedAi().personaId
            repository.executeJustAiTakeover(targetId, isDeveloperTest = true)
            _mostUsedAiInfo.value = repository.resolveMostUsedAi()
        }
    }

    fun resetJustCharacterTakeoverForDev() {
        viewModelScope.launch {
            repository.resetJustCharacterTakeoverTriggered()
        }
    }

    fun dismissJustAiEasterEgg() {
        _justAiEasterEgg.value = null
    }

    fun triggerJustCharacterTwoEasterEggManually() {
        viewModelScope.launch {
            val resolvedSecond = repository.resolveSecondMostUsedAi()
            val preview = repository.buildJustAiPreviewData(resolvedSecond.personaId)
            _justCharacterTwoEasterEgg.value = JustAiEasterEggState(
                aiName = preview.profile.displayName(),
                avatarType = preview.profile.avatarType,
                avatarPath = preview.profile.avatarPath,
                isManual = true,
                otherAiNames = preview.otherAiNames
            )
        }
    }

    fun dismissJustCharacterTwoEasterEgg() {
        _justCharacterTwoEasterEgg.value = null
    }

    fun triggerStayInCharacterEasterEggManually() {
        _stayInCharacterEasterEgg.value = StayInCharacterEasterEggState(
            isManual = true,
            triggerId = System.nanoTime()
        )
    }

    fun dismissStayInCharacterEasterEgg() {
        _stayInCharacterEasterEgg.value = null
    }

    fun saveUserProfile(
        name: String,
        username: String,
        avatarPath: String?,
        bannerPath: String?,
        aboutForAi: String,
        onResult: (com.example.data.preferences.UserProfileSaveResult) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.saveUserProfile(name, username, avatarPath, bannerPath, aboutForAi)
            val updatedConfig = repository.apiConfigFlow.first()
            val uid = Firebase.auth.currentUser?.uid
            if (uid != null && restoredCloudUid == uid) {
                FirestoreSyncManager.syncUserData(
                    context = getApplication(),
                    profileName = name,
                    username = updatedConfig.userUsername,
                    avatarPath = avatarPath,
                    bannerPath = bannerPath,
                    aboutForAi = aboutForAi,
                    isDeveloper = updatedConfig.isDeveloperMode,
                    unlockedAchievements = updatedConfig.unlockedAchievements
                )
                scheduleCloudBackup(delayMs = 300L)
            }
            _showUserProfileSheet.value = false
            onResult(result)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun setThemePalette(palette: AppThemePalette) {
        viewModelScope.launch {
            repository.setThemePalette(palette)
        }
    }

    fun setBubbleShapeStyle(style: BubbleShapeStyle) {
        viewModelScope.launch {
            repository.setBubbleShapeStyle(style)
        }
    }

    fun setChatBackgroundStyle(style: ChatBackgroundStyle) {
        viewModelScope.launch {
            repository.setChatBackgroundStyle(style)
        }
    }

    fun setChatWallpaperPath(path: String?) {
        viewModelScope.launch {
            repository.setChatWallpaperPath(path)
        }
    }

    fun setChatWallpaperOpacity(opacity: Float) {
        viewModelScope.launch {
            repository.setChatWallpaperOpacity(opacity)
        }
    }

    fun setChatWallpaperDim(dim: Float) {
        viewModelScope.launch {
            repository.setChatWallpaperDim(dim)
        }
    }

    fun setChatWallpaperBlurDp(blurDp: Float) {
        viewModelScope.launch {
            repository.setChatWallpaperBlurDp(blurDp)
        }
    }

    fun setChatWallpaperScaleMode(mode: ChatWallpaperScaleMode) {
        viewModelScope.launch {
            repository.setChatWallpaperScaleMode(mode)
        }
    }

    fun setChatBubbleOpacity(opacity: Float) {
        viewModelScope.launch {
            repository.setChatBubbleOpacity(opacity)
        }
    }

    fun setChatTextScale(scale: Float) {
        viewModelScope.launch {
            repository.setChatTextScale(scale)
        }
    }

    fun setCustomOutgoingBubbleColor(argb: Long?) {
        viewModelScope.launch {
            repository.setCustomOutgoingBubbleColor(argb)
        }
    }

    fun setCustomIncomingBubbleColor(argb: Long?) {
        viewModelScope.launch {
            repository.setCustomIncomingBubbleColor(argb)
        }
    }

    fun resetAdvancedChatTheme() {
        viewModelScope.launch {
            repository.resetAdvancedChatTheme()
        }
    }

    fun testConnection(
        apiKey: String,
        provider: AiProvider,
        model: String,
        customBaseUrl: String
    ) {
        viewModelScope.launch {
            _connectionTestState.value = ConnectionTestState.Testing
            val testConfig = ApiConfig(
                apiKey = apiKey.trim(),
                provider = provider,
                model = model.trim().ifBlank { provider.defaultModel },
                customBaseUrl = customBaseUrl.trim().ifBlank { "https://api.openai.com/v1" }
            )
            val result = repository.testConnection(testConfig)
            _connectionTestState.value = result.fold(
                onSuccess = { ConnectionTestState.Success(it) },
                onFailure = {
                    ConnectionTestState.Error(it.message ?: "Error al verificar la clave.")
                }
            )
        }
    }

    fun openMacroPermissionsDialog() {
        _showMacroPermissionsDialog.value = true
    }

    fun dismissMacroPermissionsDialog(markOnboardingShown: Boolean = true) {
        _showMacroPermissionsDialog.value = false
        if (markOnboardingShown) {
            viewModelScope.launch {
                repository.setMacroOnboardingShown(true)
            }
        }
    }

    fun markBetaWelcomeShown() {
        viewModelScope.launch {
            repository.setBetaWelcomeShown(true)
        }
    }

    fun openAppTutorial() {
        _showAppTutorial.value = true
    }

    fun dismissAppTutorial(markShown: Boolean = true) {
        _showAppTutorial.value = false
        if (markShown) {
            viewModelScope.launch {
                repository.setAppTutorialShown(true)
            }
        }
    }

    fun syncMacroMonitorService() {
        val enabledCount = allMacros.value.count { it.isEnabled }
        MacroMonitorService.syncMonitorState(getApplication(), enabledCount)
    }

    fun saveMacro(
        existingId: Long?,
        personaId: String?,
        title: String,
        targetPackage: String,
        targetAppName: String,
        triggerContext: String,
        cooldownMinutes: Int,
        isEnabled: Boolean = true,
        isGlobal: Boolean = personaId.isNullOrBlank(),
        category: String = MacroCategory.GENERAL,
        assignedPersonaIds: List<String> = emptyList(),
        allowReply: Boolean = true,
        maxReplyTurns: Int = 1
    ) {
        viewModelScope.launch {
            repository.saveMacro(
                existingId = existingId,
                personaId = personaId,
                title = title,
                targetPackage = targetPackage,
                targetAppName = targetAppName,
                triggerContext = triggerContext,
                cooldownMinutes = cooldownMinutes,
                isEnabled = isEnabled,
                isGlobal = isGlobal,
                category = category,
                assignedPersonaIds = assignedPersonaIds,
                allowReply = allowReply,
                maxReplyTurns = maxReplyTurns
            )
        }
    }

    fun setMacroEnabled(macroId: Long, enabled: Boolean) {
        viewModelScope.launch {
            repository.setMacroEnabled(macroId, enabled)
        }
    }

    fun moveMacroToCategory(macroId: Long, category: String) {
        viewModelScope.launch {
            repository.moveMacroToCategory(macroId, category)
        }
    }

    fun updateGlobalMacroAssignments(macroId: Long, targetPersonaIds: List<String>) {
        viewModelScope.launch {
            repository.updateGlobalMacroAssignments(macroId, targetPersonaIds)
        }
    }

    fun toggleGlobalMacroPersonaLink(macroId: Long, personaId: String, linked: Boolean) {
        viewModelScope.launch {
            repository.toggleGlobalMacroPersonaLink(macroId, personaId, linked)
        }
    }

    fun cloneMacroToPersonas(macroId: Long, targetPersonaIds: List<String>) {
        viewModelScope.launch {
            repository.cloneMacroToPersonas(macroId, targetPersonaIds)
        }
    }

    fun promoteMacroToGlobal(macroId: Long) {
        viewModelScope.launch {
            repository.promoteMacroToGlobal(macroId, assignAllChats = true)
        }
    }

    fun addMacroCategory(category: String) {
        viewModelScope.launch {
            repository.addMacroCategory(category)
        }
    }

    fun renameMacroCategory(oldCategory: String, newCategory: String) {
        viewModelScope.launch {
            repository.renameMacroCategory(oldCategory, newCategory)
        }
    }

    fun deleteMacroCategory(category: String) {
        viewModelScope.launch {
            repository.deleteMacroCategory(category)
        }
    }

    fun deleteMacro(macroId: Long) {
        viewModelScope.launch {
            repository.deleteMacro(macroId)
        }
    }

    suspend fun testMacroTrigger(
        macro: AiMacroEntity,
        overridePersonaId: String? = null
    ): Result<String> = repository.executeMacroTrigger(getApplication(), macro, overridePersonaId)

    // --- AI Voice Calls ---
    fun requestCall(profile: AiProfileEntity, conversationId: Long? = null) {
        _pendingCallTarget.value = PendingCallTarget(
            profile = profile,
            conversationId = conversationId
        )
    }

    fun dismissPreCallDialog() {
        _pendingCallTarget.value = null
    }

    fun confirmPreCallMode(mode: CallIntegrationMode) {
        val target = _pendingCallTarget.value ?: return
        _pendingCallTarget.value = null
        if (!apiConfig.value.isAiReady) {
            _pendingCallAfterApiKey.value = target to mode
            openApiKeySheet()
            return
        }
        launchCallSession(target, mode)
    }

    private fun launchCallSession(target: PendingCallTarget, mode: CallIntegrationMode) {
        val isIndependent = mode == CallIntegrationMode.INDEPENDENT
        val initialConvId = if (isIndependent) null else target.conversationId
        _activeCallState.value = ActiveCallState(
            profile = target.profile,
            mode = mode,
            conversationId = initialConvId,
            isConnecting = true,
            isThinking = true,
            startedAtMillis = System.currentTimeMillis()
        )
        viewModelScope.launch {
            val result = repository.generateCallTurn(
                personaId = target.profile.id,
                isIndependent = isIndependent,
                conversationId = initialConvId,
                userUtterance = null,
                independentHistory = emptyList(),
                isOpeningGreeting = true
            )
            val current = _activeCallState.value ?: return@launch
            result.fold(
                onSuccess = { output ->
                    val entry = CallTranscriptEntry(
                        id = "ai_${System.nanoTime()}",
                        isUser = false,
                        text = output.aiReply
                    )
                    val nextHistory = if (isIndependent) {
                        current.independentHistory + MessageEntity(
                            conversationId = 0L,
                            role = MessageRole.ASSISTANT,
                            content = output.aiReply
                        )
                    } else {
                        current.independentHistory
                    }
                    val resolvedConvId = output.resolvedConversationId ?: current.conversationId
                    _activeCallState.value = current.copy(
                        conversationId = resolvedConvId,
                        isConnecting = false,
                        isThinking = false,
                        transcript = current.transcript + entry,
                        independentHistory = nextHistory,
                        latestAiSpeechText = output.aiReply,
                        latestAiSpeechId = System.currentTimeMillis(),
                        errorMessage = null
                    )
                    if (!isIndependent && resolvedConvId != null && resolvedConvId > 0L) {
                        pushConversationToCloudSoon(resolvedConvId)
                    }
                },
                onFailure = { error ->
                    _activeCallState.value = current.copy(
                        isConnecting = false,
                        isThinking = false,
                        errorMessage = error.message ?: "No se pudo conectar la llamada."
                    )
                }
            )
        }
    }

    fun sendCallTurn(rawText: String) {
        val cleanText = rawText.trim()
        if (cleanText.isBlank()) return
        val current = _activeCallState.value ?: return
        if (current.isThinking) return

        val isIndependent = current.mode == CallIntegrationMode.INDEPENDENT
        val userEntry = CallTranscriptEntry(
            id = "user_${System.nanoTime()}",
            isUser = true,
            text = cleanText
        )
        val historyBeforeAi = current.independentHistory
        val updatedIndependentAfterUser = if (isIndependent) {
            historyBeforeAi + MessageEntity(
                conversationId = 0L,
                role = MessageRole.USER,
                content = cleanText
            )
        } else {
            historyBeforeAi
        }

        _activeCallState.value = current.copy(
            isConnecting = false,
            isThinking = true,
            transcript = current.transcript + userEntry,
            independentHistory = updatedIndependentAfterUser,
            errorMessage = null
        )

        viewModelScope.launch {
            val result = repository.generateCallTurn(
                personaId = current.profile.id,
                isIndependent = isIndependent,
                conversationId = current.conversationId,
                userUtterance = cleanText,
                independentHistory = historyBeforeAi,
                isOpeningGreeting = false
            )
            val latest = _activeCallState.value ?: return@launch
            result.fold(
                onSuccess = { output ->
                    val aiEntry = CallTranscriptEntry(
                        id = "ai_${System.nanoTime()}",
                        isUser = false,
                        text = output.aiReply
                    )
                    val nextIndependent = if (isIndependent) {
                        latest.independentHistory + MessageEntity(
                            conversationId = 0L,
                            role = MessageRole.ASSISTANT,
                            content = output.aiReply
                        )
                    } else {
                        latest.independentHistory
                    }
                    val resolvedConvId = output.resolvedConversationId ?: latest.conversationId
                    _activeCallState.value = latest.copy(
                        conversationId = resolvedConvId,
                        isThinking = false,
                        transcript = latest.transcript + aiEntry,
                        independentHistory = nextIndependent,
                        latestAiSpeechText = output.aiReply,
                        latestAiSpeechId = System.currentTimeMillis(),
                        errorMessage = null
                    )
                    if (!isIndependent && resolvedConvId != null && resolvedConvId > 0L) {
                        pushConversationToCloudSoon(resolvedConvId)
                    }
                },
                onFailure = { error ->
                    _activeCallState.value = latest.copy(
                        isThinking = false,
                        errorMessage = error.message ?: "No se pudo obtener respuesta en la llamada."
                    )
                    val convId = latest.conversationId
                    if (!isIndependent && convId != null && convId > 0L) {
                        pushConversationToCloudSoon(convId)
                    }
                }
            )
        }
    }

    fun reportCallFeedback(message: String) {
        _activeCallState.value?.let { current ->
            _activeCallState.value = current.copy(errorMessage = message)
        }
    }

    fun clearCallFeedback() {
        _activeCallState.value?.let { current ->
            _activeCallState.value = current.copy(errorMessage = null)
        }
    }

    fun endCall() {
        _activeCallState.value = null
    }

    // --- Calendar & Relationship Indicator ---
    fun selectCalendarPersona(personaId: String?) {
        _selectedCalendarPersonaId.value = personaId
        _calendarFeedback.value = null
    }

    fun clearCalendarFeedback() {
        _calendarFeedback.value = null
    }

    fun updateRelationshipStage(personaId: String, stage: String) {
        viewModelScope.launch {
            repository.updateRelationshipStage(personaId, stage)
        }
    }

    fun resetRelationshipStats(personaId: String) {
        viewModelScope.launch {
            repository.resetRelationshipStats(personaId)
            val refreshed = repository.getProfileOrDefault(personaId)
            _activeCallState.value?.let { call ->
                if (call.profile.id == personaId) {
                    _activeCallState.value = call.copy(profile = refreshed)
                }
            }
        }
    }

    fun updateAiDeveloperConsole(
        personaId: String,
        affection: Int,
        disgust: Int,
        relationshipProgress: Int,
        stage: String,
        botUserPerception: String,
        isNsfwAllowed: Boolean,
        tagline: String,
        personality: String,
        behaviorInstructions: String
    ) {
        viewModelScope.launch {
            repository.updateAiDeveloperConsole(
                personaId = personaId,
                affection = affection,
                disgust = disgust,
                relationshipProgress = relationshipProgress,
                stage = stage,
                botUserPerception = botUserPerception,
                isNsfwAllowed = isNsfwAllowed,
                tagline = tagline,
                personality = personality,
                behaviorInstructions = behaviorInstructions
            )
            val refreshed = repository.getProfileOrDefault(personaId)
            _activeCallState.value?.let { call ->
                if (call.profile.id == personaId) {
                    _activeCallState.value = call.copy(profile = refreshed)
                }
            }
        }
    }

    fun saveCalendarEvent(
        existingId: Long?,
        personaId: String,
        dateKey: String,
        title: String,
        description: String,
        moodTag: String,
        includeAiComment: Boolean
    ) {
        viewModelScope.launch {
            if (includeAiComment) {
                _isGeneratingCalendarMemory.value = true
            }
            try {
                repository.saveCalendarEvent(
                    existingId = existingId,
                    personaId = personaId,
                    dateKey = dateKey,
                    title = title,
                    description = description,
                    authorType = CalendarEventAuthor.SHARED,
                    moodTag = moodTag,
                    includeAiComment = includeAiComment
                )
            } finally {
                _isGeneratingCalendarMemory.value = false
            }
        }
    }

    fun deleteCalendarEvent(eventId: Long) {
        viewModelScope.launch {
            repository.deleteCalendarEvent(eventId)
        }
    }

    fun generateAiCalendarMemory(personaId: String, dateKey: String) {
        if (!apiConfig.value.isAiReady) {
            openApiKeySheet()
            return
        }
        if (_isGeneratingCalendarMemory.value) return
        viewModelScope.launch {
            _isGeneratingCalendarMemory.value = true
            _calendarFeedback.value = null
            try {
                val res = repository.generateAiCalendarMemory(personaId, dateKey)
                res.onFailure { err ->
                    _calendarFeedback.value = err.message ?: "No se pudo guardar el recuerdo."
                }
            } finally {
                _isGeneratingCalendarMemory.value = false
            }
        }
    }

    fun evaluateRelationshipWithAi(personaId: String) {
        if (!apiConfig.value.isAiReady) {
            openApiKeySheet()
            return
        }
        if (_isEvaluatingRelationship.value) return
        viewModelScope.launch {
            _isEvaluatingRelationship.value = true
            _calendarFeedback.value = null
            try {
                val res = repository.evaluateRelationshipWithAi(personaId)
                res.onFailure { err ->
                    _calendarFeedback.value = err.message ?: "No se pudo evaluar la relación."
                }
            } finally {
                _isEvaluatingRelationship.value = false
            }
        }
    }

    fun saveMomentToCalendar(personaId: String, momentText: String) {
        viewModelScope.launch {
            repository.saveChatMomentToCalendar(personaId, momentText)
        }
    }

    // --- Chat Reminders & App Update Support ---
    fun acknowledgeForceUpdate() {
        viewModelScope.launch {
            repository.recordAppUpdateAcknowledged(BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME)
            _isForceUpdateRequired.value = false
            _forcedUpdateVersions.value = null
        }
    }

    fun recheckAppVersion() {
        viewModelScope.launch {
            val updateResult = repository.checkAppUpdateStatus(
                versionCode = BuildConfig.VERSION_CODE,
                versionName = BuildConfig.VERSION_NAME
            )
            if (updateResult.status == ChatRepository.AppUpdateStatus.FORCE_UPDATE_REQUIRED) {
                _isForceUpdateRequired.value = true
                _forcedUpdateVersions.value = updateResult.currentVersionName to updateResult.latestVersionName
                _forceUpdatePatreonUrl.value = updateResult.patreonUrl
            } else {
                _isForceUpdateRequired.value = false
                _forcedUpdateVersions.value = null
            }
        }
    }

    fun dismissAppUpdateNotice() {
        _appUpdatedNoticeVersion.value = null
    }

    private fun startAutoCloudBackupObservers() {
        val dataChangesFlow = merge(
            repository.aiProfilesFlow.drop(1),
            repository.conversationsFlow.drop(1),
            repository.messagesChangeTokenFlow.drop(1),
            repository.allMacrosFlow.drop(1),
            repository.allCalendarEventsFlow.drop(1),
            repository.userNotebookPagesFlow.drop(1),
            repository.allAiDiaryPagesFlow.drop(1),
            repository.allVirtualHomeCompanionsFlow.drop(1),
            repository.apiConfigFlow
                .map { cfg ->
                    cfg.copy(
                        apiKey = "",
                        lastUserActivityAt = 0L,
                        lastAccountUid = "",
                        accountEmail = "",
                        accountDisplayName = "",
                        accountPhotoUrl = "",
                        lastKnownVersionCode = 0,
                        lastKnownVersionName = ""
                    )
                }
                .distinctUntilChanged()
                .drop(1)
        )

        viewModelScope.launch {
            dataChangesFlow.collect {
                val uid = _firebaseUid.value ?: return@collect
                pendingUploadRequested = true
                configStore.setPendingCloudSync(true)
                if (!isRestoringFromCloud) {
                    if (restoredCloudUid == uid) {
                        scheduleCloudBackup(delayMs = 800L)
                    } else if (!_isGoogleSigningIn.value && !NetworkStatusHelper.isOffline(getApplication())) {
                        triggerCloudRestoreSession()
                    }
                }
            }
        }

        viewModelScope.launch {
            isOffline.drop(1).distinctUntilChanged().collect { offline ->
                if (!offline) {
                    val uid = Firebase.auth.currentUser?.uid ?: return@collect
                    if (restoredCloudUid != uid) {
                        triggerCloudRestoreSession()
                    } else if (!isRestoringFromCloud) {
                        val hasPending = pendingUploadRequested ||
                            dirtyFastSyncConvIds.isNotEmpty() ||
                            configStore.hasPendingCloudSync()
                        if (hasPending) {
                            scheduleCloudBackup(delayMs = 300L)
                        }
                    }
                }
            }
        }
    }

    private suspend fun flushDirtyFastSyncConversations(uid: String): Result<Long> {
        var lastTs = 0L
        while (true) {
            val convIds = dirtyFastSyncConvIds.toList()
            if (convIds.isEmpty()) break
            for (cid in convIds) {
                val activeUid = Firebase.auth.currentUser?.uid
                if (activeUid != uid) {
                    return Result.failure(Exception("Sesión cambiada"))
                }
                if (NetworkStatusHelper.isOffline(getApplication())) {
                    return Result.failure(Exception("Sin conexión a internet"))
                }
                val res = withTimeoutOrNull(45_000L) {
                    CloudBackupManager.syncSingleConversationToCloud(
                        context = getApplication(),
                        chatDao = database.chatDao(),
                        conversationId = cid
                    )
                } ?: Result.failure(
                    Exception("Tiempo de espera agotado al subir chat (${CloudBackupManager.activeUploadPhase})")
                )
                if (res.isSuccess) {
                    dirtyFastSyncConvIds.remove(cid)
                    lastTs = res.getOrDefault(System.currentTimeMillis())
                } else {
                    return res
                }
            }
        }
        return Result.success(if (lastTs > 0L) lastTs else System.currentTimeMillis())
    }

    private fun pushConversationToCloudSoon(
        conversationId: Long,
        alsoScheduleFullBackup: Boolean = true
    ) {
        if (conversationId <= 0L) return
        val uid = Firebase.auth.currentUser?.uid ?: return
        dirtyFastSyncConvIds.add(conversationId)
        pendingUploadRequested = true

        viewModelScope.launch {
            configStore.setPendingCloudSync(true)
            if (NetworkStatusHelper.isOffline(getApplication())) return@launch
            if (isRestoringFromCloud || restoredCloudUid != uid) {
                if (alsoScheduleFullBackup && !isRestoringFromCloud && !_isGoogleSigningIn.value) {
                    triggerCloudRestoreSession()
                }
                return@launch
            }

            if (fastConvSyncJob?.isActive == true) {
                fastConvSyncJob?.join()
            }
            if (dirtyFastSyncConvIds.isEmpty()) return@launch
            val latestUid = Firebase.auth.currentUser?.uid ?: return@launch
            if (latestUid != uid || isRestoringFromCloud || restoredCloudUid != latestUid) return@launch

            fastConvSyncJob = viewModelScope.launch {
                withContext(NonCancellable) {
                    _cloudSyncState.value = CloudSyncState.Syncing
                    val res = flushDirtyFastSyncConversations(latestUid)
                    if (res.isSuccess) {
                        val ts = res.getOrDefault(System.currentTimeMillis())
                        lastCloudSyncAtMillis = System.currentTimeMillis()
                        _cloudSyncState.value = CloudSyncState.Synced(ts)
                        if (alsoScheduleFullBackup) {
                            scheduleCloudBackup(delayMs = 1_500L)
                        }
                    } else {
                        configStore.setPendingCloudSync(true)
                        _cloudSyncState.value = CloudSyncState.Error(
                            res.exceptionOrNull()?.localizedMessage ?: "Error al respaldar chat en la nube"
                        )
                    }
                }
            }
        }
    }

    private fun triggerCloudRestoreSession(forceRefresh: Boolean = false, silent: Boolean = false) {
        if (!forceRefresh && cloudRestoreJob?.isActive == true) return
        if (silent && (cloudRestoreJob?.isActive == true || isRestoringFromCloud || isUploadingToCloud)) return
        cloudRestoreJob?.cancel()
        cloudRestoreJob = viewModelScope.launch {
            restoreOrMergeCloudSessionInternal(forceRefresh = forceRefresh, silent = silent)
        }
    }

    private suspend fun restoreCloudDownloadPhase(uid: String): Boolean {
        val lastAccountUid = configStore.getLastAccountUid()
        val isAccountSwitch = lastAccountUid.isNotBlank() && lastAccountUid != uid
        val restoreResult = withTimeoutOrNull(90_000L) {
            CloudBackupManager.restoreOrMergeFromCloud(
                context = getApplication(),
                chatDao = database.chatDao(),
                configStore = configStore,
                isAccountSwitch = isAccountSwitch
            )
        } ?: Result.failure(Exception("Tiempo de espera agotado al sincronizar con la nube"))

        return if (restoreResult.isSuccess) {
            repository.ensureDefaultProfiles()
            repository.ensureDefaultNotebookPage()
            if (isAccountSwitch) {
                _selectedConversationId.value = null
                _selectedSharedChatId.value = null
                dirtyFastSyncConvIds.clear()
                clearAllEphemeralState()
            }
            restoredCloudUid = uid
            true
        } else {
            val errMsg = restoreResult.exceptionOrNull()?.localizedMessage ?: "No se pudo sincronizar"
            _cloudSyncState.value = CloudSyncState.Error(errMsg)
            false
        }
    }

    private suspend fun restoreOrMergeCloudSessionInternal(
        forceRefresh: Boolean = false,
        silent: Boolean = false
    ) {
        val user = Firebase.auth.currentUser ?: return
        val uid = user.uid
        if (!forceRefresh && restoredCloudUid == uid) return
        if (NetworkStatusHelper.isOffline(getApplication())) {
            if (!silent && _cloudSyncState.value is CloudSyncState.Syncing) {
                _cloudSyncState.value = CloudSyncState.Idle
            }
            return
        }
        cloudSyncDebounceJob?.cancel()
        isRestoringFromCloud = true
        if (!silent) {
            _cloudSyncState.value = CloudSyncState.Syncing
        }
        try {
            val restoreOk = restoreCloudDownloadPhase(uid)
            if (restoreOk) {
                val uploadResult = withContext(NonCancellable) {
                    if (dirtyFastSyncConvIds.isNotEmpty()) {
                        flushDirtyFastSyncConversations(uid)
                    }
                    pendingUploadRequested = false
                    withTimeoutOrNull(120_000L) {
                        CloudBackupManager.syncAllUserDataToCloud(
                            context = getApplication(),
                            chatDao = database.chatDao(),
                            configStore = configStore
                        )
                    } ?: Result.failure(
                        Exception("Tiempo de espera agotado al subir datos (${CloudBackupManager.activeUploadPhase})")
                    )
                }

                if (uploadResult.isSuccess) {
                    lastCloudSyncAtMillis = System.currentTimeMillis()
                    dirtyFastSyncConvIds.clear()
                    if (!pendingUploadRequested) {
                        configStore.setPendingCloudSync(false)
                    }
                } else {
                    configStore.setPendingCloudSync(true)
                }
                _cloudSyncState.value = uploadResult.fold(
                    onSuccess = { CloudSyncState.Synced(it) },
                    onFailure = { err ->
                        CloudSyncState.Error(err.localizedMessage ?: "Error al respaldar datos en la nube")
                    }
                )
            }
        } catch (e: Exception) {
            if (e !is CancellationException) {
                configStore.setPendingCloudSync(true)
                _cloudSyncState.value = CloudSyncState.Error(e.localizedMessage ?: "Error de sincronización")
            }
        } finally {
            delay(150L)
            isRestoringFromCloud = false
            if (_cloudSyncState.value is CloudSyncState.Syncing) {
                _cloudSyncState.value = CloudSyncState.Synced(System.currentTimeMillis())
            }
            if ((pendingUploadRequested || dirtyFastSyncConvIds.isNotEmpty()) &&
                Firebase.auth.currentUser?.uid == uid &&
                restoredCloudUid == uid
            ) {
                scheduleCloudBackup(delayMs = 300L)
            }
        }
    }

    fun scheduleCloudBackup(delayMs: Long = 1_500L) {
        val uid = Firebase.auth.currentUser?.uid ?: return
        pendingUploadRequested = true
        viewModelScope.launch { configStore.setPendingCloudSync(true) }
        if (isRestoringFromCloud || isUploadingToCloud) {
            return
        }
        if (restoredCloudUid != uid) {
            if (!_isGoogleSigningIn.value && !NetworkStatusHelper.isOffline(getApplication())) {
                triggerCloudRestoreSession()
            }
            return
        }
        cloudSyncDebounceJob?.cancel()
        cloudSyncDebounceJob = viewModelScope.launch {
            delay(delayMs)
            val activeUid = Firebase.auth.currentUser?.uid ?: return@launch
            if (isRestoringFromCloud || restoredCloudUid != activeUid) {
                pendingUploadRequested = true
                return@launch
            }
            if (NetworkStatusHelper.isOffline(getApplication())) return@launch
            isUploadingToCloud = true
            _cloudSyncState.value = CloudSyncState.Syncing
            try {
                withContext(NonCancellable) {
                    do {
                        if (dirtyFastSyncConvIds.isNotEmpty()) {
                            flushDirtyFastSyncConversations(activeUid)
                        }
                        pendingUploadRequested = false
                        val result = withTimeoutOrNull(120_000L) {
                            CloudBackupManager.syncAllUserDataToCloud(
                                context = getApplication(),
                                chatDao = database.chatDao(),
                                configStore = configStore
                            )
                        } ?: Result.failure(
                            Exception("Tiempo de espera agotado al respaldar datos (${CloudBackupManager.activeUploadPhase})")
                        )

                        if (result.isSuccess) {
                            lastCloudSyncAtMillis = System.currentTimeMillis()
                            dirtyFastSyncConvIds.clear()
                            if (!pendingUploadRequested) {
                                configStore.setPendingCloudSync(false)
                            }
                            _cloudSyncState.value = CloudSyncState.Synced(
                                result.getOrDefault(lastCloudSyncAtMillis)
                            )
                        } else {
                            configStore.setPendingCloudSync(true)
                            _cloudSyncState.value = CloudSyncState.Error(
                                result.exceptionOrNull()?.localizedMessage ?: "Error al sincronizar"
                            )
                            break
                        }
                    } while (pendingUploadRequested && Firebase.auth.currentUser?.uid == activeUid)
                }
            } catch (e: Exception) {
                if (e !is CancellationException) {
                    configStore.setPendingCloudSync(true)
                    _cloudSyncState.value = CloudSyncState.Error(e.localizedMessage ?: "Error de sincronización")
                }
            } finally {
                isUploadingToCloud = false
                if (_cloudSyncState.value is CloudSyncState.Syncing) {
                    _cloudSyncState.value = CloudSyncState.Synced(System.currentTimeMillis())
                }
            }
        }
    }

    fun flushCloudBackupOnBackground() {
        val uid = Firebase.auth.currentUser?.uid ?: return
        if (NetworkStatusHelper.isOffline(getApplication())) return
        val hasFastConvs = dirtyFastSyncConvIds.isNotEmpty()
        val hasPendingDebounce = cloudSyncDebounceJob?.isActive == true
        cloudSyncDebounceJob?.cancel()

        viewModelScope.launch {
            withContext(NonCancellable) {
                val hasDurablePending = configStore.hasPendingCloudSync()
                val hasAnythingToFlush = hasFastConvs ||
                    hasPendingDebounce ||
                    pendingUploadRequested ||
                    hasDurablePending ||
                    restoredCloudUid != uid
                if (!hasAnythingToFlush &&
                    System.currentTimeMillis() - lastCloudSyncAtMillis < 10_000L
                ) {
                    return@withContext
                }
                if (isRestoringFromCloud || isUploadingToCloud) {
                    pendingUploadRequested = true
                    configStore.setPendingCloudSync(true)
                    if (dirtyFastSyncConvIds.isNotEmpty()) {
                        flushDirtyFastSyncConversations(uid)
                    }
                    return@withContext
                }

                isUploadingToCloud = true
                try {
                    if (dirtyFastSyncConvIds.isNotEmpty()) {
                        val fastRes = flushDirtyFastSyncConversations(uid)
                        if (fastRes.isFailure) {
                            configStore.setPendingCloudSync(true)
                            _cloudSyncState.value = CloudSyncState.Error(
                                fastRes.exceptionOrNull()?.localizedMessage ?: "Error al respaldar chat"
                            )
                        }
                    }
                    if (restoredCloudUid != uid) {
                        if (hasPendingDebounce || pendingUploadRequested || hasDurablePending || dirtyFastSyncConvIds.isNotEmpty()) {
                            configStore.setPendingCloudSync(true)
                        }
                        return@withContext
                    }
                    do {
                        pendingUploadRequested = false
                        val result = withTimeoutOrNull(90_000L) {
                            CloudBackupManager.syncAllUserDataToCloud(
                                context = getApplication(),
                                chatDao = database.chatDao(),
                                configStore = configStore
                            )
                        } ?: Result.failure(
                            Exception("Tiempo de espera agotado al respaldar en segundo plano (${CloudBackupManager.activeUploadPhase})")
                        )
                        if (result.isSuccess) {
                            lastCloudSyncAtMillis = System.currentTimeMillis()
                            dirtyFastSyncConvIds.clear()
                            if (!pendingUploadRequested) {
                                configStore.setPendingCloudSync(false)
                            }
                            _cloudSyncState.value = CloudSyncState.Synced(
                                result.getOrDefault(lastCloudSyncAtMillis)
                            )
                        } else {
                            configStore.setPendingCloudSync(true)
                            _cloudSyncState.value = CloudSyncState.Error(
                                result.exceptionOrNull()?.localizedMessage ?: "Error al respaldar en segundo plano"
                            )
                            break
                        }
                    } while (pendingUploadRequested && Firebase.auth.currentUser?.uid == uid)
                } catch (e: Exception) {
                    if (e !is CancellationException) {
                        configStore.setPendingCloudSync(true)
                        _cloudSyncState.value = CloudSyncState.Error(
                            e.localizedMessage ?: "Error al respaldar en segundo plano"
                        )
                    }
                } finally {
                    isUploadingToCloud = false
                }
            }
        }
    }

    suspend fun signInWithGoogle(context: Context): Result<Boolean> {
        _isGoogleSigningIn.value = true
        return try {
            val authResult = AuthManager.signInWithGoogle(context)
            if (authResult.isSuccess) {
                val uid = Firebase.auth.currentUser?.uid
                _firebaseUid.value = uid
                if (!uid.isNullOrBlank() && !NetworkStatusHelper.isOffline(getApplication())) {
                    val restoreDeferred = viewModelScope.async {
                        cloudRestoreJob?.cancel()
                        cloudSyncDebounceJob?.cancel()
                        fastConvSyncJob?.cancel()
                        isRestoringFromCloud = true
                        _cloudSyncState.value = CloudSyncState.Syncing
                        try {
                            val restoreOk = restoreCloudDownloadPhase(uid)
                            if (restoreOk) {
                                val uploadRes = withContext(NonCancellable) {
                                    if (dirtyFastSyncConvIds.isNotEmpty()) {
                                        flushDirtyFastSyncConversations(uid)
                                    }
                                    pendingUploadRequested = false
                                    withTimeoutOrNull(120_000L) {
                                        CloudBackupManager.syncAllUserDataToCloud(
                                            context = getApplication(),
                                            chatDao = database.chatDao(),
                                            configStore = configStore
                                        )
                                    } ?: Result.failure(
                                        Exception("Tiempo de espera agotado al respaldar tras iniciar sesión (${CloudBackupManager.activeUploadPhase})")
                                    )
                                }
                                if (uploadRes.isSuccess) {
                                    lastCloudSyncAtMillis = System.currentTimeMillis()
                                    dirtyFastSyncConvIds.clear()
                                    if (!pendingUploadRequested) {
                                        configStore.setPendingCloudSync(false)
                                    }
                                    _cloudSyncState.value = CloudSyncState.Synced(
                                        uploadRes.getOrDefault(lastCloudSyncAtMillis)
                                    )
                                } else {
                                    configStore.setPendingCloudSync(true)
                                    _cloudSyncState.value = CloudSyncState.Error(
                                        uploadRes.exceptionOrNull()?.localizedMessage ?: "Error al respaldar datos"
                                    )
                                }
                            }
                            restoreOk
                        } finally {
                            isRestoringFromCloud = false
                        }
                    }
                    restoreDeferred.await()
                }
                Result.success(true)
            } else {
                Result.failure(authResult.exceptionOrNull() ?: Exception("No se pudo iniciar sesión con Google"))
            }
        } finally {
            _isGoogleSigningIn.value = false
        }
    }

    fun signOutGoogle(onCompleted: () -> Unit = {}) {
        viewModelScope.launch {
            cloudSyncDebounceJob?.cancel()
            cloudRestoreJob?.cancel()
            fastConvSyncJob?.cancel()
            val uid = Firebase.auth.currentUser?.uid
            if (uid != null && !NetworkStatusHelper.isOffline(getApplication())) {
                withContext(NonCancellable) {
                    if (dirtyFastSyncConvIds.isNotEmpty()) {
                        flushDirtyFastSyncConversations(uid)
                    }
                    withTimeoutOrNull(15_000L) {
                        CloudBackupManager.syncAllUserDataToCloud(
                            context = getApplication(),
                            chatDao = database.chatDao(),
                            configStore = configStore
                        )
                    }
                }
            }
            dirtyFastSyncConvIds.clear()
            pendingUploadRequested = false
            configStore.setPendingCloudSync(false)
            restoredCloudUid = null
            lastCloudSyncAtMillis = 0L
            CloudBackupManager.resetSessionTracking()
            AuthManager.signOut()
            _firebaseUid.value = null
            _selectedSharedChatId.value = null
            _cloudSyncState.value = CloudSyncState.Idle
            onCompleted()
        }
    }

    fun syncCloudNow() {
        Firebase.auth.currentUser ?: return
        triggerCloudRestoreSession(forceRefresh = true)
    }

    fun onUserSessionActive() {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val updatedConfig = repository.recordUserActivity(now)
            val currentUser = Firebase.auth.currentUser
            if (currentUser != null) {
                _firebaseUid.value = currentUser.uid
                val hasDurablePending = configStore.hasPendingCloudSync()
                val hasPending = pendingUploadRequested ||
                    dirtyFastSyncConvIds.isNotEmpty() ||
                    hasDurablePending
                if (hasPending) {
                    pendingUploadRequested = true
                }
                if (restoredCloudUid != currentUser.uid) {
                    triggerCloudRestoreSession()
                } else if (_sendingConversationIds.value.isEmpty() &&
                    !isRestoringFromCloud &&
                    !isUploadingToCloud &&
                    !NetworkStatusHelper.isOffline(getApplication())
                ) {
                    if (hasPending) {
                        scheduleCloudBackup(delayMs = 200L)
                    } else if (now - lastCloudSyncAtMillis >= 5_000L) {
                        triggerCloudRestoreSession(forceRefresh = true, silent = true)
                    }
                }
            }
            ChatReminderManager.syncReminder(
                context = getApplication(),
                enabled = updatedConfig.chatReminderEnabled,
                intervalHours = updatedConfig.chatReminderIntervalHours,
                lastUserActivityAt = now
            )
        }
    }

    fun setChatReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setChatReminderEnabled(enabled)
            val now = System.currentTimeMillis()
            val updatedConfig = repository.recordUserActivity(now)
            ChatReminderManager.syncReminder(
                context = getApplication(),
                enabled = enabled,
                intervalHours = updatedConfig.chatReminderIntervalHours,
                lastUserActivityAt = now
            )
        }
    }

    fun setChatReminderIntervalHours(hours: Int) {
        viewModelScope.launch {
            repository.setChatReminderIntervalHours(hours)
            val now = System.currentTimeMillis()
            val updatedConfig = repository.recordUserActivity(now)
            ChatReminderManager.syncReminder(
                context = getApplication(),
                enabled = updatedConfig.chatReminderEnabled,
                intervalHours = hours,
                lastUserActivityAt = now
            )
        }
    }

    suspend fun sendTestReminderNotification(): Boolean =
        ChatReminderManager.showReminderNotification(getApplication(), isTest = true)

    // --- Offline Gemini Nano Support ---
    fun refreshNanoSupport() {
        viewModelScope.launch {
            _nanoSupportState.value = NanoSupportState.Checking
            _nanoSupportState.value = localNanoAiService.checkAvailability()
        }
    }

    fun downloadNanoModel() {
        if (_nanoSupportState.value is NanoSupportState.Downloading) return
        viewModelScope.launch {
            localNanoAiService.downloadModel().collect { state ->
                _nanoSupportState.value = state
            }
        }
    }

    fun enableOfflineNanoMode() {
        viewModelScope.launch {
            repository.enableOfflineNanoProvider()
            _showOfflineCompatibilityDialog.value = false
        }
    }

    fun setOfflineChatStorageMode(mode: OfflineChatStorageMode) {
        viewModelScope.launch {
            repository.setOfflineChatStorageMode(mode)
            if (mode != OfflineChatStorageMode.DO_NOT_SAVE) {
                clearAllEphemeralState()
            }
        }
    }

    fun setAppLanguage(language: AppLanguage, onApplied: () -> Unit = {}) {
        viewModelScope.launch {
            repository.setAppLanguage(language)
            onApplied()
        }
    }

    fun dismissOfflineCompatibilityDialog() {
        _showOfflineCompatibilityDialog.value = false
    }

    // --- Diaries & User Canvas Notebook ---
    fun clearDiaryFeedback() {
        _diaryFeedback.value = null
    }

    fun onDiariesScreenOpened() {
        viewModelScope.launch {
            repository.ensureDefaultNotebookPage()
            repository.ensureDiariesForAllConversedPersonas()
        }
    }

    fun createNotebookPage(
        coverColorId: String,
        paperStyle: String,
        onCreated: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            val id = repository.createUserNotebookPage(coverColorId, paperStyle)
            onCreated(id)
        }
    }

    fun saveNotebookPage(page: UserNotebookPageEntity) {
        viewModelScope.launch {
            repository.saveUserNotebookPage(page)
        }
    }

    fun deleteNotebookPage(pageId: Long) {
        viewModelScope.launch {
            repository.deleteUserNotebookPage(pageId)
        }
    }

    fun syncDiaryForPersona(personaId: String, forceEdit: Boolean = false) {
        if (forceEdit && !apiConfig.value.isAiReady) {
            openApiKeySheet()
            return
        }
        if (_isUpdatingAiDiary.value) return
        viewModelScope.launch {
            _isUpdatingAiDiary.value = true
            _diaryFeedback.value = null
            try {
                val res = repository.syncTodayAiDiaryPage(
                    personaId = personaId,
                    forceEdit = forceEdit,
                    isBackgroundAuto = false
                )
                res.onFailure { err ->
                    if (forceEdit) {
                        _diaryFeedback.value = err.message ?: "No se pudo actualizar el diario."
                    }
                }
            } finally {
                _isUpdatingAiDiary.value = false
            }
        }
    }

    fun rewriteOriginDiaryForPersona(personaId: String) {
        if (!apiConfig.value.isAiReady) {
            openApiKeySheet()
            return
        }
        if (_isUpdatingAiDiary.value) return
        viewModelScope.launch {
            _isUpdatingAiDiary.value = true
            _diaryFeedback.value = null
            try {
                val res = repository.ensureOriginDiaryPageForPersona(
                    personaId = personaId,
                    forceAiRewrite = true
                )
                res.onFailure { err ->
                    _diaryFeedback.value = err.message ?: "No se pudo reescribir el inicio del diario."
                }
            } finally {
                _isUpdatingAiDiary.value = false
            }
        }
    }

    // --- Visual Novels ---
    fun openNovelPicker() {
        _isNovelPickerOpen.value = true
    }

    fun dismissNovelPicker() {
        _isNovelPickerOpen.value = false
    }

    fun startVisualNovel(
        profile: AiProfileEntity,
        startFresh: Boolean = false,
        onCreated: (Long) -> Unit = {}
    ) {
        _isNovelPickerOpen.value = false
        val config = apiConfig.value
        if (isDoNotSaveOffline(config)) {
            val existingVirtual = if (!startFresh) {
                _ephemeralConversations.value.values.firstOrNull {
                    it.isVisualNovel && it.personaId == profile.id
                }
            } else {
                null
            }
            val virtualId = if (existingVirtual != null) {
                existingVirtual.id
            } else {
                val id = nextEphemeralConvId--
                val now = System.currentTimeMillis()
                val displayName = profile.displayName()
                val preview = profile.openingPrompt.trim().ifBlank { "Novela visual interactiva" }
                val virtualConv = ConversationEntity(
                    id = id,
                    title = "Novela · $displayName",
                    personaId = profile.id,
                    personaName = displayName,
                    personaTagline = profile.tagline,
                    lastMessagePreview = preview.replace('\n', ' '),
                    updatedAt = now,
                    createdAt = now,
                    isOfflineOnly = true,
                    isVisualNovel = true
                )
                _ephemeralConversations.value = _ephemeralConversations.value + (id to virtualConv)
                id
            }
            _selectedConversationId.value = virtualId
            _targetScrollMessageId.value = null
            onCreated(virtualId)
            val hasMessages = _ephemeralMessages.value[virtualId].orEmpty()
                .any { it.role == MessageRole.ASSISTANT }
            if (!hasMessages && config.isAiReady) {
                launchEphemeralVisualNovelOpening(virtualId, profile.id)
            }
            return
        }

        viewModelScope.launch {
            val isOfflineOnly = config.isOfflineNano &&
                config.offlineChatStorageMode == OfflineChatStorageMode.SEPARATE_OFFLINE
            val existing = if (!startFresh) {
                repository.getExistingVisualNovelForPersona(profile.id, isOfflineOnly)
            } else {
                null
            }
            val convId = existing?.id
                ?: repository.createVisualNovelConversation(profile, isOfflineOnly = isOfflineOnly)
            _selectedConversationId.value = convId
            _targetScrollMessageId.value = null
            if (existing == null) {
                pushConversationToCloudSoon(convId)
            }
            onCreated(convId)
            val msgs = repository.getMessagesOnce(convId)
            if (msgs.none { it.role == MessageRole.ASSISTANT } && apiConfig.value.isAiReady) {
                launchVisualNovelOpening(convId)
            }
        }
    }

    fun triggerVisualNovelOpening(conversationId: Long) {
        if (!apiConfig.value.isAiReady) {
            _pendingNovelOpeningConvId.value = conversationId
            openApiKeySheet()
            return
        }
        launchVisualNovelOpening(conversationId)
    }

    private fun launchVisualNovelOpening(conversationId: Long) {
        if (_sendingConversationIds.value.contains(conversationId)) return
        if (conversationId < 0L || isDoNotSaveOffline()) {
            val conv = _ephemeralConversations.value[conversationId]
                ?: conversations.value.firstOrNull { it.id == conversationId }
                ?: return
            launchEphemeralVisualNovelOpening(conversationId, conv.personaId)
            return
        }
        viewModelScope.launch {
            _sendingConversationIds.value = _sendingConversationIds.value + conversationId
            try {
                repository.generateVisualNovelOpening(conversationId)
            } finally {
                _sendingConversationIds.value = _sendingConversationIds.value - conversationId
                pushConversationToCloudSoon(conversationId)
            }
        }
    }

    private fun launchEphemeralVisualNovelOpening(conversationId: Long, personaId: String) {
        if (_sendingConversationIds.value.contains(conversationId)) return
        viewModelScope.launch {
            _sendingConversationIds.value = _sendingConversationIds.value + conversationId
            try {
                val res = repository.generateEphemeralVisualNovelBeat(
                    personaId = personaId,
                    history = emptyList(),
                    isOpeningScene = true,
                    chosenOptionText = null
                )
                res.fold(
                    onSuccess = { (beat, choicesJson, modelUsed) ->
                        val now = System.currentTimeMillis()
                        val msg = MessageEntity(
                            id = nextEphemeralMsgId--,
                            conversationId = conversationId,
                            role = MessageRole.ASSISTANT,
                            content = beat.narration,
                            timestamp = now,
                            modelUsed = modelUsed,
                            senderPersonaId = personaId,
                            choicesJson = choicesJson,
                            sceneMood = beat.mood,
                            sceneLocation = beat.location
                        )
                        _ephemeralMessages.value = _ephemeralMessages.value + (conversationId to listOf(msg))
                        _ephemeralConversations.value[conversationId]?.let { conv ->
                            _ephemeralConversations.value = _ephemeralConversations.value + (
                                conversationId to conv.copy(
                                    lastMessagePreview = beat.narration.replace('\n', ' '),
                                    updatedAt = now
                                )
                                )
                        }
                    },
                    onFailure = { err ->
                        val errMsg = MessageEntity(
                            id = nextEphemeralMsgId--,
                            conversationId = conversationId,
                            role = MessageRole.ERROR,
                            content = err.message ?: "No se pudo iniciar la novela.",
                            timestamp = System.currentTimeMillis()
                        )
                        _ephemeralMessages.value = _ephemeralMessages.value + (conversationId to listOf(errMsg))
                    }
                )
            } finally {
                _sendingConversationIds.value = _sendingConversationIds.value - conversationId
            }
        }
    }

    fun selectVisualNovelChoice(conversationId: Long, choiceText: String) {
        val clean = choiceText.trim()
        if (clean.isBlank()) return
        onUserSessionActive()
        if (!apiConfig.value.isAiReady) {
            _pendingNovelChoice.value = conversationId to clean
            openApiKeySheet()
            return
        }
        launchVisualNovelChoice(conversationId, clean)
    }

    private fun launchVisualNovelChoice(conversationId: Long, choiceText: String) {
        if (_sendingConversationIds.value.contains(conversationId)) return
        if (conversationId < 0L || isDoNotSaveOffline()) {
            launchEphemeralVisualNovelChoice(conversationId, choiceText)
            return
        }
        viewModelScope.launch {
            _sendingConversationIds.value = _sendingConversationIds.value + conversationId
            try {
                repository.selectVisualNovelChoice(conversationId, choiceText)
            } finally {
                _sendingConversationIds.value = _sendingConversationIds.value - conversationId
                pushConversationToCloudSoon(conversationId)
            }
        }
    }

    private fun launchEphemeralVisualNovelChoice(conversationId: Long, choiceText: String) {
        viewModelScope.launch {
            _sendingConversationIds.value = _sendingConversationIds.value + conversationId
            try {
                val conv = _ephemeralConversations.value[conversationId]
                    ?: repository.getConversationOnce(conversationId)
                    ?: return@launch
                val now = System.currentTimeMillis()
                val userMsg = MessageEntity(
                    id = nextEphemeralMsgId--,
                    conversationId = conversationId,
                    role = MessageRole.USER,
                    content = choiceText,
                    timestamp = now
                )
                val currentEph = _ephemeralMessages.value[conversationId].orEmpty()
                    .filter { it.role != MessageRole.ERROR } + userMsg
                _ephemeralMessages.value = _ephemeralMessages.value + (conversationId to currentEph)

                val roomHistory = if (conversationId > 0L) {
                    repository.getMessagesOnce(conversationId)
                        .filter { it.role == MessageRole.USER || it.role == MessageRole.ASSISTANT }
                } else {
                    emptyList()
                }
                val res = repository.generateEphemeralVisualNovelBeat(
                    personaId = conv.personaId,
                    history = roomHistory + currentEph,
                    isOpeningScene = false,
                    chosenOptionText = choiceText
                )
                res.fold(
                    onSuccess = { (beat, choicesJson, modelUsed) ->
                        val replyTime = System.currentTimeMillis()
                        val aiMsg = MessageEntity(
                            id = nextEphemeralMsgId--,
                            conversationId = conversationId,
                            role = MessageRole.ASSISTANT,
                            content = beat.narration,
                            timestamp = replyTime,
                            modelUsed = modelUsed,
                            senderPersonaId = conv.personaId,
                            choicesJson = choicesJson,
                            sceneMood = beat.mood,
                            sceneLocation = beat.location
                        )
                        val latestEph = _ephemeralMessages.value[conversationId].orEmpty() + aiMsg
                        _ephemeralMessages.value = _ephemeralMessages.value + (conversationId to latestEph)
                        if (conversationId < 0L) {
                            _ephemeralConversations.value[conversationId]?.let { c ->
                                _ephemeralConversations.value = _ephemeralConversations.value + (
                                    conversationId to c.copy(
                                        lastMessagePreview = beat.narration.replace('\n', ' '),
                                        updatedAt = replyTime
                                    )
                                    )
                            }
                        }
                    },
                    onFailure = { err ->
                        val errMsg = MessageEntity(
                            id = nextEphemeralMsgId--,
                            conversationId = conversationId,
                            role = MessageRole.ERROR,
                            content = err.message ?: "No se pudo continuar la escena.",
                            timestamp = System.currentTimeMillis()
                        )
                        val latestEph = _ephemeralMessages.value[conversationId].orEmpty() + errMsg
                        _ephemeralMessages.value = _ephemeralMessages.value + (conversationId to latestEph)
                    }
                )
            } finally {
                _sendingConversationIds.value = _sendingConversationIds.value - conversationId
            }
        }
    }

    fun retryVisualNovelTurn(conversationId: Long) {
        if (!apiConfig.value.isAiReady) {
            _pendingNovelOpeningConvId.value = conversationId
            openApiKeySheet()
            return
        }
        if (_sendingConversationIds.value.contains(conversationId)) return
        if (conversationId < 0L || isDoNotSaveOffline()) {
            val conv = _ephemeralConversations.value[conversationId]
                ?: conversations.value.firstOrNull { it.id == conversationId }
                ?: return
            val existing = _ephemeralMessages.value[conversationId].orEmpty()
            val cleaned = if (existing.lastOrNull()?.role == MessageRole.ERROR) {
                existing.dropLast(1)
            } else {
                existing
            }
            _ephemeralMessages.value = _ephemeralMessages.value + (conversationId to cleaned)
            val lastUser = cleaned.lastOrNull { it.role == MessageRole.USER }
            if (lastUser == null && cleaned.none { it.role == MessageRole.ASSISTANT }) {
                launchEphemeralVisualNovelOpening(conversationId, conv.personaId)
            } else {
                viewModelScope.launch {
                    _sendingConversationIds.value = _sendingConversationIds.value + conversationId
                    try {
                        val roomHistory = if (conversationId > 0L) {
                            repository.getMessagesOnce(conversationId)
                                .filter { it.role == MessageRole.USER || it.role == MessageRole.ASSISTANT }
                        } else {
                            emptyList()
                        }
                        val res = repository.generateEphemeralVisualNovelBeat(
                            personaId = conv.personaId,
                            history = roomHistory + cleaned,
                            isOpeningScene = lastUser == null,
                            chosenOptionText = lastUser?.content
                        )
                        res.fold(
                            onSuccess = { (beat, choicesJson, modelUsed) ->
                                val aiMsg = MessageEntity(
                                    id = nextEphemeralMsgId--,
                                    conversationId = conversationId,
                                    role = MessageRole.ASSISTANT,
                                    content = beat.narration,
                                    timestamp = System.currentTimeMillis(),
                                    modelUsed = modelUsed,
                                    senderPersonaId = conv.personaId,
                                    choicesJson = choicesJson,
                                    sceneMood = beat.mood,
                                    sceneLocation = beat.location
                                )
                                _ephemeralMessages.value = _ephemeralMessages.value + (
                                    conversationId to (_ephemeralMessages.value[conversationId].orEmpty() + aiMsg)
                                    )
                            },
                            onFailure = { err ->
                                val errMsg = MessageEntity(
                                    id = nextEphemeralMsgId--,
                                    conversationId = conversationId,
                                    role = MessageRole.ERROR,
                                    content = err.message ?: "No se pudo generar la escena.",
                                    timestamp = System.currentTimeMillis()
                                )
                                _ephemeralMessages.value = _ephemeralMessages.value + (
                                    conversationId to (_ephemeralMessages.value[conversationId].orEmpty() + errMsg)
                                    )
                            }
                        )
                    } finally {
                        _sendingConversationIds.value = _sendingConversationIds.value - conversationId
                    }
                }
            }
            return
        }
        viewModelScope.launch {
            _sendingConversationIds.value = _sendingConversationIds.value + conversationId
            try {
                repository.retryVisualNovelTurn(conversationId)
            } finally {
                _sendingConversationIds.value = _sendingConversationIds.value - conversationId
                pushConversationToCloudSoon(conversationId)
            }
        }
    }

    fun restartVisualNovel(conversationId: Long) {
        if (_sendingConversationIds.value.contains(conversationId)) return
        if (conversationId < 0L || isDoNotSaveOffline()) {
            _ephemeralMessages.value = _ephemeralMessages.value + (conversationId to emptyList())
            val conv = _ephemeralConversations.value[conversationId]
                ?: conversations.value.firstOrNull { it.id == conversationId }
            if (conv != null && apiConfig.value.isAiReady) {
                launchEphemeralVisualNovelOpening(conversationId, conv.personaId)
            }
            return
        }
        viewModelScope.launch {
            repository.clearConversationMessages(conversationId)
            pushConversationToCloudSoon(conversationId)
            if (apiConfig.value.isAiReady) {
                launchVisualNovelOpening(conversationId)
            }
        }
    }

    // --- Virtual Home (Casa Virtual) ---
    val allVirtualHomeCompanions: StateFlow<List<VirtualHomeCompanionEntity>> =
        repository.allVirtualHomeCompanionsFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val _isVirtualHomePickerOpen = MutableStateFlow(false)
    val isVirtualHomePickerOpen: StateFlow<Boolean> = _isVirtualHomePickerOpen.asStateFlow()

    private val _activeVirtualHomeProfile = MutableStateFlow<AiProfileEntity?>(null)
    val activeVirtualHomeProfile: StateFlow<AiProfileEntity?> = _activeVirtualHomeProfile.asStateFlow()

    private val _activeVirtualHomeCompanion = MutableStateFlow<VirtualHomeCompanionEntity?>(null)
    val activeVirtualHomeCompanion: StateFlow<VirtualHomeCompanionEntity?> = _activeVirtualHomeCompanion.asStateFlow()

    private val _isVirtualHomeSetupOpen = MutableStateFlow(false)
    val isVirtualHomeSetupOpen: StateFlow<Boolean> = _isVirtualHomeSetupOpen.asStateFlow()

    private val _pendingBabyArrivalCompanion = MutableStateFlow<VirtualHomeCompanionEntity?>(null)
    val pendingBabyArrivalCompanion: StateFlow<VirtualHomeCompanionEntity?> = _pendingBabyArrivalCompanion.asStateFlow()

    fun openVirtualHomePicker() {
        _isVirtualHomePickerOpen.value = true
    }

    fun dismissVirtualHomePicker() {
        _isVirtualHomePickerOpen.value = false
    }

    fun selectCompanionForVirtualHome(profile: AiProfileEntity) {
        _isVirtualHomePickerOpen.value = false
        viewModelScope.launch {
            val companion = repository.getVirtualHomeCompanionOnce(profile.id)
            val userSpriteReady = !apiConfig.value.userSpritePath.isNullOrBlank()
            val aiSpriteReady = !companion?.aiSpritePath.isNullOrBlank()

            if (!userSpriteReady || !aiSpriteReady) {
                _activeVirtualHomeProfile.value = profile
                _activeVirtualHomeCompanion.value = companion
                _isVirtualHomeSetupOpen.value = true
            } else {
                val babyCheck = repository.evaluateVirtualHomeEntryBabyEvent(getApplication(), profile.id)
                val finalComp = babyCheck?.companion ?: companion
                if (babyCheck?.justArrived == true) {
                    _pendingBabyArrivalCompanion.value = finalComp
                }
                _activeVirtualHomeProfile.value = profile
                _activeVirtualHomeCompanion.value = finalComp
            }
        }
    }

    fun dismissVirtualHomeSetup() {
        _isVirtualHomeSetupOpen.value = false
        _activeVirtualHomeProfile.value = null
    }

    fun generateVirtualHomeSprites(
        userPhotoUri: Uri,
        aiPhotoUri: Uri,
        style: VirtualSpriteStyle
    ) {
        val profile = _activeVirtualHomeProfile.value ?: return
        viewModelScope.launch {
            val userPath = AvatarStorage.copyPickedVirtualHomePhoto(getApplication(), userPhotoUri, "user_photo")
            val aiPath = AvatarStorage.copyPickedVirtualHomePhoto(getApplication(), aiPhotoUri, "ai_photo")
            if (userPath != null && aiPath != null) {
                val res = repository.generateVirtualHomeSprites(
                    context = getApplication(),
                    personaId = profile.id,
                    userPhotoPath = userPath,
                    aiPhotoPath = aiPath,
                    style = style
                )
                res.onSuccess { comp ->
                    _isVirtualHomeSetupOpen.value = false
                    val babyCheck = repository.evaluateVirtualHomeEntryBabyEvent(getApplication(), profile.id)
                    val finalComp = babyCheck?.companion ?: comp
                    if (babyCheck?.justArrived == true) {
                        _pendingBabyArrivalCompanion.value = finalComp
                    }
                    _activeVirtualHomeCompanion.value = finalComp
                }
            }
        }
    }

    fun closeVirtualHomePlayground() {
        _activeVirtualHomeProfile.value = null
        _activeVirtualHomeCompanion.value = null
    }

    fun performVirtualHomeInteraction(actionKey: String, actionLabel: String) {
        val profile = _activeVirtualHomeProfile.value ?: return
        viewModelScope.launch {
            repository.performVirtualHomeInteraction(profile.id, actionKey, actionLabel)
            val updatedComp = repository.getVirtualHomeCompanionOnce(profile.id)
            if (updatedComp != null) {
                _activeVirtualHomeCompanion.value = updatedComp
            }
        }
    }

    fun saveVirtualHomePositions(userX: Float, userY: Float, aiX: Float, aiY: Float) {
        val profile = _activeVirtualHomeProfile.value ?: return
        viewModelScope.launch {
            repository.saveVirtualHomePositions(profile.id, userX, userY, aiX, aiY)
        }
    }

    fun dismissBabyArrivalDialog() {
        _pendingBabyArrivalCompanion.value = null
    }

    fun updateVirtualHomeBabyName(newName: String) {
        val comp = _pendingBabyArrivalCompanion.value ?: _activeVirtualHomeCompanion.value ?: return
        viewModelScope.launch {
            repository.updateVirtualHomeBabyName(comp.personaId, newName)
            val updated = repository.getVirtualHomeCompanionOnce(comp.personaId)
            if (updated != null) {
                _activeVirtualHomeCompanion.value = updated
            }
            _pendingBabyArrivalCompanion.value = null
        }
    }

    private val _aiTransferFeedback = MutableStateFlow<String?>(null)
    val aiTransferFeedback: StateFlow<String?> = _aiTransferFeedback.asStateFlow()

    fun clearAiTransferFeedback() {
        _aiTransferFeedback.value = null
    }

    fun exportAiCharacter(
        personaId: String,
        onResult: (com.example.data.local.AiExportResult?, String?) -> Unit
    ) {
        viewModelScope.launch {
            val res = com.example.data.local.AiCharacterTransferManager.exportAiToDownloads(
                context = getApplication(),
                chatDao = database.chatDao(),
                personaId = personaId
            )
            res.fold(
                onSuccess = { exportData ->
                    _aiTransferFeedback.value = "¡Personaje exportado con éxito a ${exportData.displayLocation}!"
                    onResult(exportData, null)
                },
                onFailure = { err ->
                    val msg = err.localizedMessage ?: "No se pudo exportar el personaje"
                    _aiTransferFeedback.value = "Error al exportar: $msg"
                    onResult(null, msg)
                }
            )
        }
    }

    fun exportAiCharacterToUri(
        personaId: String,
        targetUri: Uri,
        displayFileName: String?,
        onResult: (com.example.data.local.AiExportResult?, String?) -> Unit
    ) {
        viewModelScope.launch {
            val res = com.example.data.local.AiCharacterTransferManager.exportAiToUri(
                context = getApplication(),
                chatDao = database.chatDao(),
                personaId = personaId,
                targetUri = targetUri,
                displayFileName = displayFileName
            )
            res.fold(
                onSuccess = { exportData ->
                    _aiTransferFeedback.value = "¡Personaje exportado con éxito!"
                    onResult(exportData, null)
                },
                onFailure = { err ->
                    val msg = err.localizedMessage ?: "No se pudo exportar el personaje"
                    _aiTransferFeedback.value = "Error al exportar: $msg"
                    onResult(null, msg)
                }
            )
        }
    }

    fun importAiCharacter(
        sourceUri: Uri,
        onResult: (com.example.data.local.AiImportResult?, String?) -> Unit
    ) {
        viewModelScope.launch {
            val res = com.example.data.local.AiCharacterTransferManager.importAiBundleFromUri(
                context = getApplication(),
                database = database,
                configStore = configStore,
                sourceUri = sourceUri
            )
            res.fold(
                onSuccess = { importData ->
                    _aiTransferFeedback.value = "¡Personaje '${importData.profile.displayName()}' importado con éxito! (${importData.conversationCount} chats, ${importData.messageCount} mensajes)"
                    onResult(importData, null)
                },
                onFailure = { err ->
                    val msg = err.localizedMessage ?: "No se pudo importar el archivo"
                    _aiTransferFeedback.value = "Error al importar: $msg"
                    onResult(null, msg)
                }
            )
        }
    }

    fun recordMinigamePlayed(
        personaId: String,
        onRewarded: (ChatRepository.MinigameRewardResult) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.awardMinigameAffection(
                personaId = personaId,
                affectionGain = 10
            )
            onRewarded(result)
        }
    }

    override fun onCleared() {
        try {
            Firebase.auth.removeAuthStateListener(authStateListener)
        } catch (e: Exception) {
            // Ignore if Firebase not initialized
        }
        localNanoAiService.close()
        super.onCleared()
    }
}
