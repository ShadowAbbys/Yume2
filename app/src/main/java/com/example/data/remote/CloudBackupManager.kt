package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.data.local.AiDiaryPageEntity
import com.example.data.local.AiMacroEntity
import com.example.data.local.AiProfileEntity
import com.example.data.local.AvatarPreset
import com.example.data.local.AvatarStorage
import com.example.data.local.CalendarEventAuthor
import com.example.data.local.CalendarEventEntity
import com.example.data.local.ChatDao
import com.example.data.local.ConversationEntity
import com.example.data.local.MacroCategory
import com.example.data.local.MacroTriggerType
import com.example.data.local.MessageEntity
import com.example.data.local.MessageRole
import com.example.data.local.NotebookCoverStyle
import com.example.data.local.NotebookPaperStyle
import com.example.data.local.RelationshipStage
import com.example.data.local.ResponseStyle
import com.example.data.local.UserNotebookPageEntity
import com.example.data.local.VirtualHomeCompanionEntity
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
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

sealed interface CloudSyncState {
    data object Idle : CloudSyncState
    data object Syncing : CloudSyncState
    data class Synced(val syncedAtMillis: Long) : CloudSyncState
    data class Error(val message: String) : CloudSyncState
}

object CloudBackupManager {
    private const val TAG = "CloudBackupManager"

    private val syncMutex = Mutex()

    @Volatile
    private var restoredSessionUid: String? = null

    fun resetSessionTracking() {
        restoredSessionUid = null
    }

    fun sanitizeDocId(raw: String): String =
        raw.trim().replace(Regex("[^a-zA-Z0-9_.-]"), "_").take(120).ifBlank { "doc" }

    private fun conversationDocId(conv: ConversationEntity): String =
        "conv_${conv.createdAt}_${conv.id}"

    private fun messageDocId(msg: MessageEntity): String =
        "msg_${msg.timestamp}_${msg.id}"

    private fun macroDocId(macro: AiMacroEntity): String =
        "macro_${macro.createdAt}_${macro.id}"

    private fun calendarEventDocId(event: CalendarEventEntity): String =
        "cal_${event.createdAt}_${event.id}"

    private fun notebookPageDocId(page: UserNotebookPageEntity): String =
        "nb_${page.createdAt}_${page.id}"

    private fun aiDiaryDocId(page: AiDiaryPageEntity): String =
        sanitizeDocId("${page.personaId}__${page.dateKey}")

    private fun encodePngDataUri(path: String?, maxDimension: Int = 360, maxChars: Int = 160_000): String {
        val clean = path?.trim()?.takeIf { it.isNotBlank() } ?: return ""
        if (clean.startsWith("http://", ignoreCase = true) ||
            clean.startsWith("https://", ignoreCase = true) ||
            clean.startsWith("data:image/", ignoreCase = true)
        ) {
            return clean.take(maxChars + 64)
        }
        val encoded = AvatarStorage.encodeFileToSyncBase64(
            path = clean,
            maxDimension = maxDimension,
            maxChars = maxChars,
            preserveTransparencyPng = true
        ) ?: return AvatarStorage.encodeAvatarForCloudDataUri(
            path = clean,
            maxDimension = maxDimension,
            maxChars = maxChars
        ).orEmpty()
        return "data:image/png;base64,$encoded"
    }

