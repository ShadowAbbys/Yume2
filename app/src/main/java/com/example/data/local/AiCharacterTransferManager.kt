package com.example.data.local

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.room.withTransaction
import com.example.data.preferences.ApiConfigStore
import com.example.data.repository.DefaultAiProfiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class AiExportResult(
    val personaId: String,
    val personaName: String,
    val fileName: String,
    val displayLocation: String,
    val savedToDownloads: Boolean,
    val contentUri: Uri?,
    val conversationCount: Int,
    val messageCount: Int,
    val calendarEventCount: Int,
    val diaryPageCount: Int
)

data class AiImportResult(
    val profile: AiProfileEntity,
    val conversationCount: Int,
    val messageCount: Int,
    val calendarEventCount: Int,
    val diaryPageCount: Int,
    val macroCount: Int,
    val restoredVirtualHome: Boolean,
    val affectedConversationIds: List<Long>
)

object AiCharacterTransferManager {
    private const val BUNDLE_FORMAT = "yumechat_ai_bundle"
    private const val BUNDLE_VERSION = 1
    private const val MANIFEST_ENTRY = "manifest.json"
    private const val MAX_MANIFEST_BYTES = 32 * 1024 * 1024
    private const val MAX_MEDIA_BYTES = 32 * 1024 * 1024L

