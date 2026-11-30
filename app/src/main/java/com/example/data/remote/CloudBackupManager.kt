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
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

sealed interface CloudSyncState {
    data object Idle : CloudSyncState
    data object Syncing : CloudSyncState
    data class Synced(val syncedAtMillis: Long) : CloudSyncState
    data class Error(val message: String) : CloudSyncState
}

object CloudBackupManager {
    private const val TAG = "CloudBackupManager"

    private val syncMutex = Mutex()
    private val encodeSemaphore = Semaphore(4)

    @Volatile
    private var restoredSessionUid: String? = null

    @Volatile
    var activeUploadPhase: String = "iniciando"
        private set

    private val syncedConvFingerprints = ConcurrentHashMap<String, String>()
    private val syncedConfigFingerprints = ConcurrentHashMap<String, String>()
    private val syncedAuthorSnapshots = ConcurrentHashMap<String, String>()

    fun resetSessionTracking() {
        restoredSessionUid = null
        syncedConvFingerprints.clear()
        syncedConfigFingerprints.clear()
        syncedAuthorSnapshots.clear()
    }

    fun sanitizeDocId(raw: String): String =
        raw.trim().replace(Regex("[^a-zA-Z0-9_.-]"), "_").take(120).ifBlank { "doc" }

    private fun boundedDocId(prefix: String, raw: String, suffix: String = ""): String {
        val clean = raw.trim().replace(Regex("[^a-zA-Z0-9_.-]"), "_").ifBlank { "doc" }
        val available = (128 - prefix.length - suffix.length).coerceAtLeast(1)
        val body = if (clean.length > available) {
            val hash = Integer.toHexString(clean.hashCode())
            val headLen = (available - hash.length - 1).coerceAtLeast(1)
            "${clean.take(headLen)}_$hash".take(available)
        } else {
            clean
        }
        return "$prefix$body$suffix"
    }

    private fun safeMessageRole(role: String): String = when (role) {
        MessageRole.USER, MessageRole.ASSISTANT, MessageRole.ERROR -> role
        else -> MessageRole.ASSISTANT
    }

    private fun fitMaxOrEmpty(value: String, maxLen: Int): String =
        if (value.length <= maxLen) value else ""

    fun conversationDocId(conv: ConversationEntity): String =
        if (conv.isGroup) {
            boundedDocId("conv_grp_${conv.createdAt}_", conv.title)
        } else {
            val type = if (conv.isVisualNovel) "_vn" else if (conv.isOfflineOnly) "_off" else ""
            boundedDocId("conv_", conv.personaId, type)
        }

    fun messageDocId(msg: MessageEntity): String {
        val hash = (msg.content.hashCode() and 0xFFFF).toString(16)
        val role = sanitizeDocId(safeMessageRole(msg.role)).take(8)
        return "msg_${msg.timestamp}_${role}_$hash"
    }

    private fun macroDocId(macro: AiMacroEntity): String =
        boundedDocId("macro_${macro.createdAt}_", macro.title)

    private fun calendarEventDocId(event: CalendarEventEntity): String =
        boundedDocId(
            prefix = "cal_${boundedDocId("", event.personaId).take(56)}_${sanitizeDocId(event.dateKey).take(20)}_",
            raw = event.createdAt.toString()
        )

    private fun notebookPageDocId(page: UserNotebookPageEntity): String =
        boundedDocId("nb_${page.pageOrder}_", page.createdAt.toString())

    private fun aiDiaryDocId(page: AiDiaryPageEntity): String =
        boundedDocId("", page.personaId, "__${sanitizeDocId(page.dateKey).take(20)}")

    private suspend fun Query.getServerFirst(): QuerySnapshot =
        get(Source.SERVER).await()

    private suspend fun DocumentReference.getServerFirst(): DocumentSnapshot =
        get(Source.SERVER).await()

    private suspend fun encodePngDataUri(
        context: Context,
        path: String?,
        maxDimension: Int = 360,
        maxChars: Int = 160_000
    ): String {
        val clean = path?.trim()?.takeIf { it.isNotBlank() } ?: return ""
        if (clean.startsWith("http://", ignoreCase = true) ||
            clean.startsWith("https://", ignoreCase = true)
        ) {
            return if (clean.length <= maxChars + 64) clean else ""
        }
        if (clean.startsWith("data:image/", ignoreCase = true)) {
            if (clean.length <= maxChars + 64) return clean
            return AvatarStorage.encodeAnyImageToCloudDataUri(
                context = context,
                source = clean,
                maxDimension = maxDimension,
                maxChars = maxChars
            ).orEmpty()
        }
        val encoded = AvatarStorage.encodeFileToSyncBase64(
            path = clean,
            maxDimension = maxDimension,
            maxChars = maxChars,
            preserveTransparencyPng = true
        ) ?: return AvatarStorage.encodeAnyImageToCloudDataUri(
            context = context,
            source = clean,
            maxDimension = maxDimension,
            maxChars = maxChars
        ).orEmpty()
        return "data:image/png;base64,$encoded"
    }

    private fun localFileExists(path: String?): Boolean {
        val clean = path?.trim()?.takeIf { it.isNotBlank() } ?: return false
        if (clean.startsWith("http://", ignoreCase = true) ||
            clean.startsWith("https://", ignoreCase = true) ||
            clean.startsWith("data:", ignoreCase = true)
        ) return true
        return runCatching { File(clean).exists() }.getOrDefault(false)
    }

    private fun localAudioFitsCloudLimit(path: String?): Boolean {
        val clean = path?.trim()?.takeIf { it.isNotBlank() } ?: return false
        if (clean.startsWith("data:audio/", ignoreCase = true)) {
            return clean.length <= 380_064
        }
        return runCatching {
            val file = File(clean)
            file.exists() && file.isFile && file.length() in 1L..278_000L
        }.getOrDefault(false)
    }

    private fun buildConversationFingerprint(
        conv: ConversationEntity,
        msgs: List<MessageEntity>
    ): String {
        val maxMsgTs = msgs.maxOfOrNull { it.timestamp } ?: 0L
        val msgChecksum = msgs.sumOf { m ->
            m.content.length + m.statAffectionDelta + m.statProgressDelta + m.statDisgustDelta +
                (if (m.isEdited) 7 else 0) + (if (m.hasStatDelta) 13 else 0)
        }
        val mediaCount = msgs.count { !it.imagePath.isNullOrBlank() || !it.audioPath.isNullOrBlank() }
        return "${conv.updatedAt}|${conv.createdAt}|${conv.title}|${conv.lastMessagePreview}|" +
            "${conv.isGroup}|${conv.participantIds}|${msgs.size}|$maxMsgTs|$msgChecksum|$mediaCount"
    }

    private fun buildConfigFingerprint(config: ApiConfig, user: FirebaseUser): String =
        listOf(
            config.clientUpdatedAt,
            config.userName,
            config.userUsername,
            config.userAvatarPath.orEmpty(),
            config.userFullBodyPhotoPath.orEmpty(),
            config.userSpritePath.orEmpty(),
            config.chatWallpaperPath.orEmpty(),
            config.userAboutForAi,
            config.virtualHomeStyleId,
            config.provider.name,
            config.model,
            config.customBaseUrl,
            config.themeMode.name,
            config.themePalette.name,
            config.bubbleShapeStyle.name,
            config.chatBackgroundStyle.name,
            config.chatWallpaperOpacity,
            config.chatWallpaperDim,
            config.chatWallpaperBlurDp,
            config.chatWallpaperScaleMode.name,
            config.chatBubbleOpacity,
            config.chatTextScale,
            config.customOutgoingBubbleColor,
            config.customIncomingBubbleColor,
            config.isDeveloperMode,
            config.unlockedAchievements.size,
            config.deliveredMilestonePromptKeys.size,
            config.deletedBuiltInPersonaIds.size,
            config.customMacroCategories.size,
            user.email.orEmpty(),
            user.displayName.orEmpty()
        ).joinToString("|")

    private data class BatchWriteOp(
        val estimatedBytes: Int,
        val apply: (com.google.firebase.firestore.WriteBatch) -> Unit
    )