    suspend fun syncAllUserDataToCloud(
        context: Context,
        chatDao: ChatDao,
        configStore: ApiConfigStore
    ): Result<Long> = withContext(Dispatchers.IO) {
        val user = Firebase.auth.currentUser ?: return@withContext Result.failure(Exception("No autenticado"))
        if (NetworkStatusHelper.isOffline(context)) {
            return@withContext Result.failure(Exception("Sin conexión a internet"))
        }
        syncMutex.withLock {
            val uid = user.uid
            val currentPath = "users/$uid"
            try {
                val db = FirestoreSyncManager.getFirestore(context)
                val userRef = db.collection("users").document(uid)
                val config = configStore.configFlow.first()

                // 1. Sync Config, Public Profile & User's Forum Posts author metadata
                syncConfigAndPublicProfile(
                    context = context,
                    db = db,
                    user = user,
                    config = config
                )

                val canPruneRemote = restoredSessionUid == uid

                // 2. Sync AI Profiles (including stats, perception, voice, avatars)
                val profiles = chatDao.getAllAiProfilesOnce()
                val profileDocIds = mutableSetOf<String>()
                profiles.forEach { profile ->
                    val docId = sanitizeDocId(profile.id)
                    profileDocIds.add(docId)
                    val avatarDataUri = AvatarStorage.encodeAvatarForCloudDataUri(
                        path = profile.avatarPath,
                        maxDimension = 256,
                        maxChars = 150_000
                    ).orEmpty()
                    val payload = mapOf(
                        "id" to profile.id.take(128),
                        "name" to profile.name.ifBlank { "Personaje IA" }.take(120),
                        "nickname" to profile.nickname.take(120),
                        "tagline" to profile.tagline.take(300),
                        "appearance" to profile.appearance.take(4000),
                        "personality" to profile.personality.take(8000),
                        "behaviorInstructions" to profile.behaviorInstructions.take(8000),
                        "responseStyle" to profile.responseStyle.take(40),
                        "avatarType" to profile.avatarType.take(60),
                        "avatarDataUri" to avatarDataUri,
                        "openingPrompt" to profile.openingPrompt.take(8000),
                        "voiceMode" to profile.voiceMode.take(40),
                        "voicePresetId" to profile.voicePresetId.take(60),
                        "voicePrompt" to profile.voicePrompt.take(2000),
                        "relationshipStage" to profile.relationshipStage.take(60),
                        "affection" to profile.affection,
                        "disgust" to profile.disgust,
                        "relationshipProgress" to profile.relationshipProgress,
                        "botUserPerception" to profile.botUserPerception.take(4000),
                        "isBuiltIn" to profile.isBuiltIn,
                        "updatedAt" to profile.updatedAt,
                        "cloudUpdatedAt" to FieldValue.serverTimestamp()
                    )
                    userRef.collection("ai_profiles").document(docId).set(payload).await()
                }
                if (canPruneRemote) {
                    val existingProfiles = userRef.collection("ai_profiles").get().await()
                    existingProfiles.documents.forEach { doc ->
                        if (doc.id !in profileDocIds) {
                            doc.reference.delete().await()
                        }
                    }
                }

                // 3. Sync Conversations + Messages
                val conversations = chatDao.getAllConversationsOnce().filter { it.id > 0L }
                val allMessagesByConv = chatDao.getAllMessagesOnce()
                    .filter { it.id > 0L && it.conversationId > 0L }
                    .groupBy { it.conversationId }
                val convDocIds = mutableSetOf<String>()

                for (conv in conversations) {
                    val convDocId = conversationDocId(conv)
                    convDocIds.add(convDocId)
                    val convRef = userRef.collection("conversations").document(convDocId)
                    val convPayload = mapOf(
                        "localId" to conv.id,
                        "title" to conv.title.take(240),
                        "personaId" to conv.personaId.take(128),
                        "personaName" to conv.personaName.take(120),
                        "personaTagline" to conv.personaTagline.take(300),
                        "lastMessagePreview" to conv.lastMessagePreview.take(1000),
                        "updatedAt" to conv.updatedAt,
                        "createdAt" to conv.createdAt,
                        "isGroup" to conv.isGroup,
                        "participantIds" to conv.participantIds.take(2000),
                        "isOfflineOnly" to conv.isOfflineOnly,
                        "isVisualNovel" to conv.isVisualNovel,
                        "cloudUpdatedAt" to FieldValue.serverTimestamp()
                    )
                    convRef.set(convPayload).await()

                    val msgs = allMessagesByConv[conv.id].orEmpty()
                    val remoteMsgsSnap = convRef.collection("messages").get().await()
                    val remoteMsgMap = remoteMsgsSnap.documents.associateBy { it.id }
                    val localMsgDocIds = mutableSetOf<String>()

                    msgs.forEach { msg ->
                        val msgDocId = messageDocId(msg)
                        localMsgDocIds.add(msgDocId)
                        val existingRemote = remoteMsgMap[msgDocId]
                        val needsWrite = if (existingRemote == null) {
                            true
                        } else {
                            (existingRemote.getString("content") ?: "") != msg.content.take(40000) ||
                                (existingRemote.getBoolean("isEdited") ?: false) != msg.isEdited ||
                                (existingRemote.getBoolean("hasStatDelta") ?: false) != msg.hasStatDelta ||
                                ((existingRemote.getLong("statAffectionDelta") ?: 0L).toInt()) != msg.statAffectionDelta ||
                                ((existingRemote.getLong("statDisgustDelta") ?: 0L).toInt()) != msg.statDisgustDelta ||
                                ((existingRemote.getLong("statProgressDelta") ?: 0L).toInt()) != msg.statProgressDelta ||
                                ((existingRemote.getLong("audioDurationMs") ?: 0L)) != msg.audioDurationMs ||
                                (existingRemote.getString("audioWaveform") ?: "") != msg.audioWaveform.take(500) ||
                                (!msg.audioPath.isNullOrBlank() && (existingRemote.getString("audioDataUri") ?: "").isBlank()) ||
                                (existingRemote.getString("choicesJson") ?: "[]") != msg.choicesJson.take(20000)
                        }
                        if (needsWrite) {
                            val imageDataUri = if (!msg.imagePath.isNullOrBlank()) {
                                AvatarStorage.encodeAnyImageToCloudDataUri(
                                    context = context,
                                    source = msg.imagePath,
                                    maxDimension = 840,
                                    maxChars = 400_000
                                ).orEmpty()
                            } else {
                                ""
                            }
                            val audioDataUri = if (!msg.audioPath.isNullOrBlank()) {
                                AvatarStorage.encodeChatAudioToCloudDataUri(
                                    path = msg.audioPath,
                                    maxChars = 380_000
                                ).orEmpty()
                            } else {
                                ""
                            }
                            val msgPayload = mapOf(
                                "localId" to msg.id,
                                "conversationLocalId" to msg.conversationId,
                                "role" to msg.role.take(32),
                                "content" to msg.content.take(40000),
                                "timestamp" to msg.timestamp,
                                "modelUsed" to msg.modelUsed.take(120),
                                "isEdited" to msg.isEdited,
                                "senderPersonaId" to (msg.senderPersonaId ?: "").take(128),
                                "statAffectionDelta" to msg.statAffectionDelta,
                                "statDisgustDelta" to msg.statDisgustDelta,
                                "statProgressDelta" to msg.statProgressDelta,
                                "hasStatDelta" to msg.hasStatDelta,
                                "imageDataUri" to imageDataUri,
                                "audioDataUri" to audioDataUri,
                                "audioDurationMs" to msg.audioDurationMs,
                                "audioWaveform" to msg.audioWaveform.take(500),
                                "choicesJson" to msg.choicesJson.take(20000),
                                "sceneMood" to msg.sceneMood.take(120),
                                "sceneLocation" to msg.sceneLocation.take(240),
                                "cloudUpdatedAt" to FieldValue.serverTimestamp()
                            )
                            convRef.collection("messages").document(msgDocId).set(msgPayload).await()
                        }
                    }

                    if (canPruneRemote) {
                        remoteMsgsSnap.documents.forEach { doc ->
                            if (doc.id !in localMsgDocIds) {
                                doc.reference.delete().await()
                            }
                        }
                    }
                }

                if (canPruneRemote) {
                    val existingConvs = userRef.collection("conversations").get().await()
                    for (convDoc in existingConvs.documents) {
                        if (convDoc.id !in convDocIds) {
                            deleteSubcollectionDocs(convDoc.reference.collection("messages"))
                            convDoc.reference.delete().await()
                        }
                    }
                }

                // 4. Sync AI Macros
                val macros = chatDao.getAllMacrosOnce().filter { it.id > 0L }
                val macroDocIds = mutableSetOf<String>()
                macros.forEach { macro ->
                    val docId = macroDocId(macro)
                    macroDocIds.add(docId)
                    val payload = mapOf(
                        "localId" to macro.id,
                        "personaId" to (macro.personaId ?: "").take(128),
                        "title" to macro.title.take(200),
                        "triggerType" to macro.triggerType.take(60),
                        "targetPackage" to macro.targetPackage.take(200),
                        "targetAppName" to macro.targetAppName.take(120),
                        "triggerContext" to macro.triggerContext.take(4000),
                        "cooldownMinutes" to macro.cooldownMinutes,
                        "isEnabled" to macro.isEnabled,
                        "lastTriggeredAt" to macro.lastTriggeredAt,
                        "createdAt" to macro.createdAt,
                        "isGlobal" to macro.isGlobal,
                        "category" to macro.category.take(80),
                        "assignedPersonaIds" to macro.assignedPersonaIds.take(2000),
                        "allowReply" to macro.allowReply,
                        "maxReplyTurns" to macro.maxReplyTurns,
                        "cloudUpdatedAt" to FieldValue.serverTimestamp()
                    )
                    userRef.collection("ai_macros").document(docId).set(payload).await()
                }
                if (canPruneRemote) {
                    val existingMacros = userRef.collection("ai_macros").get().await()
                    existingMacros.documents.forEach { doc ->
                        if (doc.id !in macroDocIds) {
                            doc.reference.delete().await()
                        }
                    }
                }

                // 5. Sync Calendar Events
                val events = chatDao.getAllCalendarEventsOnce().filter { it.id > 0L }
                val eventDocIds = mutableSetOf<String>()
                events.forEach { event ->
                    val docId = calendarEventDocId(event)
                    eventDocIds.add(docId)
                    val payload = mapOf(
                        "localId" to event.id,
                        "personaId" to event.personaId.take(128),
                        "dateKey" to event.dateKey.take(20),
                        "title" to event.title.take(200),
                        "description" to event.description.take(4000),
                        "authorType" to event.authorType.take(40),
                        "moodTag" to event.moodTag.take(120),
                        "createdAt" to event.createdAt,
                        "cloudUpdatedAt" to FieldValue.serverTimestamp()
                    )
                    userRef.collection("calendar_events").document(docId).set(payload).await()
                }
                if (canPruneRemote) {
                    val existingEvents = userRef.collection("calendar_events").get().await()
                    existingEvents.documents.forEach { doc ->
                        if (doc.id !in eventDocIds) {
                            doc.reference.delete().await()
                        }
                    }
                }

                // 6. Sync User Notebook Pages
                val notebookPages = chatDao.getUserNotebookPagesOnce().filter { it.id > 0L }
                val notebookDocIds = mutableSetOf<String>()
                notebookPages.forEach { page ->
                    val docId = notebookPageDocId(page)
                    notebookDocIds.add(docId)
                    val payload = mapOf(
                        "localId" to page.id,
                        "pageOrder" to page.pageOrder,
                        "title" to page.title.take(240),
                        "noteText" to page.noteText.take(40000),
                        "coverColorId" to page.coverColorId.take(60),
                        "paperStyle" to page.paperStyle.take(60),
                        "strokesJson" to page.strokesJson.take(700000),
                        "stickersJson" to page.stickersJson.take(100000),
                        "updatedAt" to page.updatedAt,
                        "createdAt" to page.createdAt,
                        "cloudUpdatedAt" to FieldValue.serverTimestamp()
                    )
                    userRef.collection("notebook_pages").document(docId).set(payload).await()
                }
                if (canPruneRemote) {
                    val existingPages = userRef.collection("notebook_pages").get().await()
                    existingPages.documents.forEach { doc ->
                        if (doc.id !in notebookDocIds) {
                            doc.reference.delete().await()
                        }
                    }
                }

                // 7. Sync AI Diary Pages
                val diaryPages = chatDao.getAllAiDiaryPagesOnce().filter { it.id > 0L }
                val diaryDocIds = mutableSetOf<String>()
                diaryPages.forEach { page ->
                    val docId = aiDiaryDocId(page)
                    diaryDocIds.add(docId)
                    val payload = mapOf(
                        "localId" to page.id,
                        "personaId" to page.personaId.take(128),
                        "dateKey" to page.dateKey.take(20),
                        "pageNumber" to page.pageNumber,
                        "isOriginPage" to page.isOriginPage,
                        "title" to page.title.take(240),
                        "content" to page.content.take(40000),
                        "moodTag" to page.moodTag.take(120),
                        "revisionCount" to page.revisionCount,
                        "lastSyncedMsgTimestamp" to page.lastSyncedMsgTimestamp,
                        "createdAt" to page.createdAt,
                        "updatedAt" to page.updatedAt,
                        "cloudUpdatedAt" to FieldValue.serverTimestamp()
                    )
                    userRef.collection("ai_diary_pages").document(docId).set(payload).await()
                }
                if (canPruneRemote) {
                    val existingDiaries = userRef.collection("ai_diary_pages").get().await()
                    existingDiaries.documents.forEach { doc ->
                        if (doc.id !in diaryDocIds) {
                            doc.reference.delete().await()
                        }
                    }
                }

                // 8. Sync Virtual Home Companions
                val companions = chatDao.getAllVirtualHomeCompanionsOnce()
                val companionDocIds = mutableSetOf<String>()
                companions.forEach { comp ->
                    val docId = sanitizeDocId(comp.personaId)
                    companionDocIds.add(docId)
                    val aiFullBodyUri = AvatarStorage.encodeAnyImageToCloudDataUri(
                        context = context,
                        source = comp.aiFullBodyPhotoPath,
                        maxDimension = 640,
                        maxChars = 160_000
                    ).orEmpty()
                    val aiSpriteUri = encodePngDataUri(
                        path = comp.aiSpritePath,
                        maxDimension = 360,
                        maxChars = 160_000
                    )
                    val babySpriteUri = encodePngDataUri(
                        path = comp.babySpritePath,
                        maxDimension = 320,
                        maxChars = 150_000
                    )
                    val payload = mapOf(
                        "personaId" to comp.personaId.take(128),
                        "aiFullBodyDataUri" to aiFullBodyUri,
                        "aiSpriteDataUri" to aiSpriteUri,
                        "aiSpriteDnaJson" to comp.aiSpriteDnaJson.take(20000),
                        "spriteStyleId" to comp.spriteStyleId.take(60),
                        "userPosX" to comp.userPosX.coerceIn(0f, 1f).toDouble(),
                        "userPosY" to comp.userPosY.coerceIn(0f, 1f).toDouble(),
                        "aiPosX" to comp.aiPosX.coerceIn(0f, 1f).toDouble(),
                        "aiPosY" to comp.aiPosY.coerceIn(0f, 1f).toDouble(),
                        "hasBaby" to comp.hasBaby,
                        "babyName" to comp.babyName.take(120),
                        "babySpriteDataUri" to babySpriteUri,
                        "babyDnaJson" to comp.babyDnaJson.take(20000),
                        "babyTraitsSummary" to comp.babyTraitsSummary.take(1000),
                        "babyArrivedAt" to comp.babyArrivedAt,
                        "totalInteractions" to comp.totalInteractions,
                        "updatedAt" to comp.updatedAt,
                        "cloudUpdatedAt" to FieldValue.serverTimestamp()
                    )
                    userRef.collection("virtual_home_companions").document(docId).set(payload).await()
                }
                if (canPruneRemote) {
                    val existingComps = userRef.collection("virtual_home_companions").get().await()
                    existingComps.documents.forEach { doc ->
                        if (doc.id !in companionDocIds) {
                            doc.reference.delete().await()
                        }
                    }
                }

                val now = System.currentTimeMillis()
                Log.d(TAG, "Backup completo sincronizado para UID=$uid")
                Result.success(now)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                try {
                    handleFirestoreError(e, OperationType.WRITE, currentPath)
                } catch (wrapped: Exception) {
                    Result.failure(wrapped)
                }
            }
        }
    }