    fun suggestedFileName(profile: AiProfileEntity): String {
        val raw = profile.displayName().trim().ifBlank { "personaje" }
        val safeName = raw
            .replace(Regex("[^\\p{L}\\p{N}_-]+"), "_")
            .trim('_')
            .take(36)
            .ifBlank { "personaje" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        return "${safeName}_${stamp}_YumeChat.yumeai.zip"
    }

    suspend fun exportAiToDownloads(
        context: Context,
        chatDao: ChatDao,
        personaId: String
    ): Result<AiExportResult> = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return@withContext Result.failure(
                IllegalStateException("Selecciona una carpeta para guardar el archivo")
            )
        }
        val profile = chatDao.getAiProfile(personaId)
            ?: return@withContext Result.failure(IllegalArgumentException("No se encontró el personaje"))
        val fileName = suggestedFileName(profile)
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, "application/zip")
            put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/YumeChat")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        var insertedUri: Uri? = null
        try {
            insertedUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext Result.failure(
                    IllegalStateException("No se pudo crear el archivo en Descargas")
                )
            val stats = resolver.openOutputStream(insertedUri)?.use { out ->
                writeAiBundleToStream(context, chatDao, profile, out)
            } ?: throw IllegalStateException("No se pudo abrir el archivo para escritura")

            val publishValues = ContentValues().apply {
                put(MediaStore.Downloads.IS_PENDING, 0)
            }
            resolver.update(insertedUri, publishValues, null, null)

            Result.success(
                AiExportResult(
                    personaId = profile.id,
                    personaName = profile.displayName(),
                    fileName = fileName,
                    displayLocation = "Descargas/YumeChat/$fileName",
                    savedToDownloads = true,
                    contentUri = insertedUri,
                    conversationCount = stats.conversationCount,
                    messageCount = stats.messageCount,
                    calendarEventCount = stats.calendarEventCount,
                    diaryPageCount = stats.diaryPageCount
                )
            )
        } catch (e: Exception) {
            insertedUri?.let { uri -> runCatching { resolver.delete(uri, null, null) } }
            Result.failure(e)
        }
    }

    suspend fun exportAiToUri(
        context: Context,
        chatDao: ChatDao,
        personaId: String,
        targetUri: Uri,
        displayFileName: String? = null
    ): Result<AiExportResult> = withContext(Dispatchers.IO) {
        try {
            val profile = chatDao.getAiProfile(personaId)
                ?: return@withContext Result.failure(IllegalArgumentException("No se encontró el personaje"))
            val stats = context.contentResolver.openOutputStream(targetUri)?.use { out ->
                writeAiBundleToStream(context, chatDao, profile, out)
            } ?: return@withContext Result.failure(
                IllegalStateException("No se pudo escribir en la ubicación seleccionada")
            )
            val resolvedName = displayFileName?.takeIf { it.isNotBlank() } ?: suggestedFileName(profile)
            Result.success(
                AiExportResult(
                    personaId = profile.id,
                    personaName = profile.displayName(),
                    fileName = resolvedName,
                    displayLocation = resolvedName,
                    savedToDownloads = false,
                    contentUri = targetUri,
                    conversationCount = stats.conversationCount,
                    messageCount = stats.messageCount,
                    calendarEventCount = stats.calendarEventCount,
                    diaryPageCount = stats.diaryPageCount
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private data class ExportWriteStats(
        val conversationCount: Int,
        val messageCount: Int,
        val calendarEventCount: Int,
        val diaryPageCount: Int
    )

    private data class MediaWriteSource(
        val entryPath: String,
        val source: String
    )

    private suspend fun writeAiBundleToStream(
        context: Context,
        chatDao: ChatDao,
        profile: AiProfileEntity,
        outputStream: OutputStream
    ): ExportWriteStats {
        val conversations = chatDao.getAllConversationsOnce()
            .filter { !it.isGroup && it.personaId == profile.id }
            .sortedBy { it.createdAt }
        val messagesByConv = conversations.associate { conv ->
            conv.id to chatDao.getMessagesOnce(conv.id)
        }
        val calendarEvents = chatDao.getCalendarEventsForPersonaOnce(profile.id)
        val diaryPages = chatDao.getAiDiaryPagesForPersonaOnce(profile.id)
        val macros = chatDao.getAllMacrosOnce().filter { !it.isGlobal && it.personaId == profile.id }
        val companion = chatDao.getVirtualHomeCompanionOnce(profile.id)

        val mediaSources = mutableListOf<MediaWriteSource>()
        var mediaCounter = 0

        fun queueMediaIfLocal(source: String?, prefix: String, fallbackExt: String): Pair<String, String> {
            val clean = source?.trim()?.takeIf { it.isNotBlank() } ?: return "" to ""
            if (clean.startsWith("http://", ignoreCase = true) ||
                clean.startsWith("https://", ignoreCase = true) ||
                clean.startsWith("data:", ignoreCase = true)
            ) {
                return "" to clean
            }
            if (!isReadableLocalMedia(context, clean)) {
                return "" to ""
            }
            val ext = clean.substringAfterLast('.', fallbackExt)
                .lowercase(Locale.US)
                .take(6)
                .takeIf { it.matches(Regex("[a-z0-9]+")) }
                ?: fallbackExt
            val entryPath = "media/${prefix}_${++mediaCounter}.$ext"
            mediaSources.add(MediaWriteSource(entryPath = entryPath, source = clean))
            return entryPath to ""
        }

        val (avatarEntry, avatarExtUrl) = queueMediaIfLocal(profile.avatarPath, "avatar", "jpg")

        val profileJson = JSONObject().apply {
            put("id", profile.id)
            put("name", profile.name)
            put("nickname", profile.nickname)
            put("tagline", profile.tagline)
            put("appearance", profile.appearance)
            put("personality", profile.personality)
            put("behaviorInstructions", profile.behaviorInstructions)
            put("responseStyle", profile.responseStyle)
            put("avatarType", profile.avatarType)
            put("avatarMediaEntry", avatarEntry)
            put("avatarExternalUrl", avatarExtUrl)
            put("openingPrompt", profile.openingPrompt)
            put("voiceMode", profile.voiceMode)
            put("voicePresetId", profile.voicePresetId)
            put("voicePrompt", profile.voicePrompt)
            put("relationshipStage", profile.relationshipStage)
            put("affection", profile.affection)
            put("disgust", profile.disgust)
            put("relationshipProgress", profile.relationshipProgress)
            put("botUserPerception", profile.botUserPerception)
            put("isNsfwAllowed", profile.isNsfwAllowed)
            put("isBuiltIn", profile.isBuiltIn)
            put("updatedAt", profile.updatedAt)
        }

        var totalMessages = 0
        val conversationsJson = JSONArray()
        conversations.forEachIndexed { cIdx, conv ->
            val msgs = messagesByConv[conv.id].orEmpty()
            totalMessages += msgs.size
            val msgsJson = JSONArray()
            msgs.forEachIndexed { mIdx, msg ->
                val (imgEntry, imgExtUrl) = queueMediaIfLocal(
                    msg.imagePath,
                    "msg_img_${cIdx}_${mIdx}",
                    "jpg"
                )
                val (audEntry, _) = queueMediaIfLocal(
                    msg.audioPath,
                    "msg_aud_${cIdx}_${mIdx}",
                    "m4a"
                )
                msgsJson.put(
                    JSONObject().apply {
                        put("role", msg.role)
                        put("content", msg.content)
                        put("timestamp", msg.timestamp)
                        put("modelUsed", msg.modelUsed)
                        put("isEdited", msg.isEdited)
                        put("senderPersonaId", msg.senderPersonaId ?: "")
                        put("statAffectionDelta", msg.statAffectionDelta)
                        put("statDisgustDelta", msg.statDisgustDelta)
                        put("statProgressDelta", msg.statProgressDelta)
                        put("hasStatDelta", msg.hasStatDelta)
                        put("imageMediaEntry", imgEntry)
                        put("imageExternalUrl", imgExtUrl)
                        put("audioMediaEntry", audEntry)
                        put("audioDurationMs", msg.audioDurationMs)
                        put("audioWaveform", msg.audioWaveform)
                        put("choicesJson", msg.choicesJson)
                        put("sceneMood", msg.sceneMood)
                        put("sceneLocation", msg.sceneLocation)
                    }
                )
            }
            conversationsJson.put(
                JSONObject().apply {
                    put("title", conv.title)
                    put("personaName", conv.personaName)
                    put("personaTagline", conv.personaTagline)
                    put("lastMessagePreview", conv.lastMessagePreview)
                    put("updatedAt", conv.updatedAt)
                    put("createdAt", conv.createdAt)
                    put("isOfflineOnly", conv.isOfflineOnly)
                    put("isVisualNovel", conv.isVisualNovel)
                    put("messages", msgsJson)
                }
            )
        }

        val calendarJson = JSONArray()
        calendarEvents.forEach { ev ->
            calendarJson.put(
                JSONObject().apply {
                    put("dateKey", ev.dateKey)
                    put("title", ev.title)
                    put("description", ev.description)
                    put("authorType", ev.authorType)
                    put("moodTag", ev.moodTag)
                    put("createdAt", ev.createdAt)
                }
            )
        }

        val diaryJson = JSONArray()
        diaryPages.forEach { page ->
            diaryJson.put(
                JSONObject().apply {
                    put("dateKey", page.dateKey)
                    put("pageNumber", page.pageNumber)
                    put("isOriginPage", page.isOriginPage)
                    put("title", page.title)
                    put("content", page.content)
                    put("moodTag", page.moodTag)
                    put("revisionCount", page.revisionCount)
                    put("lastSyncedMsgTimestamp", page.lastSyncedMsgTimestamp)
                    put("createdAt", page.createdAt)
                    put("updatedAt", page.updatedAt)
                }
            )
        }

        val macrosJson = JSONArray()
        macros.forEach { macro ->
            macrosJson.put(
                JSONObject().apply {
                    put("title", macro.title)
                    put("triggerType", macro.triggerType)
                    put("targetPackage", macro.targetPackage)
                    put("targetAppName", macro.targetAppName)
                    put("triggerContext", macro.triggerContext)
                    put("cooldownMinutes", macro.cooldownMinutes)
                    put("isEnabled", macro.isEnabled)
                    put("lastTriggeredAt", macro.lastTriggeredAt)
                    put("createdAt", macro.createdAt)
                    put("category", macro.category)
                    put("allowReply", macro.allowReply)
                    put("maxReplyTurns", macro.maxReplyTurns)
                }
            )
        }

        val companionJson = companion?.let { comp ->
            val (fullBodyEntry, _) = queueMediaIfLocal(comp.aiFullBodyPhotoPath, "vh_fullbody", "jpg")
            val (spriteEntry, _) = queueMediaIfLocal(comp.aiSpritePath, "vh_sprite", "png")
            val (babyEntry, _) = queueMediaIfLocal(comp.babySpritePath, "vh_baby", "png")
            JSONObject().apply {
                put("fullBodyMediaEntry", fullBodyEntry)
                put("spriteMediaEntry", spriteEntry)
                put("babySpriteMediaEntry", babyEntry)
                put("aiSpriteDnaJson", comp.aiSpriteDnaJson)
                put("spriteStyleId", comp.spriteStyleId)
                put("userPosX", comp.userPosX.toDouble())
                put("userPosY", comp.userPosY.toDouble())
                put("aiPosX", comp.aiPosX.toDouble())
                put("aiPosY", comp.aiPosY.toDouble())
                put("hasBaby", comp.hasBaby)
                put("babyName", comp.babyName)
                put("babyDnaJson", comp.babyDnaJson)
                put("babyTraitsSummary", comp.babyTraitsSummary)
                put("babyArrivedAt", comp.babyArrivedAt)
                put("totalInteractions", comp.totalInteractions)
                put("updatedAt", comp.updatedAt)
            }
        }

        val manifest = JSONObject().apply {
            put("format", BUNDLE_FORMAT)
            put("version", BUNDLE_VERSION)
            put("exportedAt", System.currentTimeMillis())
            put("profile", profileJson)
            put("conversations", conversationsJson)
            put("calendarEvents", calendarJson)
            put("diaryPages", diaryJson)
            put("macros", macrosJson)
            if (companionJson != null) {
                put("virtualHomeCompanion", companionJson)
            }
        }

        ZipOutputStream(outputStream.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(MANIFEST_ENTRY))
            zip.write(manifest.toString().toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            mediaSources.forEach { item ->
                openLocalMediaStream(context, item.source)?.use { input ->
                    zip.putNextEntry(ZipEntry(item.entryPath))
                    input.copyTo(zip)
                    zip.closeEntry()
                }
            }
        }

        return ExportWriteStats(
            conversationCount = conversations.size,
            messageCount = totalMessages,
            calendarEventCount = calendarEvents.size,
            diaryPageCount = diaryPages.size
        )
    }

    suspend fun importAiBundleFromUri(
        context: Context,
        database: NexoDatabase,
        configStore: ApiConfigStore,
        sourceUri: Uri
    ): Result<AiImportResult> = withContext(Dispatchers.IO) {
        val tempDir = File(context.cacheDir, "ai_import_${UUID.randomUUID()}").apply { mkdirs() }
        try {
            val chatDao = database.chatDao()
            var manifestText: String? = null
            val mediaFilesByEntry = mutableMapOf<String, File>()

            val rawStream = context.contentResolver.openInputStream(sourceUri)
                ?: return@withContext Result.failure(
                    IllegalStateException("No se pudo abrir el archivo seleccionado")
                )

            BufferedInputStream(rawStream).use { buffered ->
                buffered.mark(8)
                val header = ByteArray(4)
                val readHeader = buffered.read(header)
                buffered.reset()

                val isZip = readHeader >= 2 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte()
                if (isZip) {
                    ZipInputStream(buffered).use { zis ->
                        var entry = zis.nextEntry
                        while (entry != null) {
                            if (!entry.isDirectory) {
                                val normalized = entry.name.replace('\\', '/').trimStart('/')
                                if (!normalized.contains("..")) {
                                    if (normalized == MANIFEST_ENTRY) {
                                        manifestText = readBoundedUtf8(zis, MAX_MANIFEST_BYTES)
                                    } else if (normalized.startsWith("media/")) {
                                        val safeName = File(normalized).name
                                            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                                        if (safeName.isNotBlank()) {
                                            val outFile = File(tempDir, safeName)
                                            copyBoundedToFile(zis, outFile, MAX_MEDIA_BYTES)
                                            mediaFilesByEntry[normalized] = outFile
                                        }
                                    }
                                }
                            }
                            zis.closeEntry()
                            entry = zis.nextEntry
                        }
                    }
                } else {
                    manifestText = readBoundedUtf8(buffered, MAX_MANIFEST_BYTES)
                }
            }

            val rawJson = manifestText?.takeIf { it.isNotBlank() }
                ?: return@withContext Result.failure(
                    IllegalArgumentException("El archivo seleccionado no es un personaje válido de YumeChat")
                )

            val root = runCatching { JSONObject(rawJson) }.getOrNull()
                ?: return@withContext Result.failure(
                    IllegalArgumentException("No se pudo leer el contenido del archivo")
                )

            if (root.optString("format") != BUNDLE_FORMAT) {
                return@withContext Result.failure(
                    IllegalArgumentException("Formato de archivo incompatible")
                )
            }

            val profileObj = root.optJSONObject("profile")
                ?: return@withContext Result.failure(
                    IllegalArgumentException("El archivo no contiene datos del personaje")
                )

            val personaId = profileObj.optString("id").trim()
                .takeIf { it.isNotBlank() }
                ?: return@withContext Result.failure(
                    IllegalArgumentException("El personaje exportado no tiene identificador válido")
                )
            val personaName = profileObj.optString("name").trim().ifBlank { "Personaje IA" }

            fun resolveImportedMedia(
                entryName: String,
                externalUrl: String,
                targetSubDir: String,
                prefix: String,
                defaultExt: String
            ): String? {
                if (entryName.isNotBlank()) {
                    val tempFile = mediaFilesByEntry[entryName]
                    if (tempFile != null && tempFile.exists() && tempFile.length() > 0L) {
                        val destDir = File(context.filesDir, targetSubDir).apply { mkdirs() }
                        val ext = tempFile.extension.takeIf { it.isNotBlank() } ?: defaultExt
                        val dest = File(destDir, "${prefix}_${UUID.randomUUID()}.$ext")
                        tempFile.copyTo(dest, overwrite = true)
                        return dest.absolutePath
                    }
                }
                return externalUrl.trim().takeIf { it.isNotBlank() }
            }

            val now = System.currentTimeMillis()
            val importedAvatarPath = resolveImportedMedia(
                entryName = profileObj.optString("avatarMediaEntry"),
                externalUrl = profileObj.optString("avatarExternalUrl"),
                targetSubDir = AvatarStorage.SYNC_DIR_AVATARS,
                prefix = "avatar_imp_${sanitizeFilePart(personaId)}",
                defaultExt = "jpg"
            )

            val existingProfile = chatDao.getAiProfile(personaId)
            val rawAffection = profileObj.optInt("affection", 20)
                .coerceIn(0, RelationshipStatsSnapshot.MAX_AFFECTION)
            val rawDisgust = profileObj.optInt("disgust", 0)
                .coerceIn(0, RelationshipStatsSnapshot.MAX_DISGUST)
            val rawProgress = RelationshipStatsLogic.clampProgress(
                rawProgress = profileObj.optInt("relationshipProgress", 10),
                affection = rawAffection
            )

            val rawAvatarType = profileObj.optString("avatarType", AvatarPreset.ORB)
                .ifBlank { AvatarPreset.ORB }
            val resolvedAvatarPath = importedAvatarPath ?: existingProfile?.avatarPath
            val resolvedAvatarType = if (!resolvedAvatarPath.isNullOrBlank()) {
                AvatarPreset.PHOTO
            } else if (rawAvatarType == AvatarPreset.PHOTO) {
                AvatarPreset.ORB
            } else {
                rawAvatarType
            }

            val importedProfile = AiProfileEntity(
                id = personaId,
                name = personaName,
                nickname = profileObj.optString("nickname", ""),
                tagline = profileObj.optString("tagline", ""),
                appearance = profileObj.optString("appearance", ""),
                personality = profileObj.optString("personality", ""),
                behaviorInstructions = profileObj.optString("behaviorInstructions", ""),
                responseStyle = profileObj.optString("responseStyle", ResponseStyle.BALANCED)
                    .ifBlank { ResponseStyle.BALANCED },
                avatarType = resolvedAvatarType,
                avatarPath = resolvedAvatarPath,
                openingPrompt = profileObj.optString("openingPrompt", ""),
                voiceMode = profileObj.optString("voiceMode", VoiceConfigMode.BANK)
                    .ifBlank { VoiceConfigMode.BANK },
                voicePresetId = profileObj.optString("voicePresetId", "sweet_soft")
                    .ifBlank { "sweet_soft" },
                voicePrompt = profileObj.optString("voicePrompt", ""),
                relationshipStage = profileObj.optString("relationshipStage", RelationshipStage.ACQUAINTANCES)
                    .ifBlank { RelationshipStage.ACQUAINTANCES },
                affection = rawAffection,
                disgust = rawDisgust,
                relationshipProgress = rawProgress,
                botUserPerception = profileObj.optString("botUserPerception", ""),
                isNsfwAllowed = profileObj.optBoolean("isNsfwAllowed", false),
                isBuiltIn = profileObj.optBoolean("isBuiltIn", false),
                updatedAt = maxOf(
                    profileObj.optLong("updatedAt", now),
                    existingProfile?.updatedAt ?: 0L,
                    now
                )
            )

            // Pre-decode companion & message media before DB transaction
            val compObj = root.optJSONObject("virtualHomeCompanion")
            val decodedCompanion = compObj?.let { obj ->
                val fullBody = resolveImportedMedia(
                    entryName = obj.optString("fullBodyMediaEntry"),
                    externalUrl = "",
                    targetSubDir = AvatarStorage.SYNC_DIR_VIRTUAL_HOME,
                    prefix = "vh_full_${sanitizeFilePart(personaId)}",
                    defaultExt = "jpg"
                )
                val sprite = resolveImportedMedia(
                    entryName = obj.optString("spriteMediaEntry"),
                    externalUrl = "",
                    targetSubDir = AvatarStorage.SYNC_DIR_VIRTUAL_HOME,
                    prefix = "vh_sprite_${sanitizeFilePart(personaId)}",
                    defaultExt = "png"
                )
                val baby = resolveImportedMedia(
                    entryName = obj.optString("babySpriteMediaEntry"),
                    externalUrl = "",
                    targetSubDir = AvatarStorage.SYNC_DIR_VIRTUAL_HOME,
                    prefix = "vh_baby_${sanitizeFilePart(personaId)}",
                    defaultExt = "png"
                )
                VirtualHomeCompanionEntity(
                    personaId = personaId,
                    aiFullBodyPhotoPath = fullBody,
                    aiSpritePath = sprite,
                    aiSpriteDnaJson = obj.optString("aiSpriteDnaJson", ""),
                    spriteStyleId = obj.optString("spriteStyleId", "chibi_cozy").ifBlank { "chibi_cozy" },
                    userPosX = obj.optDouble("userPosX", 0.28).toFloat().coerceIn(0f, 1f),
                    userPosY = obj.optDouble("userPosY", 0.68).toFloat().coerceIn(0f, 1f),
                    aiPosX = obj.optDouble("aiPosX", 0.68).toFloat().coerceIn(0f, 1f),
                    aiPosY = obj.optDouble("aiPosY", 0.58).toFloat().coerceIn(0f, 1f),
                    hasBaby = obj.optBoolean("hasBaby", false),
                    babyName = obj.optString("babyName", ""),
                    babySpritePath = baby,
                    babyDnaJson = obj.optString("babyDnaJson", ""),
                    babyTraitsSummary = obj.optString("babyTraitsSummary", ""),
                    babyArrivedAt = obj.optLong("babyArrivedAt", 0L),
                    totalInteractions = obj.optInt("totalInteractions", 0),
                    updatedAt = maxOf(obj.optLong("updatedAt", now), now)
                )
            }

            data class PreparedConvImport(
                val conv: ConversationEntity,
                val messages: List<MessageEntity>
            )

            val convArray = root.optJSONArray("conversations") ?: JSONArray()
            val preparedConvs = mutableListOf<PreparedConvImport>()
            for (i in 0 until convArray.length()) {
                val cObj = convArray.optJSONObject(i) ?: continue
                val convCreatedAt = cObj.optLong("createdAt", now)
                val convUpdatedAt = cObj.optLong("updatedAt", convCreatedAt)
                val isOfflineOnly = cObj.optBoolean("isOfflineOnly", false)
                val isVisualNovel = cObj.optBoolean("isVisualNovel", false)
                val convTitle = cObj.optString("title").ifBlank { importedProfile.displayName() }
                val convPersonaName = cObj.optString("personaName").ifBlank { importedProfile.displayName() }
                val convTagline = cObj.optString("personaTagline", importedProfile.tagline)
                val convPreview = cObj.optString("lastMessagePreview", "")

                val msgsArray = cObj.optJSONArray("messages") ?: JSONArray()
                val preparedMsgs = mutableListOf<MessageEntity>()
                for (mIdx in 0 until msgsArray.length()) {
                    val mObj = msgsArray.optJSONObject(mIdx) ?: continue
                    val role = mObj.optString("role").let {
                        if (it == MessageRole.USER || it == MessageRole.ASSISTANT || it == MessageRole.ERROR) {
                            it
                        } else {
                            MessageRole.ASSISTANT
                        }
                    }
                    val imgPath = resolveImportedMedia(
                        entryName = mObj.optString("imageMediaEntry"),
                        externalUrl = mObj.optString("imageExternalUrl"),
                        targetSubDir = AvatarStorage.SYNC_DIR_CHAT_IMAGES,
                        prefix = "chat_img_imp_${i}_$mIdx",
                        defaultExt = "jpg"
                    )
                    val audPath = resolveImportedMedia(
                        entryName = mObj.optString("audioMediaEntry"),
                        externalUrl = "",
                        targetSubDir = AvatarStorage.SYNC_DIR_CHAT_AUDIO,
                        prefix = "chat_aud_imp_${i}_$mIdx",
                        defaultExt = "m4a"
                    )
                    preparedMsgs.add(
                        MessageEntity(
                            id = 0L,
                            conversationId = 0L,
                            role = role,
                            content = mObj.optString("content", ""),
                            timestamp = mObj.optLong("timestamp", now),
                            modelUsed = mObj.optString("modelUsed", ""),
                            isEdited = mObj.optBoolean("isEdited", false),
                            senderPersonaId = mObj.optString("senderPersonaId").takeIf { it.isNotBlank() },
                            statAffectionDelta = mObj.optInt("statAffectionDelta", 0),
                            statDisgustDelta = mObj.optInt("statDisgustDelta", 0),
                            statProgressDelta = mObj.optInt("statProgressDelta", 0),
                            hasStatDelta = mObj.optBoolean("hasStatDelta", false),
                            imagePath = imgPath,
                            audioPath = audPath,
                            audioDurationMs = mObj.optLong("audioDurationMs", 0L).coerceAtLeast(0L),
                            audioWaveform = mObj.optString("audioWaveform", ""),
                            choicesJson = mObj.optString("choicesJson", "[]").ifBlank { "[]" },
                            sceneMood = mObj.optString("sceneMood", ""),
                            sceneLocation = mObj.optString("sceneLocation", "")
                        )
                    )
                }

                preparedConvs.add(
                    PreparedConvImport(
                        conv = ConversationEntity(
                            id = 0L,
                            title = convTitle,
                            personaId = personaId,
                            personaName = convPersonaName,
                            personaTagline = convTagline,
                            lastMessagePreview = convPreview,
                            updatedAt = convUpdatedAt,
                            createdAt = convCreatedAt,
                            isGroup = false,
                            participantIds = "",
                            isOfflineOnly = isOfflineOnly,
                            isVisualNovel = isVisualNovel
                        ),
                        messages = preparedMsgs
                    )
                )
            }

            if (importedProfile.isBuiltIn || DefaultAiProfiles.defaults.any { it.id == personaId }) {
                configStore.unmarkBuiltInPersonaDeleted(personaId)
            }

            var importedConvCount = 0
            var importedMsgCount = 0
            var importedEventCount = 0
            var importedDiaryCount = 0
            var importedMacroCount = 0
            val affectedConvIds = mutableListOf<Long>()

            database.withTransaction {
                chatDao.insertAiProfile(importedProfile)

                val existingConvs = chatDao.getAllConversationsOnce()
                    .filter { !it.isGroup && it.personaId == personaId }
                    .toMutableList()

                for (item in preparedConvs) {
                    val matchedExisting = existingConvs.firstOrNull { local ->
                        local.isVisualNovel == item.conv.isVisualNovel &&
                            local.isOfflineOnly == item.conv.isOfflineOnly &&
                            local.createdAt == item.conv.createdAt
                    } ?: run {
                        // Also reuse an empty starter single conversation with no user turns if one exists
                        val candidate = existingConvs.firstOrNull { local ->
                            local.isVisualNovel == item.conv.isVisualNovel &&
                                local.isOfflineOnly == item.conv.isOfflineOnly
                        }
                        if (candidate != null) {
                            val localMsgs = chatDao.getMessagesOnce(candidate.id)
                            if (localMsgs.none { it.role == MessageRole.USER }) candidate else null
                        } else {
                            null
                        }
                    }

                    val targetConvId = if (matchedExisting != null) {
                        val updatedConv = matchedExisting.copy(
                            title = if (item.conv.updatedAt >= matchedExisting.updatedAt ||
                                matchedExisting.title == matchedExisting.personaName
                            ) {
                                item.conv.title
                            } else {
                                matchedExisting.title
                            },
                            personaName = importedProfile.displayName(),
                            personaTagline = importedProfile.tagline,
                            lastMessagePreview = if (item.conv.updatedAt >= matchedExisting.updatedAt) {
                                item.conv.lastMessagePreview
                            } else {
                                matchedExisting.lastMessagePreview
                            },
                            updatedAt = maxOf(matchedExisting.updatedAt, item.conv.updatedAt),
                            createdAt = if (item.conv.createdAt > 0L) item.conv.createdAt else matchedExisting.createdAt
                        )
                        chatDao.updateConversation(updatedConv)
                        matchedExisting.id
                    } else {
                        val newId = chatDao.insertConversation(item.conv.copy(id = 0L))
                        existingConvs.add(item.conv.copy(id = newId))
                        importedConvCount++
                        newId
                    }

                    affectedConvIds.add(targetConvId)
                    val existingMsgs = chatDao.getMessagesOnce(targetConvId)
                    val toInsert = mutableListOf<MessageEntity>()
                    item.messages.forEach { msg ->
                        val duplicate = existingMsgs.any { local ->
                            local.timestamp == msg.timestamp &&
                                local.role == msg.role &&
                                local.senderPersonaId.orEmpty() == msg.senderPersonaId.orEmpty() &&
                                local.content == msg.content
                        }
                        if (!duplicate) {
                            toInsert.add(msg.copy(id = 0L, conversationId = targetConvId))
                        }
                    }
                    if (toInsert.isNotEmpty()) {
                        chatDao.insertMessages(toInsert)
                        importedMsgCount += toInsert.size
                        if (matchedExisting != null) {
                            importedConvCount++
                        }
                    }

                    // Ensure conversation header accurately reflects latest message
                    val latestConv = chatDao.getConversation(targetConvId)
                    val allConvMsgs = chatDao.getMessagesOnce(targetConvId)
                    val latestMsg = allConvMsgs.maxByOrNull { it.timestamp }
                    if (latestConv != null && latestMsg != null) {
                        val rawSnippet = latestMsg.content.trim().replace('\n', ' ')
                        val baseSnippet = when {
                            rawSnippet.isNotBlank() -> rawSnippet.take(160)
                            !latestMsg.audioPath.isNullOrBlank() -> "🎤 Mensaje de voz"
                            !latestMsg.imagePath.isNullOrBlank() -> "📷 Imagen"
                            else -> ""
                        }
                        val prefix = if (latestMsg.role == MessageRole.USER) "Tú: " else ""
                        val preview = (prefix + baseSnippet).take(200)
                        chatDao.updateConversation(
                            latestConv.copy(
                                lastMessagePreview = preview.ifBlank { latestConv.lastMessagePreview },
                                updatedAt = maxOf(latestConv.updatedAt, latestMsg.timestamp)
                            )
                        )
                    }
                }

                // Merge calendar events
                val eventsArray = root.optJSONArray("calendarEvents") ?: JSONArray()
                val existingEvents = chatDao.getCalendarEventsForPersonaOnce(personaId).toMutableList()
                for (i in 0 until eventsArray.length()) {
                    val eObj = eventsArray.optJSONObject(i) ?: continue
                    val dateKey = eObj.optString("dateKey").trim()
                    val title = eObj.optString("title").trim()
                    if (dateKey.isBlank() || title.isBlank()) continue
                    val description = eObj.optString("description", "")
                    val authorType = eObj.optString("authorType", CalendarEventAuthor.SHARED)
                        .ifBlank { CalendarEventAuthor.SHARED }
                    val moodTag = eObj.optString("moodTag", "")
                    val createdAt = eObj.optLong("createdAt", now)

                    val duplicate = existingEvents.any { local ->
                        local.dateKey == dateKey &&
                            local.title.trim() == title &&
                            local.createdAt == createdAt &&
                            local.authorType == authorType
                    }
                    if (!duplicate) {
                        val entity = CalendarEventEntity(
                            id = 0L,
                            personaId = personaId,
                            dateKey = dateKey,
                            title = title,
                            description = description,
                            authorType = authorType,
                            moodTag = moodTag,
                            createdAt = createdAt
                        )
                        val insertedId = chatDao.insertCalendarEvent(entity)
                        existingEvents.add(entity.copy(id = insertedId))
                        importedEventCount++
                    }
                }

                // Merge AI diary pages (respecting unique index on personaId + dateKey)
                val diaryArray = root.optJSONArray("diaryPages") ?: JSONArray()
                for (i in 0 until diaryArray.length()) {
                    val dObj = diaryArray.optJSONObject(i) ?: continue
                    val dateKey = dObj.optString("dateKey").trim()
                    if (dateKey.isBlank()) continue
                    val incomingUpdatedAt = dObj.optLong("updatedAt", now)
                    val incomingRev = dObj.optInt("revisionCount", 1)
                    val incomingContent = dObj.optString("content", "")
                    val existingPage = chatDao.getAiDiaryPageByDateOnce(personaId, dateKey)
                    if (existingPage == null) {
                        chatDao.insertAiDiaryPage(
                            AiDiaryPageEntity(
                                id = 0L,
                                personaId = personaId,
                                dateKey = dateKey,
                                pageNumber = dObj.optInt("pageNumber", 1),
                                isOriginPage = dObj.optBoolean("isOriginPage", false),
                                title = dObj.optString("title", ""),
                                content = incomingContent,
                                moodTag = dObj.optString("moodTag", ""),
                                revisionCount = incomingRev,
                                lastSyncedMsgTimestamp = dObj.optLong("lastSyncedMsgTimestamp", 0L),
                                createdAt = dObj.optLong("createdAt", now),
                                updatedAt = maxOf(incomingUpdatedAt, now)
                            )
                        )
                        importedDiaryCount++
                    } else if (incomingRev > existingPage.revisionCount ||
                        (incomingRev == existingPage.revisionCount && incomingUpdatedAt >= existingPage.updatedAt) ||
                        (existingPage.revisionCount == 0 && incomingContent.isNotBlank())
                    ) {
                        chatDao.updateAiDiaryPage(
                            existingPage.copy(
                                pageNumber = dObj.optInt("pageNumber", existingPage.pageNumber),
                                isOriginPage = dObj.optBoolean("isOriginPage", existingPage.isOriginPage),
                                title = dObj.optString("title", existingPage.title),
                                content = incomingContent,
                                moodTag = dObj.optString("moodTag", existingPage.moodTag),
                                revisionCount = maxOf(incomingRev, existingPage.revisionCount),
                                lastSyncedMsgTimestamp = maxOf(
                                    dObj.optLong("lastSyncedMsgTimestamp", 0L),
                                    existingPage.lastSyncedMsgTimestamp
                                ),
                                updatedAt = maxOf(incomingUpdatedAt, existingPage.updatedAt, now)
                            )
                        )
                        importedDiaryCount++
                    }
                }

                // Merge Virtual Home companion
                if (decodedCompanion != null) {
                    val existingComp = chatDao.getVirtualHomeCompanionOnce(personaId)
                    val finalComp = decodedCompanion.copy(
                        aiFullBodyPhotoPath = decodedCompanion.aiFullBodyPhotoPath
                            ?: existingComp?.aiFullBodyPhotoPath,
                        aiSpritePath = decodedCompanion.aiSpritePath
                            ?: existingComp?.aiSpritePath,
                        babySpritePath = decodedCompanion.babySpritePath
                            ?: existingComp?.babySpritePath,
                        totalInteractions = maxOf(
                            decodedCompanion.totalInteractions,
                            existingComp?.totalInteractions ?: 0
                        ),
                        updatedAt = maxOf(
                            decodedCompanion.updatedAt,
                            existingComp?.updatedAt ?: 0L,
                            now
                        )
                    )
                    chatDao.upsertVirtualHomeCompanion(finalComp)
                }

                // Merge persona-specific macros
                val macrosArray = root.optJSONArray("macros") ?: JSONArray()
                val existingMacros = chatDao.getAllMacrosOnce()
                    .filter { !it.isGlobal && it.personaId == personaId }
                    .toMutableList()
                for (i in 0 until macrosArray.length()) {
                    val mObj = macrosArray.optJSONObject(i) ?: continue
                    val title = mObj.optString("title").trim()
                    if (title.isBlank()) continue
                    val targetPackage = mObj.optString("targetPackage", "")
                    val createdAt = mObj.optLong("createdAt", now)
                    val duplicate = existingMacros.any { local ->
                        local.title == title &&
                            local.targetPackage == targetPackage &&
                            local.createdAt == createdAt
                    }
                    if (!duplicate) {
                        val macro = AiMacroEntity(
                            id = 0L,
                            personaId = personaId,
                            title = title,
                            triggerType = mObj.optString("triggerType", MacroTriggerType.APP_OPENED)
                                .ifBlank { MacroTriggerType.APP_OPENED },
                            targetPackage = targetPackage,
                            targetAppName = mObj.optString("targetAppName", ""),
                            triggerContext = mObj.optString("triggerContext", ""),
                            cooldownMinutes = mObj.optInt("cooldownMinutes", 5),
                            isEnabled = mObj.optBoolean("isEnabled", true),
                            lastTriggeredAt = mObj.optLong("lastTriggeredAt", 0L),
                            createdAt = createdAt,
                            isGlobal = false,
                            category = mObj.optString("category", MacroCategory.GENERAL)
                                .ifBlank { MacroCategory.GENERAL },
                            assignedPersonaIds = "",
                            allowReply = mObj.optBoolean("allowReply", true),
                            maxReplyTurns = mObj.optInt("maxReplyTurns", 1)
                        )
                        val insertedId = chatDao.insertMacro(macro)
                        existingMacros.add(macro.copy(id = insertedId))
                        importedMacroCount++
                    }
                }
            }

            // Sync affection achievements unlocked by imported stats
            val earnedIds = ProfileAchievements.evaluateEarnedIds(
                RelationshipStatsLogic.snapshotFromProfile(importedProfile)
            )
            if (earnedIds.isNotEmpty()) {
                configStore.unlockAchievements(earnedIds)
            }

            Result.success(
                AiImportResult(
                    profile = importedProfile,
                    conversationCount = importedConvCount,
                    messageCount = importedMsgCount,
                    calendarEventCount = importedEventCount,
                    diaryPageCount = importedDiaryCount,
                    macroCount = importedMacroCount,
                    restoredVirtualHome = decodedCompanion != null,
                    affectedConversationIds = affectedConvIds.distinct()
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { tempDir.deleteRecursively() }
        }
    }

    private fun isReadableLocalMedia(context: Context, source: String): Boolean {
        return if (source.startsWith("content://", ignoreCase = true) ||
            source.startsWith("file://", ignoreCase = true)
        ) {
            runCatching {
                context.contentResolver.openAssetFileDescriptor(Uri.parse(source), "r")?.use { true }
                    ?: false
            }.getOrDefault(false)
        } else {
            val file = File(source)
            file.exists() && file.isFile && file.length() > 0L
        }
    }

    private fun openLocalMediaStream(context: Context, source: String): InputStream? {
        return if (source.startsWith("content://", ignoreCase = true) ||
            source.startsWith("file://", ignoreCase = true)
        ) {
            runCatching { context.contentResolver.openInputStream(Uri.parse(source)) }.getOrNull()
        } else {
            val file = File(source)
            if (file.exists() && file.isFile) runCatching { file.inputStream() }.getOrNull() else null
        }
    }

    private fun readBoundedUtf8(input: InputStream, maxBytes: Int): String {
        val baos = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                throw IllegalArgumentException("El archivo excede el tamaño permitido")
            }
            baos.write(buf, 0, read)
        }
        return baos.toString(Charsets.UTF_8.name())
    }

    private fun copyBoundedToFile(input: InputStream, dest: File, maxBytes: Long) {
        var total = 0L
        val buf = ByteArray(8192)
        dest.outputStream().use { out ->
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                total += read
                if (total > maxBytes) {
                    throw IllegalArgumentException("Archivo multimedia demasiado grande")
                }
                out.write(buf, 0, read)
            }
        }
    }

    private fun sanitizeFilePart(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24).ifBlank { "ai" }
}