    private suspend fun commitBatchOps(
        db: FirebaseFirestore,
        ops: List<BatchWriteOp>
    ) {
        if (ops.isEmpty()) return
        val maxOpsPerBatch = 35
        val maxBytesPerBatch = 800_000
        val chunks = mutableListOf<List<BatchWriteOp>>()
        var current = mutableListOf<BatchWriteOp>()
        var currentBytes = 0

        for (op in ops) {
            val opSize = op.estimatedBytes.coerceAtLeast(128)
            if (current.isNotEmpty() &&
                (current.size >= maxOpsPerBatch || currentBytes + opSize > maxBytesPerBatch)
            ) {
                chunks.add(current)
                current = mutableListOf()
                currentBytes = 0
            }
            current.add(op)
            currentBytes += opSize
        }
        if (current.isNotEmpty()) {
            chunks.add(current)
        }

        chunks.chunked(3).forEach { window ->
            coroutineScope {
                window.map { chunk ->
                    async {
                        val batch = db.batch()
                        chunk.forEach { it.apply(batch) }
                        batch.commit().await()
                    }
                }.awaitAll()
            }
        }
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
        activeUploadPhase = "esperando_turno"
        syncMutex.withLock {
            val uid = user.uid
            val currentPath = "users/$uid"
            try {
                val db = FirestoreSyncManager.getFirestore(context)
                val userRef = db.collection("users").document(uid)
                val config = configStore.configFlow.first()
                val configFp = buildConfigFingerprint(config, user)
                val configNeedsSync = syncedConfigFingerprints[uid] != configFp

                val canPruneRemote = restoredSessionUid == uid

                // Fetch all remote top-level snapshots from server in parallel!
                activeUploadPhase = "leyendo_nube"
                val remoteSnaps = coroutineScope {
                    val p = async { userRef.collection("ai_profiles").getServerFirst() }
                    val c = async { userRef.collection("conversations").getServerFirst() }
                    val m = async { userRef.collection("ai_macros").getServerFirst() }
                    val e = async { userRef.collection("calendar_events").getServerFirst() }
                    val n = async { userRef.collection("notebook_pages").getServerFirst() }
                    val d = async { userRef.collection("ai_diary_pages").getServerFirst() }
                    val v = async { userRef.collection("virtual_home_companions").getServerFirst() }
                    RemoteSyncSnapshots(
                        profiles = p.await(),
                        conversations = c.await(),
                        macros = m.await(),
                        events = e.await(),
                        notebookPages = n.await(),
                        diaries = d.await(),
                        companions = v.await()
                    )
                }
                val existingProfilesSnap = remoteSnaps.profiles
                val existingConvsSnap = remoteSnaps.conversations
                val existingMacrosSnap = remoteSnaps.macros
                val existingEventsSnap = remoteSnaps.events
                val existingPagesSnap = remoteSnaps.notebookPages
                val existingDiariesSnap = remoteSnaps.diaries
                val existingCompsSnap = remoteSnaps.companions

                val coreChatOps = mutableListOf<BatchWriteOp>()
                val secondaryOps = mutableListOf<BatchWriteOp>()

                // 2. Sync AI Profiles (diff against remote + parallel avatar encode + batch)
                activeUploadPhase = "codificando_perfiles"
                val profiles = chatDao.getAllAiProfilesOnce()
                val existingProfilesById = existingProfilesSnap.documents.associateBy { it.id }
                val profileDocIds = mutableSetOf<String>()
                val dirtyProfiles = mutableListOf<Triple<AiProfileEntity, String, String>>()
                profiles.forEach { profile ->
                    val docId = sanitizeDocId(profile.id)
                    profileDocIds.add(docId)
                    val remote = existingProfilesById[docId]
                    val cleanName = profile.name.ifBlank { "Personaje IA" }.take(120)
                    val needsWrite = remote == null ||
                        (remote.getLong("updatedAt") ?: -1L) != profile.updatedAt ||
                        (remote.getString("name") ?: "") != cleanName ||
                        (remote.getString("nickname") ?: "") != profile.nickname.take(120) ||
                        (remote.getString("relationshipStage") ?: "") != profile.relationshipStage.take(60) ||
                        ((remote.getLong("affection") ?: -1L).toInt()) != profile.affection ||
                        ((remote.getLong("disgust") ?: -1L).toInt()) != profile.disgust ||
                        ((remote.getLong("relationshipProgress") ?: -1L).toInt()) != profile.relationshipProgress ||
                        (remote.getBoolean("isNsfwAllowed") ?: false) != profile.isNsfwAllowed ||
                        (localFileExists(profile.avatarPath) && (remote.getString("avatarDataUri") ?: "").isBlank())

                    if (needsWrite) {
                        val existingRemoteAvatar = remote?.getString("avatarDataUri").orEmpty()
                        dirtyProfiles.add(Triple(profile, docId, existingRemoteAvatar))
                    }
                }
                val encodedProfilePayloads = coroutineScope {
                    dirtyProfiles.map { (profile, docId, existingRemoteAvatar) ->
                        async {
                            val cleanName = profile.name.ifBlank { "Personaje IA" }.take(120)
                            val rawAvatarDataUri = if (localFileExists(profile.avatarPath)) {
                                encodeSemaphore.withPermit {
                                    AvatarStorage.encodeAnyImageToCloudDataUri(
                                        context = context,
                                        source = profile.avatarPath,
                                        maxDimension = 256,
                                        maxChars = 150_000
                                    ).orEmpty()
                                }
                            } else {
                                existingRemoteAvatar
                            }
                            val avatarDataUri = fitMaxOrEmpty(rawAvatarDataUri, 180_000)
                            val payload = mapOf(
                                "id" to profile.id.take(128),
                                "name" to cleanName,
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
                                "isNsfwAllowed" to profile.isNsfwAllowed,
                                "isBuiltIn" to profile.isBuiltIn,
                                "updatedAt" to profile.updatedAt,
                                "cloudUpdatedAt" to FieldValue.serverTimestamp()
                            )
                            val ref = userRef.collection("ai_profiles").document(docId)
                            BatchWriteOp(8_000 + avatarDataUri.length) { b -> b.set(ref, payload) }
                        }
                    }.awaitAll()
                }
                coreChatOps.addAll(encodedProfilePayloads)
                if (canPruneRemote) {
                    existingProfilesSnap.documents.forEach { doc ->
                        if (doc.id !in profileDocIds) {
                            coreChatOps.add(BatchWriteOp(256) { b -> b.delete(doc.reference) })
                        }
                    }
                }

                // 3. Sync Conversations + Messages (parallel fetch for dirty conversations only + parallel media encoding + batched writes)
                activeUploadPhase = "leyendo_mensajes_sucios"
                val conversations = chatDao.getAllConversationsOnce().filter { it.id > 0L }
                val allMessagesByConv = chatDao.getAllMessagesOnce()
                    .filter { it.id > 0L && it.conversationId > 0L }
                    .groupBy { it.conversationId }
                val existingConvsById = existingConvsSnap.documents.associateBy { it.id }
                val convDocIds = mutableSetOf<String>()

                data class DirtyConvSync(
                    val conv: ConversationEntity,
                    val convDocId: String,
                    val fingerprint: String,
                    val msgs: List<MessageEntity>
                )

                val dirtyConvs = mutableListOf<DirtyConvSync>()
                for (conv in conversations) {
                    val convDocId = conversationDocId(conv)
                    convDocIds.add(convDocId)
                    val msgs = allMessagesByConv[conv.id].orEmpty()
                    val fp = buildConversationFingerprint(conv, msgs)
                    val remoteConv = existingConvsById[convDocId]
                    val alreadySyncedInSession = canPruneRemote &&
                        remoteConv != null &&
                        syncedConvFingerprints["$uid:$convDocId"] == fp

                    if (!alreadySyncedInSession) {
                        dirtyConvs.add(DirtyConvSync(conv, convDocId, fp, msgs))
                    }
                }

                // Fetch remote messages from server in parallel only for dirty conversations
                val dirtyRemoteMsgsList = coroutineScope {
                    dirtyConvs.map { item ->
                        async {
                            val convRef = userRef.collection("conversations").document(item.convDocId)
                            item to convRef.collection("messages").getServerFirst()
                        }
                    }.awaitAll()
                }

                activeUploadPhase = "codificando_mensajes"
                data class DirtyMsgEncodeTask(
                    val convRef: com.google.firebase.firestore.DocumentReference,
                    val msgDocId: String,
                    val msg: MessageEntity,
                    val existingRemoteImg: String,
                    val existingRemoteAud: String
                )

                val dirtyMsgTasks = mutableListOf<DirtyMsgEncodeTask>()
                val syncedConvUpdates = mutableListOf<Pair<String, String>>()

                for ((item, remoteMsgsSnap) in dirtyRemoteMsgsList) {
                    val conv = item.conv
                    val convRef = userRef.collection("conversations").document(item.convDocId)
                    val remoteConv = existingConvsById[item.convDocId]
                    val convNeedsWrite = remoteConv == null ||
                        (remoteConv.getLong("updatedAt") ?: -1L) != conv.updatedAt ||
                        (remoteConv.getString("lastMessagePreview") ?: "") != conv.lastMessagePreview.take(1000) ||
                        (remoteConv.getString("title") ?: "") != conv.title.take(240) ||
                        (remoteConv.getString("personaName") ?: "") != conv.personaName.take(120) ||
                        (remoteConv.getString("participantIds") ?: "") != conv.participantIds.take(2000) ||
                        (remoteConv.getLong("createdAt") ?: -1L) != conv.createdAt

                    if (convNeedsWrite) {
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
                        coreChatOps.add(BatchWriteOp(2_000) { b -> b.set(convRef, convPayload) })
                    }

                    val remoteMsgMap = remoteMsgsSnap.documents.associateBy { it.id }
                    val localMsgDocIds = mutableSetOf<String>()

                    item.msgs.forEach { msg ->
                        val msgDocId = messageDocId(msg)
                        localMsgDocIds.add(msgDocId)
                        val existingRemote = remoteMsgMap[msgDocId]
                        val remoteAudio = existingRemote?.getString("audioDataUri").orEmpty()
                        val remoteImg = existingRemote?.getString("imageDataUri").orEmpty()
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
                                (localAudioFitsCloudLimit(msg.audioPath) && remoteAudio.isBlank()) ||
                                (existingRemote.getString("choicesJson") ?: "[]") != msg.choicesJson.take(20000)
                        }
                        if (needsWrite) {
                            dirtyMsgTasks.add(
                                DirtyMsgEncodeTask(
                                    convRef = convRef,
                                    msgDocId = msgDocId,
                                    msg = msg,
                                    existingRemoteImg = remoteImg,
                                    existingRemoteAud = remoteAudio
                                )
                            )
                        }
                    }

                    if (canPruneRemote) {
                        remoteMsgsSnap.documents.forEach { doc ->
                            if (doc.id !in localMsgDocIds) {
                                coreChatOps.add(BatchWriteOp(256) { b -> b.delete(doc.reference) })
                            }
                        }
                    }

                    syncedConvUpdates.add("$uid:${item.convDocId}" to item.fingerprint)
                }

                // Encode all dirty message media in bounded parallel!
                if (dirtyMsgTasks.isNotEmpty()) {
                    val encodedMsgOps = coroutineScope {
                        dirtyMsgTasks.map { task ->
                            async {
                                val msg = task.msg
                                val rawImageDataUri = if (task.existingRemoteImg.isNotBlank()) {
                                    task.existingRemoteImg
                                } else if (localFileExists(msg.imagePath)) {
                                    encodeSemaphore.withPermit {
                                        AvatarStorage.encodeAnyImageToCloudDataUri(
                                            context = context,
                                            source = msg.imagePath,
                                            maxDimension = 840,
                                            maxChars = 400_000
                                        ).orEmpty()
                                    }
                                } else {
                                    ""
                                }
                                val imageDataUri = fitMaxOrEmpty(rawImageDataUri, 460_000)
                                val rawAudioDataUri = if (task.existingRemoteAud.isNotBlank()) {
                                    task.existingRemoteAud
                                } else if (localAudioFitsCloudLimit(msg.audioPath)) {
                                    encodeSemaphore.withPermit {
                                        AvatarStorage.encodeChatAudioToCloudDataUri(
                                            path = msg.audioPath,
                                            maxChars = 380_000
                                        ).orEmpty()
                                    }
                                } else {
                                    ""
                                }
                                val audioDataUri = fitMaxOrEmpty(rawAudioDataUri, 420_000)
                                val msgPayload = mapOf(
                                    "localId" to msg.id,
                                    "conversationLocalId" to msg.conversationId,
                                    "role" to safeMessageRole(msg.role),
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
                                val msgRef = task.convRef.collection("messages").document(task.msgDocId)
                                val estBytes = 1_500 + msg.content.length + imageDataUri.length +
                                    audioDataUri.length + msg.choicesJson.length
                                BatchWriteOp(estBytes) { b -> b.set(msgRef, msgPayload) }
                            }
                        }.awaitAll()
                    }
                    coreChatOps.addAll(encodedMsgOps)
                }

                // Commit core AI profiles, conversations, and messages FIRST so recent chats always persist cleanly
                if (coreChatOps.isNotEmpty()) {
                    activeUploadPhase = "subiendo_chats (${coreChatOps.size})"
                    commitBatchOps(db, coreChatOps)
                }
                syncedConvUpdates.forEach { (k, v) -> syncedConvFingerprints[k] = v }

                // Prune stale deleted conversations in parallel (including subcollections)
                if (canPruneRemote) {
                    val staleConvs = existingConvsSnap.documents.filter { it.id !in convDocIds }
                    if (staleConvs.isNotEmpty()) {
                        activeUploadPhase = "limpiando_obsoletos (${staleConvs.size})"
                        coroutineScope {
                            staleConvs.map { convDoc ->
                                async {
                                    deleteSubcollectionDocs(convDoc.reference.collection("messages"))
                                    convDoc.reference.delete().await()
                                }
                            }.awaitAll()
                        }
                    }
                }

                // 4. Sync AI Macros
                val macros = chatDao.getAllMacrosOnce().filter { it.id > 0L }
                val existingMacrosById = existingMacrosSnap.documents.associateBy { it.id }
                val macroDocIds = mutableSetOf<String>()
                macros.forEach { macro ->
                    val docId = macroDocId(macro)
                    macroDocIds.add(docId)
                    val remote = existingMacrosById[docId]
                    val needsWrite = remote == null ||
                        (remote.getLong("lastTriggeredAt") ?: -1L) != macro.lastTriggeredAt ||
                        (remote.getBoolean("isEnabled") ?: true) != macro.isEnabled ||
                        (remote.getString("triggerContext") ?: "") != macro.triggerContext.take(4000) ||
                        (remote.getString("assignedPersonaIds") ?: "") != macro.assignedPersonaIds.take(2000)
                    if (needsWrite) {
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
                        val ref = userRef.collection("ai_macros").document(docId)
                        secondaryOps.add(BatchWriteOp(2_000) { b -> b.set(ref, payload) })
                    }
                }
                if (canPruneRemote) {
                    existingMacrosSnap.documents.forEach { doc ->
                        if (doc.id !in macroDocIds) {
                            secondaryOps.add(BatchWriteOp(256) { b -> b.delete(doc.reference) })
                        }
                    }
                }

                // 5. Sync Calendar Events
                val events = chatDao.getAllCalendarEventsOnce().filter { it.id > 0L }
                val existingEventsById = existingEventsSnap.documents.associateBy { it.id }
                val eventDocIds = mutableSetOf<String>()
                events.forEach { event ->
                    val docId = calendarEventDocId(event)
                    eventDocIds.add(docId)
                    val remote = existingEventsById[docId]
                    val needsWrite = remote == null ||
                        (remote.getString("title") ?: "") != event.title.take(200) ||
                        (remote.getString("description") ?: "") != event.description.take(4000)
                    if (needsWrite) {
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
                        val ref = userRef.collection("calendar_events").document(docId)
                        secondaryOps.add(BatchWriteOp(2_000) { b -> b.set(ref, payload) })
                    }
                }
                if (canPruneRemote) {
                    existingEventsSnap.documents.forEach { doc ->
                        if (doc.id !in eventDocIds) {
                            secondaryOps.add(BatchWriteOp(256) { b -> b.delete(doc.reference) })
                        }
                    }
                }

                // 6. Sync User Notebook Pages (skip 700KB strokes upload if updatedAt unchanged!)
                val notebookPages = chatDao.getUserNotebookPagesOnce().filter { it.id > 0L }
                val existingPagesById = existingPagesSnap.documents.associateBy { it.id }
                val notebookDocIds = mutableSetOf<String>()
                notebookPages.forEach { page ->
                    val docId = notebookPageDocId(page)
                    notebookDocIds.add(docId)
                    val remote = existingPagesById[docId]
                    val needsWrite = remote == null ||
                        (remote.getLong("updatedAt") ?: -1L) != page.updatedAt ||
                        (remote.getString("title") ?: "") != page.title.take(240)
                    if (needsWrite) {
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
                        val ref = userRef.collection("notebook_pages").document(docId)
                        val estBytes = 4_000 + page.noteText.length + page.strokesJson.length + page.stickersJson.length
                        secondaryOps.add(BatchWriteOp(estBytes) { b -> b.set(ref, payload) })
                    }
                }
                if (canPruneRemote) {
                    existingPagesSnap.documents.forEach { doc ->
                        if (doc.id !in notebookDocIds) {
                            secondaryOps.add(BatchWriteOp(256) { b -> b.delete(doc.reference) })
                        }
                    }
                }

                // 7. Sync AI Diary Pages
                val diaryPages = chatDao.getAllAiDiaryPagesOnce().filter { it.id > 0L }
                val existingDiariesById = existingDiariesSnap.documents.associateBy { it.id }
                val diaryDocIds = mutableSetOf<String>()
                diaryPages.forEach { page ->
                    val docId = aiDiaryDocId(page)
                    diaryDocIds.add(docId)
                    val remote = existingDiariesById[docId]
                    val needsWrite = remote == null ||
                        (remote.getLong("updatedAt") ?: -1L) != page.updatedAt ||
                        ((remote.getLong("revisionCount") ?: -1L).toInt()) != page.revisionCount
                    if (needsWrite) {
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
                        val ref = userRef.collection("ai_diary_pages").document(docId)
                        secondaryOps.add(BatchWriteOp(2_000 + page.content.length) { b -> b.set(ref, payload) })
                    }
                }
                if (canPruneRemote) {
                    existingDiariesSnap.documents.forEach { doc ->
                        if (doc.id !in diaryDocIds) {
                            secondaryOps.add(BatchWriteOp(256) { b -> b.delete(doc.reference) })
                        }
                    }
                }

                // 8. Sync Virtual Home Companions (parallel sprite encoding ONLY if updatedAt changed!)
                activeUploadPhase = "codificando_companions"
                val companions = chatDao.getAllVirtualHomeCompanionsOnce()
                val existingCompsById = existingCompsSnap.documents.associateBy { it.id }
                val companionDocIds = mutableSetOf<String>()
                val dirtyCompanions = mutableListOf<Pair<VirtualHomeCompanionEntity, String>>()
                companions.forEach { comp ->
                    val docId = sanitizeDocId(comp.personaId)
                    companionDocIds.add(docId)
                    val remote = existingCompsById[docId]
                    val needsWrite = remote == null ||
                        (remote.getLong("updatedAt") ?: -1L) != comp.updatedAt ||
                        ((remote.getLong("totalInteractions") ?: -1L).toInt()) != comp.totalInteractions
                    if (needsWrite) {
                        dirtyCompanions.add(comp to docId)
                    }
                }
                if (dirtyCompanions.isNotEmpty()) {
                    val compOps = coroutineScope {
                        dirtyCompanions.map { (comp, docId) ->
                            async {
                                val (aiFullBodyUri, aiSpriteUri, babySpriteUri) = coroutineScope {
                                    val fb = async {
                                        encodeSemaphore.withPermit {
                                            AvatarStorage.encodeAnyImageToCloudDataUri(
                                                context = context,
                                                source = comp.aiFullBodyPhotoPath,
                                                maxDimension = 640,
                                                maxChars = 160_000
                                            ).orEmpty()
                                        }
                                    }
                                    val sp = async {
                                        encodeSemaphore.withPermit {
                                            encodePngDataUri(
                                                context = context,
                                                path = comp.aiSpritePath,
                                                maxDimension = 360,
                                                maxChars = 160_000
                                            )
                                        }
                                    }
                                    val bs = async {
                                        encodeSemaphore.withPermit {
                                            encodePngDataUri(
                                                context = context,
                                                path = comp.babySpritePath,
                                                maxDimension = 320,
                                                maxChars = 150_000
                                            )
                                        }
                                    }
                                    Triple(fb.await(), sp.await(), bs.await())
                                }
                                val payload = mapOf(
                                    "personaId" to comp.personaId.take(128),
                                    "aiFullBodyDataUri" to fitMaxOrEmpty(aiFullBodyUri, 200_000),
                                    "aiSpriteDataUri" to fitMaxOrEmpty(aiSpriteUri, 200_000),
                                    "aiSpriteDnaJson" to comp.aiSpriteDnaJson.take(20000),
                                    "spriteStyleId" to comp.spriteStyleId.take(60),
                                    "userPosX" to comp.userPosX.coerceIn(0f, 1f).toDouble(),
                                    "userPosY" to comp.userPosY.coerceIn(0f, 1f).toDouble(),
                                    "aiPosX" to comp.aiPosX.coerceIn(0f, 1f).toDouble(),
                                    "aiPosY" to comp.aiPosY.coerceIn(0f, 1f).toDouble(),
                                    "hasBaby" to comp.hasBaby,
                                    "babyName" to comp.babyName.take(120),
                                    "babySpriteDataUri" to fitMaxOrEmpty(babySpriteUri, 200_000),
                                    "babyDnaJson" to comp.babyDnaJson.take(20000),
                                    "babyTraitsSummary" to comp.babyTraitsSummary.take(1000),
                                    "babyArrivedAt" to comp.babyArrivedAt,
                                    "totalInteractions" to comp.totalInteractions,
                                    "updatedAt" to comp.updatedAt,
                                    "cloudUpdatedAt" to FieldValue.serverTimestamp()
                                )
                                val ref = userRef.collection("virtual_home_companions").document(docId)
                                val estBytes = 10_000 + aiFullBodyUri.length + aiSpriteUri.length + babySpriteUri.length
                                BatchWriteOp(estBytes) { b -> b.set(ref, payload) }
                            }
                        }.awaitAll()
                    }
                    secondaryOps.addAll(compOps)
                }
                if (canPruneRemote) {
                    existingCompsSnap.documents.forEach { doc ->
                        if (doc.id !in companionDocIds) {
                            secondaryOps.add(BatchWriteOp(256) { b -> b.delete(doc.reference) })
                        }
                    }
                }

                // Commit secondary batched writes/deletes and config AFTER core chats are safely saved
                var deferredFailure: Exception? = null
                if (secondaryOps.isNotEmpty()) {
                    activeUploadPhase = "subiendo_extras (${secondaryOps.size})"
                    try {
                        commitBatchOps(db, secondaryOps)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        deferredFailure = e
                        Log.w(TAG, "Secondary backup ops failed after core chats persisted", e)
                    }
                }

                if (configNeedsSync) {
                    activeUploadPhase = "configuracion_perfil"
                    try {
                        syncConfigAndPublicProfile(
                            context = context,
                            db = db,
                            user = user,
                            config = config
                        )
                        syncedConfigFingerprints[uid] = configFp
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (deferredFailure == null) deferredFailure = e
                        Log.w(TAG, "Config/profile backup failed after core chats persisted", e)
                    }
                }

                deferredFailure?.let { throw it }

                activeUploadPhase = "completado"
                val now = System.currentTimeMillis()
                Log.d(
                    TAG,
                    "Backup rápido sincronizado para UID=$uid (coreOps=${coreChatOps.size}, secondaryOps=${secondaryOps.size})"
                )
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

    suspend fun syncSingleConversationToCloud(
        context: Context,
        chatDao: ChatDao,
        conversationId: Long
    ): Result<Long> = withContext(Dispatchers.IO) {
        if (conversationId <= 0L) return@withContext Result.success(System.currentTimeMillis())
        val user = Firebase.auth.currentUser ?: return@withContext Result.failure(Exception("No autenticado"))
        if (NetworkStatusHelper.isOffline(context)) {
            return@withContext Result.failure(Exception("Sin conexión a internet"))
        }
        activeUploadPhase = "chat_rapido_turno"
        syncMutex.withLock {
            val uid = user.uid
            val currentPath = "users/$uid/conversations"
            try {
                val conv = chatDao.getConversation(conversationId)
                    ?: return@withLock Result.success(System.currentTimeMillis())
                val msgs = chatDao.getMessagesOnce(conversationId)
                    .filter { it.id > 0L && it.conversationId > 0L }
                val convDocId = conversationDocId(conv)
                val fp = buildConversationFingerprint(conv, msgs)
                val canPruneRemote = restoredSessionUid == uid
                if (canPruneRemote && syncedConvFingerprints["$uid:$convDocId"] == fp) {
                    activeUploadPhase = "completado"
                    return@withLock Result.success(System.currentTimeMillis())
                }

                val db = FirestoreSyncManager.getFirestore(context)
                val userRef = db.collection("users").document(uid)
                val convRef = userRef.collection("conversations").document(convDocId)

                val participantIds = if (conv.isGroup) {
                    conv.parsedParticipantIds().ifEmpty { listOf(conv.personaId) }.distinct()
                } else {
                    listOf(conv.personaId)
                }.filter { it.isNotBlank() }

                val localProfiles = participantIds.mapNotNull { pid -> chatDao.getAiProfile(pid) }

                activeUploadPhase = "chat_rapido_leyendo"
                val (remoteConv, remoteMsgsSnap, remoteProfileMap) = coroutineScope {
                    val convTask = async { convRef.getServerFirst() }
                    val msgsTask = async { convRef.collection("messages").getServerFirst() }
                    val profTasks = localProfiles.map { profile ->
                        async {
                            val docId = sanitizeDocId(profile.id)
                            profile to userRef.collection("ai_profiles").document(docId).getServerFirst()
                        }
                    }
                    Triple(
                        convTask.await(),
                        msgsTask.await(),
                        profTasks.awaitAll().toMap()
                    )
                }

                val ops = mutableListOf<BatchWriteOp>()

                // 1. Ensure referenced AI profile(s) exist/are up to date before/alongside conversation
                activeUploadPhase = "chat_rapido_perfiles"
                val dirtyProfiles = localProfiles.mapNotNull { profile ->
                    val remote = remoteProfileMap[profile]
                    val cleanName = profile.name.ifBlank { "Personaje IA" }.take(120)
                    val needsWrite = remote == null || !remote.exists() ||
                        (remote.getLong("updatedAt") ?: -1L) != profile.updatedAt ||
                        (remote.getString("name") ?: "") != cleanName ||
                        (remote.getString("nickname") ?: "") != profile.nickname.take(120) ||
                        (remote.getString("relationshipStage") ?: "") != profile.relationshipStage.take(60) ||
                        ((remote.getLong("affection") ?: -1L).toInt()) != profile.affection ||
                        ((remote.getLong("disgust") ?: -1L).toInt()) != profile.disgust ||
                        ((remote.getLong("relationshipProgress") ?: -1L).toInt()) != profile.relationshipProgress ||
                        (remote.getBoolean("isNsfwAllowed") ?: false) != profile.isNsfwAllowed ||
                        (localFileExists(profile.avatarPath) && (remote.getString("avatarDataUri") ?: "").isBlank())
                    if (needsWrite) {
                        Triple(profile, sanitizeDocId(profile.id), remote?.getString("avatarDataUri").orEmpty())
                    } else {
                        null
                    }
                }
                if (dirtyProfiles.isNotEmpty()) {
                    val profileOps = coroutineScope {
                        dirtyProfiles.map { (profile, docId, existingRemoteAvatar) ->
                            async {
                                val cleanName = profile.name.ifBlank { "Personaje IA" }.take(120)
                                val rawAvatar = if (localFileExists(profile.avatarPath)) {
                                    encodeSemaphore.withPermit {
                                        AvatarStorage.encodeAnyImageToCloudDataUri(
                                            context = context,
                                            source = profile.avatarPath,
                                            maxDimension = 256,
                                            maxChars = 150_000
                                        ).orEmpty()
                                    }
                                } else {
                                    existingRemoteAvatar
                                }
                                val avatarDataUri = fitMaxOrEmpty(rawAvatar, 180_000)
                                val payload = mapOf(
                                    "id" to profile.id.take(128),
                                    "name" to cleanName,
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
                                    "isNsfwAllowed" to profile.isNsfwAllowed,
                                    "isBuiltIn" to profile.isBuiltIn,
                                    "updatedAt" to profile.updatedAt,
                                    "cloudUpdatedAt" to FieldValue.serverTimestamp()
                                )
                                val ref = userRef.collection("ai_profiles").document(docId)
                                BatchWriteOp(8_000 + avatarDataUri.length) { b -> b.set(ref, payload) }
                            }
                        }.awaitAll()
                    }
                    ops.addAll(profileOps)
                }

                // 2. Conversation header
                val convNeedsWrite = !remoteConv.exists() ||
                    (remoteConv.getLong("updatedAt") ?: -1L) != conv.updatedAt ||
                    (remoteConv.getString("lastMessagePreview") ?: "") != conv.lastMessagePreview.take(1000) ||
                    (remoteConv.getString("title") ?: "") != conv.title.take(240) ||
                    (remoteConv.getString("personaName") ?: "") != conv.personaName.take(120) ||
                    (remoteConv.getString("participantIds") ?: "") != conv.participantIds.take(2000) ||
                    (remoteConv.getLong("createdAt") ?: -1L) != conv.createdAt

                if (convNeedsWrite) {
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
                    ops.add(BatchWriteOp(2_000) { b -> b.set(convRef, convPayload) })
                }

                // 3. Diff & encode dirty messages for this conversation only
                activeUploadPhase = "chat_rapido_mensajes"
                val remoteMsgMap = remoteMsgsSnap.documents.associateBy { it.id }
                val localMsgDocIds = mutableSetOf<String>()
                val dirtyMsgs = mutableListOf<Triple<String, MessageEntity, Pair<String, String>>>()

                msgs.forEach { msg ->
                    val msgDocId = messageDocId(msg)
                    localMsgDocIds.add(msgDocId)
                    val existingRemote = remoteMsgMap[msgDocId]
                    val remoteAudio = existingRemote?.getString("audioDataUri").orEmpty()
                    val remoteImg = existingRemote?.getString("imageDataUri").orEmpty()
                    val needsWrite = existingRemote == null ||
                        (existingRemote.getString("content") ?: "") != msg.content.take(40000) ||
                        (existingRemote.getBoolean("isEdited") ?: false) != msg.isEdited ||
                        (existingRemote.getBoolean("hasStatDelta") ?: false) != msg.hasStatDelta ||
                        ((existingRemote.getLong("statAffectionDelta") ?: 0L).toInt()) != msg.statAffectionDelta ||
                        ((existingRemote.getLong("statDisgustDelta") ?: 0L).toInt()) != msg.statDisgustDelta ||
                        ((existingRemote.getLong("statProgressDelta") ?: 0L).toInt()) != msg.statProgressDelta ||
                        ((existingRemote.getLong("audioDurationMs") ?: 0L)) != msg.audioDurationMs ||
                        (existingRemote.getString("audioWaveform") ?: "") != msg.audioWaveform.take(500) ||
                        (localAudioFitsCloudLimit(msg.audioPath) && remoteAudio.isBlank()) ||
                        (existingRemote.getString("choicesJson") ?: "[]") != msg.choicesJson.take(20000)
                    if (needsWrite) {
                        dirtyMsgs.add(Triple(msgDocId, msg, remoteImg to remoteAudio))
                    }
                }

                if (canPruneRemote) {
                    remoteMsgsSnap.documents.forEach { doc ->
                        if (doc.id !in localMsgDocIds) {
                            ops.add(BatchWriteOp(256) { b -> b.delete(doc.reference) })
                        }
                    }
                }

                if (dirtyMsgs.isNotEmpty()) {
                    val msgOps = coroutineScope {
                        dirtyMsgs.map { (msgDocId, msg, remoteMedia) ->
                            async {
                                val (existingRemoteImg, existingRemoteAud) = remoteMedia
                                val rawImg = if (existingRemoteImg.isNotBlank()) {
                                    existingRemoteImg
                                } else if (localFileExists(msg.imagePath)) {
                                    encodeSemaphore.withPermit {
                                        AvatarStorage.encodeAnyImageToCloudDataUri(
                                            context = context,
                                            source = msg.imagePath,
                                            maxDimension = 840,
                                            maxChars = 400_000
                                        ).orEmpty()
                                    }
                                } else {
                                    ""
                                }
                                val imageDataUri = fitMaxOrEmpty(rawImg, 460_000)
                                val rawAud = if (existingRemoteAud.isNotBlank()) {
                                    existingRemoteAud
                                } else if (localAudioFitsCloudLimit(msg.audioPath)) {
                                    encodeSemaphore.withPermit {
                                        AvatarStorage.encodeChatAudioToCloudDataUri(
                                            path = msg.audioPath,
                                            maxChars = 380_000
                                        ).orEmpty()
                                    }
                                } else {
                                    ""
                                }
                                val audioDataUri = fitMaxOrEmpty(rawAud, 420_000)
                                val msgPayload = mapOf(
                                    "localId" to msg.id,
                                    "conversationLocalId" to msg.conversationId,
                                    "role" to safeMessageRole(msg.role),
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
                                val msgRef = convRef.collection("messages").document(msgDocId)
                                val estBytes = 1_500 + msg.content.length + imageDataUri.length +
                                    audioDataUri.length + msg.choicesJson.length
                                BatchWriteOp(estBytes) { b -> b.set(msgRef, msgPayload) }
                            }
                        }.awaitAll()
                    }
                    ops.addAll(msgOps)
                }

                if (ops.isNotEmpty()) {
                    activeUploadPhase = "chat_rapido_subiendo (${ops.size})"
                    commitBatchOps(db, ops)
                }
                syncedConvFingerprints["$uid:$convDocId"] = fp
                activeUploadPhase = "completado"
                val now = System.currentTimeMillis()
                Log.d(TAG, "Fast-path chat sync ok for conv=$conversationId (${ops.size} ops)")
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

        val (rawPortablePhoto, rawPortableFullBody, rawPortableSprite, rawPortableWallpaper) = coroutineScope {
            val p1 = async {
                AvatarStorage.encodeAnyImageToCloudDataUri(
                    context = context,
                    source = avatarSource,
                    maxDimension = 256,
                    maxChars = 100_000
                ).orEmpty()
            }
            val p2 = async {
                AvatarStorage.encodeAnyImageToCloudDataUri(
                    context = context,
                    source = config.userFullBodyPhotoPath,
                    maxDimension = 640,
                    maxChars = 140_000
                ).orEmpty()
            }
            val p3 = async {
                encodePngDataUri(
                    context = context,
                    path = config.userSpritePath,
                    maxDimension = 360,
                    maxChars = 130_000
                )
            }
            val p4 = async {
                AvatarStorage.encodeAnyImageToCloudDataUri(
                    context = context,
                    source = config.chatWallpaperPath,
                    maxDimension = 1080,
                    maxChars = 280_000
                ).orEmpty()
            }
            listOf(p1.await(), p2.await(), p3.await(), p4.await())
        }
        val portablePhoto = fitMaxOrEmpty(rawPortablePhoto, 200_000)
        val portableFullBody = fitMaxOrEmpty(rawPortableFullBody, 220_000)
        val portableSprite = fitMaxOrEmpty(rawPortableSprite, 220_000)
        val portableWallpaper = fitMaxOrEmpty(rawPortableWallpaper, 420_000)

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
                config.deliveredMilestonePromptKeys.toList().take(200)
            )
            put("updatedAt", updatedStamp)
            put("cloudUpdatedAt", FieldValue.serverTimestamp())
        }

        val userRef = db.collection("users").document(uid)
        val profileRef = db.collection("profiles").document(uid)

        coroutineScope {
            val writeConfig = async {
                userRef.collection("preferences").document("config").set(configMap).await()
            }
            val writePublicProfile = async {
                val snapshot = profileRef.getServerFirst()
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
                profileRef.set(publicProfileMap, SetOptions.merge()).await()
            }
            writeConfig.await()
            writePublicProfile.await()
        }

        // Only query & update YumeFeed post author metadata if author identity actually changed
        val authorKey = "$resolvedName|$cleanUsername|${avatarSource.orEmpty()}"
        if (syncedAuthorSnapshots[uid] != authorKey) {
            runCatching {
                val myPosts = db.collection("forum_posts")
                    .whereEqualTo("authorId", uid)
                    .limit(50L)
                    .get()
                    .await()
                if (!myPosts.isEmpty) {
                    val postAvatar = AvatarStorage.encodeAnyImageToCloudDataUri(
                        context = context,
                        source = avatarSource,
                        maxDimension = 200,
                        maxChars = 85_000
                    ).orEmpty()
                    val postOps = mutableListOf<BatchWriteOp>()
                    myPosts.documents.forEach { doc ->
                        val curName = doc.getString("authorName").orEmpty()
                        val curUsername = doc.getString("authorUsername").orEmpty()
                        val curAvatar = doc.getString("authorAvatarPath").orEmpty()
                        if (curName != resolvedName || curUsername != cleanUsername || curAvatar != postAvatar) {
                            postOps.add(
                                BatchWriteOp(1_000 + postAvatar.length) { b ->
                                    b.update(
                                        doc.reference,
                                        mapOf(
                                            "authorName" to resolvedName,
                                            "authorUsername" to cleanUsername,
                                            "authorAvatarPath" to postAvatar
                                        )
                                    )
                                }
                            )
                        }
                    }
                    commitBatchOps(db, postOps)
                }
                syncedAuthorSnapshots[uid] = authorKey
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
        if (NetworkStatusHelper.isOffline(context)) {
            return@withContext Result.failure(Exception("Sin conexión a internet"))
        }
        syncMutex.withLock {
            val uid = user.uid
            try {
                val db = FirestoreSyncManager.getFirestore(context)
                val userRef = db.collection("users").document(uid)

                // 1. Fetch config and all 7 top-level collections directly from Firestore SERVER in parallel!
                val (configSnap, remoteSnaps) = coroutineScope {
                    val cfg = async { userRef.collection("preferences").document("config").getServerFirst() }
                    val p = async { userRef.collection("ai_profiles").getServerFirst() }
                    val c = async { userRef.collection("conversations").getServerFirst() }
                    val m = async { userRef.collection("ai_macros").getServerFirst() }
                    val e = async { userRef.collection("calendar_events").getServerFirst() }
                    val n = async { userRef.collection("notebook_pages").getServerFirst() }
                    val d = async { userRef.collection("ai_diary_pages").getServerFirst() }
                    val v = async { userRef.collection("virtual_home_companions").getServerFirst() }
                    cfg.await() to RemoteSyncSnapshots(
                        profiles = p.await(),
                        conversations = c.await(),
                        macros = m.await(),
                        events = e.await(),
                        notebookPages = n.await(),
                        diaries = d.await(),
                        companions = v.await()
                    )
                }
                val cloudProfilesSnap = remoteSnaps.profiles
                val cloudConvsSnap = remoteSnaps.conversations
                val cloudMacrosSnap = remoteSnaps.macros
                val cloudEventsSnap = remoteSnaps.events
                val cloudPagesSnap = remoteSnaps.notebookPages
                val cloudDiariesSnap = remoteSnaps.diaries
                val cloudCompsSnap = remoteSnaps.companions

                val sortedCloudConvDocs = cloudConvsSnap.documents.sortedByDescending { doc ->
                    (doc.get("updatedAt") as? Number)?.toLong() ?: 0L
                }

                // Fetch fallback public profile (if needed) AND all conversation message subcollections from SERVER in parallel!
                val (publicProfileSnap, cloudConvsWithMsgs) = coroutineScope {
                    val pubTask = if (!configSnap.exists()) {
                        async { runCatching { db.collection("profiles").document(uid).getServerFirst() }.getOrNull() }
                    } else {
                        null
                    }
                    val convMsgsTasks = sortedCloudConvDocs.map { convDoc ->
                        async {
                            val cloudConv = convDoc.toConversationEntity() ?: return@async null
                            val msgsSnap = convDoc.reference.collection("messages").getServerFirst()
                            Triple(convDoc.id, cloudConv, msgsSnap)
                        }
                    }
                    Pair(pubTask?.await(), convMsgsTasks.awaitAll().filterNotNull())
                }

                if (isAccountSwitch) {
                    chatDao.clearAllUserDataForAccountSwitch()
                    configStore.clearForAccountSwitch()
                    AvatarStorage.clearAllUserMediaForAccountSwitch(context)
                    resetSessionTracking()
                }
                val localBefore = if (isAccountSwitch) ApiConfig() else configStore.configFlow.first()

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
                        val fullBodySource = configSnap.getString("userFullBodyDataUri").orEmpty()
                        val spriteSource = configSnap.getString("userSpriteDataUri").orEmpty()
                        val wallpaperSource = configSnap.getString("chatWallpaperDataUri").orEmpty()

                        val sameVersionLocalValid = !isAccountSwitch &&
                            localBefore.hasUserProfile &&
                            cloudUpdatedAt > 0L &&
                            cloudUpdatedAt == localBefore.clientUpdatedAt

                        val needDecodeAvatar = !(sameVersionLocalValid &&
                            (photoSource.isBlank() || localFileExists(localBefore.userAvatarPath)))
                        val needDecodeFullBody = !(sameVersionLocalValid &&
                            (fullBodySource.isBlank() || localFileExists(localBefore.userFullBodyPhotoPath)))
                        val needDecodeSprite = !(sameVersionLocalValid &&
                            (spriteSource.isBlank() || localFileExists(localBefore.userSpritePath)))
                        val needDecodeWallpaper = !(sameVersionLocalValid &&
                            (wallpaperSource.isBlank() || localFileExists(localBefore.chatWallpaperPath)))

                        val (decodedAvatarPath, decodedFullBodyPath, decodedSpritePath, decodedWallpaperPath) = coroutineScope {
                            val d1 = async {
                                if (!needDecodeAvatar) {
                                    localBefore.userAvatarPath.orEmpty()
                                } else {
                                    AvatarStorage.decodeCloudDataUriToFile(
                                        context = context,
                                        source = photoSource,
                                        subDir = AvatarStorage.SYNC_DIR_AVATARS,
                                        fileNamePrefix = "user_avatar_${sanitizeDocId(uid)}"
                                    ) ?: ""
                                }
                            }
                            val d2 = async {
                                if (!needDecodeFullBody) {
                                    localBefore.userFullBodyPhotoPath.orEmpty()
                                } else {
                                    AvatarStorage.decodeCloudDataUriToFile(
                                        context = context,
                                        source = fullBodySource,
                                        subDir = AvatarStorage.SYNC_DIR_VIRTUAL_HOME,
                                        fileNamePrefix = "user_fullbody_${sanitizeDocId(uid)}"
                                    ) ?: ""
                                }
                            }
                            val d3 = async {
                                if (!needDecodeSprite) {
                                    localBefore.userSpritePath.orEmpty()
                                } else {
                                    AvatarStorage.decodeCloudDataUriToFile(
                                        context = context,
                                        source = spriteSource,
                                        subDir = AvatarStorage.SYNC_DIR_VIRTUAL_HOME,
                                        fileNamePrefix = "user_sprite_${sanitizeDocId(uid)}"
                                    ) ?: ""
                                }
                            }
                            val d4 = async {
                                if (!needDecodeWallpaper) {
                                    localBefore.chatWallpaperPath.orEmpty()
                                } else {
                                    AvatarStorage.decodeCloudDataUriToFile(
                                        context = context,
                                        source = wallpaperSource,
                                        subDir = AvatarStorage.SYNC_DIR_WALLPAPERS,
                                        fileNamePrefix = "wallpaper_${sanitizeDocId(uid)}"
                                    ) ?: ""
                                }
                            }
                            listOf(d1.await(), d2.await(), d3.await(), d4.await())
                        }

                        val setsUnchanged = restoredDeletedBuiltIns == localBefore.deletedBuiltInPersonaIds &&
                            mergedCategories == localBefore.customMacroCategories &&
                            mergedAchievements == localBefore.unlockedAchievements &&
                            mergedDeliveredMilestones == localBefore.deliveredMilestonePromptKeys

                        val skipConfigWrite = sameVersionLocalValid &&
                            !needDecodeAvatar &&
                            !needDecodeFullBody &&
                            !needDecodeSprite &&
                            !needDecodeWallpaper &&
                            setsUnchanged

                        if (!skipConfigWrite) {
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
                        }

                        val noLocalConfigExtras = restoredDeletedBuiltIns == cloudDeletedBuiltIns &&
                            mergedCategories.size == cloudCategories.size &&
                            mergedAchievements.size == cloudAchievements.size &&
                            mergedDeliveredMilestones.size == cloudDeliveredMilestones.size
                        if (!isAccountSwitch &&
                            cloudUpdatedAt > 0L &&
                            localBefore.hasUserProfile &&
                            noLocalConfigExtras
                        ) {
                            val configAfter = if (skipConfigWrite) localBefore else configStore.configFlow.first()
                            syncedConfigFingerprints[uid] = buildConfigFingerprint(configAfter, user)
                        }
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
                    val bannerUrl = publicProfileSnap.getString("bannerPath").orEmpty()
                    val (decodedAvatarPath, decodedBannerPath) = coroutineScope {
                        val a1 = async {
                            AvatarStorage.decodeCloudDataUriToFile(
                                context = context,
                                source = photoUrl,
                                subDir = AvatarStorage.SYNC_DIR_AVATARS,
                                fileNamePrefix = "user_avatar_${sanitizeDocId(uid)}"
                            ) ?: ""
                        }
                        val a2 = async {
                            AvatarStorage.decodeCloudDataUriToFile(
                                context = context,
                                source = bannerUrl,
                                subDir = AvatarStorage.SYNC_DIR_VIRTUAL_HOME,
                                fileNamePrefix = "user_fullbody_${sanitizeDocId(uid)}"
                            ) ?: ""
                        }
                        a1.await() to a2.await()
                    }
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

                // 2. Restore AI Profiles (decode avatars in parallel ONLY when actually needed!)
                val isFreshInstallBeforeCloud = localBefore.clientUpdatedAt == 0L && !localBefore.hasUserProfile
                if (!cloudProfilesSnap.isEmpty) {
                    cloudHadAnyData = true
                }
                val existingProfilesById = chatDao.getAllAiProfilesOnce().associateBy { it.id }
                val parsedProfiles = cloudProfilesSnap.documents.mapNotNull { it.toAiProfileMetadata() }
                val cloudProfilesById = mutableMapOf<String, AiProfileEntity>()

                data class PendingProfileRestore(
                    val profile: AiProfileEntity,
                    val localExisting: AiProfileEntity?,
                    val avatarDataUri: String?,
                    val needAvatarDecode: Boolean
                )

                val pendingProfiles = mutableListOf<PendingProfileRestore>()
                for ((profile, avatarDataUri) in parsedProfiles) {
                    cloudProfilesById[profile.id] = profile
                    val localExisting = existingProfilesById[profile.id]
                    val shouldOverwrite = localExisting == null ||
                        isAccountSwitch ||
                        isFreshInstallBeforeCloud ||
                        localExisting.updatedAt == 0L ||
                        profile.updatedAt >= localExisting.updatedAt
                    if (shouldOverwrite) {
                        val sameStampAndLocalAvatarValid = !isAccountSwitch &&
                            localExisting != null &&
                            localExisting.updatedAt == profile.updatedAt &&
                            profile.updatedAt > 0L &&
                            localFileExists(localExisting.avatarPath)

                        val needAvatarDecode = !avatarDataUri.isNullOrBlank() &&
                            !sameStampAndLocalAvatarValid &&
                            (localExisting == null ||
                                isAccountSwitch ||
                                profile.updatedAt > localExisting.updatedAt ||
                                !localFileExists(localExisting.avatarPath))

                        val sameDataAlreadyLocal = !needAvatarDecode &&
                            localExisting != null &&
                            localExisting.updatedAt == profile.updatedAt &&
                            profile.updatedAt > 0L &&
                            localExisting.name == profile.name &&
                            localExisting.nickname == profile.nickname &&
                            localExisting.affection == profile.affection &&
                            localExisting.disgust == profile.disgust &&
                            localExisting.relationshipProgress == profile.relationshipProgress &&
                            localExisting.relationshipStage == profile.relationshipStage &&
                            localExisting.isNsfwAllowed == profile.isNsfwAllowed &&
                            localExisting.botUserPerception == profile.botUserPerception

                        if (!sameDataAlreadyLocal) {
                            pendingProfiles.add(
                                PendingProfileRestore(profile, localExisting, avatarDataUri, needAvatarDecode)
                            )
                        }
                    }
                }

                val resolvedProfiles = coroutineScope {
                    pendingProfiles.map { item ->
                        async {
                            val decodedAvatar = if (item.needAvatarDecode) {
                                AvatarStorage.decodeCloudDataUriToFile(
                                    context = context,
                                    source = item.avatarDataUri,
                                    subDir = AvatarStorage.SYNC_DIR_AVATARS,
                                    fileNamePrefix = "ai_avatar_${sanitizeDocId(item.profile.id)}"
                                )
                            } else {
                                null
                            }
                            val finalAvatarPath = decodedAvatar ?: item.localExisting?.avatarPath
                            item.profile.copy(avatarPath = finalAvatarPath)
                        }
                    }.awaitAll()
                }
                resolvedProfiles.forEach { chatDao.insertAiProfile(it) }

                // Respect deleted built-in personas when restoring on a fresh device
                restoredDeletedBuiltIns.forEach { deletedId ->
                    if (deletedId !in cloudProfilesById) {
                        chatDao.deleteSingleConversationsForPersona(deletedId)
                        chatDao.deleteAiProfileById(deletedId)
                    }
                }

                val availableProfileIds = chatDao.getAllAiProfilesOnce().map { it.id }.toSet()

                // 3. Restore Conversations & Messages (already fetched in parallel; decode missing media in parallel + batch insert!)
                if (!cloudConvsSnap.isEmpty) {
                    cloudHadAnyData = true
                }
                val localConvs = chatDao.getAllConversationsOnce().toMutableList()
                val allLocalMessages = chatDao.getAllMessagesOnce()
                val localMsgsByConvId = allLocalMessages
                    .groupBy { it.conversationId }
                    .mapValues { it.value.toMutableList() }
                    .toMutableMap()

                data class PendingMsgOp(
                    val docId: String,
                    val cloudMsg: MessageEntity,
                    val matchingLocal: MessageEntity?,
                    val imageUriToDecode: String?,
                    val audioUriToDecode: String?,
                    val isInsert: Boolean
                )

                for ((cloudDocId, cloudConv, cloudMsgsSnap) in cloudConvsWithMsgs) {
                    val existingLocalConv = localConvs.firstOrNull { local ->
                        (local.id == cloudConv.id && local.createdAt == cloudConv.createdAt) ||
                            (!cloudConv.isGroup && !local.isGroup &&
                                local.personaId == cloudConv.personaId &&
                                local.isVisualNovel == cloudConv.isVisualNovel &&
                                local.isOfflineOnly == cloudConv.isOfflineOnly) ||
                            (cloudConv.isGroup && local.isGroup && local.createdAt == cloudConv.createdAt)
                    }

                    val existingMessages = if (existingLocalConv != null) {
                        localMsgsByConvId.getOrPut(existingLocalConv.id) { mutableListOf() }
                    } else {
                        mutableListOf()
                    }

                    val existingLocalUpdatedAt = existingLocalConv?.updatedAt ?: 0L
                    var currentConvSnapshot: ConversationEntity
                    val mappedConvId = if (existingLocalConv != null) {
                        val localHasUserMsgs = existingMessages.any { it.role == MessageRole.USER }
                        val shouldUpdateFromCloud = isAccountSwitch ||
                            !localHasUserMsgs ||
                            cloudConv.updatedAt >= existingLocalConv.updatedAt
                        if (shouldUpdateFromCloud) {
                            val adoptedCreatedAt = if (cloudConv.createdAt > 0L) {
                                cloudConv.createdAt
                            } else {
                                existingLocalConv.createdAt
                            }
                            val updatedConv = cloudConv.copy(
                                id = existingLocalConv.id,
                                createdAt = adoptedCreatedAt
                            )
                            if (updatedConv != existingLocalConv) {
                                chatDao.updateConversation(updatedConv)
                                val idx = localConvs.indexOfFirst { it.id == existingLocalConv.id }
                                if (idx >= 0) localConvs[idx] = updatedConv
                            }
                            currentConvSnapshot = updatedConv
                        } else {
                            currentConvSnapshot = existingLocalConv
                        }
                        existingLocalConv.id
                    } else {
                        // Always use autogenerated id = 0L to prevent Room REPLACE PK collisions
                        val insertedId = chatDao.insertConversation(cloudConv.copy(id = 0L))
                        val insertedConv = cloudConv.copy(id = insertedId)
                        localConvs.add(insertedConv)
                        localMsgsByConvId[insertedId] = existingMessages
                        currentConvSnapshot = insertedConv
                        insertedId
                    }

                    val parsedCloudMsgs = cloudMsgsSnap.documents.mapNotNull { doc ->
                        doc.toParsedCloudMessage(mappedConvId, doc.id)
                    }.sortedWith(compareBy<ParsedCloudMessage> { it.entity.timestamp }.thenBy { it.entity.id })

                    val pendingOps = mutableListOf<PendingMsgOp>()
                    var matchedLocalMsgCount = 0
                    var localHadUnuploadedDiff = existingLocalUpdatedAt > cloudConv.updatedAt

                    for (parsed in parsedCloudMsgs) {
                        val cloudMsg = parsed.entity
                        val matchingLocal = existingMessages.firstOrNull { local ->
                            (local.id == cloudMsg.id && local.timestamp == cloudMsg.timestamp && local.role == cloudMsg.role) ||
                                (local.timestamp == cloudMsg.timestamp &&
                                    local.role == cloudMsg.role &&
                                    local.senderPersonaId.orEmpty() == cloudMsg.senderPersonaId.orEmpty() &&
                                    (local.content == cloudMsg.content || cloudMsg.isEdited))
                        }
                        if (matchingLocal == null) {
                            pendingOps.add(
                                PendingMsgOp(
                                    docId = parsed.docId,
                                    cloudMsg = cloudMsg,
                                    matchingLocal = null,
                                    imageUriToDecode = parsed.imageDataUri?.takeIf { it.isNotBlank() },
                                    audioUriToDecode = parsed.audioDataUri?.takeIf { it.isNotBlank() },
                                    isInsert = true
                                )
                            )
                        } else {
                            matchedLocalMsgCount++
                            val needImgDecode = !parsed.imageDataUri.isNullOrBlank() &&
                                (isAccountSwitch || !localFileExists(matchingLocal.imagePath))
                            val needAudioDecode = !parsed.audioDataUri.isNullOrBlank() &&
                                (isAccountSwitch || !localFileExists(matchingLocal.audioPath))

                            val localAheadOnMediaOrEdits = (matchingLocal.isEdited && !cloudMsg.isEdited) ||
                                (matchingLocal.hasStatDelta && !cloudMsg.hasStatDelta) ||
                                (localFileExists(matchingLocal.audioPath) && parsed.audioDataUri.isNullOrBlank()) ||
                                (matchingLocal.content != cloudMsg.content && !cloudMsg.isEdited)
                            if (localAheadOnMediaOrEdits) {
                                localHadUnuploadedDiff = true
                            }

                            val needsUpdate = isAccountSwitch ||
                                (cloudMsg.isEdited && (!matchingLocal.isEdited || cloudMsg.content != matchingLocal.content)) ||
                                (cloudMsg.hasStatDelta && !matchingLocal.hasStatDelta) ||
                                needImgDecode ||
                                needAudioDecode

                            if (needsUpdate) {
                                pendingOps.add(
                                    PendingMsgOp(
                                        docId = parsed.docId,
                                        cloudMsg = cloudMsg,
                                        matchingLocal = matchingLocal,
                                        imageUriToDecode = parsed.imageDataUri?.takeIf { needImgDecode },
                                        audioUriToDecode = parsed.audioDataUri?.takeIf { needAudioDecode },
                                        isInsert = false
                                    )
                                )
                            }
                        }
                    }

                    // Decode only actually-needed message images/audio in parallel!
                    if (pendingOps.isNotEmpty()) {
                        val preparedMsgs = coroutineScope {
                            pendingOps.map { op ->
                                async {
                                    val imgAsync = async {
                                        op.imageUriToDecode?.let { uri ->
                                            AvatarStorage.decodeCloudDataUriToFile(
                                                context = context,
                                                source = uri,
                                                subDir = AvatarStorage.SYNC_DIR_CHAT_IMAGES,
                                                fileNamePrefix = "chat_img_${mappedConvId}_${sanitizeDocId(op.docId)}"
                                            )
                                        }
                                    }
                                    val audAsync = async {
                                        op.audioUriToDecode?.let { uri ->
                                            AvatarStorage.decodeCloudDataUriToFile(
                                                context = context,
                                                source = uri,
                                                subDir = AvatarStorage.SYNC_DIR_CHAT_AUDIO,
                                                fileNamePrefix = "chat_audio_${mappedConvId}_${sanitizeDocId(op.docId)}"
                                            )
                                        }
                                    }
                                    val decodedImg = imgAsync.await()
                                    val decodedAud = audAsync.await()
                                    if (op.isInsert) {
                                        // Always use autogenerated id = 0L to prevent Room REPLACE PK collisions
                                        Triple(
                                            true,
                                            op.cloudMsg.copy(
                                                id = 0L,
                                                imagePath = decodedImg,
                                                audioPath = decodedAud
                                            ),
                                            null as Long?
                                        )
                                    } else {
                                        val local = op.matchingLocal!!
                                        Triple(
                                            false,
                                            op.cloudMsg.copy(
                                                id = local.id,
                                                imagePath = decodedImg ?: local.imagePath,
                                                audioPath = decodedAud ?: local.audioPath
                                            ),
                                            local.id
                                        )
                                    }
                                }
                            }.awaitAll()
                        }

                        val toInsert = mutableListOf<MessageEntity>()
                        val toUpdate = mutableListOf<MessageEntity>()
                        preparedMsgs.forEach { (isInsert, entity, _) ->
                            if (isInsert) toInsert.add(entity) else toUpdate.add(entity)
                        }

                        if (toInsert.isNotEmpty()) {
                            val insertedIds = chatDao.insertMessagesReturningIds(toInsert)
                            toInsert.forEachIndexed { idx, msg ->
                                val newId = insertedIds.getOrNull(idx) ?: msg.id
                                existingMessages.add(msg.copy(id = newId))
                            }
                        }
                        if (toUpdate.isNotEmpty()) {
                            chatDao.insertMessages(toUpdate)
                            toUpdate.forEach { updated ->
                                val idx = existingMessages.indexOfFirst { it.id == updated.id }
                                if (idx >= 0) existingMessages[idx] = updated
                            }
                        }
                    }

                    // CRITICAL: Ensure conversation preview and updatedAt reflect the latest restored message!
                    val latestMsg = existingMessages.maxByOrNull { it.timestamp }
                    if (latestMsg != null) {
                        val rawSnippet = latestMsg.content.trim().replace('\n', ' ')
                        val baseSnippet = when {
                            rawSnippet.isNotBlank() -> rawSnippet.take(160)
                            !latestMsg.audioPath.isNullOrBlank() -> "🎤 Mensaje de voz"
                            !latestMsg.imagePath.isNullOrBlank() -> "📷 Imagen"
                            else -> ""
                        }
                        val formattedPreview = when {
                            baseSnippet.isBlank() -> currentConvSnapshot.lastMessagePreview
                            latestMsg.role == MessageRole.USER && !baseSnippet.startsWith("Tú:") ->
                                "Tú: $baseSnippet".take(160)
                            else -> baseSnippet
                        }
                        val bestUpdatedAt = maxOf(currentConvSnapshot.updatedAt, cloudConv.updatedAt, latestMsg.timestamp)
                        val bestCreatedAt = if (cloudConv.createdAt in 1L until currentConvSnapshot.createdAt) {
                            cloudConv.createdAt
                        } else {
                            currentConvSnapshot.createdAt
                        }
                        val normalizedConv = currentConvSnapshot.copy(
                            createdAt = bestCreatedAt,
                            lastMessagePreview = formattedPreview,
                            updatedAt = bestUpdatedAt
                        )
                        if (normalizedConv != currentConvSnapshot) {
                            chatDao.updateConversation(normalizedConv)
                            val idx = localConvs.indexOfFirst { it.id == mappedConvId }
                            if (idx >= 0) localConvs[idx] = normalizedConv
                            currentConvSnapshot = normalizedConv
                        }
                    }

                    // If local conversation & messages match cloud 1-to-1, cache fingerprint so upload skips re-fetching!
                    val canonicalDocId = conversationDocId(currentConvSnapshot)
                    val headerMatchesCloud = currentConvSnapshot.updatedAt == cloudConv.updatedAt &&
                        currentConvSnapshot.createdAt == cloudConv.createdAt &&
                        currentConvSnapshot.title.take(240) == cloudConv.title.take(240) &&
                        currentConvSnapshot.lastMessagePreview.take(1000) == cloudConv.lastMessagePreview.take(1000)
                    if (!localHadUnuploadedDiff &&
                        cloudDocId == canonicalDocId &&
                        headerMatchesCloud &&
                        existingMessages.size == parsedCloudMsgs.size &&
                        matchedLocalMsgCount + pendingOps.count { it.isInsert } == parsedCloudMsgs.size
                    ) {
                        syncedConvFingerprints["$uid:$canonicalDocId"] =
                            buildConversationFingerprint(currentConvSnapshot, existingMessages)
                    }
                }

                // 4. Restore AI Macros
                if (!cloudMacrosSnap.isEmpty) {
                    cloudHadAnyData = true
                }
                val localMacros = chatDao.getAllMacrosOnce().toMutableList()
                for (doc in cloudMacrosSnap.documents) {
                    val cloudMacro = doc.toAiMacroEntity(availableProfileIds) ?: continue
                    val existing = localMacros.firstOrNull { local ->
                        (local.id == cloudMacro.id && local.createdAt == cloudMacro.createdAt) ||
                            (local.createdAt == cloudMacro.createdAt &&
                                local.title == cloudMacro.title &&
                                local.targetPackage == cloudMacro.targetPackage)
                    }
                    if (existing == null) {
                        val insertedId = chatDao.insertMacro(cloudMacro.copy(id = 0L))
                        localMacros.add(cloudMacro.copy(id = insertedId))
                    } else if (isAccountSwitch || cloudMacro.lastTriggeredAt > existing.lastTriggeredAt) {
                        chatDao.updateMacro(cloudMacro.copy(id = existing.id))
                    }
                }

                // 5. Restore Calendar Events
                if (!cloudEventsSnap.isEmpty) {
                    cloudHadAnyData = true
                }
                val localEvents = chatDao.getAllCalendarEventsOnce().toMutableList()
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
                        val insertedId = chatDao.insertCalendarEvent(cloudEvent.copy(id = 0L))
                        localEvents.add(cloudEvent.copy(id = insertedId))
                    }
                }

                // 6. Restore User Notebook Pages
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
                for (doc in cloudPagesSnap.documents) {
                    val cloudPage = doc.toUserNotebookPageEntity() ?: continue
                    val existing = localPages.firstOrNull { local ->
                        (local.id == cloudPage.id && local.createdAt == cloudPage.createdAt) ||
                            (local.createdAt == cloudPage.createdAt && local.pageOrder == cloudPage.pageOrder)
                    }
                    if (existing == null) {
                        val insertedId = chatDao.insertUserNotebookPage(cloudPage.copy(id = 0L))
                        localPages.add(cloudPage.copy(id = insertedId))
                    } else if (isAccountSwitch || cloudPage.updatedAt > existing.updatedAt) {
                        chatDao.updateUserNotebookPage(cloudPage.copy(id = existing.id))
                    }
                }

                // 7. Restore AI Diary Pages (in-memory lookup instead of per-row Room query)
                if (!cloudDiariesSnap.isEmpty) {
                    cloudHadAnyData = true
                }
                val localDiaries = chatDao.getAllAiDiaryPagesOnce()
                val localDiaryMap = localDiaries.associateBy { "${it.personaId}__${it.dateKey}" }.toMutableMap()
                for (doc in cloudDiariesSnap.documents) {
                    val cloudDiary = doc.toAiDiaryPageEntity() ?: continue
                    if (cloudDiary.personaId !in availableProfileIds) continue
                    val diaryKey = "${cloudDiary.personaId}__${cloudDiary.dateKey}"
                    val existing = localDiaryMap[diaryKey]
                    if (existing == null) {
                        val insertedId = chatDao.insertAiDiaryPage(cloudDiary.copy(id = 0L))
                        localDiaryMap[diaryKey] = cloudDiary.copy(id = insertedId)
                    } else if (isAccountSwitch ||
                        cloudDiary.updatedAt > existing.updatedAt ||
                        cloudDiary.revisionCount > existing.revisionCount
                    ) {
                        val updated = cloudDiary.copy(id = existing.id)
                        chatDao.updateAiDiaryPage(updated)
                        localDiaryMap[diaryKey] = updated
                    }
                }

                // 8. Restore Virtual Home Companions (decode sprites in parallel ONLY when missing or newer!)
                if (!cloudCompsSnap.isEmpty) {
                    cloudHadAnyData = true
                }
                val localCompsByPersona = chatDao.getAllVirtualHomeCompanionsOnce().associateBy { it.personaId }
                val parsedComps = cloudCompsSnap.documents.mapNotNull { it.toVirtualHomeCompanionMetadata() }

                data class PendingCompRestore(
                    val comp: VirtualHomeCompanionEntity,
                    val existing: VirtualHomeCompanionEntity?,
                    val fullBodyUri: String?,
                    val spriteUri: String?,
                    val babyUri: String?,
                    val needFullBody: Boolean,
                    val needSprite: Boolean,
                    val needBaby: Boolean
                )

                val pendingComps = parsedComps.mapNotNull { (cloudComp, fullBodyUri, spriteUri, babyUri) ->
                    if (cloudComp.personaId !in availableProfileIds) return@mapNotNull null
                    val existing = localCompsByPersona[cloudComp.personaId]
                    val newerOrMissing = existing == null ||
                        isAccountSwitch ||
                        cloudComp.updatedAt > existing.updatedAt
                    val needFullBody = !fullBodyUri.isNullOrBlank() &&
                        (newerOrMissing || !localFileExists(existing?.aiFullBodyPhotoPath))
                    val needSprite = !spriteUri.isNullOrBlank() &&
                        (newerOrMissing || !localFileExists(existing?.aiSpritePath))
                    val needBaby = !babyUri.isNullOrBlank() &&
                        (newerOrMissing || !localFileExists(existing?.babySpritePath))

                    if (!newerOrMissing && !needFullBody && !needSprite && !needBaby) {
                        null
                    } else {
                        PendingCompRestore(
                            comp = cloudComp,
                            existing = existing,
                            fullBodyUri = fullBodyUri,
                            spriteUri = spriteUri,
                            babyUri = babyUri,
                            needFullBody = needFullBody,
                            needSprite = needSprite,
                            needBaby = needBaby
                        )
                    }
                }

                val restoredComps = coroutineScope {
                    pendingComps.map { item ->
                        async {
                            val safePid = sanitizeDocId(item.comp.personaId)
                            val fbAsync = async {
                                if (item.needFullBody) {
                                    AvatarStorage.decodeCloudDataUriToFile(
                                        context = context,
                                        source = item.fullBodyUri,
                                        subDir = AvatarStorage.SYNC_DIR_VIRTUAL_HOME,
                                        fileNamePrefix = "ai_fullbody_$safePid"
                                    )
                                } else {
                                    null
                                }
                            }
                            val spAsync = async {
                                if (item.needSprite) {
                                    AvatarStorage.decodeCloudDataUriToFile(
                                        context = context,
                                        source = item.spriteUri,
                                        subDir = AvatarStorage.SYNC_DIR_VIRTUAL_HOME,
                                        fileNamePrefix = "ai_sprite_$safePid"
                                    )
                                } else {
                                    null
                                }
                            }
                            val bsAsync = async {
                                if (item.needBaby) {
                                    AvatarStorage.decodeCloudDataUriToFile(
                                        context = context,
                                        source = item.babyUri,
                                        subDir = AvatarStorage.SYNC_DIR_VIRTUAL_HOME,
                                        fileNamePrefix = "baby_sprite_$safePid"
                                    )
                                } else {
                                    null
                                }
                            }
                            item.comp.copy(
                                aiFullBodyPhotoPath = fbAsync.await() ?: item.existing?.aiFullBodyPhotoPath,
                                aiSpritePath = spAsync.await() ?: item.existing?.aiSpritePath,
                                babySpritePath = bsAsync.await() ?: item.existing?.babySpritePath
                            )
                        }
                    }.awaitAll()
                }
                restoredComps.forEach { chatDao.upsertVirtualHomeCompanion(it) }

                restoredSessionUid = uid
                configStore.setAccountSessionInfo(
                    uid = uid,
                    email = user.email,
                    displayName = user.displayName,
                    photoUrl = user.photoUrl?.toString()
                )
                Log.d(TAG, "Restauración rápida completada para UID=$uid (cloudHadAnyData=$cloudHadAnyData)")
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
            val currentDocId = conversationDocId(conv)
            val convRef = db.collection("users").document(user.uid)
                .collection("conversations").document(currentDocId)
            deleteSubcollectionDocs(convRef.collection("messages"))
            convRef.delete().await()

            val legacyDocId = "conv_${conv.createdAt}_${conv.id}"
            if (legacyDocId != currentDocId) {
                val legacyRef = db.collection("users").document(user.uid)
                    .collection("conversations").document(legacyDocId)
                deleteSubcollectionDocs(legacyRef.collection("messages"))
                legacyRef.delete().await()
            }
        }.onFailure { e ->
            if (e is CancellationException) throw e
            Log.w(TAG, "Error deleting conversation ${conv.id} from cloud", e)
        }
    }

    private suspend fun deleteSubcollectionDocs(collectionRef: com.google.firebase.firestore.CollectionReference) {
        val snap = collectionRef.get().await()
        if (snap.isEmpty) return
        var batch = collectionRef.firestore.batch()
        var count = 0
        for (doc in snap.documents) {
            batch.delete(doc.reference)
            count++
            if (count >= 400) {
                batch.commit().await()
                batch = collectionRef.firestore.batch()
                count = 0
            }
        }
        if (count > 0) {
            batch.commit().await()
        }
    }

    private data class RemoteSyncSnapshots(
        val profiles: com.google.firebase.firestore.QuerySnapshot,
        val conversations: com.google.firebase.firestore.QuerySnapshot,
        val macros: com.google.firebase.firestore.QuerySnapshot,
        val events: com.google.firebase.firestore.QuerySnapshot,
        val notebookPages: com.google.firebase.firestore.QuerySnapshot,
        val diaries: com.google.firebase.firestore.QuerySnapshot,
        val companions: com.google.firebase.firestore.QuerySnapshot
    )

    private data class ParsedCloudMessage(
        val docId: String,
        val entity: MessageEntity,
        val imageDataUri: String?,
        val audioDataUri: String?
    )

    private data class ParsedVirtualHomeCompanion(
        val entity: VirtualHomeCompanionEntity,
        val aiFullBodyDataUri: String?,
        val aiSpriteDataUri: String?,
        val babySpriteDataUri: String?
    )

    private fun DocumentSnapshot.toAiProfileMetadata(): Pair<AiProfileEntity, String?>? {
        val data = data ?: return null
        val id = (data["id"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val name = (data["name"] as? String)?.takeIf { it.isNotBlank() } ?: "Personaje IA"
        val avatarDataUri = data["avatarDataUri"] as? String
        val entity = AiProfileEntity(
            id = id,
            name = name,
            nickname = data["nickname"] as? String ?: "",
            tagline = data["tagline"] as? String ?: "",
            appearance = data["appearance"] as? String ?: "",
            personality = data["personality"] as? String ?: "",
            behaviorInstructions = data["behaviorInstructions"] as? String ?: "",
            responseStyle = data["responseStyle"] as? String ?: ResponseStyle.BALANCED,
            avatarType = data["avatarType"] as? String ?: AvatarPreset.ORB,
            avatarPath = null,
            openingPrompt = data["openingPrompt"] as? String ?: "",
            voiceMode = data["voiceMode"] as? String ?: VoiceConfigMode.BANK,
            voicePresetId = data["voicePresetId"] as? String ?: "sweet_soft",
            voicePrompt = data["voicePrompt"] as? String ?: "",
            relationshipStage = data["relationshipStage"] as? String ?: RelationshipStage.ACQUAINTANCES,
            affection = (data["affection"] as? Number)?.toInt() ?: 20,
            disgust = (data["disgust"] as? Number)?.toInt() ?: 0,
            relationshipProgress = (data["relationshipProgress"] as? Number)?.toInt() ?: 10,
            botUserPerception = data["botUserPerception"] as? String ?: "",
            isNsfwAllowed = data["isNsfwAllowed"] as? Boolean ?: false,
            isBuiltIn = data["isBuiltIn"] as? Boolean ?: false,
            updatedAt = (data["updatedAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
        )
        return entity to avatarDataUri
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

    private fun DocumentSnapshot.toParsedCloudMessage(
        mappedConvId: Long,
        docKey: String
    ): ParsedCloudMessage? {
        val data = data ?: return null
        val localId = (data["localId"] as? Number)?.toLong() ?: 0L
        val entity = MessageEntity(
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
            imagePath = null,
            audioPath = null,
            audioDurationMs = (data["audioDurationMs"] as? Number)?.toLong() ?: 0L,
            audioWaveform = data["audioWaveform"] as? String ?: "",
            choicesJson = data["choicesJson"] as? String ?: "[]",
            sceneMood = data["sceneMood"] as? String ?: "",
            sceneLocation = data["sceneLocation"] as? String ?: ""
        )
        return ParsedCloudMessage(
            docId = docKey,
            entity = entity,
            imageDataUri = data["imageDataUri"] as? String,
            audioDataUri = data["audioDataUri"] as? String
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

    private fun DocumentSnapshot.toVirtualHomeCompanionMetadata(): ParsedVirtualHomeCompanion? {
        val data = data ?: return null
        val personaId = (data["personaId"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        return ParsedVirtualHomeCompanion(
            entity = VirtualHomeCompanionEntity(
                personaId = personaId,
                aiFullBodyPhotoPath = null,
                aiSpritePath = null,
                aiSpriteDnaJson = data["aiSpriteDnaJson"] as? String ?: "",
                spriteStyleId = data["spriteStyleId"] as? String ?: "chibi_cozy",
                userPosX = (data["userPosX"] as? Number)?.toFloat() ?: 0.28f,
                userPosY = (data["userPosY"] as? Number)?.toFloat() ?: 0.68f,
                aiPosX = (data["aiPosX"] as? Number)?.toFloat() ?: 0.68f,
                aiPosY = (data["aiPosY"] as? Number)?.toFloat() ?: 0.58f,
                hasBaby = data["hasBaby"] as? Boolean ?: false,
                babyName = data["babyName"] as? String ?: "",
                babySpritePath = null,
                babyDnaJson = data["babyDnaJson"] as? String ?: "",
                babyTraitsSummary = data["babyTraitsSummary"] as? String ?: "",
                babyArrivedAt = (data["babyArrivedAt"] as? Number)?.toLong() ?: 0L,
                totalInteractions = (data["totalInteractions"] as? Number)?.toInt() ?: 0,
                updatedAt = (data["updatedAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
            ),
            aiFullBodyDataUri = data["aiFullBodyDataUri"] as? String,
            aiSpriteDataUri = data["aiSpriteDataUri"] as? String,
            babySpriteDataUri = data["babySpriteDataUri"] as? String
        )
    }
}