    private suspend fun syncConfigAndPublicProfile(
        context: Context,
        db: FirebaseFirestore,
        user: FirebaseUser,
        config: ApiConfig
    ) {
        val uid = user.uid
        val resolvedName = config.userName.trim().ifBlank {
            user.displayName?.trim()?.takeIf { it.isNotBlank() }
                ?: user.email?.substringBefore("@")
                ?: "Usuario"
        }.take(120)
        val cleanUsername = ApiConfigStore.sanitizeUsername(config.userUsername).take(60)
        val cleanAbout = config.userAboutForAi.trim().take(4000)
        val cleanEmail = (user.email ?: "").take(200)

        val avatarSource = config.userAvatarPath
            ?: if (!config.hasUserProfile) user.photoUrl?.toString() else null
        val portablePhoto = AvatarStorage.encodeAnyImageToCloudDataUri(
            context = context,
            source = avatarSource,
            maxDimension = 256,
            maxChars = 100_000
        ).orEmpty()
        val portableFullBody = AvatarStorage.encodeAnyImageToCloudDataUri(
            context = context,
            source = config.userFullBodyPhotoPath,
            maxDimension = 640,
            maxChars = 140_000
        ).orEmpty()
        val portableSprite = encodePngDataUri(
            path = config.userSpritePath,
            maxDimension = 360,
            maxChars = 130_000
        )
        val portableWallpaper = AvatarStorage.encodeAnyImageToCloudDataUri(
            context = context,
            source = config.chatWallpaperPath,
            maxDimension = 1080,
            maxChars = 280_000
        ).orEmpty()

        val updatedStamp = config.clientUpdatedAt.takeIf { it > 0L } ?: System.currentTimeMillis()
        val configMap = buildMap<String, Any> {
            put("userName", resolvedName)
            put("userUsername", cleanUsername)
            put("userAvatarPath", (config.userAvatarPath ?: "").take(1200))
            put("userBannerPath", (config.userFullBodyPhotoPath ?: "").take(1200))
            put("userAboutForAi", cleanAbout)
            put("email", cleanEmail)
            put("displayName", resolvedName)
            put("username", cleanUsername)
            put("photoUrl", portablePhoto)
            put("userFullBodyDataUri", portableFullBody)
            put("userSpriteDataUri", portableSprite)
            put("userSpriteDnaJson", config.userSpriteDnaJson.take(20000))
            put("virtualHomeStyleId", config.virtualHomeStyleId.take(60))
            put("provider", config.provider.name)
            put("model", config.model.take(120))
            put("customBaseUrl", config.customBaseUrl.take(500))
            put("themeMode", config.themeMode.name)
            put("themePalette", config.themePalette.name)
            put("bubbleShapeStyle", config.bubbleShapeStyle.name)
            put("chatBackgroundStyle", config.chatBackgroundStyle.name)
            put("chatWallpaperDataUri", portableWallpaper)
            put("chatWallpaperOpacity", config.chatWallpaperOpacity.toDouble())
            put("chatWallpaperDim", config.chatWallpaperDim.toDouble())
            put("chatWallpaperBlurDp", config.chatWallpaperBlurDp.toDouble())
            put("chatWallpaperScaleMode", config.chatWallpaperScaleMode.name)
            put("chatBubbleOpacity", config.chatBubbleOpacity.toDouble())
            put("chatTextScale", config.chatTextScale.toDouble())
            config.customOutgoingBubbleColor?.let { put("customOutgoingBubbleColor", it) }
            config.customIncomingBubbleColor?.let { put("customIncomingBubbleColor", it) }
            put("macroOnboardingShown", config.macroOnboardingShown)
            put("betaWelcomeShown", config.betaWelcomeShown)
            put("appTutorialShown", config.appTutorialShown)
            put("chatReminderEnabled", config.chatReminderEnabled)
            put("chatReminderIntervalHours", config.chatReminderIntervalHours)
            put("offlineChatStorageMode", config.offlineChatStorageMode.name)
            put("appLanguage", config.appLanguage.name)
            put("deletedBuiltInPersonaIds", config.deletedBuiltInPersonaIds.take(50))
            put("customMacroCategories", config.customMacroCategories.take(100))
            put(
                "unlockedAchievements",
                com.example.data.local.ProfileAchievements.normalizeIds(config.unlockedAchievements)
            )
            put(
                "deliveredMilestonePromptKeys",
                config.deliveredMilestonePromptKeys.toList()
            )
            put("updatedAt", updatedStamp)
            put("cloudUpdatedAt", FieldValue.serverTimestamp())
        }

        val userRef = db.collection("users").document(uid)
        userRef.collection("preferences").document("config").set(configMap).await()

        val profileRef = db.collection("profiles").document(uid)
        db.runTransaction { transaction ->
            val snapshot = transaction.get(profileRef)
            val followers = (snapshot.get("followersList") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            val following = (snapshot.get("followingList") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            val remoteAchievements = (snapshot.get("unlockedAchievements") as? List<*>)
                ?.mapNotNull { it as? String }
                ?: emptyList()
            val mergedAchievements = com.example.data.local.ProfileAchievements.normalizeIds(
                remoteAchievements + config.unlockedAchievements
            )

            val publicProfileMap = mapOf(
                "userId" to uid,
                "displayName" to resolvedName,
                "username" to cleanUsername,
                "email" to cleanEmail,
                "photoUrl" to portablePhoto,
                "bannerPath" to portableFullBody,
                "aboutForAi" to cleanAbout,
                "followersList" to followers,
                "followingList" to following,
                "followersCount" to followers.size,
                "followingCount" to following.size,
                "isDeveloper" to config.isDeveloperMode,
                "unlockedAchievements" to mergedAchievements,
                "updatedAt" to System.currentTimeMillis()
            )
            transaction.set(profileRef, publicProfileMap, SetOptions.merge())
        }.await()

        // Keep user's YumeFeed post author snapshot up-to-date
        runCatching {
            val myPosts = db.collection("forum_posts")
                .whereEqualTo("authorId", uid)
                .limit(50L)
                .get()
                .await()
            val postAvatar = AvatarStorage.encodeAnyImageToCloudDataUri(
                context = context,
                source = avatarSource,
                maxDimension = 200,
                maxChars = 85_000
            ).orEmpty()
            myPosts.documents.forEach { doc ->
                val curName = doc.getString("authorName").orEmpty()
                val curUsername = doc.getString("authorUsername").orEmpty()
                val curAvatar = doc.getString("authorAvatarPath").orEmpty()
                if (curName != resolvedName || curUsername != cleanUsername || curAvatar != postAvatar) {
                    doc.reference.update(
                        mapOf(
                            "authorName" to resolvedName,
                            "authorUsername" to cleanUsername,
                            "authorAvatarPath" to postAvatar
                        )
                    ).await()
                }
            }
        }
    }

    suspend fun restoreOrMergeFromCloud(
        context: Context,
        chatDao: ChatDao,
        configStore: ApiConfigStore,
        isAccountSwitch: Boolean
    ): Result<Long> = withContext(Dispatchers.IO) {
        val user = Firebase.auth.currentUser ?: return@withContext Result.failure(Exception("No autenticado"))
        syncMutex.withLock {
            val uid = user.uid
            try {
                if (isAccountSwitch) {
                    chatDao.clearAllUserDataForAccountSwitch()
                    configStore.clearForAccountSwitch()
                    AvatarStorage.clearAllUserMediaForAccountSwitch(context)
                    restoredSessionUid = null
                }

                val db = FirestoreSyncManager.getFirestore(context)
                val userRef = db.collection("users").document(uid)

                // 1. Restore Preferences & Profile Config
                val localBefore = configStore.configFlow.first()
                val configSnap = userRef.collection("preferences").document("config").get().await()
                val publicProfileSnap = if (!configSnap.exists()) {
                    runCatching { db.collection("profiles").document(uid).get().await() }.getOrNull()
                } else {
                    null
                }

                var restoredDeletedBuiltIns: Set<String> = localBefore.deletedBuiltInPersonaIds
                var cloudHadAnyData = false

                if (configSnap.exists()) {
                    cloudHadAnyData = true
                    val cloudUpdatedAt = (configSnap.get("updatedAt") as? Number)?.toLong() ?: 0L
                    val cloudWins = isAccountSwitch ||
                        localBefore.clientUpdatedAt == 0L ||
                        cloudUpdatedAt >= localBefore.clientUpdatedAt

                    val cloudDeletedBuiltIns = (configSnap.get("deletedBuiltInPersonaIds") as? List<*>)
                        ?.mapNotNull { it as? String }
                        ?.map { it.trim() }
                        ?.filter { it.isNotBlank() }
                        ?.toSet()
                        ?: emptySet()
                    restoredDeletedBuiltIns = if (isAccountSwitch || localBefore.clientUpdatedAt == 0L) {
                        cloudDeletedBuiltIns
                    } else {
                        localBefore.deletedBuiltInPersonaIds + cloudDeletedBuiltIns
                    }

                    val cloudCategories = (configSnap.get("customMacroCategories") as? List<*>)
                        ?.mapNotNull { it as? String }
                        ?.map { it.trim() }
                        ?.filter { it.isNotBlank() }
                        ?: emptyList()
                    val mergedCategories = if (isAccountSwitch || localBefore.clientUpdatedAt == 0L) {
                        cloudCategories.distinct()
                    } else {
                        (cloudCategories + localBefore.customMacroCategories).distinctBy { it.lowercase() }
                    }
                    val cloudAchievements = com.example.data.local.ProfileAchievements.normalizeIds(
                        (configSnap.get("unlockedAchievements") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                    )
                    val mergedAchievements = if (isAccountSwitch) {
                        cloudAchievements
                    } else {
                        com.example.data.local.ProfileAchievements.normalizeIds(
                            cloudAchievements + localBefore.unlockedAchievements
                        )
                    }
                    val cloudDeliveredMilestones = (configSnap.get("deliveredMilestonePromptKeys") as? List<*>)
                        ?.mapNotNull { it as? String }
                        ?.map { it.trim() }
                        ?.filter { it.isNotBlank() }
                        ?.toSet()
                        ?: emptySet()
                    val mergedDeliveredMilestones = if (isAccountSwitch) {
                        cloudDeliveredMilestones
                    } else {
                        cloudDeliveredMilestones + localBefore.deliveredMilestonePromptKeys
                    }

                    if (cloudWins) {
                        val photoSource = configSnap.getString("photoUrl").orEmpty()
                        val decodedAvatarPath = AvatarStorage.decodeCloudDataUriToFile(
                            context = context,
                            source = photoSource,
                            subDir = AvatarStorage.SYNC_DIR_AVATARS,
                            fileNamePrefix = "user_avatar_${sanitizeDocId(uid)}"
                        ) ?: ""

                        val fullBodySource = configSnap.getString("userFullBodyDataUri").orEmpty()
                        val decodedFullBodyPath = AvatarStorage.decodeCloudDataUriToFile(
                            context = context,
                            source = fullBodySource,
                            subDir = AvatarStorage.SYNC_DIR_VIRTUAL_HOME,
                            fileNamePrefix = "user_fullbody_${sanitizeDocId(uid)}"
                        ) ?: ""

                        val spriteSource = configSnap.getString("userSpriteDataUri").orEmpty()
                        val decodedSpritePath = AvatarStorage.decodeCloudDataUriToFile(
                            context = context,
                            source = spriteSource,
                            subDir = AvatarStorage.SYNC_DIR_VIRTUAL_HOME,
                            fileNamePrefix = "user_sprite_${sanitizeDocId(uid)}"
                        ) ?: ""

                        val wallpaperSource = configSnap.getString("chatWallpaperDataUri").orEmpty()
                        val decodedWallpaperPath = AvatarStorage.decodeCloudDataUriToFile(
                            context = context,
                            source = wallpaperSource,
                            subDir = AvatarStorage.SYNC_DIR_WALLPAPERS,
                            fileNamePrefix = "wallpaper_${sanitizeDocId(uid)}"
                        ) ?: ""

                        val cloudProvider = configSnap.getString("provider")?.let { raw ->
                            AiProvider.entries.firstOrNull { it.name == raw }
                        }
                        val cloudThemeMode = configSnap.getString("themeMode")?.let { raw ->
                            ThemeMode.entries.firstOrNull { it.name == raw }
                        }
                        val cloudPalette = configSnap.getString("themePalette")?.let { raw ->
                            AppThemePalette.entries.firstOrNull { it.name == raw }
                        }
                        val cloudBubbleShape = configSnap.getString("bubbleShapeStyle")?.let { raw ->
                            BubbleShapeStyle.entries.firstOrNull { it.name == raw }
                        }
                        val cloudChatBg = configSnap.getString("chatBackgroundStyle")?.let { raw ->
                            ChatBackgroundStyle.entries.firstOrNull { it.name == raw }
                        }
                        val cloudWallpaperScale = configSnap.getString("chatWallpaperScaleMode")?.let { raw ->
                            ChatWallpaperScaleMode.entries.firstOrNull { it.name == raw }
                        }
                        val cloudOfflineStorage = configSnap.getString("offlineChatStorageMode")?.let { raw ->
                            OfflineChatStorageMode.entries.firstOrNull { it.name == raw }
                        }
                        val cloudLang = configSnap.getString("appLanguage")?.let { raw ->
                            AppLanguage.entries.firstOrNull { it.name == raw }
                        }

                        configStore.applyCloudConfig(
                            userName = configSnap.getString("userName"),
                            userUsername = configSnap.getString("userUsername"),
                            userAvatarPath = decodedAvatarPath,
                            userFullBodyPhotoPath = decodedFullBodyPath,
                            userSpritePath = decodedSpritePath,
                            userSpriteDnaJson = configSnap.getString("userSpriteDnaJson"),
                            virtualHomeStyleId = configSnap.getString("virtualHomeStyleId"),
                            userAboutForAi = configSnap.getString("userAboutForAi"),
                            provider = cloudProvider,
                            model = configSnap.getString("model"),
                            customBaseUrl = configSnap.getString("customBaseUrl"),
                            themeMode = cloudThemeMode,
                            themePalette = cloudPalette,
                            bubbleShapeStyle = cloudBubbleShape,
                            chatBackgroundStyle = cloudChatBg,
                            chatWallpaperPath = decodedWallpaperPath,
                            chatWallpaperOpacity = (configSnap.get("chatWallpaperOpacity") as? Number)?.toFloat(),
                            chatWallpaperDim = (configSnap.get("chatWallpaperDim") as? Number)?.toFloat(),
                            chatWallpaperBlurDp = (configSnap.get("chatWallpaperBlurDp") as? Number)?.toFloat(),
                            chatWallpaperScaleMode = cloudWallpaperScale,
                            chatBubbleOpacity = (configSnap.get("chatBubbleOpacity") as? Number)?.toFloat(),
                            chatTextScale = (configSnap.get("chatTextScale") as? Number)?.toFloat(),
                            customOutgoingBubbleColor = (configSnap.get("customOutgoingBubbleColor") as? Number)?.toLong(),
                            customIncomingBubbleColor = (configSnap.get("customIncomingBubbleColor") as? Number)?.toLong(),
                            hasCustomOutgoingColorField = true,
                            hasCustomIncomingColorField = true,
                            macroOnboardingShown = configSnap.getBoolean("macroOnboardingShown"),
                            betaWelcomeShown = configSnap.getBoolean("betaWelcomeShown"),
                            appTutorialShown = configSnap.getBoolean("appTutorialShown"),
                            chatReminderEnabled = configSnap.getBoolean("chatReminderEnabled"),
                            chatReminderIntervalHours = (configSnap.get("chatReminderIntervalHours") as? Number)?.toInt(),
                            offlineChatStorageMode = cloudOfflineStorage,
                            appLanguage = cloudLang,
                            deletedBuiltInPersonaIds = restoredDeletedBuiltIns,
                            customMacroCategories = mergedCategories,
                            unlockedAchievements = mergedAchievements,
                            deliveredMilestonePromptKeys = mergedDeliveredMilestones,
                            updatedAt = cloudUpdatedAt
                        )
                    } else {
                        configStore.applyCloudConfig(
                            userName = null,
                            userUsername = null,
                            userAvatarPath = null,
                            userFullBodyPhotoPath = null,
                            userSpritePath = null,
                            userSpriteDnaJson = null,
                            virtualHomeStyleId = null,
                            userAboutForAi = null,
                            provider = null,
                            model = null,
                            customBaseUrl = null,
                            themeMode = null,
                            themePalette = null,
                            bubbleShapeStyle = null,
                            chatBackgroundStyle = null,
                            chatWallpaperPath = null,
                            chatWallpaperOpacity = null,
                            chatWallpaperDim = null,
                            chatWallpaperBlurDp = null,
                            chatWallpaperScaleMode = null,
                            chatBubbleOpacity = null,
                            chatTextScale = null,
                            customOutgoingBubbleColor = null,
                            customIncomingBubbleColor = null,
                            hasCustomOutgoingColorField = false,
                            hasCustomIncomingColorField = false,
                            macroOnboardingShown = null,
                            betaWelcomeShown = null,
                            appTutorialShown = null,
                            chatReminderEnabled = null,
                            chatReminderIntervalHours = null,
                            offlineChatStorageMode = null,
                            appLanguage = null,
                            deletedBuiltInPersonaIds = restoredDeletedBuiltIns,
                            customMacroCategories = mergedCategories,
                            unlockedAchievements = mergedAchievements,
                            deliveredMilestonePromptKeys = mergedDeliveredMilestones,
                            updatedAt = 0L
                        )
                    }
                } else if (publicProfileSnap != null && publicProfileSnap.exists()) {
                    cloudHadAnyData = true
                    val photoUrl = publicProfileSnap.getString("photoUrl").orEmpty()
                    val decodedAvatarPath = AvatarStorage.decodeCloudDataUriToFile(
                        context = context,
                        source = photoUrl,
                        subDir = AvatarStorage.SYNC_DIR_AVATARS,
                        fileNamePrefix = "user_avatar_${sanitizeDocId(uid)}"
                    ) ?: ""
                    val bannerUrl = publicProfileSnap.getString("bannerPath").orEmpty()
                    val decodedBannerPath = AvatarStorage.decodeCloudDataUriToFile(
                        context = context,
                        source = bannerUrl,
                        subDir = AvatarStorage.SYNC_DIR_VIRTUAL_HOME,
                        fileNamePrefix = "user_fullbody_${sanitizeDocId(uid)}"
                    ) ?: ""
                    configStore.applyCloudConfig(
                        userName = publicProfileSnap.getString("displayName"),
                        userUsername = publicProfileSnap.getString("username"),
                        userAvatarPath = decodedAvatarPath,
                        userFullBodyPhotoPath = decodedBannerPath,
                        userSpritePath = null,
                        userSpriteDnaJson = null,
                        virtualHomeStyleId = null,
                        userAboutForAi = publicProfileSnap.getString("aboutForAi"),
                        provider = null,
                        model = null,
                        customBaseUrl = null,
                        themeMode = null,
                        themePalette = null,
                        bubbleShapeStyle = null,
                        chatBackgroundStyle = null,
                        chatWallpaperPath = null,
                        chatWallpaperOpacity = null,
                        chatWallpaperDim = null,
                        chatWallpaperBlurDp = null,
                        chatWallpaperScaleMode = null,
                        chatBubbleOpacity = null,
                        chatTextScale = null,
                        customOutgoingBubbleColor = null,
                        customIncomingBubbleColor = null,
                        hasCustomOutgoingColorField = false,
                        hasCustomIncomingColorField = false,
                        macroOnboardingShown = null,
                        betaWelcomeShown = null,
                        appTutorialShown = null,
                        chatReminderEnabled = null,
                        chatReminderIntervalHours = null,
                        offlineChatStorageMode = null,
                        appLanguage = null,
                        deletedBuiltInPersonaIds = null,
                        customMacroCategories = null,
                        unlockedAchievements = com.example.data.local.ProfileAchievements.normalizeIds(
                            (publicProfileSnap.get("unlockedAchievements") as? List<*>)
                                ?.mapNotNull { it as? String }
                                ?: emptyList()
                        ),
                        updatedAt = 0L
                    )
                }

                // 2. Restore AI Profiles
                val cloudProfilesSnap = userRef.collection("ai_profiles").get().await()
                if (!cloudProfilesSnap.isEmpty) {
                    cloudHadAnyData = true
                }
                val cloudProfilesById = mutableMapOf<String, AiProfileEntity>()
                for (doc in cloudProfilesSnap.documents) {
                    val profile = doc.toAiProfileEntity(context) ?: continue
                    cloudProfilesById[profile.id] = profile
                    val localExisting = chatDao.getAiProfile(profile.id)
                    if (localExisting == null || isAccountSwitch || profile.updatedAt >= localExisting.updatedAt) {
                        val finalAvatarPath = profile.avatarPath ?: localExisting?.avatarPath
                        chatDao.insertAiProfile(profile.copy(avatarPath = finalAvatarPath))
                    }
                }
                // Respect deleted built-in personas when restoring on a fresh device
                restoredDeletedBuiltIns.forEach { deletedId ->
                    if (deletedId !in cloudProfilesById) {
                        chatDao.deleteSingleConversationsForPersona(deletedId)
                        chatDao.deleteAiProfileById(deletedId)
                    }
                }

                val availableProfileIds = chatDao.getAllAiProfilesOnce().map { it.id }.toSet()

                // 3. Restore Conversations & Messages
                val cloudConvsSnap = userRef.collection("conversations").get().await()
                if (!cloudConvsSnap.isEmpty) {
                    cloudHadAnyData = true
                }
                val localConvs = chatDao.getAllConversationsOnce().toMutableList()
                val usedConvIds = localConvs.map { it.id }.toMutableSet()
                val usedMsgIds = chatDao.getAllMessagesOnce().map { it.id }.toMutableSet()

                for (convDoc in cloudConvsSnap.documents) {
                    val cloudConv = convDoc.toConversationEntity() ?: continue
                    val existingLocalConv = localConvs.firstOrNull { local ->
                        (local.id == cloudConv.id && local.createdAt == cloudConv.createdAt) ||
                            (!cloudConv.isGroup && !local.isGroup &&
                                local.personaId == cloudConv.personaId &&
                                local.isVisualNovel == cloudConv.isVisualNovel &&
                                local.isOfflineOnly == cloudConv.isOfflineOnly)
                    }

                    val mappedConvId = if (existingLocalConv != null) {
                        if (isAccountSwitch || cloudConv.updatedAt > existingLocalConv.updatedAt) {
                            chatDao.updateConversation(
                                cloudConv.copy(id = existingLocalConv.id)
                            )
                        }
                        existingLocalConv.id
                    } else {
                        val targetId = if (cloudConv.id > 0L && usedConvIds.add(cloudConv.id)) {
                            cloudConv.id
                        } else {
                            0L
                        }
                        val insertedId = chatDao.insertConversation(cloudConv.copy(id = targetId))
                        usedConvIds.add(insertedId)
                        localConvs.add(cloudConv.copy(id = insertedId))
                        insertedId
                    }

                    val existingMessages = chatDao.getMessagesOnce(mappedConvId).toMutableList()
                    val cloudMsgsSnap = convDoc.reference.collection("messages").get().await()
                    val cloudMsgs = cloudMsgsSnap.documents.mapNotNull { doc ->
                        doc.toMessageEntity(context, mappedConvId, doc.id)
                    }.sortedWith(compareBy<MessageEntity> { it.timestamp }.thenBy { it.id })

                    for (cloudMsg in cloudMsgs) {
                        val matchingLocal = existingMessages.firstOrNull { local ->
                            (local.id == cloudMsg.id && local.timestamp == cloudMsg.timestamp) ||
                                (local.timestamp == cloudMsg.timestamp &&
                                    local.role == cloudMsg.role &&
                                    (local.content == cloudMsg.content || cloudMsg.isEdited))
                        }
                        if (matchingLocal == null) {
                            val targetMsgId = if (cloudMsg.id > 0L && usedMsgIds.add(cloudMsg.id)) {
                                cloudMsg.id
                            } else {
                                0L
                            }
                            val insertedMsgId = chatDao.insertMessage(cloudMsg.copy(id = targetMsgId))
                            usedMsgIds.add(insertedMsgId)
                            existingMessages.add(cloudMsg.copy(id = insertedMsgId))
                        } else {
                            val needsUpdate = isAccountSwitch ||
                                (cloudMsg.isEdited && (!matchingLocal.isEdited || cloudMsg.content != matchingLocal.content)) ||
                                (cloudMsg.hasStatDelta && !matchingLocal.hasStatDelta) ||
                                (cloudMsg.imagePath != null && matchingLocal.imagePath == null) ||
                                (cloudMsg.audioPath != null && matchingLocal.audioPath == null)
                            if (needsUpdate) {
                                chatDao.insertMessage(
                                    cloudMsg.copy(
                                        id = matchingLocal.id,
                                        imagePath = cloudMsg.imagePath ?: matchingLocal.imagePath,
                                        audioPath = cloudMsg.audioPath ?: matchingLocal.audioPath
                                    )
                                )
                            }
                        }
                    }
                }

                // 4. Restore AI Macros
                val cloudMacrosSnap = userRef.collection("ai_macros").get().await()
                if (!cloudMacrosSnap.isEmpty) {
                    cloudHadAnyData = true
                }
                val localMacros = chatDao.getAllMacrosOnce().toMutableList()
                val usedMacroIds = localMacros.map { it.id }.toMutableSet()
                for (doc in cloudMacrosSnap.documents) {
                    val cloudMacro = doc.toAiMacroEntity(availableProfileIds) ?: continue
                    val existing = localMacros.firstOrNull { local ->
                        (local.id == cloudMacro.id && local.createdAt == cloudMacro.createdAt) ||
                            (local.createdAt == cloudMacro.createdAt &&
                                local.title == cloudMacro.title &&
                                local.targetPackage == cloudMacro.targetPackage)
                    }
                    if (existing == null) {
                        val targetId = if (cloudMacro.id > 0L && usedMacroIds.add(cloudMacro.id)) {
                            cloudMacro.id
                        } else {
                            0L
                        }
                        val insertedId = chatDao.insertMacro(cloudMacro.copy(id = targetId))
                        usedMacroIds.add(insertedId)
                        localMacros.add(cloudMacro.copy(id = insertedId))
                    } else if (isAccountSwitch || cloudMacro.lastTriggeredAt > existing.lastTriggeredAt) {
                        chatDao.updateMacro(cloudMacro.copy(id = existing.id))
                    }
                }

                // 5. Restore Calendar Events
                val cloudEventsSnap = userRef.collection("calendar_events").get().await()
                if (!cloudEventsSnap.isEmpty) {
                    cloudHadAnyData = true
                }
                val localEvents = chatDao.getAllCalendarEventsOnce().toMutableList()
                val usedEventIds = localEvents.map { it.id }.toMutableSet()
                for (doc in cloudEventsSnap.documents) {
                    val cloudEvent = doc.toCalendarEventEntity() ?: continue
                    if (cloudEvent.personaId !in availableProfileIds) continue
                    val existing = localEvents.firstOrNull { local ->
                        (local.id == cloudEvent.id && local.createdAt == cloudEvent.createdAt) ||
                            (local.personaId == cloudEvent.personaId &&
                                local.dateKey == cloudEvent.dateKey &&
                                local.createdAt == cloudEvent.createdAt &&
                                local.title == cloudEvent.title)
                    }
                    if (existing == null) {
                        val targetId = if (cloudEvent.id > 0L && usedEventIds.add(cloudEvent.id)) {
                            cloudEvent.id
                        } else {
                            0L
                        }
                        val insertedId = chatDao.insertCalendarEvent(cloudEvent.copy(id = targetId))
                        usedEventIds.add(insertedId)
                        localEvents.add(cloudEvent.copy(id = insertedId))
                    }
                }

                // 6. Restore User Notebook Pages
                val cloudPagesSnap = userRef.collection("notebook_pages").get().await()
                if (!cloudPagesSnap.isEmpty) {
                    cloudHadAnyData = true
                    val currentLocalPages = chatDao.getUserNotebookPagesOnce()
                    // Remove empty untouched auto-seeded placeholder page so cloud pages restore cleanly
                    if (currentLocalPages.size == 1) {
                        val lone = currentLocalPages.first()
                        val isUntouchedDefault = lone.title.isBlank() &&
                            lone.noteText.isBlank() &&
                            lone.strokesJson == "[]" &&
                            lone.stickersJson == "[]"
                        if (isUntouchedDefault) {
                            chatDao.deleteUserNotebookPageById(lone.id)
                        }
                    }
                }
                val localPages = chatDao.getUserNotebookPagesOnce().toMutableList()
                val usedPageIds = localPages.map { it.id }.toMutableSet()
                for (doc in cloudPagesSnap.documents) {
                    val cloudPage = doc.toUserNotebookPageEntity() ?: continue
                    val existing = localPages.firstOrNull { local ->
                        (local.id == cloudPage.id && local.createdAt == cloudPage.createdAt) ||
                            (local.createdAt == cloudPage.createdAt && local.pageOrder == cloudPage.pageOrder)
                    }
                    if (existing == null) {
                        val targetId = if (cloudPage.id > 0L && usedPageIds.add(cloudPage.id)) {
                            cloudPage.id
                        } else {
                            0L
                        }
                        val insertedId = chatDao.insertUserNotebookPage(cloudPage.copy(id = targetId))
                        usedPageIds.add(insertedId)
                        localPages.add(cloudPage.copy(id = insertedId))
                    } else if (isAccountSwitch || cloudPage.updatedAt > existing.updatedAt) {
                        chatDao.updateUserNotebookPage(cloudPage.copy(id = existing.id))
                    }
                }

                // 7. Restore AI Diary Pages
                val cloudDiariesSnap = userRef.collection("ai_diary_pages").get().await()
                if (!cloudDiariesSnap.isEmpty) {
                    cloudHadAnyData = true
                }
                val usedDiaryIds = chatDao.getAllAiDiaryPagesOnce().map { it.id }.toMutableSet()
                for (doc in cloudDiariesSnap.documents) {
                    val cloudDiary = doc.toAiDiaryPageEntity() ?: continue
                    if (cloudDiary.personaId !in availableProfileIds) continue
                    val existing = chatDao.getAiDiaryPageByDateOnce(cloudDiary.personaId, cloudDiary.dateKey)
                    if (existing == null) {
                        val targetId = if (cloudDiary.id > 0L && usedDiaryIds.add(cloudDiary.id)) {
                            cloudDiary.id
                        } else {
                            0L
                        }
                        val insertedId = chatDao.insertAiDiaryPage(cloudDiary.copy(id = targetId))
                        usedDiaryIds.add(insertedId)
                    } else if (isAccountSwitch ||
                        cloudDiary.updatedAt > existing.updatedAt ||
                        cloudDiary.revisionCount > existing.revisionCount
                    ) {
                        chatDao.updateAiDiaryPage(cloudDiary.copy(id = existing.id))
                    }
                }

                // 8. Restore Virtual Home Companions
                val cloudCompsSnap = userRef.collection("virtual_home_companions").get().await()
                if (!cloudCompsSnap.isEmpty) {
                    cloudHadAnyData = true
                }
                for (doc in cloudCompsSnap.documents) {
                    val cloudComp = doc.toVirtualHomeCompanionEntity(context) ?: continue
                    if (cloudComp.personaId !in availableProfileIds) continue
                    val existing = chatDao.getVirtualHomeCompanionOnce(cloudComp.personaId)
                    if (existing == null || isAccountSwitch || cloudComp.updatedAt > existing.updatedAt) {
                        chatDao.upsertVirtualHomeCompanion(
                            cloudComp.copy(
                                aiFullBodyPhotoPath = cloudComp.aiFullBodyPhotoPath ?: existing?.aiFullBodyPhotoPath,
                                aiSpritePath = cloudComp.aiSpritePath ?: existing?.aiSpritePath,
                                babySpritePath = cloudComp.babySpritePath ?: existing?.babySpritePath
                            )
                        )
                    }
                }

                restoredSessionUid = uid
                configStore.setAccountSessionInfo(
                    uid = uid,
                    email = user.email,
                    displayName = user.displayName,
                    photoUrl = user.photoUrl?.toString()
                )
                Log.d(TAG, "Restauración completada para UID=$uid (cloudHadAnyData=$cloudHadAnyData)")
                Result.success(System.currentTimeMillis())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                try {
                    handleFirestoreError(e, OperationType.GET, "users/$uid")
                } catch (wrapped: Exception) {
                    Result.failure(wrapped)
                }
            }
        }
    }

    suspend fun deleteAiProfileFromCloud(context: Context, profileId: String) = withContext(Dispatchers.IO) {
        val user = Firebase.auth.currentUser ?: return@withContext
        if (profileId.isBlank() || NetworkStatusHelper.isOffline(context)) return@withContext
        runCatching {
            val db = FirestoreSyncManager.getFirestore(context)
            db.collection("users").document(user.uid)
                .collection("ai_profiles").document(sanitizeDocId(profileId))
                .delete().await()
        }.onFailure { e ->
            if (e is CancellationException) throw e
            Log.w(TAG, "Error deleting AI profile $profileId from cloud", e)
        }
    }

    suspend fun deleteConversationFromCloud(context: Context, conv: ConversationEntity) = withContext(Dispatchers.IO) {
        val user = Firebase.auth.currentUser ?: return@withContext
        if (conv.id <= 0L || NetworkStatusHelper.isOffline(context)) return@withContext
        runCatching {
            val db = FirestoreSyncManager.getFirestore(context)
            val convRef = db.collection("users").document(user.uid)
                .collection("conversations").document(conversationDocId(conv))
            deleteSubcollectionDocs(convRef.collection("messages"))
            convRef.delete().await()
        }.onFailure { e ->
            if (e is CancellationException) throw e
            Log.w(TAG, "Error deleting conversation ${conv.id} from cloud", e)
        }
    }

    private suspend fun deleteSubcollectionDocs(collectionRef: com.google.firebase.firestore.CollectionReference) {
        val snap = collectionRef.get().await()
        snap.documents.forEach { it.reference.delete().await() }
    }

    private suspend fun DocumentSnapshot.toAiProfileEntity(context: Context): AiProfileEntity? {
        val data = data ?: return null
        val id = (data["id"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val name = (data["name"] as? String)?.takeIf { it.isNotBlank() } ?: "Personaje IA"
        val avatarDataUri = data["avatarDataUri"] as? String
        val avatarPath = AvatarStorage.decodeCloudDataUriToFile(
            context = context,
            source = avatarDataUri,
            subDir = AvatarStorage.SYNC_DIR_AVATARS,
            fileNamePrefix = "ai_avatar_${sanitizeDocId(id)}"
        )
        return AiProfileEntity(
            id = id,
            name = name,
            nickname = data["nickname"] as? String ?: "",
            tagline = data["tagline"] as? String ?: "",
            appearance = data["appearance"] as? String ?: "",
            personality = data["personality"] as? String ?: "",
            behaviorInstructions = data["behaviorInstructions"] as? String ?: "",
            responseStyle = data["responseStyle"] as? String ?: ResponseStyle.BALANCED,
            avatarType = data["avatarType"] as? String ?: AvatarPreset.ORB,
            avatarPath = avatarPath,
            openingPrompt = data["openingPrompt"] as? String ?: "",
            voiceMode = data["voiceMode"] as? String ?: VoiceConfigMode.BANK,
            voicePresetId = data["voicePresetId"] as? String ?: "sweet_soft",
            voicePrompt = data["voicePrompt"] as? String ?: "",
            relationshipStage = data["relationshipStage"] as? String ?: RelationshipStage.ACQUAINTANCES,
            affection = (data["affection"] as? Number)?.toInt() ?: 20,
            disgust = (data["disgust"] as? Number)?.toInt() ?: 0,
            relationshipProgress = (data["relationshipProgress"] as? Number)?.toInt() ?: 10,
            botUserPerception = data["botUserPerception"] as? String ?: "",
            isBuiltIn = data["isBuiltIn"] as? Boolean ?: false,
            updatedAt = (data["updatedAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    private fun DocumentSnapshot.toConversationEntity(): ConversationEntity? {
        val data = data ?: return null
        val localId = (data["localId"] as? Number)?.toLong() ?: 0L
        return ConversationEntity(
            id = localId.coerceAtLeast(0L),
            title = data["title"] as? String ?: "Chat",
            personaId = data["personaId"] as? String ?: "",
            personaName = data["personaName"] as? String ?: "",
            personaTagline = data["personaTagline"] as? String ?: "",
            lastMessagePreview = data["lastMessagePreview"] as? String ?: "",
            updatedAt = (data["updatedAt"] as? Number)?.toLong() ?: System.currentTimeMillis(),
            createdAt = (data["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis(),
            isGroup = data["isGroup"] as? Boolean ?: false,
            participantIds = data["participantIds"] as? String ?: "",
            isOfflineOnly = data["isOfflineOnly"] as? Boolean ?: false,
            isVisualNovel = data["isVisualNovel"] as? Boolean ?: false
        )
    }

    private suspend fun DocumentSnapshot.toMessageEntity(
        context: Context,
        mappedConvId: Long,
        docKey: String
    ): MessageEntity? {
        val data = data ?: return null
        val localId = (data["localId"] as? Number)?.toLong() ?: 0L
        val imageDataUri = data["imageDataUri"] as? String
        val restoredImagePath = AvatarStorage.decodeCloudDataUriToFile(
            context = context,
            source = imageDataUri,
            subDir = AvatarStorage.SYNC_DIR_CHAT_IMAGES,
            fileNamePrefix = "chat_img_${mappedConvId}_${sanitizeDocId(docKey)}"
        )
        val audioDataUri = data["audioDataUri"] as? String
        val restoredAudioPath = AvatarStorage.decodeCloudDataUriToFile(
            context = context,
            source = audioDataUri,
            subDir = AvatarStorage.SYNC_DIR_CHAT_AUDIO,
            fileNamePrefix = "chat_audio_${mappedConvId}_${sanitizeDocId(docKey)}"
        )
        return MessageEntity(
            id = localId.coerceAtLeast(0L),
            conversationId = mappedConvId,
            role = data["role"] as? String ?: MessageRole.USER,
            content = data["content"] as? String ?: "",
            timestamp = (data["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis(),
            modelUsed = data["modelUsed"] as? String ?: "",
            isEdited = data["isEdited"] as? Boolean ?: false,
            senderPersonaId = (data["senderPersonaId"] as? String)?.takeIf { it.isNotBlank() },
            statAffectionDelta = (data["statAffectionDelta"] as? Number)?.toInt() ?: 0,
            statDisgustDelta = (data["statDisgustDelta"] as? Number)?.toInt() ?: 0,
            statProgressDelta = (data["statProgressDelta"] as? Number)?.toInt() ?: 0,
            hasStatDelta = data["hasStatDelta"] as? Boolean ?: false,
            imagePath = restoredImagePath,
            audioPath = restoredAudioPath,
            audioDurationMs = (data["audioDurationMs"] as? Number)?.toLong() ?: 0L,
            audioWaveform = data["audioWaveform"] as? String ?: "",
            choicesJson = data["choicesJson"] as? String ?: "[]",
            sceneMood = data["sceneMood"] as? String ?: "",
            sceneLocation = data["sceneLocation"] as? String ?: ""
        )
    }

    private fun DocumentSnapshot.toAiMacroEntity(availableProfileIds: Set<String>): AiMacroEntity? {
        val data = data ?: return null
        val rawPersonaId = (data["personaId"] as? String)?.takeIf { it.isNotBlank() }
        val resolvedPersonaId = rawPersonaId?.takeIf { it in availableProfileIds }
        return AiMacroEntity(
            id = ((data["localId"] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L),
            personaId = resolvedPersonaId,
            title = data["title"] as? String ?: "",
            triggerType = data["triggerType"] as? String ?: MacroTriggerType.APP_OPENED,
            targetPackage = data["targetPackage"] as? String ?: "",
            targetAppName = data["targetAppName"] as? String ?: "",
            triggerContext = data["triggerContext"] as? String ?: "",
            cooldownMinutes = (data["cooldownMinutes"] as? Number)?.toInt() ?: 5,
            isEnabled = data["isEnabled"] as? Boolean ?: true,
            lastTriggeredAt = (data["lastTriggeredAt"] as? Number)?.toLong() ?: 0L,
            createdAt = (data["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis(),
            isGlobal = data["isGlobal"] as? Boolean ?: false,
            category = data["category"] as? String ?: MacroCategory.GENERAL,
            assignedPersonaIds = data["assignedPersonaIds"] as? String ?: "",
            allowReply = data["allowReply"] as? Boolean ?: true,
            maxReplyTurns = (data["maxReplyTurns"] as? Number)?.toInt() ?: 1
        )
    }

    private fun DocumentSnapshot.toCalendarEventEntity(): CalendarEventEntity? {
        val data = data ?: return null
        val personaId = (data["personaId"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val dateKey = (data["dateKey"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        return CalendarEventEntity(
            id = ((data["localId"] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L),
            personaId = personaId,
            dateKey = dateKey,
            title = data["title"] as? String ?: "",
            description = data["description"] as? String ?: "",
            authorType = data["authorType"] as? String ?: CalendarEventAuthor.SHARED,
            moodTag = data["moodTag"] as? String ?: "",
            createdAt = (data["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    private fun DocumentSnapshot.toUserNotebookPageEntity(): UserNotebookPageEntity? {
        val data = data ?: return null
        return UserNotebookPageEntity(
            id = ((data["localId"] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L),
            pageOrder = (data["pageOrder"] as? Number)?.toInt() ?: 0,
            title = data["title"] as? String ?: "",
            noteText = data["noteText"] as? String ?: "",
            coverColorId = data["coverColorId"] as? String ?: NotebookCoverStyle.ROSE,
            paperStyle = data["paperStyle"] as? String ?: NotebookPaperStyle.LINED,
            strokesJson = data["strokesJson"] as? String ?: "[]",
            stickersJson = data["stickersJson"] as? String ?: "[]",
            updatedAt = (data["updatedAt"] as? Number)?.toLong() ?: System.currentTimeMillis(),
            createdAt = (data["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    private fun DocumentSnapshot.toAiDiaryPageEntity(): AiDiaryPageEntity? {
        val data = data ?: return null
        val personaId = (data["personaId"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val dateKey = (data["dateKey"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        return AiDiaryPageEntity(
            id = ((data["localId"] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L),
            personaId = personaId,
            dateKey = dateKey,
            pageNumber = (data["pageNumber"] as? Number)?.toInt() ?: 1,
            isOriginPage = data["isOriginPage"] as? Boolean ?: false,
            title = data["title"] as? String ?: "",
            content = data["content"] as? String ?: "",
            moodTag = data["moodTag"] as? String ?: "",
            revisionCount = (data["revisionCount"] as? Number)?.toInt() ?: 1,
            lastSyncedMsgTimestamp = (data["lastSyncedMsgTimestamp"] as? Number)?.toLong() ?: 0L,
            createdAt = (data["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis(),
            updatedAt = (data["updatedAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }

    private suspend fun DocumentSnapshot.toVirtualHomeCompanionEntity(
        context: Context
    ): VirtualHomeCompanionEntity? {
        val data = data ?: return null
        val personaId = (data["personaId"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val safePid = sanitizeDocId(personaId)
        val fullBodyPath = AvatarStorage.decodeCloudDataUriToFile(
            context = context,
            source = data["aiFullBodyDataUri"] as? String,
            subDir = AvatarStorage.SYNC_DIR_VIRTUAL_HOME,
            fileNamePrefix = "ai_fullbody_$safePid"
        )
        val spritePath = AvatarStorage.decodeCloudDataUriToFile(
            context = context,
            source = data["aiSpriteDataUri"] as? String,
            subDir = AvatarStorage.SYNC_DIR_VIRTUAL_HOME,
            fileNamePrefix = "ai_sprite_$safePid"
        )
        val babySpritePath = AvatarStorage.decodeCloudDataUriToFile(
            context = context,
            source = data["babySpriteDataUri"] as? String,
            subDir = AvatarStorage.SYNC_DIR_VIRTUAL_HOME,
            fileNamePrefix = "baby_sprite_$safePid"
        )
        return VirtualHomeCompanionEntity(
            personaId = personaId,
            aiFullBodyPhotoPath = fullBodyPath,
            aiSpritePath = spritePath,
            aiSpriteDnaJson = data["aiSpriteDnaJson"] as? String ?: "",
            spriteStyleId = data["spriteStyleId"] as? String ?: "chibi_cozy",
            userPosX = (data["userPosX"] as? Number)?.toFloat() ?: 0.28f,
            userPosY = (data["userPosY"] as? Number)?.toFloat() ?: 0.68f,
            aiPosX = (data["aiPosX"] as? Number)?.toFloat() ?: 0.68f,
            aiPosY = (data["aiPosY"] as? Number)?.toFloat() ?: 0.58f,
            hasBaby = data["hasBaby"] as? Boolean ?: false,
            babyName = data["babyName"] as? String ?: "",
            babySpritePath = babySpritePath,
            babyDnaJson = data["babyDnaJson"] as? String ?: "",
            babyTraitsSummary = data["babyTraitsSummary"] as? String ?: "",
            babyArrivedAt = (data["babyArrivedAt"] as? Number)?.toLong() ?: 0L,
            totalInteractions = (data["totalInteractions"] as? Number)?.toInt() ?: 0,
            updatedAt = (data["updatedAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
    }
}
