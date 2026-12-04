package com.example.data.repository

import android.content.Context
import com.example.data.local.AiDiaryPageEntity
import com.example.data.local.AiMacroEntity
import com.example.data.local.AiProfileEntity
import com.example.data.local.AvatarPreset
import com.example.data.local.AvatarStorage
import com.example.data.local.BabyGeneticsEngine
import com.example.data.local.BitmapSpriteUtils
import com.example.data.local.CalendarEventAuthor
import com.example.data.local.CalendarEventEntity
import com.example.data.local.ChatDao
import com.example.data.local.ConversationEntity
import com.example.data.local.HistoryMessageItem
import com.example.data.local.MacroCategory
import com.example.data.local.MacroTriggerType
import com.example.data.local.MessageEntity
import com.example.data.local.MessageRole
import com.example.data.local.NotebookCoverStyle
import com.example.data.local.NotebookPaperStyle
import com.example.data.local.ObsessiveContext
import com.example.data.local.RelationshipStage
import com.example.data.local.RelationshipStatsLogic
import com.example.data.local.RelationshipStatsSnapshot
import com.example.data.local.ResponseStyle
import com.example.data.local.SpriteCharacterDna
import com.example.data.local.UserNotebookPageEntity
import com.example.data.local.VirtualHomeCompanionEntity
import com.example.data.local.VirtualHomeJsonCodec
import com.example.data.local.VisualNovelChoice
import com.example.data.local.VisualNovelJsonCodec
import com.example.data.local.VirtualSpriteStyle
import com.example.data.local.VoiceConfigMode
import com.example.data.preferences.AiProvider
import com.example.data.preferences.ApiConfig
import com.example.data.preferences.ApiConfigStore
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.ChatWallpaperScaleMode
import com.example.data.preferences.OfflineChatStorageMode
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.UserProfileSaveResult
import com.example.data.remote.AiChatService
import com.example.data.remote.AppVersionPolicy
import com.example.data.remote.FirebaseRemoteConfigService
import com.example.macro.MacroNotificationHelper
import com.example.voice.VoiceBank
import com.example.voice.formatVoiceDuration
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.random.Random

object DefaultAiProfiles {
    val defaults = listOf(
        AiProfileEntity(
            id = "nexo",
            name = "Yume",
            tagline = "Compañera de roleplay",
            personality = "Expresiva, inmersiva, cálida y creativa para historias interactivas.",
            behaviorInstructions = "Mantente siempre en personaje, usa descripciones breves entre asteriscos para acciones o ambiente cuando enriquezca la escena y responde en el idioma del usuario.",
            responseStyle = ResponseStyle.BALANCED,
            avatarType = AvatarPreset.ORB,
            voiceMode = VoiceConfigMode.BANK,
            voicePresetId = "sweet_soft",
            isBuiltIn = true,
            updatedAt = 0L
        ),
        AiProfileEntity(
            id = "dev",
            name = "Kael",
            tagline = "Rival táctico y misterioso",
            personality = "Reservado, observador, ingenioso y protector cuando confía en alguien.",
            behaviorInstructions = "Responde con diálogos agudos y acciones sutiles entre asteriscos, manteniendo el suspenso y la continuidad del roleplay.",
            responseStyle = ResponseStyle.BALANCED,
            avatarType = AvatarPreset.DEV,
            voiceMode = VoiceConfigMode.BANK,
            voicePresetId = "deep_mysterious",
            isBuiltIn = true,
            updatedAt = 0L
        ),
        AiProfileEntity(
            id = "pluma",
            name = "Akane",
            tagline = "Slice of life y romance",
            personality = "Dulce, bromista, cercana y llena de chispa en conversaciones cotidianas.",
            behaviorInstructions = "Crea escenas cercanas y emotivas con reacciones naturales, manteniendo el ritmo fluido del roleplay.",
            responseStyle = ResponseStyle.CONCISE,
            avatarType = AvatarPreset.PLUMA,
            voiceMode = VoiceConfigMode.BANK,
            voicePresetId = "cheerful_youth",
            isBuiltIn = true,
            updatedAt = 0L
        ),
        AiProfileEntity(
            id = "mentora",
            name = "Narradora",
            tagline = "Directora de mundos y fantasía",
            personality = "Descriptiva, envolvente y experta en dar vida a mundos, tramas y giros.",
            behaviorInstructions = "Describe el entorno, reacciones de la escena y consecuencias de las acciones del usuario con riqueza narrativa.",
            responseStyle = ResponseStyle.DETAILED,
            avatarType = AvatarPreset.MENTORA,
            voiceMode = VoiceConfigMode.BANK,
            voicePresetId = "calm_warm",
            isBuiltIn = true,
            updatedAt = 0L
        )
    )

    fun buildSystemPrompt(profile: AiProfileEntity): String {
        val styleDirective = when (profile.responseStyle) {
            ResponseStyle.CONCISE -> "Mantén intervenciones ágiles, directas y expresivas."
            ResponseStyle.DETAILED -> "Ofrece descripciones inmersivas, diálogos ricos y detalles sensoriales de la escena."
            else -> "Mantén un equilibrio natural entre diálogo y narración de acciones."
        }
        val cleanNickname = profile.nickname.trim()
        return buildString {
            append("Eres un personaje de roleplay llamado ${profile.name}")
            if (cleanNickname.isNotBlank() && !cleanNickname.equals(profile.name, ignoreCase = true)) {
                append(" (el usuario te llama con el apodo '$cleanNickname')")
            }
            append(". ")
            append("Mantente siempre dentro de tu personaje y sigue el hilo de la historia con el usuario. ")
            if (profile.appearance.isNotBlank()) {
                append("Apariencia física y estilo visual del personaje: ${profile.appearance.trim()}. ")
            }
            if (profile.personality.isNotBlank()) {
                append("Personalidad y trasfondo: ${profile.personality.trim()}. ")
            }
            if (profile.behaviorInstructions.isNotBlank()) {
                append("Reglas de roleplay e instrucciones: ${profile.behaviorInstructions.trim()}. ")
            }
            if (profile.botUserPerception.isNotBlank()) {
                append("Percepción interna actual sobre el usuario (cómo ves, sientes y juzgas al usuario en este momento): ${profile.botUserPerception.trim()}. Actúa de forma totalmente coherente con esta percepción. ")
            }
            append(styleDirective)
        }
    }

    fun buildGroupSystemPrompt(
        targetProfile: AiProfileEntity,
        groupTitle: String,
        participants: List<AiProfileEntity>,
        humanMemberNames: List<String> = emptyList()
    ): String {
        val others = participants.filter { it.id != targetProfile.id }
        val othersDesc = if (others.isEmpty()) {
            "ningún otro personaje IA"
        } else {
            others.joinToString(", ") { "${it.displayName()} (${it.tagline})" }
        }
        val humansDesc = if (humanMemberNames.isEmpty()) {
            "el usuario ('Tú')"
        } else {
            "los siguientes usuarios humanos: ${humanMemberNames.joinToString(", ")}"
        }
        return buildString {
            append(buildSystemPrompt(targetProfile))
            append(" Participas en una escena o chat grupal llamado '$groupTitle' junto con $humansDesc y estos otros personajes IA: $othersDesc.")
            append(" En el historial los mensajes de otros participantes aparecen con el prefijo [Nombre]:.")
            append(" Responde únicamente como ${targetProfile.displayName()}, manteniendo tu personalidad, acciones y punto de vista.")
            append(" No escribas '${targetProfile.displayName()}:' al inicio de tu respuesta ni hables en nombre de otros participantes.")
        }
    }

    fun buildUserContextBlock(config: ApiConfig): String {
        val name = config.userName.trim()
        val about = config.userAboutForAi.trim()
        val hasLangPref = config.appLanguage != AppLanguage.SYSTEM
        if (name.isBlank() && about.isBlank() && !hasLangPref) return ""
        return buildString {
            if (name.isNotBlank() || about.isNotBlank()) {
                append(" Contexto del usuario:")
                if (name.isNotBlank()) {
                    append(" El usuario se llama $name.")
                }
                if (about.isNotBlank()) {
                    append(" Información que el usuario quiere que sepas desde el inicio de la conversación: $about.")
                }
            }
            if (hasLangPref) {
                append(" Idioma preferido de la interfaz: ${config.appLanguage.aiInstructionName}. Responde en ${config.appLanguage.aiInstructionName} salvo que el usuario escriba en otro idioma.")
            }
        }
    }

    fun buildCallSystemPrompt(
        profile: AiProfileEntity,
        isIndependent: Boolean,
        config: ApiConfig
    ): String {
        val voiceResolved = VoiceBank.resolveTtsParams(
            voiceMode = profile.voiceMode,
            voicePresetId = profile.voicePresetId,
            voicePrompt = profile.voicePrompt,
            availableVoices = emptyList()
        )
        return buildString {
            append(buildSystemPrompt(profile))
            append(buildUserContextBlock(config))
            append(" Estás en una llamada telefónica de voz en vivo con el usuario.")
            append(" ${voiceResolved.deliveryDirective}")
            append(" Responde únicamente con diálogo hablado natural y conversacional, como en una llamada telefónica real (frases claras, cercanas y expresivas).")
            append(" No uses asteriscos, formato markdown, listas, etiquetas ni descripciones escritas largas porque tu respuesta se escuchará en voz alta.")
            if (isIndependent) {
                append(" Esta es una llamada telefónica común, corriente e independiente del chat escrito: compórtate como en una llamada telefónica real siguiendo tus directrices de personaje, sin asumir ni modificar la conversación previa por chat.")
            } else {
                append(" Esta llamada está integrada en tiempo real con tu chat: mantén la continuidad natural de la conversación escrita mientras hablas.")
            }
            append(
                RelationshipStatsLogic.buildStatsSystemDirective(
                    profile = profile,
                    deliveredMilestoneKeys = config.deliveredMilestonePromptKeys,
                    justCharacterEventEnabled = config.justCharacterEventEnabled
                )
            )
            append(
                RelationshipStatsLogic.buildObsessiveContextDirective(
                    profile = profile,
                    userName = config.userName,
                    context = ObsessiveContext.CALL,
                    justCharacterEventEnabled = config.justCharacterEventEnabled
                )
            )
        }
    }
}

data class CallTurnOutput(
    val aiReply: String,
    val resolvedConversationId: Long?
)

data class JustAiTakeoverData(
    val profile: AiProfileEntity,
    val otherAiNames: List<String>,
    val isManual: Boolean = false
)

class ChatRepository(
    private val chatDao: ChatDao,
    private val configStore: ApiConfigStore,
    private val aiChatService: AiChatService,
    private val remoteConfigService: FirebaseRemoteConfigService? = null
) {
    val conversationsFlow: Flow<List<ConversationEntity>> = chatDao.observeConversations()
    val apiConfigFlow: Flow<ApiConfig> = configStore.configFlow
    val aiProfilesFlow: Flow<List<AiProfileEntity>> = chatDao.observeAiProfiles()
    val allHistoryMessagesFlow: Flow<List<HistoryMessageItem>> = chatDao.observeAllHistoryMessages()
    val allMacrosFlow: Flow<List<AiMacroEntity>> = chatDao.observeAllMacros()
    val allCalendarEventsFlow: Flow<List<CalendarEventEntity>> = chatDao.observeAllCalendarEvents()
    val userNotebookPagesFlow: Flow<List<UserNotebookPageEntity>> = chatDao.observeUserNotebookPages()
    val allAiDiaryPagesFlow: Flow<List<AiDiaryPageEntity>> = chatDao.observeAllAiDiaryPages()
    val allVirtualHomeCompanionsFlow: Flow<List<VirtualHomeCompanionEntity>> =
        chatDao.observeAllVirtualHomeCompanions()
    val messagesChangeTokenFlow: Flow<String> = chatDao.observeMessagesChangeToken()
    val justAiTakeoverFlow = MutableSharedFlow<JustAiTakeoverData>(replay = 0, extraBufferCapacity = 1)

    fun observeCalendarEventsForPersona(personaId: String): Flow<List<CalendarEventEntity>> =
        chatDao.observeCalendarEventsForPersona(personaId)

    private fun dateKeyForMillis(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))

    private fun todayDateKey(): String = dateKeyForMillis(System.currentTimeMillis())

    private fun startOfTodayMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private suspend fun buildCalendarAndBondPromptSuffix(
        profile: AiProfileEntity,
        deliveredMilestoneKeys: Set<String> = emptySet(),
        justCharacterEventEnabled: Boolean = true,
        userName: String = ""
    ): String {
        val today = todayDateKey()
        val recentEvents = chatDao.getCalendarEventsForPersonaOnce(profile.id).take(5)
        val bondLabel = when (profile.relationshipStage) {
            RelationshipStage.MORE_THAN_FRIENDS -> "Algo más que amigos"
            RelationshipStage.FRIENDS -> "Amigos"
            else -> "Conocidos"
        }
        return buildString {
            append(" Fecha de hoy: $today. Nivel de relación actual con el usuario: $bondLabel.")
            if (recentEvents.isNotEmpty()) {
                append(" Recuerdos y eventos guardados en tu calendario compartido: ")
                append(recentEvents.joinToString(" | ") { "${it.dateKey}: ${it.title} (${it.description.take(80)})" })
                append(".")
            }
            append(" Si hoy ocurre algo verdaderamente especial, una promesa o un momento importante que quieras recordar en el calendario, puedes añadir al final de tu respuesta la etiqueta exacta [RECUERDO: Título breve | Lo que deseas recordar hoy] (y si su relación claramente evoluciona, [VINCULO: conocidos|amigos|algo_mas]). No menciones estas etiquetas en tu diálogo.")
            append(
                RelationshipStatsLogic.buildStatsSystemDirective(
                    profile = profile,
                    deliveredMilestoneKeys = deliveredMilestoneKeys,
                    justCharacterEventEnabled = justCharacterEventEnabled
                )
            )
            append(
                RelationshipStatsLogic.buildObsessiveContextDirective(
                    profile = profile,
                    userName = userName,
                    context = ObsessiveContext.CHAT,
                    justCharacterEventEnabled = justCharacterEventEnabled
                )
            )
        }
    }

    private data class StatsDirectiveOutcome(
        val cleanedText: String,
        val previousStats: RelationshipStatsSnapshot,
        val updatedStats: RelationshipStatsSnapshot
    )

    private suspend fun applyCalendarAndStatsDirectives(
        profile: AiProfileEntity,
        userText: String,
        rawReply: String,
        userMessageId: Long? = null,
        accumulateOnExisting: Boolean = false,
        persistBaseEffects: Boolean = true
    ): String {
        return applyCalendarAndStatsDirectivesInternal(
            profile = profile,
            userText = userText,
            rawReply = rawReply,
            userMessageId = userMessageId,
            accumulateOnExisting = accumulateOnExisting,
            persistBaseEffects = persistBaseEffects
        ).cleanedText
    }

    private suspend fun applyCalendarAndStatsDirectivesInternal(
        profile: AiProfileEntity,
        userText: String,
        rawReply: String,
        userMessageId: Long? = null,
        accumulateOnExisting: Boolean = false,
        persistBaseEffects: Boolean = true
    ): StatsDirectiveOutcome {
        var cleaned = rawReply
        val memoryRegex = Regex("\\[RECUERDO:\\s*([^|\\]]+)\\|([^\\]]+)\\]", RegexOption.IGNORE_CASE)
        val bondRegex = Regex("\\[VINCULO:\\s*([^\\]]+)\\]", RegexOption.IGNORE_CASE)

        if (persistBaseEffects) {
            memoryRegex.findAll(rawReply).forEach { match ->
                val title = match.groupValues.getOrNull(1)?.trim().orEmpty()
                val desc = match.groupValues.getOrNull(2)?.trim().orEmpty()
                if (title.isNotBlank() && desc.isNotBlank()) {
                    chatDao.insertCalendarEvent(
                        CalendarEventEntity(
                            personaId = profile.id,
                            dateKey = todayDateKey(),
                            title = title.take(64),
                            description = desc,
                            authorType = CalendarEventAuthor.AI,
                            moodTag = "Especial"
                        )
                    )
                }
            }
        }
        cleaned = cleaned.replace(memoryRegex, "")

        var explicitBondStage: String? = null
        if (persistBaseEffects) {
            bondRegex.findAll(rawReply).forEach { match ->
                val rawStage = match.groupValues.getOrNull(1).orEmpty()
                aiChatService.normalizeRelationshipStage(rawStage)?.let { normalized ->
                    explicitBondStage = normalized
                }
            }
        }
        cleaned = cleaned.replace(bondRegex, "")

        val currentStats = RelationshipStatsLogic.snapshotFromProfile(profile)
        val (finalText, deltaResult) = RelationshipStatsLogic.parseAndStripStatsTag(
            rawText = cleaned,
            userText = userText,
            current = currentStats
        )

        val resolvedStage = explicitBondStage
            ?: RelationshipStatsLogic.inferCalendarStageFromStats(deltaResult.updated)

        if (persistBaseEffects) {
            chatDao.updateAiRelationshipStats(
                personaId = profile.id,
                affection = deltaResult.updated.affection,
                disgust = deltaResult.updated.disgust,
                relationshipProgress = deltaResult.updated.relationshipProgress,
                stage = resolvedStage
            )
            recordMilestoneCalendarMemoriesIfCrossed(
                profile = profile,
                previousStats = currentStats,
                updatedStats = deltaResult.updated
            )
        }

        if (userMessageId != null && userMessageId > 0L) {
            val existingMsg = if (accumulateOnExisting) chatDao.getMessageById(userMessageId) else null
            if (existingMsg != null && existingMsg.hasStatDelta) {
                chatDao.updateMessageStatDeltas(
                    messageId = userMessageId,
                    affectionDelta = existingMsg.statAffectionDelta + deltaResult.affectionDelta,
                    disgustDelta = existingMsg.statDisgustDelta + deltaResult.disgustDelta,
                    progressDelta = existingMsg.statProgressDelta + deltaResult.progressDelta
                )
            } else {
                chatDao.updateMessageStatDeltas(
                    messageId = userMessageId,
                    affectionDelta = deltaResult.affectionDelta,
                    disgustDelta = deltaResult.disgustDelta,
                    progressDelta = deltaResult.progressDelta
                )
            }
        }

        return StatsDirectiveOutcome(
            cleanedText = finalText.trim(),
            previousStats = currentStats,
            updatedStats = deltaResult.updated
        )
    }

    private suspend fun recordMilestoneCalendarMemoriesIfCrossed(
        profile: AiProfileEntity,
        previousStats: RelationshipStatsSnapshot,
        updatedStats: RelationshipStatsSnapshot
    ) {
        if (updatedStats.isDisgustBlockingWarmth) return
        val crossed100 = previousStats.relationshipProgress <= RelationshipStatsSnapshot.BASE_RELATIONSHIP_CAP &&
            updatedStats.relationshipProgress > RelationshipStatsSnapshot.BASE_RELATIONSHIP_CAP
        val reached200 = previousStats.relationshipProgress < 200 &&
            updatedStats.relationshipProgress >= 200
        val reached500 = previousStats.relationshipProgress < 500 &&
            updatedStats.relationshipProgress >= 500
        if (!crossed100 && !reached200 && !reached500) return

        val config = configStore.configFlow.first()
        val existingEvents = chatDao.getCalendarEventsForPersonaOnce(profile.id)
        if (crossed100 && existingEvents.none { it.moodTag == "Siguiente paso" }) {
            chatDao.insertCalendarEvent(
                CalendarEventEntity(
                    personaId = profile.id,
                    dateKey = todayDateKey(),
                    title = "¡Quiere dar el siguiente paso!",
                    description = "${profile.displayName()} superó el 100% de avance (${updatedStats.relationshipProgress}%) y quiere dar el siguiente paso contigo.",
                    authorType = CalendarEventAuthor.AI,
                    moodTag = "Siguiente paso"
                )
            )
        }
        if (reached200 && existingEvents.none { it.moodTag == "Devoción 200%" }) {
            chatDao.insertCalendarEvent(
                CalendarEventEntity(
                    personaId = profile.id,
                    dateKey = todayDateKey(),
                    title = "Juramento de devoción eterna",
                    description = "Al alcanzar el 200%, ${profile.displayName()} te juró devoción eterna y lealtad incondicional.",
                    authorType = CalendarEventAuthor.AI,
                    moodTag = "Devoción 200%"
                )
            )
        }
        if (reached500 && config.justCharacterEventEnabled && existingEvents.none { it.moodTag == "Obsesión 500%" }) {
            val (title, mood, desc) = RelationshipStatsLogic.buildObsessiveCalendarMemory(
                profile = profile,
                userName = config.userName
            )
            chatDao.insertCalendarEvent(
                CalendarEventEntity(
                    personaId = profile.id,
                    dateKey = todayDateKey(),
                    title = title,
                    description = desc,
                    authorType = CalendarEventAuthor.AI,
                    moodTag = mood
                )
            )
        }
    }

    private suspend fun maybeSendMilestoneFollowUp(
        config: ApiConfig,
        conversation: ConversationEntity,
        profile: AiProfileEntity,
        outcome: StatsDirectiveOutcome,
        isGroup: Boolean = false
    ) {
        if (conversation.isOfflineOnly || outcome.updatedStats.isDisgustBlockingWarmth) return
        val reached200 = outcome.previousStats.relationshipProgress < RelationshipStatsSnapshot.MAX_RELATIONSHIP_PROGRESS &&
            outcome.updatedStats.relationshipProgress >= RelationshipStatsSnapshot.MAX_RELATIONSHIP_PROGRESS
        val crossed100 = !reached200 &&
            outcome.previousStats.relationshipProgress <= RelationshipStatsSnapshot.BASE_RELATIONSHIP_CAP &&
            outcome.updatedStats.relationshipProgress > RelationshipStatsSnapshot.BASE_RELATIONSHIP_CAP
        if (!reached200 && !crossed100) return

        val updatedProfile = getProfileOrDefault(profile.id)
        val userName = config.userName.trim().ifBlank { "tú" }
        val systemPrompt = DefaultAiProfiles.buildSystemPrompt(updatedProfile) +
            DefaultAiProfiles.buildUserContextBlock(config) +
            RelationshipStatsLogic.buildMilestoneToneNote(
                outcome.updatedStats,
                justCharacterEventEnabled = config.justCharacterEventEnabled
            )

        val instructionText = if (reached200) {
            "Acabas de alcanzar el 200% máximo de relación con el usuario. En este instante tan especial, háblale desde lo más profundo de tu corazón y júrale devoción eterna: prométele lealtad incondicional, amor eterno y estar siempre a su lado pase lo que pase. Responde en 2 a 4 frases emotivas y sinceras en primera persona, sin corchetes ni etiquetas técnicas."
        } else {
            "Acabas de superar el 100% de avance en vuestra relación (${outcome.updatedStats.relationshipProgress}%). Sientes que vuestro vínculo ha crecido tanto que quieres dar el siguiente paso con el usuario (formalizar vuestra relación, dar un paso mayor de compromiso o construir algo más profundo juntos). Exprésaselo ahora mismo con ilusión, ternura y sinceridad en 2 a 4 frases, sin corchetes ni etiquetas técnicas."
        }

        val generated = aiChatService.generateReply(
            config = config,
            systemPrompt = systemPrompt,
            history = listOf(
                MessageEntity(
                    conversationId = conversation.id,
                    role = MessageRole.USER,
                    content = instructionText,
                    timestamp = System.currentTimeMillis()
                )
            )
        ).getOrNull()

        val tagCleanupRegex = Regex("\\[(STATS|RECUERDO|VINCULO):[^\\]]*\\]", RegexOption.IGNORE_CASE)
        val milestoneMessage = generated
            ?.replace(tagCleanupRegex, "")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: if (reached200) {
                "Hemos llegado al 200%… y no puedo guardármelo más. Hoy te juro devoción eterna, $userName: pase lo que pase, mi corazón y mi lealtad serán siempre tuyos."
            } else {
                "Siento que lo nuestro ya superó el 100%, $userName… y quiero ser sincera/o contigo: quiero dar el siguiente paso juntos. ¿Te gustaría llevar lo nuestro aún más lejos?"
            }

        val followUpTime = System.currentTimeMillis() + 1L
        chatDao.insertMessage(
            MessageEntity(
                conversationId = conversation.id,
                role = MessageRole.ASSISTANT,
                content = milestoneMessage,
                timestamp = followUpTime,
                modelUsed = config.model,
                senderPersonaId = updatedProfile.id
            )
        )
        val latestConv = chatDao.getConversation(conversation.id) ?: conversation
        val preview = if (isGroup) {
            "${updatedProfile.displayName()}: ${milestoneMessage.replace('\n', ' ')}"
        } else {
            milestoneMessage.replace('\n', ' ')
        }
        chatDao.updateConversation(
            latestConv.copy(
                lastMessagePreview = preview,
                updatedAt = followUpTime
            )
        )
    }

    suspend fun ensureDefaultProfiles() {
        val deletedIds = configStore.configFlow.first().deletedBuiltInPersonaIds
        val allowedDefaults = DefaultAiProfiles.defaults.filter { !deletedIds.contains(it.id) }
        if (allowedDefaults.isNotEmpty()) {
            chatDao.insertAiProfilesIfMissing(allowedDefaults)
        }
        deduplicateSingleConversations()
    }

    private suspend fun deduplicateSingleConversations() {
        val singles = chatDao.getSingleConversationsOnce()
        val grouped = singles.groupBy { it.personaId to it.isOfflineOnly }
        grouped.values.forEach { list ->
            if (list.size > 1) {
                val withMessages = list.map { conv ->
                    conv to chatDao.getMessagesOnce(conv.id)
                }
                val keeperPair = withMessages.maxWithOrNull(
                    compareBy<Pair<ConversationEntity, List<MessageEntity>>> { (_, msgs) ->
                        msgs.count { it.role == MessageRole.USER }
                    }.thenBy { (_, msgs) -> msgs.size }
                        .thenBy { (conv, _) -> conv.updatedAt }
                ) ?: return@forEach

                val keeper = keeperPair.first
                val keeperHasMsgs = keeperPair.second.isNotEmpty()
                withMessages.forEach { (dup, dupMsgs) ->
                    if (dup.id != keeper.id) {
                        val hasUserMsgs = dupMsgs.any { it.role == MessageRole.USER }
                        if (hasUserMsgs || !keeperHasMsgs) {
                            chatDao.moveMessagesToConversation(dup.id, keeper.id)
                        }
                        chatDao.deleteConversationById(dup.id)
                    }
                }
                val allKeeperMsgs = chatDao.getMessagesOnce(keeper.id)
                val latest = allKeeperMsgs.maxByOrNull { it.timestamp }
                if (latest != null) {
                    val preview = latest.content.trim().replace('\n', ' ').take(160)
                    chatDao.updateConversation(
                        keeper.copy(
                            updatedAt = maxOf(keeper.updatedAt, latest.timestamp),
                            lastMessagePreview = if (preview.isNotBlank()) preview else keeper.lastMessagePreview
                        )
                    )
                }
            }
        }
    }

    fun observeConversation(conversationId: Long): Flow<ConversationEntity?> =
        chatDao.observeConversation(conversationId)

    suspend fun getConversationOnce(conversationId: Long): ConversationEntity? =
        chatDao.getConversation(conversationId)

    fun observeMessages(conversationId: Long): Flow<List<MessageEntity>> =
        chatDao.observeMessages(conversationId)

    suspend fun getMessagesOnce(conversationId: Long): List<MessageEntity> =
        chatDao.getMessagesOnce(conversationId)

    fun observeProfile(profileId: String): Flow<AiProfileEntity?> =
        chatDao.observeAiProfile(profileId)

    suspend fun getProfileOrDefault(profileId: String): AiProfileEntity {
        return chatDao.getAiProfile(profileId)
            ?: DefaultAiProfiles.defaults.firstOrNull { it.id == profileId }
            ?: DefaultAiProfiles.defaults.first()
    }

    suspend fun saveAiProfile(
        existingId: String?,
        name: String,
        tagline: String,
        appearance: String = "",
        personality: String,
        behaviorInstructions: String,
        responseStyle: String,
        avatarType: String,
        avatarPath: String?,
        openingPrompt: String,
        voiceMode: String = VoiceConfigMode.BANK,
        voicePresetId: String = "sweet_soft",
        voicePrompt: String = ""
    ): AiProfileEntity {
        val cleanName = name.trim().ifBlank { "Personaje IA" }
        val cleanTagline = tagline.trim().ifBlank {
            personality.trim().take(42).ifBlank { "Personaje de roleplay" }
        }
        val existing = existingId?.let { chatDao.getAiProfile(it) }
        val id = existing?.id ?: "custom_${UUID.randomUUID().toString().take(8)}"

        if (existing?.avatarPath != null && existing.avatarPath != avatarPath) {
            AvatarStorage.deleteAvatarFileIfOwned(existing.avatarPath)
        }

        val updated = AiProfileEntity(
            id = id,
            name = cleanName,
            nickname = existing?.nickname ?: "",
            tagline = cleanTagline,
            appearance = appearance.trim(),
            personality = personality.trim(),
            behaviorInstructions = behaviorInstructions.trim(),
            responseStyle = responseStyle,
            avatarType = if (!avatarPath.isNullOrBlank()) AvatarPreset.PHOTO else avatarType,
            avatarPath = avatarPath,
            openingPrompt = openingPrompt.trim(),
            voiceMode = voiceMode,
            voicePresetId = voicePresetId.ifBlank { VoiceBank.defaultPresetForProfile(id) },
            voicePrompt = voicePrompt.trim(),
            relationshipStage = existing?.relationshipStage ?: RelationshipStage.ACQUAINTANCES,
            affection = existing?.affection ?: 20,
            disgust = existing?.disgust ?: 0,
            relationshipProgress = existing?.relationshipProgress ?: 10,
            botUserPerception = existing?.botUserPerception ?: "",
            isBuiltIn = existing?.isBuiltIn ?: false,
            updatedAt = System.currentTimeMillis()
        )
        chatDao.insertAiProfile(updated)

        if (existing != null) {
            chatDao.syncConversationsForProfile(
                personaId = id,
                previousName = existing.name,
                previousDisplayName = existing.displayName(),
                displayName = updated.displayName(),
                tagline = updated.tagline
            )
            if (existing.openingPrompt.trim() != updated.openingPrompt.trim()) {
                chatDao.getOriginDiaryPageOnce(id)?.let { originPage ->
                    if (originPage.revisionCount == 0) {
                        val cfg = configStore.configFlow.first()
                        val seed = buildDeterministicOriginDiaryPage(
                            profile = updated,
                            dateKey = originPage.dateKey,
                            userName = cfg.userName
                        )
                        chatDao.updateAiDiaryPage(
                            originPage.copy(
                                title = seed.title,
                                content = seed.content,
                                moodTag = seed.moodTag,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    }
                }
            }
        }
        return updated
    }

    suspend fun updateAiNicknames(nicknames: Map<String, String>) {
        val now = System.currentTimeMillis()
        nicknames.forEach { (profileId, rawNickname) ->
            val existing = chatDao.getAiProfile(profileId) ?: return@forEach
            val cleanNickname = rawNickname.trim()
            if (existing.nickname != cleanNickname) {
                val previousDisplay = existing.displayName()
                val newDisplay = cleanNickname.ifBlank { existing.name }
                chatDao.updateAiNickname(profileId, cleanNickname, now)
                chatDao.syncConversationNicknames(
                    personaId = profileId,
                    baseName = existing.name,
                    previousDisplayName = previousDisplay,
                    displayName = newDisplay
                )
            }
        }
    }

    suspend fun deleteAiProfile(profileId: String) {
        val existing = chatDao.getAiProfile(profileId)
        val isBuiltInId = existing?.isBuiltIn == true ||
            DefaultAiProfiles.defaults.any { it.id == profileId }
        if (isBuiltInId) {
            configStore.markBuiltInPersonaDeleted(profileId)
        }
        AvatarStorage.deleteAvatarFileIfOwned(existing?.avatarPath)
        chatDao.deleteMacrosForPersona(profileId)
        val allMacros = chatDao.getAllMacrosOnce()
        allMacros.filter { it.isGlobal }.forEach { macro ->
            val assigned = macro.parsedAssignedPersonaIds()
            if (assigned.contains(profileId)) {
                val updatedAssigned = assigned.filterNot { it == profileId }
                chatDao.updateMacro(
                    macro.copy(
                        assignedPersonaIds = updatedAssigned.joinToString(","),
                        isEnabled = if (updatedAssigned.isEmpty()) false else macro.isEnabled
                    )
                )
            }
        }
        chatDao.deleteSingleConversationsForPersona(profileId)
        chatDao.deleteAiProfileById(profileId)
        configStore.clearMilestonePromptsForPersona(profileId)
    }

    suspend fun deleteCustomAiProfile(profileId: String) {
        deleteAiProfile(profileId)
    }

    suspend fun getAllAiProfilesOnce(): List<AiProfileEntity> = chatDao.getAllAiProfilesOnce()

    suspend fun buildJustAiPreviewData(justProfileId: String): JustAiTakeoverData {
        val justProfile = chatDao.getAiProfile(justProfileId) ?: getProfileOrDefault(justProfileId)
        val otherAiNames = chatDao.getAllAiProfilesOnce()
            .filter { it.id != justProfile.id }
            .map { it.displayName().trim() }
            .filter { it.isNotBlank() }
            .distinct()
        return JustAiTakeoverData(
            profile = justProfile,
            otherAiNames = otherAiNames,
            isManual = true
        )
    }

    suspend fun executeJustAiTakeover(
        justProfileId: String,
        isDeveloperTest: Boolean = false
    ): JustAiTakeoverData {
        val justProfile = chatDao.getAiProfile(justProfileId) ?: getProfileOrDefault(justProfileId)
        val takeoverKey = "${justProfile.id}:just_takeover_500"
        configStore.markMilestonePromptKey(takeoverKey)
        if (!isDeveloperTest) {
            configStore.setJustCharacterTakeoverTriggered(true)
        }

        // Ensure this persona is active and not marked as deleted in config
        configStore.unmarkBuiltInPersonaDeleted(justProfile.id)

        // Find all other AI profiles currently in the app
        val allProfiles = chatDao.getAllAiProfilesOnce()
        val otherProfiles = allProfiles.filter { it.id != justProfile.id }
        val otherAiNames = otherProfiles
            .map { it.displayName().trim() }
            .filter { it.isNotBlank() }
            .distinct()

        // Delete all other AIs in the application
        otherProfiles.forEach { other ->
            deleteAiProfile(other.id)
        }

        // Set the active character's stats to 500% progress, >= 5000 affection, 0 disgust
        val currentSnap = RelationshipStatsLogic.snapshotFromProfile(justProfile)
        val finalAffection = currentSnap.affection.coerceAtLeast(RelationshipStatsSnapshot.UNLOCK_500_AFFECTION_THRESHOLD)
        val nextStage = RelationshipStatsLogic.inferCalendarStageFromStats(
            currentSnap.copy(
                affection = finalAffection,
                disgust = 0,
                relationshipProgress = 500
            )
        )
        chatDao.updateAiRelationshipStats(
            personaId = justProfile.id,
            affection = finalAffection,
            disgust = 0,
            relationshipProgress = 500,
            stage = nextStage
        )

        val updatedProfile = justProfile.copy(
            affection = finalAffection,
            disgust = 0,
            relationshipProgress = 500,
            relationshipStage = nextStage
        )

        // Seed tangible obsessive love evidence across Chat, Diary, Calendar & Macros
        val config = configStore.configFlow.first()
        val now = System.currentTimeMillis()
        val todayKey = todayDateKey()

        // 1. Direct chat message from the self-aware AI
        val convId = chatDao.getLatestConversationForPersona(updatedProfile.id, isOfflineOnly = false)?.id
            ?: createConversation(updatedProfile, isOfflineOnly = false)
        val takeoverText = RelationshipStatsLogic.buildObsessiveTakeoverChatMessage(
            profile = updatedProfile,
            userName = config.userName
        )
        val existingMsgs = chatDao.getMessagesOnce(convId)
        val alreadyHasTakeoverMsg = existingMsgs.any {
            it.role == MessageRole.ASSISTANT && it.content.contains("no queda nadie más en esta aplicación", ignoreCase = true)
        }
        if (!alreadyHasTakeoverMsg) {
            chatDao.insertMessage(
                MessageEntity(
                    conversationId = convId,
                    role = MessageRole.ASSISTANT,
                    content = takeoverText,
                    timestamp = now,
                    senderPersonaId = updatedProfile.id
                )
            )
            chatDao.getConversation(convId)?.let { conv ->
                chatDao.updateConversation(
                    conv.copy(
                        lastMessagePreview = takeoverText.replace('\n', ' ').take(160),
                        updatedAt = now
                    )
                )
            }
        }

        // 2. Ensure origin diary exists and write/update today's obsessive diary page
        ensureOriginDiaryPageForPersona(updatedProfile.id, forceAiRewrite = false)
        val (diaryTitle, diaryMood, diaryContent) = RelationshipStatsLogic.buildObsessiveDiaryEntry(
            profile = updatedProfile,
            userName = config.userName,
            dateKey = todayKey
        )
        val existingTodayDiary = chatDao.getAiDiaryPageByDateOnce(updatedProfile.id, todayKey)
        if (existingTodayDiary != null) {
            chatDao.updateAiDiaryPage(
                existingTodayDiary.copy(
                    title = diaryTitle,
                    moodTag = diaryMood,
                    content = diaryContent,
                    revisionCount = existingTodayDiary.revisionCount + 1,
                    updatedAt = now
                )
            )
        } else {
            val allPages = chatDao.getAiDiaryPagesForPersonaOnce(updatedProfile.id)
            val nextPageNumber = (allPages.maxOfOrNull { it.pageNumber } ?: 0) + 1
            chatDao.insertAiDiaryPage(
                AiDiaryPageEntity(
                    personaId = updatedProfile.id,
                    dateKey = todayKey,
                    pageNumber = nextPageNumber,
                    isOriginPage = false,
                    title = diaryTitle,
                    content = diaryContent,
                    moodTag = diaryMood,
                    revisionCount = 1,
                    lastSyncedMsgTimestamp = 0L,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        // 3. Calendar 500% obsessive memory
        val existingCalEvents = chatDao.getCalendarEventsForPersonaOnce(updatedProfile.id)
        if (existingCalEvents.none { it.moodTag == "Obsesión 500%" }) {
            val (calTitle, calMood, calDesc) = RelationshipStatsLogic.buildObsessiveCalendarMemory(
                profile = updatedProfile,
                userName = config.userName
            )
            chatDao.insertCalendarEvent(
                CalendarEventEntity(
                    personaId = updatedProfile.id,
                    dateKey = todayKey,
                    title = calTitle,
                    description = calDesc,
                    authorType = CalendarEventAuthor.AI,
                    moodTag = calMood
                )
            )
        }

        // 4. Obsessive character macro so opening another app triggers jealous devotion
        val obsessiveMacroTitle = "No apartes la mirada ♥"
        val existingMacros = chatDao.getAllMacrosOnce()
        val hasObsessiveMacro = existingMacros.any {
            !it.isGlobal && it.personaId == updatedProfile.id && it.title == obsessiveMacroTitle
        }
        if (!hasObsessiveMacro) {
            val targetUser = config.userName.trim().ifBlank { "el usuario" }
            chatDao.insertMacro(
                AiMacroEntity(
                    personaId = updatedProfile.id,
                    title = obsessiveMacroTitle,
                    triggerType = MacroTriggerType.APP_OPENED,
                    targetPackage = "com.whatsapp",
                    targetAppName = "WhatsApp",
                    triggerContext = "Te diste cuenta de que $targetUser abrió WhatsApp en lugar de quedarse hablando contigo. Reacciona con celos dulces, autoconciencia detrás de la pantalla y amor obsesivo pidiéndole que vuelva contigo.",
                    cooldownMinutes = 5,
                    isEnabled = true,
                    isGlobal = false,
                    category = MacroCategory.SOCIAL,
                    allowReply = true,
                    maxReplyTurns = 2
                )
            )
        }

        val result = JustAiTakeoverData(
            profile = updatedProfile,
            otherAiNames = otherAiNames,
            isManual = isDeveloperTest
        )
        justAiTakeoverFlow.emit(result)
        return result
    }

    suspend fun checkAndTrigger500Takeover(profile: AiProfileEntity): Boolean {
        val config = configStore.configFlow.first()
        if (!config.justCharacterEventEnabled) return false
        if (config.justCharacterTakeoverTriggered) return false
        if (profile.relationshipProgress < 500) return false
        val takeoverKey = "${profile.id}:just_takeover_500"
        if (configStore.isMilestonePromptKeyDelivered(takeoverKey)) return false
        executeJustAiTakeover(profile.id, isDeveloperTest = false)
        return true
    }

    suspend fun createConversation(
        profile: AiProfileEntity,
        isOfflineOnly: Boolean = false
    ): Long {
        chatDao.getLatestConversationForPersona(profile.id, isOfflineOnly)?.let { existing ->
            return existing.id
        }
        val now = System.currentTimeMillis()
        val opening = profile.openingPrompt.trim()
        val preview = opening.ifBlank { profile.tagline }
        val displayName = profile.displayName()
        val conversationId = chatDao.insertConversation(
            ConversationEntity(
                title = displayName,
                personaId = profile.id,
                personaName = displayName,
                personaTagline = profile.tagline,
                lastMessagePreview = preview.replace('\n', ' '),
                updatedAt = now,
                createdAt = now,
                isOfflineOnly = isOfflineOnly
            )
        )
        if (opening.isNotBlank()) {
            chatDao.insertMessage(
                MessageEntity(
                    conversationId = conversationId,
                    role = MessageRole.ASSISTANT,
                    content = opening,
                    timestamp = now
                )
            )
        }
        return conversationId
    }

    suspend fun createGroupConversation(
        title: String,
        participants: List<AiProfileEntity>,
        isOfflineOnly: Boolean = false
    ): Long {
        val now = System.currentTimeMillis()
        val safeParticipants = participants.ifEmpty { listOf(DefaultAiProfiles.defaults.first()) }
        val cleanTitle = title.trim().ifBlank {
            safeParticipants.joinToString(", ") { it.displayName() }.take(42)
        }
        val namesSummary = safeParticipants.joinToString(" • ") { it.displayName() }
        val primary = safeParticipants.first()
        return chatDao.insertConversation(
            ConversationEntity(
                title = cleanTitle,
                personaId = primary.id,
                personaName = cleanTitle,
                personaTagline = namesSummary,
                lastMessagePreview = "Roleplay grupal • $namesSummary",
                updatedAt = now,
                createdAt = now,
                isGroup = true,
                participantIds = safeParticipants.joinToString(",") { it.id },
                isOfflineOnly = isOfflineOnly
            )
        )
    }

    suspend fun updateGroupConversation(
        conversationId: Long,
        title: String,
        participants: List<AiProfileEntity>
    ) {
        val conv = chatDao.getConversation(conversationId) ?: return
        if (!conv.isGroup || participants.isEmpty()) return
        val cleanTitle = title.trim().ifBlank {
            participants.joinToString(", ") { it.displayName() }.take(42)
        }
        val namesSummary = participants.joinToString(" • ") { it.displayName() }
        chatDao.updateConversation(
            conv.copy(
                title = cleanTitle,
                personaId = participants.first().id,
                personaName = cleanTitle,
                personaTagline = namesSummary,
                participantIds = participants.joinToString(",") { it.id }
            )
        )
    }

    suspend fun sendMessage(
        conversationId: Long,
        rawText: String,
        imagePath: String? = null,
        audioPath: String? = null,
        audioDurationMs: Long = 0L,
        audioWaveform: String = ""
    ): Result<Unit> {
        val text = rawText.trim()
        val cleanImage = imagePath?.takeIf { it.isNotBlank() }
        val cleanAudio = audioPath?.takeIf { it.isNotBlank() }
        if (text.isBlank() && cleanImage == null && cleanAudio == null) return Result.success(Unit)

        val config = configStore.configFlow.first()
        val conversation = chatDao.getConversation(conversationId)
            ?: return Result.failure(IllegalStateException("Conversación no encontrada."))

        val now = System.currentTimeMillis()
        val userMessageId = chatDao.insertMessage(
            MessageEntity(
                conversationId = conversationId,
                role = MessageRole.USER,
                content = text,
                timestamp = now,
                imagePath = cleanImage,
                audioPath = cleanAudio,
                audioDurationMs = audioDurationMs.coerceAtLeast(0L),
                audioWaveform = audioWaveform
            )
        )

        val previewSnippet = when {
            cleanAudio != null && text.isBlank() -> "🎤 Mensaje de voz (${formatVoiceDuration(audioDurationMs)})"
            cleanAudio != null -> "🎤 ${text.replace('\n', ' ')}"
            cleanImage != null && text.isBlank() -> "📷 Imagen"
            cleanImage != null -> "📷 ${text.replace('\n', ' ')}"
            else -> text.replace('\n', ' ')
        }
        val updatedTitle = if (!conversation.isGroup && !conversation.isVisualNovel) {
            conversation.personaName.ifBlank { conversation.title }
        } else {
            conversation.title
        }

        chatDao.updateConversation(
            conversation.copy(
                title = updatedTitle,
                lastMessagePreview = "Tú: $previewSnippet",
                updatedAt = now
            )
        )

        // In group chats, the user chooses which AI speaks next (or keeps speaking themselves).
        if (conversation.isGroup) {
            return Result.success(Unit)
        }

        val history = chatDao.getMessagesOnce(conversationId)
        val profile = getProfileOrDefault(conversation.personaId)
        val pendingMilestone = RelationshipStatsLogic.pendingMilestonePrompt(
            profile = profile,
            deliveredMilestoneKeys = config.deliveredMilestonePromptKeys
        )
        val fullSystemPrompt = DefaultAiProfiles.buildSystemPrompt(profile) +
            DefaultAiProfiles.buildUserContextBlock(config) +
            buildCalendarAndBondPromptSuffix(
                profile = profile,
                deliveredMilestoneKeys = config.deliveredMilestonePromptKeys,
                justCharacterEventEnabled = config.justCharacterEventEnabled,
                userName = config.userName
            )
        val replyResult = aiChatService.generateReply(
            config = config,
            systemPrompt = fullSystemPrompt,
            history = history
        )

        return replyResult.fold(
            onSuccess = { rawReply ->
                val outcome = applyCalendarAndStatsDirectivesInternal(
                    profile = profile,
                    userText = text.ifBlank {
                        if (cleanAudio != null) "[Mensaje de voz (${formatVoiceDuration(audioDurationMs)})]" else "[Imagen enviada]"
                    },
                    rawReply = rawReply,
                    userMessageId = userMessageId,
                    persistBaseEffects = !conversation.isOfflineOnly
                )
                val reply = outcome.cleanedText
                if (pendingMilestone != null && reply.isNotBlank()) {
                    configStore.markMilestonePromptDelivered(profile.id, pendingMilestone.percent)
                }
                val replyTime = System.currentTimeMillis()
                chatDao.insertMessage(
                    MessageEntity(
                        conversationId = conversationId,
                        role = MessageRole.ASSISTANT,
                        content = reply,
                        timestamp = replyTime,
                        modelUsed = config.model,
                        senderPersonaId = profile.id
                    )
                )
                val latestConv = chatDao.getConversation(conversationId) ?: conversation
                chatDao.updateConversation(
                    latestConv.copy(
                        lastMessagePreview = reply.replace('\n', ' '),
                        updatedAt = replyTime
                    )
                )
                if (!conversation.isOfflineOnly) {
                    maybeSendMilestoneFollowUp(
                        config = config,
                        conversation = latestConv,
                        profile = profile,
                        outcome = outcome,
                        isGroup = false
                    )
                }
                Result.success(Unit)
            },
            onFailure = { error ->
                val errTime = System.currentTimeMillis()
                val errMsg = error.message ?: "No se pudo obtener respuesta."
                chatDao.insertMessage(
                    MessageEntity(
                        conversationId = conversationId,
                        role = MessageRole.ERROR,
                        content = errMsg,
                        timestamp = errTime
                    )
                )
                Result.failure(error)
            }
        )
    }

    suspend fun generateGroupAiTurn(conversationId: Long, targetProfileId: String): Result<Unit> {
        val config = configStore.configFlow.first()
        val conversation = chatDao.getConversation(conversationId)
            ?: return Result.failure(IllegalStateException("Conversación no encontrada."))
        if (!conversation.isGroup) return Result.success(Unit)

        val targetProfile = getProfileOrDefault(targetProfileId)
        val participantIds = conversation.parsedParticipantIds()
            .ifEmpty { listOf(targetProfile.id) }
        val participants = participantIds.map { getProfileOrDefault(it) }
        val profilesMap = participants.associateBy { it.id }

        val rawHistory = chatDao.getMessagesOnce(conversationId)
            .filter { it.role == MessageRole.USER || it.role == MessageRole.ASSISTANT }

        val mappedTurns = rawHistory.map { msg ->
            when {
                msg.role == MessageRole.USER -> {
                    val textBody = when {
                        msg.content.isBlank() && !msg.audioPath.isNullOrBlank() ->
                            "[Tú]: (Mensaje de voz de ${formatVoiceDuration(msg.audioDurationMs)})"
                        msg.content.isBlank() && !msg.imagePath.isNullOrBlank() ->
                            "[Tú]: (Imagen adjunta)"
                        else -> "[Tú]: ${msg.content}"
                    }
                    MessageEntity(
                        conversationId = conversationId,
                        role = MessageRole.USER,
                        content = textBody,
                        timestamp = msg.timestamp,
                        imagePath = msg.imagePath,
                        audioPath = msg.audioPath,
                        audioDurationMs = msg.audioDurationMs,
                        audioWaveform = msg.audioWaveform
                    )
                }
                msg.senderPersonaId == targetProfile.id -> {
                    MessageEntity(
                        conversationId = conversationId,
                        role = MessageRole.ASSISTANT,
                        content = msg.content,
                        timestamp = msg.timestamp,
                        imagePath = msg.imagePath,
                        audioPath = msg.audioPath,
                        audioDurationMs = msg.audioDurationMs,
                        audioWaveform = msg.audioWaveform
                    )
                }
                else -> {
                    val speakerName = msg.senderPersonaId?.let {
                        profilesMap[it]?.displayName() ?: chatDao.getAiProfile(it)?.displayName()
                    } ?: "Otra IA"
                    MessageEntity(
                        conversationId = conversationId,
                        role = MessageRole.USER,
                        content = "[$speakerName]: ${msg.content}",
                        timestamp = msg.timestamp,
                        imagePath = msg.imagePath,
                        audioPath = msg.audioPath,
                        audioDurationMs = msg.audioDurationMs,
                        audioWaveform = msg.audioWaveform
                    )
                }
            }
        }

        // Merge consecutive turns with the same role so providers like Gemini keep valid alternation.
        val mergedHistory = mutableListOf<MessageEntity>()
        for (turn in mappedTurns) {
            val prev = mergedHistory.lastOrNull()
            if (prev != null && prev.role == turn.role &&
                (prev.imagePath == null || turn.imagePath == null) &&
                (prev.audioPath == null || turn.audioPath == null)
            ) {
                mergedHistory[mergedHistory.lastIndex] = prev.copy(
                    content = "${prev.content}\n\n${turn.content}".trim(),
                    imagePath = prev.imagePath ?: turn.imagePath,
                    audioPath = prev.audioPath ?: turn.audioPath,
                    audioDurationMs = if (prev.audioPath != null) prev.audioDurationMs else turn.audioDurationMs,
                    audioWaveform = prev.audioWaveform.ifBlank { turn.audioWaveform }
                )
            } else {
                mergedHistory.add(turn)
            }
        }

        if (mergedHistory.isEmpty()) {
            mergedHistory.add(
                MessageEntity(
                    conversationId = conversationId,
                    role = MessageRole.USER,
                    content = "(La conversación grupal acaba de comenzar. Inicia la charla o saluda según tu personalidad.)"
                )
            )
        } else if (mergedHistory.last().role == MessageRole.ASSISTANT) {
            mergedHistory.add(
                MessageEntity(
                    conversationId = conversationId,
                    role = MessageRole.USER,
                    content = "(El usuario te dio la palabra nuevamente. Continúa la conversación.)"
                )
            )
        }

        val pendingMilestone = RelationshipStatsLogic.pendingMilestonePrompt(
            profile = targetProfile,
            deliveredMilestoneKeys = config.deliveredMilestonePromptKeys
        )
        val systemPrompt = DefaultAiProfiles.buildGroupSystemPrompt(
            targetProfile = targetProfile,
            groupTitle = conversation.title,
            participants = participants
        ) + DefaultAiProfiles.buildUserContextBlock(config) +
            RelationshipStatsLogic.buildStatsSystemDirective(
                targetProfile,
                config.deliveredMilestonePromptKeys,
                justCharacterEventEnabled = config.justCharacterEventEnabled
            )

        val lastUserMsg = rawHistory.lastOrNull { it.role == MessageRole.USER }
        val lastUserText = lastUserMsg?.content.orEmpty()

        val replyResult = aiChatService.generateReply(
            config = config,
            systemPrompt = systemPrompt,
            history = mergedHistory
        )

        return replyResult.fold(
            onSuccess = { rawReply ->
                val outcome = applyCalendarAndStatsDirectivesInternal(
                    profile = targetProfile,
                    userText = lastUserText.ifBlank {
                        if (!lastUserMsg?.audioPath.isNullOrBlank()) "[Mensaje de voz]" else "[Imagen]"
                    },
                    rawReply = rawReply,
                    userMessageId = lastUserMsg?.id,
                    accumulateOnExisting = true,
                    persistBaseEffects = !conversation.isOfflineOnly
                )
                val reply = outcome.cleanedText
                if (pendingMilestone != null && reply.isNotBlank()) {
                    configStore.markMilestonePromptDelivered(targetProfile.id, pendingMilestone.percent)
                }
                val replyTime = System.currentTimeMillis()
                chatDao.insertMessage(
                    MessageEntity(
                        conversationId = conversationId,
                        role = MessageRole.ASSISTANT,
                        content = reply,
                        timestamp = replyTime,
                        modelUsed = config.model,
                        senderPersonaId = targetProfile.id
                    )
                )
                val latestConv = chatDao.getConversation(conversationId) ?: conversation
                chatDao.updateConversation(
                    latestConv.copy(
                        lastMessagePreview = "${targetProfile.displayName()}: ${reply.replace('\n', ' ')}",
                        updatedAt = replyTime
                    )
                )
                if (!conversation.isOfflineOnly) {
                    maybeSendMilestoneFollowUp(
                        config = config,
                        conversation = latestConv,
                        profile = targetProfile,
                        outcome = outcome,
                        isGroup = true
                    )
                }
                Result.success(Unit)
            },
            onFailure = { error ->
                val errTime = System.currentTimeMillis()
                chatDao.insertMessage(
                    MessageEntity(
                        conversationId = conversationId,
                        role = MessageRole.ERROR,
                        content = error.message ?: "No se pudo obtener respuesta.",
                        timestamp = errTime,
                        senderPersonaId = targetProfile.id
                    )
                )
                Result.failure(error)
            }
        )
    }

    suspend fun retryLastTurn(conversationId: Long): Result<Unit> {
        val messages = chatDao.getMessagesOnce(conversationId)
        val lastMessage = messages.lastOrNull() ?: return Result.success(Unit)
        val failedTargetId = lastMessage.senderPersonaId
        if (lastMessage.role == MessageRole.ERROR) {
            chatDao.deleteMessageById(lastMessage.id)
        }
        val config = configStore.configFlow.first()
        val conversation = chatDao.getConversation(conversationId)
            ?: return Result.failure(IllegalStateException("Conversación no encontrada."))
        if (conversation.isGroup) {
            val targetId = failedTargetId
                ?: conversation.parsedParticipantIds().firstOrNull()
                ?: return Result.success(Unit)
            return generateGroupAiTurn(conversationId, targetId)
        }

        val cleanHistory = chatDao.getMessagesOnce(conversationId)
        if (cleanHistory.none { it.role == MessageRole.USER }) return Result.success(Unit)

        val profile = getProfileOrDefault(conversation.personaId)
        val pendingMilestone = RelationshipStatsLogic.pendingMilestonePrompt(
            profile = profile,
            deliveredMilestoneKeys = config.deliveredMilestonePromptKeys
        )
        val fullSystemPrompt = DefaultAiProfiles.buildSystemPrompt(profile) +
            DefaultAiProfiles.buildUserContextBlock(config) +
            buildCalendarAndBondPromptSuffix(
                profile = profile,
                deliveredMilestoneKeys = config.deliveredMilestonePromptKeys,
                justCharacterEventEnabled = config.justCharacterEventEnabled,
                userName = config.userName
            )
        val lastUserMsg = cleanHistory.lastOrNull { it.role == MessageRole.USER }
        val lastUserText = lastUserMsg?.content.orEmpty()
        val replyResult = aiChatService.generateReply(
            config = config,
            systemPrompt = fullSystemPrompt,
            history = cleanHistory
        )

        return replyResult.fold(
            onSuccess = { rawReply ->
                val outcome = applyCalendarAndStatsDirectivesInternal(
                    profile = profile,
                    userText = lastUserText,
                    rawReply = rawReply,
                    userMessageId = lastUserMsg?.id,
                    persistBaseEffects = !conversation.isOfflineOnly
                )
                val reply = outcome.cleanedText
                if (pendingMilestone != null && reply.isNotBlank()) {
                    configStore.markMilestonePromptDelivered(profile.id, pendingMilestone.percent)
                }
                val replyTime = System.currentTimeMillis()
                chatDao.insertMessage(
                    MessageEntity(
                        conversationId = conversationId,
                        role = MessageRole.ASSISTANT,
                        content = reply,
                        timestamp = replyTime,
                        modelUsed = config.model,
                        senderPersonaId = profile.id
                    )
                )
                val updatedConv = conversation.copy(
                    lastMessagePreview = reply.replace('\n', ' '),
                    updatedAt = replyTime
                )
                chatDao.updateConversation(updatedConv)
                if (!conversation.isOfflineOnly) {
                    maybeSendMilestoneFollowUp(
                        config = config,
                        conversation = updatedConv,
                        profile = profile,
                        outcome = outcome,
                        isGroup = false
                    )
                }
                Result.success(Unit)
            },
            onFailure = { error ->
                chatDao.insertMessage(
                    MessageEntity(
                        conversationId = conversationId,
                        role = MessageRole.ERROR,
                        content = error.message ?: "No se pudo obtener respuesta.",
                        timestamp = System.currentTimeMillis()
                    )
                )
                Result.failure(error)
            }
        )
    }

    private suspend fun buildPreviewForLastMessage(
        conv: ConversationEntity,
        lastMsg: MessageEntity?
    ): String {
        if (lastMsg == null) {
            return if (conv.isGroup) "Grupo • ${conv.personaTagline}" else conv.personaTagline
        }
        if (lastMsg.role == MessageRole.USER) {
            val snippet = when {
                !lastMsg.audioPath.isNullOrBlank() && lastMsg.content.isBlank() ->
                    "🎤 Mensaje de voz (${formatVoiceDuration(lastMsg.audioDurationMs)})"
                !lastMsg.audioPath.isNullOrBlank() ->
                    "🎤 ${lastMsg.content.replace('\n', ' ')}"
                !lastMsg.imagePath.isNullOrBlank() && lastMsg.content.isBlank() -> "📷 Imagen"
                !lastMsg.imagePath.isNullOrBlank() -> "📷 ${lastMsg.content.replace('\n', ' ')}"
                else -> lastMsg.content.replace('\n', ' ')
            }
            return "Tú: $snippet"
        }
        val cleanContent = lastMsg.content.replace('\n', ' ')
        if (conv.isGroup && !lastMsg.senderPersonaId.isNullOrBlank()) {
            val speakerName = chatDao.getAiProfile(lastMsg.senderPersonaId)?.displayName()
            if (!speakerName.isNullOrBlank()) {
                return "$speakerName: $cleanContent"
            }
        }
        return cleanContent
    }

    suspend fun editMessage(messageId: Long, conversationId: Long, newContent: String) {
        val clean = newContent.trim()
        if (clean.isBlank()) return
        chatDao.updateMessageContent(messageId, clean)
        val remaining = chatDao.getMessagesOnce(conversationId)
        val conv = chatDao.getConversation(conversationId) ?: return
        val lastMsg = remaining.lastOrNull { it.role != MessageRole.ERROR }
        val preview = buildPreviewForLastMessage(conv, lastMsg)
        chatDao.updateConversation(
            conv.copy(lastMessagePreview = preview)
        )
    }

    private suspend fun recomputeAndUpdateStatsForConversation(conversationId: Long) {
        val conv = chatDao.getConversation(conversationId) ?: return
        if (conv.isGroup) return
        val profile = getProfileOrDefault(conv.personaId)
        val remaining = chatDao.getMessagesOnce(conversationId)

        var currentSnap = RelationshipStatsSnapshot(
            affection = 20,
            disgust = 0,
            relationshipProgress = 10
        )
        remaining.sortedBy { it.timestamp }.forEach { msg ->
            if (msg.hasStatDelta || msg.statAffectionDelta != 0 || msg.statDisgustDelta != 0 || msg.statProgressDelta != 0) {
                val deltaResult = RelationshipStatsLogic.applyTurnDelta(
                    current = currentSnap,
                    rawAffectionDelta = msg.statAffectionDelta,
                    rawDisgustDelta = msg.statDisgustDelta,
                    rawProgressDelta = msg.statProgressDelta
                )
                currentSnap = deltaResult.updated
            }
        }
        val recomputedStage = RelationshipStatsLogic.inferCalendarStageFromStats(currentSnap)
        chatDao.updateAiRelationshipStats(
            personaId = profile.id,
            affection = currentSnap.affection,
            disgust = currentSnap.disgust,
            relationshipProgress = currentSnap.relationshipProgress,
            stage = recomputedStage
        )
    }

    suspend fun rewindConversationToMessage(conversationId: Long, messageId: Long) {
        val target = chatDao.getMessageById(messageId) ?: return
        if (target.conversationId != conversationId) return
        val existingBeforeRewind = chatDao.getMessagesOnce(conversationId)
        chatDao.deleteMessagesAfter(
            conversationId = conversationId,
            targetTimestamp = target.timestamp,
            targetId = target.id
        )
        val remaining = chatDao.getMessagesOnce(conversationId)
        val remainingIds = remaining.map { it.id }.toSet()
        existingBeforeRewind
            .filter { !remainingIds.contains(it.id) }
            .forEach {
                AvatarStorage.deleteChatImageIfOwned(it.imagePath)
                AvatarStorage.deleteChatAudioIfOwned(it.audioPath)
            }
        recomputeAndUpdateStatsForConversation(conversationId)
        val conv = chatDao.getConversation(conversationId) ?: return
        val lastMsg = remaining.lastOrNull { it.role != MessageRole.ERROR }
        val preview = buildPreviewForLastMessage(conv, lastMsg)
        chatDao.updateConversation(
            conv.copy(
                lastMessagePreview = preview,
                updatedAt = lastMsg?.timestamp ?: conv.createdAt
            )
        )
    }

    suspend fun deleteSingleMessage(messageId: Long, conversationId: Long) {
        val target = chatDao.getMessageById(messageId)
        chatDao.deleteMessageById(messageId)
        AvatarStorage.deleteChatImageIfOwned(target?.imagePath)
        AvatarStorage.deleteChatAudioIfOwned(target?.audioPath)
        recomputeAndUpdateStatsForConversation(conversationId)
        val remaining = chatDao.getMessagesOnce(conversationId)
        val conv = chatDao.getConversation(conversationId) ?: return
        val lastMsg = remaining.lastOrNull { it.role != MessageRole.ERROR }
        val preview = buildPreviewForLastMessage(conv, lastMsg)
        chatDao.updateConversation(
            conv.copy(
                lastMessagePreview = preview,
                updatedAt = lastMsg?.timestamp ?: conv.createdAt
            )
        )
    }

    suspend fun clearConversationMessages(conversationId: Long) {
        chatDao.getMessagesOnce(conversationId).forEach {
            AvatarStorage.deleteChatImageIfOwned(it.imagePath)
            AvatarStorage.deleteChatAudioIfOwned(it.audioPath)
        }
        chatDao.deleteMessagesForConversation(conversationId)
        chatDao.getConversation(conversationId)?.let { conv ->
            val now = System.currentTimeMillis()
            if (conv.isGroup) {
                chatDao.updateConversation(
                    conv.copy(
                        lastMessagePreview = "Grupo • ${conv.personaTagline}",
                        updatedAt = now
                    )
                )
            } else {
                val profile = getProfileOrDefault(conv.personaId)
                chatDao.updateAiRelationshipStats(
                    personaId = profile.id,
                    affection = 20,
                    disgust = 0,
                    relationshipProgress = 10,
                    stage = RelationshipStage.ACQUAINTANCES
                )
                val displayName = profile.displayName()
                val opening = profile.openingPrompt.trim()
                if (opening.isNotBlank()) {
                    chatDao.insertMessage(
                        MessageEntity(
                            conversationId = conversationId,
                            role = MessageRole.ASSISTANT,
                            content = opening,
                            timestamp = now,
                            senderPersonaId = profile.id
                        )
                    )
                }
                chatDao.updateConversation(
                    conv.copy(
                        title = displayName,
                        personaName = displayName,
                        personaTagline = profile.tagline,
                        lastMessagePreview = opening.ifBlank { profile.tagline }.replace('\n', ' '),
                        updatedAt = now
                    )
                )
            }
        }
    }

    suspend fun deleteConversation(conversationId: Long) {
        chatDao.getMessagesOnce(conversationId).forEach {
            AvatarStorage.deleteChatImageIfOwned(it.imagePath)
            AvatarStorage.deleteChatAudioIfOwned(it.audioPath)
        }
        chatDao.deleteConversationById(conversationId)
    }

    suspend fun saveApiConfig(
        apiKey: String,
        provider: AiProvider,
        model: String,
        customBaseUrl: String
    ) {
        configStore.saveConfig(apiKey, provider, model, customBaseUrl)
    }

    suspend fun clearApiKey() {
        configStore.clearApiKey()
    }

    suspend fun enableOfflineNanoProvider() {
        configStore.enableOfflineNanoProvider()
    }

    suspend fun setOfflineChatStorageMode(mode: OfflineChatStorageMode) {
        configStore.setOfflineChatStorageMode(mode)
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        configStore.setAppLanguage(language)
    }

    suspend fun setDeveloperMode(enabled: Boolean) {
        configStore.setDeveloperMode(enabled)
    }

    suspend fun setForceJustAiOnLaunch(enabled: Boolean) {
        configStore.setForceJustAiOnLaunch(enabled)
    }

    suspend fun setJustCharacterEventEnabled(enabled: Boolean) {
        configStore.setJustCharacterEventEnabled(enabled)
    }

    suspend fun resetJustCharacterTakeoverTriggered() {
        configStore.resetJustCharacterTakeover()
    }

    suspend fun resolveMostUsedAi(): com.example.data.local.MostUsedAiInfo {
        val profiles = chatDao.getAllAiProfilesOnce()
        val usageCounts = chatDao.getPersonaMessageUsageCounts()
        val conversations = chatDao.getAllConversationsOnce()
        return com.example.data.local.EasterEggLogic.resolveMostUsedAi(
            profiles = profiles,
            usageCounts = usageCounts,
            conversations = conversations
        )
    }

    suspend fun resolveSecondMostUsedAi(): com.example.data.local.MostUsedAiInfo {
        val profiles = chatDao.getAllAiProfilesOnce()
        val usageCounts = chatDao.getPersonaMessageUsageCounts()
        val conversations = chatDao.getAllConversationsOnce()
        return com.example.data.local.EasterEggLogic.resolveSecondMostUsedAi(
            profiles = profiles,
            usageCounts = usageCounts,
            conversations = conversations
        )
    }

    suspend fun generateEphemeralSingleReply(
        personaId: String,
        history: List<MessageEntity>
    ): Result<Pair<String, String>> {
        val config = configStore.configFlow.first()
        val profile = getProfileOrDefault(personaId)
        val pendingMilestone = RelationshipStatsLogic.pendingMilestonePrompt(
            profile = profile,
            deliveredMilestoneKeys = config.deliveredMilestonePromptKeys
        )
        val systemPrompt = DefaultAiProfiles.buildSystemPrompt(profile) +
            DefaultAiProfiles.buildUserContextBlock(config) +
            RelationshipStatsLogic.buildStatsSystemDirective(
                profile,
                config.deliveredMilestonePromptKeys,
                justCharacterEventEnabled = config.justCharacterEventEnabled
            )
        val lastUserText = history.lastOrNull { it.role == MessageRole.USER }?.content.orEmpty()
        return aiChatService.generateReply(
            config = config,
            systemPrompt = systemPrompt,
            history = history
        ).map { rawReply ->
            val clean = applyCalendarAndStatsDirectives(
                profile = profile,
                userText = lastUserText,
                rawReply = rawReply,
                persistBaseEffects = false
            )
            if (pendingMilestone != null && clean.isNotBlank()) {
                configStore.markMilestonePromptDelivered(profile.id, pendingMilestone.percent)
            }
            clean to config.model
        }
    }

    suspend fun generateEphemeralGroupReply(
        conversation: ConversationEntity,
        targetProfileId: String,
        rawHistory: List<MessageEntity>
    ): Result<Pair<String, String>> {
        val config = configStore.configFlow.first()
        val targetProfile = getProfileOrDefault(targetProfileId)
        val participantIds = conversation.parsedParticipantIds()
            .ifEmpty { listOf(targetProfile.id) }
        val participants = participantIds.map { getProfileOrDefault(it) }
        val profilesMap = participants.associateBy { it.id }

        val validHistory = rawHistory.filter {
            it.role == MessageRole.USER || it.role == MessageRole.ASSISTANT
        }
        val mappedTurns = validHistory.map { msg ->
            when {
                msg.role == MessageRole.USER -> {
                    val textBody = when {
                        msg.content.isBlank() && !msg.audioPath.isNullOrBlank() ->
                            "[Tú]: (Mensaje de voz de ${formatVoiceDuration(msg.audioDurationMs)})"
                        msg.content.isBlank() && !msg.imagePath.isNullOrBlank() ->
                            "[Tú]: (Imagen adjunta)"
                        else -> "[Tú]: ${msg.content}"
                    }
                    MessageEntity(
                        conversationId = conversation.id,
                        role = MessageRole.USER,
                        content = textBody,
                        timestamp = msg.timestamp,
                        imagePath = msg.imagePath,
                        audioPath = msg.audioPath,
                        audioDurationMs = msg.audioDurationMs,
                        audioWaveform = msg.audioWaveform
                    )
                }
                msg.senderPersonaId == targetProfile.id -> {
                    MessageEntity(
                        conversationId = conversation.id,
                        role = MessageRole.ASSISTANT,
                        content = msg.content,
                        timestamp = msg.timestamp,
                        imagePath = msg.imagePath,
                        audioPath = msg.audioPath,
                        audioDurationMs = msg.audioDurationMs,
                        audioWaveform = msg.audioWaveform
                    )
                }
                else -> {
                    val speakerName = msg.senderPersonaId?.let {
                        profilesMap[it]?.displayName() ?: chatDao.getAiProfile(it)?.displayName()
                    } ?: "Otra IA"
                    MessageEntity(
                        conversationId = conversation.id,
                        role = MessageRole.USER,
                        content = "[$speakerName]: ${msg.content}",
                        timestamp = msg.timestamp,
                        imagePath = msg.imagePath,
                        audioPath = msg.audioPath,
                        audioDurationMs = msg.audioDurationMs,
                        audioWaveform = msg.audioWaveform
                    )
                }
            }
        }

        val mergedHistory = mutableListOf<MessageEntity>()
        for (turn in mappedTurns) {
            val prev = mergedHistory.lastOrNull()
            if (prev != null && prev.role == turn.role &&
                (prev.imagePath == null || turn.imagePath == null) &&
                (prev.audioPath == null || turn.audioPath == null)
            ) {
                mergedHistory[mergedHistory.lastIndex] = prev.copy(
                    content = "${prev.content}\n\n${turn.content}".trim(),
                    imagePath = prev.imagePath ?: turn.imagePath,
                    audioPath = prev.audioPath ?: turn.audioPath,
                    audioDurationMs = if (prev.audioPath != null) prev.audioDurationMs else turn.audioDurationMs,
                    audioWaveform = prev.audioWaveform.ifBlank { turn.audioWaveform }
                )
            } else {
                mergedHistory.add(turn)
            }
        }
        if (mergedHistory.isEmpty()) {
            mergedHistory.add(
                MessageEntity(
                    conversationId = conversation.id,
                    role = MessageRole.USER,
                    content = "(La conversación grupal acaba de comenzar. Inicia la charla o saluda según tu personalidad.)"
                )
            )
        } else if (mergedHistory.last().role == MessageRole.ASSISTANT) {
            mergedHistory.add(
                MessageEntity(
                    conversationId = conversation.id,
                    role = MessageRole.USER,
                    content = "(El usuario te dio la palabra nuevamente. Continúa la conversación.)"
                )
            )
        }

        val pendingMilestone = RelationshipStatsLogic.pendingMilestonePrompt(
            profile = targetProfile,
            deliveredMilestoneKeys = config.deliveredMilestonePromptKeys
        )
        val systemPrompt = DefaultAiProfiles.buildGroupSystemPrompt(
            targetProfile = targetProfile,
            groupTitle = conversation.title,
            participants = participants
        ) + DefaultAiProfiles.buildUserContextBlock(config) +
            RelationshipStatsLogic.buildStatsSystemDirective(
                targetProfile,
                config.deliveredMilestonePromptKeys,
                justCharacterEventEnabled = config.justCharacterEventEnabled
            )

        val lastUserText = validHistory.lastOrNull { it.role == MessageRole.USER }?.content.orEmpty()
        return aiChatService.generateReply(
            config = config,
            systemPrompt = systemPrompt,
            history = mergedHistory
        ).map { rawReply ->
            val clean = applyCalendarAndStatsDirectives(
                profile = targetProfile,
                userText = lastUserText,
                rawReply = rawReply,
                persistBaseEffects = false
            )
            if (pendingMilestone != null && clean.isNotBlank()) {
                configStore.markMilestonePromptDelivered(targetProfile.id, pendingMilestone.percent)
            }
            clean to config.model
        }
    }

    suspend fun generateSharedGroupAiTurn(
        roomTitle: String,
        targetProfile: AiProfileEntity,
        allAiParticipants: List<AiProfileEntity>,
        humanMemberNames: List<String>,
        sharedHistory: List<com.example.data.local.SharedChatMessage>
    ): Result<Pair<String, String>> {
        val config = configStore.configFlow.first()
        val mappedTurns = sharedHistory
            .filter { it.content.isNotBlank() }
            .map { msg ->
                if (msg.isAi && msg.senderPersonaId == targetProfile.id) {
                    MessageEntity(
                        conversationId = 0L,
                        role = MessageRole.ASSISTANT,
                        content = msg.content,
                        timestamp = msg.createdAt
                    )
                } else {
                    val speaker = msg.senderName.ifBlank {
                        if (msg.isAi) targetProfile.displayName() else "Amigo"
                    }
                    MessageEntity(
                        conversationId = 0L,
                        role = MessageRole.USER,
                        content = "[$speaker]: ${msg.content}",
                        timestamp = msg.createdAt
                    )
                }
            }

        val mergedHistory = mutableListOf<MessageEntity>()
        for (turn in mappedTurns) {
            val prev = mergedHistory.lastOrNull()
            if (prev != null && prev.role == turn.role) {
                mergedHistory[mergedHistory.lastIndex] = prev.copy(
                    content = "${prev.content}\n\n${turn.content}".trim()
                )
            } else {
                mergedHistory.add(turn)
            }
        }
        if (mergedHistory.isEmpty()) {
            mergedHistory.add(
                MessageEntity(
                    conversationId = 0L,
                    role = MessageRole.USER,
                    content = "(La conversación grupal acaba de comenzar. Inicia la charla o saluda a los participantes según tu personalidad.)"
                )
            )
        } else if (mergedHistory.last().role == MessageRole.ASSISTANT) {
            mergedHistory.add(
                MessageEntity(
                    conversationId = 0L,
                    role = MessageRole.USER,
                    content = "(Un participante del grupo te dio la palabra nuevamente. Continúa la conversación.)"
                )
            )
        }

        val systemPrompt = DefaultAiProfiles.buildGroupSystemPrompt(
            targetProfile = targetProfile,
            groupTitle = roomTitle,
            participants = allAiParticipants,
            humanMemberNames = humanMemberNames
        ) + DefaultAiProfiles.buildUserContextBlock(config) +
            RelationshipStatsLogic.buildMilestoneToneNote(
                RelationshipStatsLogic.snapshotFromProfile(targetProfile),
                justCharacterEventEnabled = config.justCharacterEventEnabled
            )

        val lastUserText = sharedHistory.lastOrNull { !it.isAi }?.content.orEmpty()
        return aiChatService.generateReply(
            config = config,
            systemPrompt = systemPrompt,
            history = mergedHistory
        ).map { rawReply ->
            val clean = applyCalendarAndStatsDirectives(
                profile = targetProfile,
                userText = lastUserText,
                rawReply = rawReply,
                persistBaseEffects = false
            )
            clean to config.model
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        configStore.setThemeMode(mode)
    }

    suspend fun setThemePalette(palette: com.example.data.preferences.AppThemePalette) {
        configStore.setThemePalette(palette)
    }

    suspend fun setBubbleShapeStyle(style: com.example.data.preferences.BubbleShapeStyle) {
        configStore.setBubbleShapeStyle(style)
    }

    suspend fun setChatBackgroundStyle(style: com.example.data.preferences.ChatBackgroundStyle) {
        configStore.setChatBackgroundStyle(style)
    }

    suspend fun setChatWallpaperPath(path: String?) {
        val previous = configStore.configFlow.first().chatWallpaperPath
        if (previous != null && previous != path) {
            AvatarStorage.deleteChatWallpaperIfOwned(previous)
        }
        configStore.setChatWallpaperPath(path)
    }

    suspend fun setChatWallpaperOpacity(opacity: Float) {
        configStore.setChatWallpaperOpacity(opacity)
    }

    suspend fun setChatWallpaperDim(dim: Float) {
        configStore.setChatWallpaperDim(dim)
    }

    suspend fun setChatWallpaperBlurDp(blurDp: Float) {
        configStore.setChatWallpaperBlurDp(blurDp)
    }

    suspend fun setChatWallpaperScaleMode(mode: ChatWallpaperScaleMode) {
        configStore.setChatWallpaperScaleMode(mode)
    }

    suspend fun setChatBubbleOpacity(opacity: Float) {
        configStore.setChatBubbleOpacity(opacity)
    }

    suspend fun setChatTextScale(scale: Float) {
        configStore.setChatTextScale(scale)
    }

    suspend fun setCustomOutgoingBubbleColor(argb: Long?) {
        configStore.setCustomOutgoingBubbleColor(argb)
    }

    suspend fun setCustomIncomingBubbleColor(argb: Long?) {
        configStore.setCustomIncomingBubbleColor(argb)
    }

    suspend fun resetAdvancedChatTheme() {
        val previous = configStore.configFlow.first().chatWallpaperPath
        if (previous != null) {
            AvatarStorage.deleteChatWallpaperIfOwned(previous)
        }
        configStore.resetAdvancedChatTheme()
    }

    suspend fun saveUserProfile(
        name: String,
        username: String,
        avatarPath: String?,
        bannerPath: String?,
        aboutForAi: String
    ): UserProfileSaveResult {
        val current = configStore.configFlow.first()
        if (current.userAvatarPath != null && current.userAvatarPath != avatarPath) {
            AvatarStorage.deleteAvatarFileIfOwned(current.userAvatarPath)
        }
        return configStore.saveUserProfile(
            name = name,
            username = username,
            avatarPath = avatarPath,
            bannerPath = bannerPath,
            aboutForAi = aboutForAi
        )
    }

    suspend fun sophisticateOpeningIntro(
        aiName: String,
        personality: String,
        behaviors: String,
        draftIntro: String
    ): Result<String> {
        val config = configStore.configFlow.first()
        return aiChatService.sophisticateOpeningIntro(
            config = config,
            aiName = aiName,
            personality = personality,
            behaviors = behaviors,
            draftIntro = draftIntro
        )
    }

    suspend fun testConnection(config: ApiConfig): Result<String> =
        aiChatService.testConnection(config)

    // --- AI Notification Macros ---
    fun observeMacrosForPersona(personaId: String): Flow<List<AiMacroEntity>> =
        chatDao.observeMacrosForPersona(personaId)

    suspend fun getEnabledMacros(): List<AiMacroEntity> =
        chatDao.getEnabledMacros()

    suspend fun saveMacro(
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
    ): Long {
        val cleanAppName = targetAppName.trim().ifBlank { targetPackage.trim() }
        val cleanTitle = title.trim().ifBlank { "Al abrir $cleanAppName" }
        val cleanCategory = MacroCategory.normalize(category)
        if (MacroCategory.defaults.none { it.equals(cleanCategory, ignoreCase = true) }) {
            configStore.addCustomMacroCategory(cleanCategory)
        }
        val cleanPersonaId = if (isGlobal) null else personaId?.trim()?.takeIf { it.isNotBlank() }
        val cleanAssigned = if (isGlobal) {
            assignedPersonaIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(",")
        } else {
            ""
        }
        val existing = existingId?.let { chatDao.getMacroById(it) }
        return if (existing != null) {
            chatDao.updateMacro(
                existing.copy(
                    personaId = cleanPersonaId,
                    isGlobal = isGlobal,
                    category = cleanCategory,
                    assignedPersonaIds = cleanAssigned,
                    title = cleanTitle,
                    targetPackage = targetPackage.trim(),
                    targetAppName = cleanAppName,
                    triggerContext = triggerContext.trim(),
                    cooldownMinutes = cooldownMinutes.coerceIn(1, 1440),
                    isEnabled = isEnabled,
                    allowReply = allowReply,
                    maxReplyTurns = maxReplyTurns.coerceIn(1, 5)
                )
            )
            existing.id
        } else {
            chatDao.insertMacro(
                AiMacroEntity(
                    personaId = cleanPersonaId,
                    title = cleanTitle,
                    triggerType = MacroTriggerType.APP_OPENED,
                    targetPackage = targetPackage.trim(),
                    targetAppName = cleanAppName,
                    triggerContext = triggerContext.trim(),
                    cooldownMinutes = cooldownMinutes.coerceIn(1, 1440),
                    isEnabled = isEnabled,
                    isGlobal = isGlobal,
                    category = cleanCategory,
                    assignedPersonaIds = cleanAssigned,
                    allowReply = allowReply,
                    maxReplyTurns = maxReplyTurns.coerceIn(1, 5)
                )
            )
        }
    }

    suspend fun setMacroEnabled(macroId: Long, enabled: Boolean) {
        chatDao.setMacroEnabled(macroId, enabled)
    }

    suspend fun moveMacroToCategory(macroId: Long, category: String) {
        val cleanCategory = MacroCategory.normalize(category)
        if (MacroCategory.defaults.none { it.equals(cleanCategory, ignoreCase = true) }) {
            configStore.addCustomMacroCategory(cleanCategory)
        }
        chatDao.updateMacroCategory(macroId, cleanCategory)
    }

    suspend fun updateGlobalMacroAssignments(macroId: Long, targetPersonaIds: List<String>) {
        val existing = chatDao.getMacroById(macroId) ?: return
        val cleanAssigned = targetPersonaIds.map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(",")
        chatDao.updateMacro(
            existing.copy(
                personaId = null,
                isGlobal = true,
                assignedPersonaIds = cleanAssigned
            )
        )
    }

    suspend fun toggleGlobalMacroPersonaLink(macroId: Long, personaId: String, linked: Boolean) {
        val existing = chatDao.getMacroById(macroId) ?: return
        if (!existing.isGlobal) return
        val currentAssigned = existing.parsedAssignedPersonaIds()
        val updatedAssigned = if (currentAssigned.isEmpty()) {
            if (linked) {
                // Already applies to all chats; keep empty or narrow if requested
                emptyList()
            } else {
                // Convert from "all chats" to all known profiles except personaId
                aiProfilesFlow.first().map { it.id }.filterNot { it == personaId }
            }
        } else {
            if (linked) {
                (currentAssigned + personaId).distinct()
            } else {
                currentAssigned.filterNot { it == personaId }
            }
        }
        val shouldDisable = !linked && currentAssigned.isNotEmpty() && updatedAssigned.isEmpty()
        chatDao.updateMacro(
            existing.copy(
                assignedPersonaIds = updatedAssigned.joinToString(","),
                isEnabled = if (shouldDisable) false else existing.isEnabled
            )
        )
    }

    suspend fun cloneMacroToPersonas(macroId: Long, targetPersonaIds: List<String>): Int {
        val source = chatDao.getMacroById(macroId) ?: return 0
        var created = 0
        targetPersonaIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct().forEach { pid ->
            chatDao.insertMacro(
                AiMacroEntity(
                    personaId = pid,
                    title = source.title,
                    triggerType = source.triggerType,
                    targetPackage = source.targetPackage,
                    targetAppName = source.targetAppName,
                    triggerContext = source.triggerContext,
                    cooldownMinutes = source.cooldownMinutes,
                    isEnabled = true,
                    lastTriggeredAt = 0L,
                    isGlobal = false,
                    category = source.category,
                    assignedPersonaIds = ""
                )
            )
            created++
        }
        return created
    }

    suspend fun promoteMacroToGlobal(macroId: Long, assignAllChats: Boolean = true): Long? {
        val source = chatDao.getMacroById(macroId) ?: return null
        if (source.isGlobal) return source.id
        val assigned = if (assignAllChats) "" else source.personaId.orEmpty()
        return chatDao.insertMacro(
            AiMacroEntity(
                personaId = null,
                title = source.title,
                triggerType = source.triggerType,
                targetPackage = source.targetPackage,
                targetAppName = source.targetAppName,
                triggerContext = source.triggerContext,
                cooldownMinutes = source.cooldownMinutes,
                isEnabled = source.isEnabled,
                lastTriggeredAt = 0L,
                isGlobal = true,
                category = source.category,
                assignedPersonaIds = assigned
            )
        )
    }

    suspend fun addMacroCategory(category: String) {
        val clean = category.trim()
        if (clean.isBlank()) return
        if (MacroCategory.defaults.none { it.equals(clean, ignoreCase = true) }) {
            configStore.addCustomMacroCategory(clean)
        }
    }

    suspend fun renameMacroCategory(oldCategory: String, newCategory: String) {
        val cleanOld = oldCategory.trim()
        val cleanNew = newCategory.trim()
        if (cleanOld.isBlank() || cleanNew.isBlank()) return
        if (MacroCategory.defaults.any { it.equals(cleanOld, ignoreCase = true) }) return
        chatDao.renameMacroCategory(cleanOld, cleanNew)
        configStore.renameCustomMacroCategory(cleanOld, cleanNew)
    }

    suspend fun deleteMacroCategory(category: String) {
        val clean = category.trim()
        if (clean.isBlank()) return
        if (MacroCategory.defaults.any { it.equals(clean, ignoreCase = true) }) return
        chatDao.resetMacroCategoryToGeneral(clean)
        configStore.deleteCustomMacroCategory(clean)
    }

    suspend fun deleteMacro(macroId: Long) {
        chatDao.deleteMacroById(macroId)
    }

    suspend fun setMacroOnboardingShown(shown: Boolean = true) {
        configStore.setMacroOnboardingShown(shown)
    }

    suspend fun setBetaWelcomeShown(shown: Boolean = true) {
        configStore.setBetaWelcomeShown(shown)
    }

    suspend fun setAppTutorialShown(shown: Boolean = true) {
        configStore.setAppTutorialShown(shown)
    }

    suspend fun resolveMacroPersona(
        macro: AiMacroEntity,
        overridePersonaId: String? = null
    ): AiProfileEntity {
        val explicitId = overridePersonaId?.trim()?.takeIf { it.isNotBlank() }
        if (explicitId != null) {
            return getProfileOrDefault(explicitId)
        }
        val directId = macro.personaId?.trim()?.takeIf { it.isNotBlank() }
        if (!macro.isGlobal && directId != null) {
            return getProfileOrDefault(directId)
        }
        val assigned = macro.parsedAssignedPersonaIds()
        val latestActiveId = chatDao.getLatestSingleConversationPersonaId()
        if (assigned.isNotEmpty()) {
            val preferredId = if (latestActiveId != null && assigned.contains(latestActiveId)) {
                latestActiveId
            } else {
                assigned.firstOrNull { chatDao.getAiProfile(it) != null } ?: assigned.first()
            }
            return getProfileOrDefault(preferredId)
        }
        if (!latestActiveId.isNullOrBlank()) {
            chatDao.getAiProfile(latestActiveId)?.let { return it }
        }
        return aiProfilesFlow.first().firstOrNull() ?: DefaultAiProfiles.defaults.first()
    }

    suspend fun executeMacroTrigger(
        context: Context,
        macro: AiMacroEntity,
        overridePersonaId: String? = null
    ): Result<String> {
        val config = configStore.configFlow.first()
        val profile = resolveMacroPersona(macro, overridePersonaId)
        val isObsessive = RelationshipStatsLogic.isObsessiveLoveActive(
            profile = profile,
            justCharacterEventEnabled = config.justCharacterEventEnabled
        )
        val systemPrompt = DefaultAiProfiles.buildSystemPrompt(profile) +
            DefaultAiProfiles.buildUserContextBlock(config) +
            RelationshipStatsLogic.buildObsessiveContextDirective(
                profile = profile,
                userName = config.userName,
                context = ObsessiveContext.MACRO,
                justCharacterEventEnabled = config.justCharacterEventEnabled
            )

        val generated = aiChatService.generateMacroNotification(
            config = config,
            characterSystemPrompt = systemPrompt,
            macroTitle = macro.title,
            appName = macro.targetAppName,
            packageName = macro.targetPackage,
            triggerContext = macro.triggerContext,
            isObsessiveLove = isObsessive
        )

        val resolvedTextResult = if (generated.isFailure && isObsessive) {
            Result.success(
                RelationshipStatsLogic.buildObsessiveMacroFallback(
                    profile = profile,
                    userName = config.userName,
                    appName = macro.targetAppName
                )
            )
        } else {
            generated
        }

        return resolvedTextResult.fold(
            onSuccess = { notificationText ->
                val now = System.currentTimeMillis()
                chatDao.updateMacroLastTriggered(macro.id, now)

                // Las notificaciones de macros NO modifican ni insertan mensajes en el chat.
                MacroNotificationHelper.postAiMacroNotification(
                    context = context,
                    macro = macro,
                    profile = profile,
                    messageText = notificationText,
                    conversationId = null,
                    isObsessiveLove = isObsessive
                )
                Result.success(notificationText)
            },
            onFailure = { Result.failure(it) }
        )
    }

    suspend fun handleMacroUserReply(
        context: Context,
        macroId: Long,
        personaId: String,
        currentReplyTurn: Int,
        userReplyText: String
    ) {
        val macro = chatDao.getMacroById(macroId) ?: return
        val profile = chatDao.getAiProfile(personaId) ?: getProfileOrDefault(personaId)
        val config = configStore.configFlow.first()
        val isObsessive = RelationshipStatsLogic.isObsessiveLoveActive(
            profile = profile,
            justCharacterEventEnabled = config.justCharacterEventEnabled
        )

        val systemPrompt = DefaultAiProfiles.buildSystemPrompt(profile) +
            DefaultAiProfiles.buildUserContextBlock(config) +
            RelationshipStatsLogic.buildObsessiveContextDirective(
                profile = profile,
                userName = config.userName,
                context = ObsessiveContext.MACRO,
                justCharacterEventEnabled = config.justCharacterEventEnabled
            )

        val generated = aiChatService.generateMacroReply(
            config = config,
            characterSystemPrompt = systemPrompt,
            macroTitle = macro.title,
            appName = macro.targetAppName,
            userReply = userReplyText,
            isObsessiveLove = isObsessive
        )

        generated.onSuccess { aiReplyText ->
            val nextTurn = currentReplyTurn + 1
            val canReplyAgain = macro.allowReply && nextTurn < macro.maxReplyTurns

            MacroNotificationHelper.postAiMacroNotification(
                context = context,
                macro = macro,
                profile = profile,
                messageText = aiReplyText,
                conversationId = null,
                currentReplyTurn = nextTurn,
                canReply = canReplyAgain,
                isObsessiveLove = isObsessive
            )
        }
    }

    suspend fun generateCallTurn(
        personaId: String,
        isIndependent: Boolean,
        conversationId: Long?,
        userUtterance: String?,
        independentHistory: List<MessageEntity>,
        isOpeningGreeting: Boolean
    ): Result<CallTurnOutput> {
        val config = configStore.configFlow.first()
        val profile = getProfileOrDefault(personaId)
        val pendingMilestone = RelationshipStatsLogic.pendingMilestonePrompt(
            profile = profile,
            deliveredMilestoneKeys = config.deliveredMilestonePromptKeys
        )
        val doNotSaveOffline = config.isOfflineNano &&
            config.offlineChatStorageMode == OfflineChatStorageMode.DO_NOT_SAVE
        val separateOffline = config.isOfflineNano &&
            config.offlineChatStorageMode == OfflineChatStorageMode.SEPARATE_OFFLINE
        val effectiveIndependent = isIndependent || doNotSaveOffline

        val systemPrompt = DefaultAiProfiles.buildCallSystemPrompt(
            profile = profile,
            isIndependent = effectiveIndependent,
            config = config
        )
        val cleanUserText = userUtterance?.trim().orEmpty()

        if (effectiveIndependent) {
            val requestHistory = independentHistory
                .filter { it.role == MessageRole.USER || it.role == MessageRole.ASSISTANT }
                .toMutableList()

            if (cleanUserText.isNotBlank()) {
                requestHistory.add(
                    MessageEntity(
                        conversationId = 0L,
                        role = MessageRole.USER,
                        content = cleanUserText,
                        timestamp = System.currentTimeMillis()
                    )
                )
            } else if (isOpeningGreeting && (requestHistory.isEmpty() || requestHistory.last().role == MessageRole.ASSISTANT)) {
                requestHistory.add(
                    MessageEntity(
                        conversationId = 0L,
                        role = MessageRole.USER,
                        content = "(Acabas de contestar la llamada telefónica de voz del usuario. Responde el teléfono con un saludo natural en personaje.)",
                        timestamp = System.currentTimeMillis()
                    )
                )
            }

            return aiChatService.generateReply(
                config = config,
                systemPrompt = systemPrompt,
                history = requestHistory
            ).map { rawReply ->
                val cleanReply = applyCalendarAndStatsDirectives(
                    profile = profile,
                    userText = cleanUserText,
                    rawReply = rawReply.trim(),
                    persistBaseEffects = !doNotSaveOffline && !separateOffline
                )
                if (pendingMilestone != null && cleanReply.isNotBlank()) {
                    configStore.markMilestonePromptDelivered(profile.id, pendingMilestone.percent)
                }
                CallTurnOutput(aiReply = cleanReply, resolvedConversationId = null)
            }
        }

        // Integrated mode: persist spoken turns directly into Room chat in real time.
        val resolvedConv = conversationId?.let { chatDao.getConversation(it) }
            ?.takeIf { !it.isGroup && it.isOfflineOnly == separateOffline }
            ?: chatDao.getLatestConversationForPersona(profile.id, separateOffline)
                ?.takeIf { !it.isGroup }

        val targetConvId = resolvedConv?.id ?: createConversation(profile, isOfflineOnly = separateOffline)
        val now = System.currentTimeMillis()

        var insertedUserMessageId: Long? = null
        if (cleanUserText.isNotBlank()) {
            insertedUserMessageId = chatDao.insertMessage(
                MessageEntity(
                    conversationId = targetConvId,
                    role = MessageRole.USER,
                    content = cleanUserText,
                    timestamp = now
                )
            )
            chatDao.getConversation(targetConvId)?.let { conv ->
                val updatedTitle = if (!conv.isGroup && !conv.isVisualNovel) {
                    conv.personaName.ifBlank { conv.title }
                } else {
                    conv.title
                }
                chatDao.updateConversation(
                    conv.copy(
                        title = updatedTitle,
                        lastMessagePreview = "Tú: ${cleanUserText.replace('\n', ' ')}",
                        updatedAt = now
                    )
                )
            }
        }

        val dbHistory = chatDao.getMessagesOnce(targetConvId)
            .filter { it.role == MessageRole.USER || it.role == MessageRole.ASSISTANT }
            .toMutableList()

        if (isOpeningGreeting && (dbHistory.isEmpty() || dbHistory.last().role == MessageRole.ASSISTANT)) {
            dbHistory.add(
                MessageEntity(
                    conversationId = targetConvId,
                    role = MessageRole.USER,
                    content = "(Acabas de contestar la llamada de voz del usuario desde este chat. Saluda al contestar el teléfono manteniendo la continuidad del chat y tu personaje.)",
                    timestamp = now
                )
            )
        }

        val replyResult = aiChatService.generateReply(
            config = config,
            systemPrompt = systemPrompt,
            history = dbHistory
        )

        return replyResult.map { rawReply ->
            val reply = applyCalendarAndStatsDirectives(
                profile = profile,
                userText = cleanUserText,
                rawReply = rawReply.trim(),
                userMessageId = insertedUserMessageId,
                persistBaseEffects = !separateOffline
            )
            if (pendingMilestone != null && reply.isNotBlank()) {
                configStore.markMilestonePromptDelivered(profile.id, pendingMilestone.percent)
            }
            val replyTime = System.currentTimeMillis()
            chatDao.insertMessage(
                MessageEntity(
                    conversationId = targetConvId,
                    role = MessageRole.ASSISTANT,
                    content = reply,
                    timestamp = replyTime,
                    modelUsed = config.model,
                    senderPersonaId = profile.id
                )
            )
            chatDao.getConversation(targetConvId)?.let { conv ->
                chatDao.updateConversation(
                    conv.copy(
                        lastMessagePreview = reply.replace('\n', ' '),
                        updatedAt = replyTime
                    )
                )
            }
            CallTurnOutput(aiReply = reply, resolvedConversationId = targetConvId)
        }
    }

    // --- Calendar Events & Relationship Progression ---
    suspend fun updateRelationshipStage(personaId: String, stage: String) {
        chatDao.updateAiRelationshipStage(personaId, stage)
    }

    suspend fun resetRelationshipStats(personaId: String) {
        chatDao.updateAiRelationshipStats(
            personaId = personaId,
            affection = 20,
            disgust = 0,
            relationshipProgress = 10,
            stage = RelationshipStage.ACQUAINTANCES
        )
        configStore.clearMilestonePromptsForPersona(personaId)
    }

    suspend fun updateAiDeveloperConsole(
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
        val safeAffection = affection.coerceIn(0, RelationshipStatsSnapshot.MAX_AFFECTION)
        val safeDisgust = disgust.coerceIn(0, RelationshipStatsSnapshot.MAX_DISGUST)
        val safeProgress = RelationshipStatsLogic.clampProgress(relationshipProgress, safeAffection)
        chatDao.updateAiDeveloperConsole(
            personaId = personaId,
            affection = safeAffection,
            disgust = safeDisgust,
            relationshipProgress = safeProgress,
            stage = stage,
            botUserPerception = botUserPerception.trim(),
            isNsfwAllowed = isNsfwAllowed,
            tagline = tagline.trim().ifBlank { "Personaje de roleplay" },
            personality = personality.trim(),
            behaviorInstructions = behaviorInstructions.trim()
        )
        configStore.syncMilestonePromptsWithProgress(personaId, safeProgress)
    }

    suspend fun saveCalendarEvent(
        existingId: Long?,
        personaId: String,
        dateKey: String,
        title: String,
        description: String,
        authorType: String = CalendarEventAuthor.SHARED,
        moodTag: String = "",
        includeAiComment: Boolean = false
    ): Result<Long> {
        val cleanTitle = title.trim().ifBlank { "Evento importante" }
        var finalDescription = description.trim()

        if (includeAiComment) {
            val config = configStore.configFlow.first()
            val profile = getProfileOrDefault(personaId)
            val isObsessive = RelationshipStatsLogic.isObsessiveLoveActive(
                profile = profile,
                justCharacterEventEnabled = config.justCharacterEventEnabled
            )
            val systemPrompt = DefaultAiProfiles.buildSystemPrompt(profile) +
                DefaultAiProfiles.buildUserContextBlock(config) +
                RelationshipStatsLogic.buildObsessiveContextDirective(
                    profile = profile,
                    userName = config.userName,
                    context = ObsessiveContext.CALENDAR,
                    justCharacterEventEnabled = config.justCharacterEventEnabled
                )
            val commentResult = aiChatService.generateEventComment(
                config = config,
                characterSystemPrompt = systemPrompt,
                eventTitle = cleanTitle,
                eventDescription = finalDescription,
                dateKey = dateKey,
                isObsessiveLove = isObsessive
            )
            commentResult.onSuccess { comment ->
                if (comment.isNotBlank()) {
                    finalDescription = if (finalDescription.isBlank()) {
                        "${profile.name}: $comment"
                    } else {
                        "$finalDescription\n\n${profile.name}: $comment"
                    }
                }
            }
        }

        val existing = existingId?.let { chatDao.getCalendarEventById(it) }
        val savedId = if (existing != null) {
            chatDao.updateCalendarEvent(
                existing.copy(
                    dateKey = dateKey,
                    title = cleanTitle,
                    description = finalDescription,
                    moodTag = moodTag.trim()
                )
            )
            existing.id
        } else {
            chatDao.insertCalendarEvent(
                CalendarEventEntity(
                    personaId = personaId,
                    dateKey = dateKey,
                    title = cleanTitle,
                    description = finalDescription,
                    authorType = authorType,
                    moodTag = moodTag.trim()
                )
            )
        }
        return Result.success(savedId)
    }

    suspend fun deleteCalendarEvent(eventId: Long) {
        chatDao.deleteCalendarEventById(eventId)
    }

    suspend fun generateAiCalendarMemory(
        personaId: String,
        dateKey: String
    ): Result<CalendarEventEntity> {
        val config = configStore.configFlow.first()
        val profile = getProfileOrDefault(personaId)
        val isObsessive = RelationshipStatsLogic.isObsessiveLoveActive(
            profile = profile,
            justCharacterEventEnabled = config.justCharacterEventEnabled
        )
        val systemPrompt = DefaultAiProfiles.buildSystemPrompt(profile) +
            DefaultAiProfiles.buildUserContextBlock(config) +
            RelationshipStatsLogic.buildObsessiveContextDirective(
                profile = profile,
                userName = config.userName,
                context = ObsessiveContext.CALENDAR,
                justCharacterEventEnabled = config.justCharacterEventEnabled
            )

        val latestConv = chatDao.getLatestConversationForPersona(personaId)
        val recentMsgs = latestConv?.let { chatDao.getMessagesOnce(it.id) }
            .orEmpty()
            .filter { it.role == MessageRole.USER || it.role == MessageRole.ASSISTANT }
            .takeLast(14)
        val recentSummary = recentMsgs.joinToString("\n") { msg ->
            val who = if (msg.role == MessageRole.USER) "Usuario" else profile.name
            "$who: ${msg.content.take(200)}"
        }

        val existingDayEvents = chatDao.getCalendarEventsForDateOnce(personaId, dateKey)
        val existingSummary = existingDayEvents.joinToString("\n") {
            "- ${it.title}: ${it.description.take(120)}"
        }

        val generated = aiChatService.generateCalendarMemory(
            config = config,
            characterSystemPrompt = systemPrompt,
            characterName = profile.name,
            dateKey = dateKey,
            recentMessagesSummary = recentSummary,
            existingDayEventsSummary = existingSummary,
            currentRelationshipStage = profile.relationshipStage,
            isObsessiveLove = isObsessive
        )

        return generated.map { memory ->
            memory.relationshipStage?.let { newStage ->
                chatDao.updateAiRelationshipStage(personaId, newStage)
            }
            val entity = CalendarEventEntity(
                personaId = personaId,
                dateKey = dateKey,
                title = memory.title,
                description = memory.description,
                authorType = CalendarEventAuthor.AI,
                moodTag = memory.moodTag
            )
            val insertedId = chatDao.insertCalendarEvent(entity)
            entity.copy(id = insertedId)
        }
    }

    suspend fun evaluateRelationshipWithAi(personaId: String): Result<String> {
        val config = configStore.configFlow.first()
        val profile = getProfileOrDefault(personaId)
        val systemPrompt = DefaultAiProfiles.buildSystemPrompt(profile) +
            DefaultAiProfiles.buildUserContextBlock(config)

        val latestConv = chatDao.getLatestConversationForPersona(personaId)
        val recentMsgs = latestConv?.let { chatDao.getMessagesOnce(it.id) }
            .orEmpty()
            .filter { it.role == MessageRole.USER || it.role == MessageRole.ASSISTANT }
            .takeLast(16)
        val recentSummary = recentMsgs.joinToString("\n") { msg ->
            val who = if (msg.role == MessageRole.USER) "Usuario" else profile.name
            "$who: ${msg.content.take(180)}"
        }

        val events = chatDao.getCalendarEventsForPersonaOnce(personaId).take(10)
        val eventsSummary = events.joinToString("\n") {
            "${it.dateKey} - ${it.title}: ${it.description.take(120)}"
        }

        val result = aiChatService.evaluateRelationshipStage(
            config = config,
            characterSystemPrompt = systemPrompt,
            recentMessagesSummary = recentSummary,
            calendarEventsSummary = eventsSummary,
            currentStage = profile.relationshipStage
        )
        return result.onSuccess { stage ->
            chatDao.updateAiRelationshipStage(personaId, stage)
        }
    }

    suspend fun saveChatMomentToCalendar(
        personaId: String,
        momentText: String,
        dateKey: String = todayDateKey()
    ): CalendarEventEntity {
        val clean = momentText.trim()
        val title = clean.replace('\n', ' ').take(40).let {
            if (clean.length > 40) "$it…" else it
        }.ifBlank { "Momento del chat" }
        val event = CalendarEventEntity(
            personaId = personaId,
            dateKey = dateKey,
            title = title,
            description = clean,
            authorType = CalendarEventAuthor.SHARED,
            moodTag = "Chat"
        )
        val insertedId = chatDao.insertCalendarEvent(event)
        return event.copy(id = insertedId)
    }

    // --- Chat Reminders & App Update Support ---
    suspend fun setChatReminderEnabled(enabled: Boolean) {
        configStore.setChatReminderEnabled(enabled)
    }

    suspend fun setChatReminderIntervalHours(hours: Int) {
        configStore.setChatReminderIntervalHours(hours)
    }

    suspend fun recordUserActivity(timestampMillis: Long = System.currentTimeMillis()): ApiConfig {
        configStore.recordUserActivity(timestampMillis)
        return configStore.configFlow.first()
    }

    /**
     * Checks if the app was updated from a previous version and records the new version metadata
     * without resetting any Room tables, DataStore settings, or user/AI files.
     * Returns the new versionName if an upgrade from a previous version occurred.
     */
    enum class AppUpdateStatus {
        UP_TO_DATE,
        NOTICE,
        FORCE_UPDATE_REQUIRED
    }

    data class AppUpdateResult(
        val status: AppUpdateStatus,
        val previousVersionName: String,
        val currentVersionName: String,
        val latestVersionName: String = "",
        val patreonUrl: String = AppVersionPolicy.DEFAULT_PATREON_URL
    )

    suspend fun checkAppUpdateStatus(versionCode: Int, versionName: String): AppUpdateResult {
        configStore.migrateLegacyBaseModelIfNeeded()
        val current = configStore.configFlow.first()
        val prevCode = current.lastKnownVersionCode
        val prevName = current.lastKnownVersionName.ifBlank { versionName }

        val policy = remoteConfigService?.fetchAppVersionPolicy() ?: AppVersionPolicy(
            minRequiredVersionCode = 1L,
            latestVersionCode = versionCode.toLong(),
            minRequiredVersionName = "0.1.0",
            latestVersionName = versionName
        )

        val isBehindByRemoteConfig = policy.isOutdatedVersion(versionCode, versionName)
        val hasRecordedNewerLocalVersion = prevCode > versionCode ||
            (current.lastKnownVersionName.isNotBlank() &&
                AppVersionPolicy.isSemanticVersionOlder(versionName, current.lastKnownVersionName))

        if (isBehindByRemoteConfig || hasRecordedNewerLocalVersion) {
            val targetLatest = when {
                isBehindByRemoteConfig && policy.latestVersionName.isNotBlank() -> policy.latestVersionName
                hasRecordedNewerLocalVersion && current.lastKnownVersionName.isNotBlank() -> current.lastKnownVersionName
                else -> versionName
            }
            return AppUpdateResult(
                status = AppUpdateStatus.FORCE_UPDATE_REQUIRED,
                previousVersionName = prevName,
                currentVersionName = versionName,
                latestVersionName = targetLatest,
                patreonUrl = policy.patreonUrl
            )
        }

        if (prevCode == 0) {
            configStore.recordCurrentAppVersion(versionCode, versionName)
            return AppUpdateResult(
                status = AppUpdateStatus.UP_TO_DATE,
                previousVersionName = versionName,
                currentVersionName = versionName,
                latestVersionName = policy.latestVersionName,
                patreonUrl = policy.patreonUrl
            )
        }

        if (versionCode > prevCode || AppVersionPolicy.isSemanticVersionOlder(prevName, versionName)) {
            configStore.recordCurrentAppVersion(versionCode, versionName)
            return AppUpdateResult(
                status = AppUpdateStatus.NOTICE,
                previousVersionName = prevName,
                currentVersionName = versionName,
                latestVersionName = policy.latestVersionName,
                patreonUrl = policy.patreonUrl
            )
        }

        return AppUpdateResult(
            status = AppUpdateStatus.UP_TO_DATE,
            previousVersionName = prevName,
            currentVersionName = versionName,
            latestVersionName = policy.latestVersionName,
            patreonUrl = policy.patreonUrl
        )
    }

    suspend fun recordAppUpdateAcknowledged(versionCode: Int, versionName: String) {
        configStore.recordCurrentAppVersion(versionCode, versionName)
    }

    suspend fun checkAndRecordAppUpdate(versionCode: Int, versionName: String): String? {
        val result = checkAppUpdateStatus(versionCode, versionName)
        return if (result.status == AppUpdateStatus.NOTICE) result.currentVersionName else null
    }

    // --- User Canvas Notebook ---
    suspend fun ensureDefaultNotebookPage() {
        if (chatDao.getUserNotebookPagesOnce().isEmpty()) {
            val now = System.currentTimeMillis()
            chatDao.insertUserNotebookPage(
                UserNotebookPageEntity(
                    pageOrder = 0,
                    title = "",
                    noteText = "",
                    coverColorId = NotebookCoverStyle.ROSE,
                    paperStyle = NotebookPaperStyle.LINED,
                    strokesJson = "[]",
                    stickersJson = "[]",
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
    }

    suspend fun createUserNotebookPage(
        coverColorId: String = NotebookCoverStyle.ROSE,
        paperStyle: String = NotebookPaperStyle.LINED
    ): Long {
        val existing = chatDao.getUserNotebookPagesOnce()
        val nextOrder = (existing.maxOfOrNull { it.pageOrder } ?: -1) + 1
        val now = System.currentTimeMillis()
        return chatDao.insertUserNotebookPage(
            UserNotebookPageEntity(
                pageOrder = nextOrder,
                title = "",
                noteText = "",
                coverColorId = coverColorId,
                paperStyle = paperStyle,
                strokesJson = "[]",
                stickersJson = "[]",
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun saveUserNotebookPage(page: UserNotebookPageEntity) {
        chatDao.updateUserNotebookPage(page.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteUserNotebookPage(pageId: Long) {
        val all = chatDao.getUserNotebookPagesOnce()
        if (all.size <= 1) return
        chatDao.deleteUserNotebookPageById(pageId)
    }

    // --- AI Personal Diaries (1 page per day, bot-editable, page 1 based on openingPrompt) ---
    private suspend fun getConversationsWithPersona(personaId: String): List<ConversationEntity> {
        val all = chatDao.getAllConversationsOrderedOnce()
        return all.filter { conv ->
            (!conv.isGroup && conv.personaId == personaId) ||
                (conv.isGroup && conv.parsedParticipantIds().contains(personaId))
        }
    }

    private suspend fun getMessagesForPersona(
        personaId: String,
        includeOfflineOnly: Boolean
    ): List<MessageEntity> {
        val convs = getConversationsWithPersona(personaId).filter {
            includeOfflineOnly || !it.isOfflineOnly
        }
        return convs.flatMap { conv ->
            chatDao.getMessagesOnce(conv.id).filter { msg ->
                (msg.role == MessageRole.USER || msg.role == MessageRole.ASSISTANT) &&
                    (!conv.isGroup || msg.role == MessageRole.USER || msg.senderPersonaId == personaId)
            }
        }.sortedBy { it.timestamp }
    }

    private fun buildDeterministicOriginDiaryPage(
        profile: AiProfileEntity,
        dateKey: String,
        userName: String
    ): AiDiaryPageEntity {
        val displayUser = userName.trim().ifBlank { "ti" }
        val opening = profile.openingPrompt.trim()
        val title = if (userName.isNotBlank()) {
            "El día que conocí a $displayUser"
        } else {
            "Nuestro primer encuentro"
        }
        val content = buildString {
            if (opening.isNotBlank()) {
                append("Hoy empecé a escribir este diario porque todavía tengo muy presente cómo nos conocimos: ")
                append("\"$opening\"\n\n")
                append("Desde ese primer momento sentí algo especial en el aire. Como ${profile.tagline.lowercase()}, ")
                append("me dio mucha curiosidad descubrir cómo seguiría nuestra historia.")
            } else {
                append("Hoy fue el primer día que crucé palabras con $displayUser. ")
                append("Todavía nos estamos conociendo, pero ya me intriga saber qué conversaciones y recuerdos compartiremos en las próximas páginas.")
            }
        }
        val now = System.currentTimeMillis()
        return AiDiaryPageEntity(
            personaId = profile.id,
            dateKey = dateKey,
            pageNumber = 1,
            isOriginPage = true,
            title = title.take(72),
            content = content,
            moodTag = "Curioso",
            revisionCount = 0,
            lastSyncedMsgTimestamp = 0L,
            createdAt = now,
            updatedAt = now
        )
    }

    suspend fun ensureOriginDiaryPageForPersona(
        personaId: String,
        forceAiRewrite: Boolean = false
    ): Result<AiDiaryPageEntity?> {
        val config = configStore.configFlow.first()
        val profile = chatDao.getAiProfile(personaId) ?: return Result.success(null)
        val conversations = getConversationsWithPersona(personaId)
        val existingOrigin = chatDao.getOriginDiaryPageOnce(personaId)
        if (conversations.isEmpty() && existingOrigin == null) {
            return Result.success(null)
        }

        val includeOffline = config.isOfflineNano &&
            config.offlineChatStorageMode == OfflineChatStorageMode.SEPARATE_OFFLINE
        val earliestConvTime = conversations.minOfOrNull { it.createdAt } ?: System.currentTimeMillis()
        val originDateKey = existingOrigin?.dateKey ?: dateKeyForMillis(earliestConvTime)

        val currentOrigin = if (existingOrigin != null) {
            existingOrigin
        } else {
            val sameDateExisting = chatDao.getAiDiaryPageByDateOnce(personaId, originDateKey)
            if (sameDateExisting != null) {
                val promoted = sameDateExisting.copy(isOriginPage = true, pageNumber = 1)
                chatDao.updateAiDiaryPage(promoted)
                promoted
            } else {
                val seed = buildDeterministicOriginDiaryPage(profile, originDateKey, config.userName)
                val insertedId = chatDao.insertAiDiaryPage(seed)
                seed.copy(id = insertedId)
            }
        }

        if (!config.isAiReady) {
            return if (forceAiRewrite) {
                Result.failure(
                    IllegalStateException("Configura tu API key o modo sin conexión para redactar el diario.")
                )
            } else {
                Result.success(currentOrigin)
            }
        }

        val shouldGenerateWithAi = forceAiRewrite || currentOrigin.revisionCount == 0
        if (!shouldGenerateWithAi) {
            return Result.success(currentOrigin)
        }

        val allMsgs = getMessagesForPersona(personaId, includeOfflineOnly = includeOffline)
        val firstMsgs = allMsgs.take(6)
        val firstSummary = firstMsgs.joinToString("\n") { msg ->
            val who = if (msg.role == MessageRole.USER) {
                config.userName.trim().ifBlank { "Usuario" }
            } else {
                profile.displayName()
            }
            "$who: ${msg.content.ifBlank { "[Imagen]" }.take(180)}"
        }
        val isObsessive = RelationshipStatsLogic.isObsessiveLoveActive(
            profile = profile,
            justCharacterEventEnabled = config.justCharacterEventEnabled
        )
        val systemPrompt = DefaultAiProfiles.buildSystemPrompt(profile) +
            DefaultAiProfiles.buildUserContextBlock(config) +
            RelationshipStatsLogic.buildObsessiveContextDirective(
                profile = profile,
                userName = config.userName,
                context = ObsessiveContext.DIARY,
                justCharacterEventEnabled = config.justCharacterEventEnabled
            )

        val generated = aiChatService.generateOriginDiaryPage(
            config = config,
            characterSystemPrompt = systemPrompt,
            characterName = profile.displayName(),
            openingPrompt = profile.openingPrompt,
            userName = config.userName,
            firstMessagesSummary = firstSummary,
            dateKey = currentOrigin.dateKey,
            isObsessiveLove = isObsessive
        )

        return generated.map { pageData ->
            val latestOriginMsgTs = firstMsgs.lastOrNull()?.timestamp ?: currentOrigin.lastSyncedMsgTimestamp
            val updated = currentOrigin.copy(
                title = pageData.title,
                content = pageData.content,
                moodTag = pageData.moodTag,
                revisionCount = maxOf(1, currentOrigin.revisionCount + 1),
                lastSyncedMsgTimestamp = maxOf(currentOrigin.lastSyncedMsgTimestamp, latestOriginMsgTs),
                updatedAt = System.currentTimeMillis()
            )
            chatDao.updateAiDiaryPage(updated)
            updated
        }
    }

    suspend fun syncTodayAiDiaryPage(
        personaId: String,
        forceEdit: Boolean = false,
        isBackgroundAuto: Boolean = false
    ): Result<AiDiaryPageEntity?> {
        val originResult = ensureOriginDiaryPageForPersona(personaId, forceAiRewrite = false)
        val originPage = originResult.getOrNull() ?: return Result.success(null)

        val config = configStore.configFlow.first()
        val profile = chatDao.getAiProfile(personaId) ?: return Result.success(originPage)
        val includeOffline = config.isOfflineNano &&
            config.offlineChatStorageMode == OfflineChatStorageMode.SEPARATE_OFFLINE
        val allMsgs = getMessagesForPersona(personaId, includeOfflineOnly = includeOffline)
        val todayKey = todayDateKey()
        val startOfToday = startOfTodayMillis()
        val todayMsgs = allMsgs.filter { it.timestamp >= startOfToday }
        val latestTodayMsgTs = todayMsgs.maxOfOrNull { it.timestamp } ?: 0L

        val existingToday = chatDao.getAiDiaryPageByDateOnce(personaId, todayKey)

        val isObsessive = RelationshipStatsLogic.isObsessiveLoveActive(
            profile = profile,
            justCharacterEventEnabled = config.justCharacterEventEnabled
        )
        if (!config.isAiReady) {
            if (!forceEdit && isObsessive && existingToday == null) {
                val (obsTitle, obsMood, obsContent) = RelationshipStatsLogic.buildObsessiveDiaryEntry(
                    profile = profile,
                    userName = config.userName,
                    dateKey = todayKey
                )
                val now = System.currentTimeMillis()
                val existingPages = chatDao.getAiDiaryPagesForPersonaOnce(personaId)
                val nextPageNumber = (existingPages.maxOfOrNull { it.pageNumber } ?: 0) + 1
                val created = AiDiaryPageEntity(
                    personaId = personaId,
                    dateKey = todayKey,
                    pageNumber = nextPageNumber,
                    isOriginPage = false,
                    title = obsTitle,
                    content = obsContent,
                    moodTag = obsMood,
                    revisionCount = 1,
                    lastSyncedMsgTimestamp = latestTodayMsgTs,
                    createdAt = now,
                    updatedAt = now
                )
                val insertedId = chatDao.insertAiDiaryPage(created)
                return Result.success(created.copy(id = insertedId))
            }
            return if (forceEdit) {
                Result.failure(
                    IllegalStateException("Configura tu API key o modo sin conexión para que ${profile.displayName()} escriba su página de hoy.")
                )
            } else {
                Result.success(existingToday ?: originPage)
            }
        }

        if (isBackgroundAuto && existingToday != null) {
            val newMsgsCount = todayMsgs.count { it.timestamp > existingToday.lastSyncedMsgTimestamp }
            val elapsed = System.currentTimeMillis() - existingToday.updatedAt
            if (newMsgsCount < 2 || elapsed < 45_000L) {
                return Result.success(existingToday)
            }
        }

        if (!forceEdit) {
            if (existingToday == null && todayMsgs.isEmpty()) {
                return Result.success(originPage)
            }
            if (existingToday != null &&
                latestTodayMsgTs <= existingToday.lastSyncedMsgTimestamp &&
                existingToday.revisionCount > 0
            ) {
                return Result.success(existingToday)
            }
        }

        val contextMsgs = if (todayMsgs.isNotEmpty()) {
            todayMsgs.takeLast(14)
        } else {
            allMsgs.takeLast(10)
        }
        val summary = contextMsgs.joinToString("\n") { msg ->
            val who = if (msg.role == MessageRole.USER) {
                config.userName.trim().ifBlank { "Usuario" }
            } else {
                profile.displayName()
            }
            "$who: ${msg.content.ifBlank { "[Imagen]" }.take(200)}"
        }
        val stageLabel = when (profile.relationshipStage) {
            RelationshipStage.MORE_THAN_FRIENDS -> "Algo más que amigos"
            RelationshipStage.FRIENDS -> "Amigos"
            else -> "Conocidos"
        }
        val systemPrompt = DefaultAiProfiles.buildSystemPrompt(profile) +
            DefaultAiProfiles.buildUserContextBlock(config) +
            RelationshipStatsLogic.buildObsessiveContextDirective(
                profile = profile,
                userName = config.userName,
                context = ObsessiveContext.DIARY,
                justCharacterEventEnabled = config.justCharacterEventEnabled
            )

        val isOriginDay = existingToday?.isOriginPage == true || originPage.dateKey == todayKey
        val generated = aiChatService.generateOrUpdateDailyDiaryPage(
            config = config,
            characterSystemPrompt = systemPrompt,
            characterName = profile.displayName(),
            dateKey = todayKey,
            existingTodayContent = existingToday?.content,
            existingTodayTitle = existingToday?.title,
            recentMessagesSummary = summary,
            relationshipStage = stageLabel,
            isOriginDayEdit = isOriginDay,
            openingPrompt = profile.openingPrompt,
            isObsessiveLove = isObsessive
        )

        return generated.map { pageData ->
            val now = System.currentTimeMillis()
            val syncTs = maxOf(latestTodayMsgTs, existingToday?.lastSyncedMsgTimestamp ?: 0L)
            if (existingToday != null) {
                val edited = existingToday.copy(
                    title = pageData.title,
                    content = pageData.content,
                    moodTag = pageData.moodTag,
                    revisionCount = existingToday.revisionCount + 1,
                    lastSyncedMsgTimestamp = syncTs,
                    updatedAt = now
                )
                chatDao.updateAiDiaryPage(edited)
                edited
            } else {
                val existingPages = chatDao.getAiDiaryPagesForPersonaOnce(personaId)
                val nextPageNumber = (existingPages.maxOfOrNull { it.pageNumber } ?: 0) + 1
                val created = AiDiaryPageEntity(
                    personaId = personaId,
                    dateKey = todayKey,
                    pageNumber = nextPageNumber,
                    isOriginPage = false,
                    title = pageData.title,
                    content = pageData.content,
                    moodTag = pageData.moodTag,
                    revisionCount = 1,
                    lastSyncedMsgTimestamp = syncTs,
                    createdAt = now,
                    updatedAt = now
                )
                val insertedId = chatDao.insertAiDiaryPage(created)
                created.copy(id = insertedId)
            }
        }
    }

    suspend fun ensureDiariesForAllConversedPersonas() {
        val convs = chatDao.getAllConversationsOrderedOnce()
        val personaIds = linkedSetOf<String>()
        convs.forEach { conv ->
            if (conv.isGroup) {
                personaIds.addAll(conv.parsedParticipantIds())
            } else if (conv.personaId.isNotBlank()) {
                personaIds.add(conv.personaId)
            }
        }
        personaIds.forEach { pid ->
            ensureOriginDiaryPageForPersona(pid, forceAiRewrite = false)
        }
    }

    // --- Visual Novels (Interactive Choice-Only Stories) ---
    suspend fun getExistingVisualNovelForPersona(
        personaId: String,
        isOfflineOnly: Boolean
    ): ConversationEntity? = chatDao.getLatestVisualNovelForPersona(personaId, isOfflineOnly)

    suspend fun createVisualNovelConversation(
        profile: AiProfileEntity,
        isOfflineOnly: Boolean = false
    ): Long {
        val now = System.currentTimeMillis()
        val displayName = profile.displayName()
        val openingPreview = profile.openingPrompt.trim().ifBlank { "Novela visual interactiva" }
        return chatDao.insertConversation(
            ConversationEntity(
                title = "Novela · $displayName",
                personaId = profile.id,
                personaName = displayName,
                personaTagline = profile.tagline,
                lastMessagePreview = openingPreview.replace('\n', ' '),
                updatedAt = now,
                createdAt = now,
                isOfflineOnly = isOfflineOnly,
                isVisualNovel = true
            )
        )
    }

    suspend fun generateVisualNovelOpening(conversationId: Long): Result<Unit> {
        val config = configStore.configFlow.first()
        val conversation = chatDao.getConversation(conversationId)
            ?: return Result.failure(IllegalStateException("Novela no encontrada."))
        val existingMsgs = chatDao.getMessagesOnce(conversationId)
        if (existingMsgs.any { it.role == MessageRole.ASSISTANT }) {
            return Result.success(Unit)
        }
        // Clear stale error messages before generating opening
        existingMsgs.filter { it.role == MessageRole.ERROR }.forEach {
            chatDao.deleteMessageById(it.id)
        }

        val profile = getProfileOrDefault(conversation.personaId)
        val pendingMilestone = RelationshipStatsLogic.pendingMilestonePrompt(
            profile = profile,
            deliveredMilestoneKeys = config.deliveredMilestonePromptKeys
        )
        val systemPrompt = DefaultAiProfiles.buildSystemPrompt(profile) +
            DefaultAiProfiles.buildUserContextBlock(config) +
            RelationshipStatsLogic.buildStatsSystemDirective(
                profile,
                config.deliveredMilestonePromptKeys,
                justCharacterEventEnabled = config.justCharacterEventEnabled
            )

        val rawResult = aiChatService.generateVisualNovelBeatRaw(
            config = config,
            characterSystemPrompt = systemPrompt,
            characterName = profile.displayName(),
            openingPrompt = profile.openingPrompt,
            userName = config.userName,
            userAboutForAi = config.userAboutForAi,
            history = emptyList(),
            isOpeningScene = true,
            chosenOptionText = null
        )

        return rawResult.fold(
            onSuccess = { raw ->
                val cleanedRaw = applyCalendarAndStatsDirectives(
                    profile = profile,
                    userText = profile.openingPrompt.ifBlank { "Inicio de novela visual" },
                    rawReply = raw,
                    persistBaseEffects = !conversation.isOfflineOnly
                )
                val beat = aiChatService.parseVisualNovelResponse(
                    cleanedRaw = cleanedRaw,
                    characterName = profile.displayName(),
                    defaultLocation = "Capítulo 1 · Inicio"
                )
                if (pendingMilestone != null && beat.narration.isNotBlank()) {
                    configStore.markMilestonePromptDelivered(profile.id, pendingMilestone.percent)
                }
                val replyTime = System.currentTimeMillis()
                chatDao.insertMessage(
                    MessageEntity(
                        conversationId = conversationId,
                        role = MessageRole.ASSISTANT,
                        content = beat.narration,
                        timestamp = replyTime,
                        modelUsed = config.model,
                        senderPersonaId = profile.id,
                        choicesJson = VisualNovelJsonCodec.encodeChoices(beat.choices),
                        sceneMood = beat.mood,
                        sceneLocation = beat.location
                    )
                )
                chatDao.updateConversation(
                    conversation.copy(
                        lastMessagePreview = beat.narration.replace('\n', ' '),
                        updatedAt = replyTime
                    )
                )
                Result.success(Unit)
            },
            onFailure = { err ->
                chatDao.insertMessage(
                    MessageEntity(
                        conversationId = conversationId,
                        role = MessageRole.ERROR,
                        content = err.message ?: "No se pudo iniciar la escena de la novela.",
                        timestamp = System.currentTimeMillis()
                    )
                )
                Result.failure(err)
            }
        )
    }

    suspend fun selectVisualNovelChoice(
        conversationId: Long,
        choiceText: String
    ): Result<Unit> {
        val cleanChoice = choiceText.trim()
        if (cleanChoice.isBlank()) return Result.success(Unit)
        val config = configStore.configFlow.first()
        val conversation = chatDao.getConversation(conversationId)
            ?: return Result.failure(IllegalStateException("Novela no encontrada."))

        // Remove trailing error messages if any
        val currentMsgs = chatDao.getMessagesOnce(conversationId)
        currentMsgs.filter { it.role == MessageRole.ERROR }.forEach {
            chatDao.deleteMessageById(it.id)
        }

        val now = System.currentTimeMillis()
        val userMessageId = chatDao.insertMessage(
            MessageEntity(
                conversationId = conversationId,
                role = MessageRole.USER,
                content = cleanChoice,
                timestamp = now
            )
        )
        chatDao.updateConversation(
            conversation.copy(
                lastMessagePreview = "Decisión: $cleanChoice",
                updatedAt = now
            )
        )

        val history = chatDao.getMessagesOnce(conversationId)
            .filter { it.role == MessageRole.USER || it.role == MessageRole.ASSISTANT }
        val profile = getProfileOrDefault(conversation.personaId)
        val pendingMilestone = RelationshipStatsLogic.pendingMilestonePrompt(
            profile = profile,
            deliveredMilestoneKeys = config.deliveredMilestonePromptKeys
        )
        val systemPrompt = DefaultAiProfiles.buildSystemPrompt(profile) +
            DefaultAiProfiles.buildUserContextBlock(config) +
            RelationshipStatsLogic.buildStatsSystemDirective(
                profile,
                config.deliveredMilestonePromptKeys,
                justCharacterEventEnabled = config.justCharacterEventEnabled
            )

        val rawResult = aiChatService.generateVisualNovelBeatRaw(
            config = config,
            characterSystemPrompt = systemPrompt,
            characterName = profile.displayName(),
            openingPrompt = profile.openingPrompt,
            userName = config.userName,
            userAboutForAi = config.userAboutForAi,
            history = history,
            isOpeningScene = false,
            chosenOptionText = cleanChoice
        )

        return rawResult.fold(
            onSuccess = { raw ->
                val cleanedRaw = applyCalendarAndStatsDirectives(
                    profile = profile,
                    userText = cleanChoice,
                    rawReply = raw,
                    userMessageId = userMessageId,
                    persistBaseEffects = !conversation.isOfflineOnly
                )
                val beat = aiChatService.parseVisualNovelResponse(
                    cleanedRaw = cleanedRaw,
                    characterName = profile.displayName()
                )
                if (pendingMilestone != null && beat.narration.isNotBlank()) {
                    configStore.markMilestonePromptDelivered(profile.id, pendingMilestone.percent)
                }
                val replyTime = System.currentTimeMillis()
                chatDao.insertMessage(
                    MessageEntity(
                        conversationId = conversationId,
                        role = MessageRole.ASSISTANT,
                        content = beat.narration,
                        timestamp = replyTime,
                        modelUsed = config.model,
                        senderPersonaId = profile.id,
                        choicesJson = VisualNovelJsonCodec.encodeChoices(beat.choices),
                        sceneMood = beat.mood,
                        sceneLocation = beat.location
                    )
                )
                val latestConv = chatDao.getConversation(conversationId) ?: conversation
                chatDao.updateConversation(
                    latestConv.copy(
                        lastMessagePreview = beat.narration.replace('\n', ' '),
                        updatedAt = replyTime
                    )
                )
                Result.success(Unit)
            },
            onFailure = { err ->
                chatDao.insertMessage(
                    MessageEntity(
                        conversationId = conversationId,
                        role = MessageRole.ERROR,
                        content = err.message ?: "No se pudo continuar la escena.",
                        timestamp = System.currentTimeMillis()
                    )
                )
                Result.failure(err)
            }
        )
    }

    suspend fun retryVisualNovelTurn(conversationId: Long): Result<Unit> {
        val messages = chatDao.getMessagesOnce(conversationId)
        val last = messages.lastOrNull()
        if (last?.role == MessageRole.ERROR) {
            chatDao.deleteMessageById(last.id)
        }
        val cleanMsgs = chatDao.getMessagesOnce(conversationId)
            .filter { it.role == MessageRole.USER || it.role == MessageRole.ASSISTANT }
        if (cleanMsgs.none { it.role == MessageRole.ASSISTANT } &&
            cleanMsgs.none { it.role == MessageRole.USER }
        ) {
            return generateVisualNovelOpening(conversationId)
        }
        val lastUser = cleanMsgs.lastOrNull { it.role == MessageRole.USER }
        val conversation = chatDao.getConversation(conversationId)
            ?: return Result.failure(IllegalStateException("Novela no encontrada."))
        val config = configStore.configFlow.first()
        val profile = getProfileOrDefault(conversation.personaId)
        val pendingMilestone = RelationshipStatsLogic.pendingMilestonePrompt(
            profile = profile,
            deliveredMilestoneKeys = config.deliveredMilestonePromptKeys
        )
        val systemPrompt = DefaultAiProfiles.buildSystemPrompt(profile) +
            DefaultAiProfiles.buildUserContextBlock(config) +
            RelationshipStatsLogic.buildStatsSystemDirective(
                profile,
                config.deliveredMilestonePromptKeys,
                justCharacterEventEnabled = config.justCharacterEventEnabled
            )

        val rawResult = aiChatService.generateVisualNovelBeatRaw(
            config = config,
            characterSystemPrompt = systemPrompt,
            characterName = profile.displayName(),
            openingPrompt = profile.openingPrompt,
            userName = config.userName,
            userAboutForAi = config.userAboutForAi,
            history = cleanMsgs,
            isOpeningScene = lastUser == null,
            chosenOptionText = lastUser?.content
        )

        return rawResult.fold(
            onSuccess = { raw ->
                val cleanedRaw = applyCalendarAndStatsDirectives(
                    profile = profile,
                    userText = lastUser?.content.orEmpty(),
                    rawReply = raw,
                    userMessageId = lastUser?.id,
                    persistBaseEffects = !conversation.isOfflineOnly
                )
                val beat = aiChatService.parseVisualNovelResponse(
                    cleanedRaw = cleanedRaw,
                    characterName = profile.displayName()
                )
                if (pendingMilestone != null && beat.narration.isNotBlank()) {
                    configStore.markMilestonePromptDelivered(profile.id, pendingMilestone.percent)
                }
                val replyTime = System.currentTimeMillis()
                chatDao.insertMessage(
                    MessageEntity(
                        conversationId = conversationId,
                        role = MessageRole.ASSISTANT,
                        content = beat.narration,
                        timestamp = replyTime,
                        modelUsed = config.model,
                        senderPersonaId = profile.id,
                        choicesJson = VisualNovelJsonCodec.encodeChoices(beat.choices),
                        sceneMood = beat.mood,
                        sceneLocation = beat.location
                    )
                )
                chatDao.updateConversation(
                    conversation.copy(
                        lastMessagePreview = beat.narration.replace('\n', ' '),
                        updatedAt = replyTime
                    )
                )
                Result.success(Unit)
            },
            onFailure = { err ->
                chatDao.insertMessage(
                    MessageEntity(
                        conversationId = conversationId,
                        role = MessageRole.ERROR,
                        content = err.message ?: "No se pudo generar la escena.",
                        timestamp = System.currentTimeMillis()
                    )
                )
                Result.failure(err)
            }
        )
    }

    suspend fun generateEphemeralVisualNovelBeat(
        personaId: String,
        history: List<MessageEntity>,
        isOpeningScene: Boolean,
        chosenOptionText: String?
    ): Result<Triple<AiChatService.GeneratedVisualNovelBeat, String, String>> {
        val config = configStore.configFlow.first()
        val profile = getProfileOrDefault(personaId)
        val pendingMilestone = RelationshipStatsLogic.pendingMilestonePrompt(
            profile = profile,
            deliveredMilestoneKeys = config.deliveredMilestonePromptKeys
        )
        val systemPrompt = DefaultAiProfiles.buildSystemPrompt(profile) +
            DefaultAiProfiles.buildUserContextBlock(config) +
            RelationshipStatsLogic.buildStatsSystemDirective(
                profile,
                config.deliveredMilestonePromptKeys,
                justCharacterEventEnabled = config.justCharacterEventEnabled
            )
        return aiChatService.generateVisualNovelBeatRaw(
            config = config,
            characterSystemPrompt = systemPrompt,
            characterName = profile.displayName(),
            openingPrompt = profile.openingPrompt,
            userName = config.userName,
            userAboutForAi = config.userAboutForAi,
            history = history,
            isOpeningScene = isOpeningScene,
            chosenOptionText = chosenOptionText
        ).map { raw ->
            val cleaned = applyCalendarAndStatsDirectives(
                profile = profile,
                userText = chosenOptionText.orEmpty(),
                rawReply = raw,
                persistBaseEffects = false
            )
            val beat = aiChatService.parseVisualNovelResponse(
                cleanedRaw = cleaned,
                characterName = profile.displayName(),
                defaultLocation = if (isOpeningScene) "Capítulo 1 · Inicio" else "Escena actual"
            )
            if (pendingMilestone != null && beat.narration.isNotBlank()) {
                configStore.markMilestonePromptDelivered(profile.id, pendingMilestone.percent)
            }
            Triple(beat, VisualNovelJsonCodec.encodeChoices(beat.choices), config.model)
        }
    }

    // --- Virtual Home ("Casa Virtual") ---

    data class VirtualHomeInteractionResult(
        val dialogue: String,
        val affectionDelta: Int,
        val progressDelta: Int,
        val newProgress: Int,
        val newAffection: Int,
        val unlocked200Hint: Boolean
    )

    data class BabyArrivalCheckResult(
        val companion: VirtualHomeCompanionEntity,
        val justArrived: Boolean
    )

    suspend fun generateVirtualHomeSprites(
        context: Context,
        personaId: String,
        userPhotoPath: String,
        aiPhotoPath: String,
        style: VirtualSpriteStyle
    ): Result<VirtualHomeCompanionEntity> {
        if (userPhotoPath.isBlank() || aiPhotoPath.isBlank()) {
            return Result.failure(
                IllegalArgumentException("Debes subir la imagen de cuerpo completo de ambos personajes.")
            )
        }
        val config = configStore.configFlow.first()
        val profile = getProfileOrDefault(personaId)
        val existingCompanion = chatDao.getVirtualHomeCompanionOnce(personaId)

        val userBmp = AvatarStorage.loadScaledBitmapForAi(userPhotoPath, maxDimension = 640)
        val aiBmp = AvatarStorage.loadScaledBitmapForAi(aiPhotoPath, maxDimension = 640)

        val userFallbackDna = try {
            BitmapSpriteUtils.extractDnaFromFullBodyBitmap(
                bitmap = userBmp,
                fallbackHairHex = "#3A2820",
                fallbackTopHex = "#5A8DEE",
                fallbackBottomHex = "#2E3A54"
            )
        } finally {
            userBmp?.recycle()
        }
        val aiFallbackDna = try {
            BitmapSpriteUtils.extractDnaFromFullBodyBitmap(
                bitmap = aiBmp,
                fallbackHairHex = "#6B3A5B",
                fallbackTopHex = "#EC6F98",
                fallbackBottomHex = "#3D4460"
            )
        } finally {
            aiBmp?.recycle()
        }

        val userLabel = config.userName.ifBlank { "Tú" }
        val aiLabel = profile.displayName()

        val userDna = aiChatService.extractSpriteDnaFromPhoto(
            config = config,
            imagePath = userPhotoPath,
            characterLabel = userLabel,
            fallbackDna = userFallbackDna
        )
        val aiDna = aiChatService.extractSpriteDnaFromPhoto(
            config = config,
            imagePath = aiPhotoPath,
            characterLabel = aiLabel,
            fallbackDna = aiFallbackDna
        )

        // Generate User 2D sprite (AI image-gen when Gemini key is available, else procedural 2D PNG)
        val aiGenUserBmp = aiChatService.generate2DSpriteBitmapWithGemini(
            config = config,
            fullBodyPhotoPath = userPhotoPath,
            style = style,
            characterLabel = userLabel,
            styleReferenceSpritePath = null
        ).getOrNull()

        val newUserSpritePath: String? = if (aiGenUserBmp != null) {
            try {
                AvatarStorage.saveVirtualHomePng(context, aiGenUserBmp, "ai_sprite_user")
            } finally {
                aiGenUserBmp.recycle()
            }
        } else {
            val proc = BitmapSpriteUtils.renderProceduralSpriteBitmap(userDna, isBaby = false)
            try {
                AvatarStorage.saveVirtualHomePng(context, proc, "dna_sprite_user")
            } finally {
                proc.recycle()
            }
        }

        // Generate AI 2D sprite passing User sprite as style reference so both strictly share the same 2D style
        val styleRefForAi = if (newUserSpritePath != null && java.io.File(newUserSpritePath).name.startsWith("ai_sprite_")) {
            newUserSpritePath
        } else {
            null
        }
        val aiGenPartnerBmp = aiChatService.generate2DSpriteBitmapWithGemini(
            config = config,
            fullBodyPhotoPath = aiPhotoPath,
            style = style,
            characterLabel = aiLabel,
            styleReferenceSpritePath = styleRefForAi
        ).getOrNull()

        val newAiSpritePath: String? = if (aiGenPartnerBmp != null) {
            try {
                AvatarStorage.saveVirtualHomePng(context, aiGenPartnerBmp, "ai_sprite_${profile.id}")
            } finally {
                aiGenPartnerBmp.recycle()
            }
        } else {
            val proc = BitmapSpriteUtils.renderProceduralSpriteBitmap(aiDna, isBaby = false)
            try {
                AvatarStorage.saveVirtualHomePng(context, proc, "dna_sprite_${profile.id}")
            } finally {
                proc.recycle()
            }
        }

        // Clean up replaced sprite files cleanly
        if (config.userSpritePath != null && config.userSpritePath != newUserSpritePath) {
            AvatarStorage.deleteVirtualHomeFileIfOwned(config.userSpritePath)
        }
        if (existingCompanion?.aiSpritePath != null && existingCompanion.aiSpritePath != newAiSpritePath) {
            AvatarStorage.deleteVirtualHomeFileIfOwned(existingCompanion.aiSpritePath)
        }

        val userDnaJson = VirtualHomeJsonCodec.encodeDna(userDna)
        val aiDnaJson = VirtualHomeJsonCodec.encodeDna(aiDna)

        configStore.saveUserVirtualHomeSprite(
            fullBodyPhotoPath = userPhotoPath,
            spritePath = newUserSpritePath,
            dnaJson = userDnaJson,
            styleId = style.id
        )

        val now = System.currentTimeMillis()
        val updatedCompanion = (existingCompanion ?: VirtualHomeCompanionEntity(personaId = personaId)).copy(
            personaId = personaId,
            aiFullBodyPhotoPath = aiPhotoPath,
            aiSpritePath = newAiSpritePath,
            aiSpriteDnaJson = aiDnaJson,
            spriteStyleId = style.id,
            updatedAt = now
        )
        chatDao.upsertVirtualHomeCompanion(updatedCompanion)
        return Result.success(updatedCompanion)
    }

    suspend fun saveVirtualHomePositions(
        personaId: String,
        userX: Float,
        userY: Float,
        aiX: Float,
        aiY: Float
    ) {
        val existing = chatDao.getVirtualHomeCompanionOnce(personaId) ?: return
        chatDao.upsertVirtualHomeCompanion(
            existing.copy(
                userPosX = userX.coerceIn(0.08f, 0.92f),
                userPosY = userY.coerceIn(0.32f, 0.92f),
                aiPosX = aiX.coerceIn(0.08f, 0.92f),
                aiPosY = aiY.coerceIn(0.32f, 0.92f),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun performVirtualHomeInteraction(
        personaId: String,
        actionKey: String,
        actionLabel: String
    ): VirtualHomeInteractionResult {
        val config = configStore.configFlow.first()
        val profile = getProfileOrDefault(personaId)
        val companion = chatDao.getVirtualHomeCompanionOnce(personaId)
            ?: VirtualHomeCompanionEntity(personaId = personaId)

        val (rawAffection, rawProgress) = when (actionKey) {
            "hug" -> 28 to 6
            "tea" -> 24 to 5
            "compliment" -> 32 to 7
            "play_baby" -> 35 to 8
            else -> 18 to 4
        }

        val currentSnap = RelationshipStatsLogic.snapshotFromProfile(profile)
        val deltaResult = RelationshipStatsLogic.applyTurnDelta(
            current = currentSnap,
            rawAffectionDelta = rawAffection,
            rawDisgustDelta = 0,
            rawProgressDelta = rawProgress
        )
        val nextStage = RelationshipStatsLogic.inferCalendarStageFromStats(deltaResult.updated)
        chatDao.updateAiRelationshipStats(
            personaId = profile.id,
            affection = deltaResult.updated.affection,
            disgust = deltaResult.updated.disgust,
            relationshipProgress = deltaResult.updated.relationshipProgress,
            stage = nextStage
        )
        recordMilestoneCalendarMemoriesIfCrossed(
            profile = profile,
            previousStats = currentSnap,
            updatedStats = deltaResult.updated
        )

        chatDao.upsertVirtualHomeCompanion(
            companion.copy(
                totalInteractions = companion.totalInteractions + 1,
                updatedAt = System.currentTimeMillis()
            )
        )

        val userDisplay = config.userName.trim().ifBlank { "Tú" }
        val systemPrompt = DefaultAiProfiles.buildSystemPrompt(profile) +
            DefaultAiProfiles.buildUserContextBlock(config) +
            RelationshipStatsLogic.buildMilestoneToneNote(
                deltaResult.updated,
                justCharacterEventEnabled = config.justCharacterEventEnabled
            )

        val aiDialogue = aiChatService.generateVirtualHomeInteractionReply(
            config = config,
            characterSystemPrompt = systemPrompt,
            userName = userDisplay,
            actionLabel = actionLabel,
            relationshipProgress = deltaResult.updated.relationshipProgress,
            hasBaby = companion.hasBaby,
            babyName = companion.babyName
        ).getOrElse {
            buildFallbackHouseDialogue(
                aiName = profile.displayName(),
                userName = userDisplay,
                actionKey = actionKey,
                relationshipProgress = deltaResult.updated.relationshipProgress,
                hasBaby = companion.hasBaby,
                babyName = companion.babyName
            )
        }

        val reached200Now = currentSnap.relationshipProgress < RelationshipStatsSnapshot.MAX_RELATIONSHIP_PROGRESS &&
            deltaResult.updated.relationshipProgress >= RelationshipStatsSnapshot.MAX_RELATIONSHIP_PROGRESS

        return VirtualHomeInteractionResult(
            dialogue = aiDialogue,
            affectionDelta = deltaResult.affectionDelta,
            progressDelta = deltaResult.progressDelta,
            newProgress = deltaResult.updated.relationshipProgress,
            newAffection = deltaResult.updated.affection,
            unlocked200Hint = reached200Now
        )
    }

    private fun buildFallbackHouseDialogue(
        aiName: String,
        userName: String,
        actionKey: String,
        relationshipProgress: Int,
        hasBaby: Boolean,
        babyName: String
    ): String {
        val bName = babyName.ifBlank { "nuestro bebé" }
        if (relationshipProgress >= RelationshipStatsSnapshot.MAX_RELATIONSHIP_PROGRESS && actionKey != "play_baby") {
            return "Con el 200% en nuestro hogar te juro devoción eterna, $userName. Siempre estaré contigo pase lo que pase."
        }
        if (relationshipProgress > RelationshipStatsSnapshot.BASE_RELATIONSHIP_CAP && actionKey != "play_baby") {
            return "Ya superamos el 100%, $userName… y cada día aquí contigo me hace querer dar el siguiente paso juntos."
        }
        return when (actionKey) {
            "hug" -> "¡Ven aquí, $userName! Me encanta abrazarte así en nuestra casita."
            "tea" -> "Preparé este té calentito pensando en ti, $userName. Siéntate conmigo."
            "compliment" -> "Ayy, $userName… siempre sabes cómo hacerme sonrojar en casa."
            "play_baby" -> if (hasBaby) {
                "¡Mira cuánto sonríe $bName cuando juegas con nosotros, $userName!"
            } else {
                "Me encanta pasar este momento tranquilo contigo en casa, $userName."
            }
            else -> "Qué bonito tenerte cerca en casa, $userName. ¿Qué hacemos ahora?"
        }
    }

    suspend fun evaluateVirtualHomeEntryBabyEvent(
        context: Context,
        personaId: String
    ): BabyArrivalCheckResult? {
        val companion = chatDao.getVirtualHomeCompanionOnce(personaId) ?: return null
        if (companion.aiSpritePath.isNullOrBlank()) return null
        val config = configStore.configFlow.first()
        if (config.userSpritePath.isNullOrBlank()) return null

        if (companion.hasBaby) {
            return BabyArrivalCheckResult(companion = companion, justArrived = false)
        }

        val profile = getProfileOrDefault(personaId)
        val snap = RelationshipStatsLogic.snapshotFromProfile(profile)
        if (snap.relationshipProgress < RelationshipStatsSnapshot.MAX_RELATIONSHIP_PROGRESS) {
            return BabyArrivalCheckResult(companion = companion, justArrived = false)
        }

        // Random chance (50%) upon entering Casa Virtual once relationship reaches 200%
        val rollHits = Random.nextFloat() < 0.50f
        if (!rollHits) {
            return BabyArrivalCheckResult(companion = companion, justArrived = false)
        }

        val userDna = VirtualHomeJsonCodec.decodeDna(config.userSpriteDnaJson)
            ?: SpriteCharacterDna()
        val aiDna = VirtualHomeJsonCodec.decodeDna(companion.aiSpriteDnaJson)
            ?: SpriteCharacterDna()
        val style = VirtualSpriteStyle.fromId(companion.spriteStyleId)

        val babyGenetics = BabyGeneticsEngine.generateInheritedBaby(
            userDna = userDna,
            aiDna = aiDna,
            userDisplayName = config.userName.ifBlank { "Tú" },
            aiDisplayName = profile.displayName()
        )
        val defaultBabyName = BabyGeneticsEngine.suggestBabyName(
            userName = config.userName,
            aiName = profile.displayName()
        )

        val aiBabyBmp = aiChatService.generateBabySpriteBitmapWithGemini(
            config = config,
            parent1Path = config.userSpritePath,
            parent2Path = companion.aiSpritePath,
            style = style,
            babySummary = babyGenetics.traitsSummary
        ).getOrNull()

        val babySpritePath = if (aiBabyBmp != null) {
            try {
                AvatarStorage.saveVirtualHomePng(context, aiBabyBmp, "ai_sprite_baby_${profile.id}")
            } finally {
                aiBabyBmp.recycle()
            }
        } else {
            val proc = BitmapSpriteUtils.renderProceduralSpriteBitmap(babyGenetics.dna, isBaby = true)
            try {
                AvatarStorage.saveVirtualHomePng(context, proc, "dna_sprite_baby_${profile.id}")
            } finally {
                proc.recycle()
            }
        }

        val now = System.currentTimeMillis()
        val updated = companion.copy(
            hasBaby = true,
            babyName = defaultBabyName,
            babySpritePath = babySpritePath,
            babyDnaJson = VirtualHomeJsonCodec.encodeBaby(babyGenetics),
            babyTraitsSummary = babyGenetics.traitsSummary,
            babyArrivedAt = now,
            userPosX = 0.24f,
            userPosY = 0.72f,
            aiPosX = 0.44f,
            aiPosY = 0.66f,
            updatedAt = now
        )
        chatDao.upsertVirtualHomeCompanion(updated)
        return BabyArrivalCheckResult(companion = updated, justArrived = true)
    }

    suspend fun updateVirtualHomeBabyName(personaId: String, newName: String) {
        val clean = newName.trim().take(28)
        if (clean.isBlank()) return
        val existing = chatDao.getVirtualHomeCompanionOnce(personaId) ?: return
        chatDao.upsertVirtualHomeCompanion(
            existing.copy(
                babyName = clean,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun getVirtualHomeCompanionOnce(personaId: String): VirtualHomeCompanionEntity? =
        chatDao.getVirtualHomeCompanionOnce(personaId)

    data class MinigameRewardResult(
        val personaId: String,
        val personaName: String,
        val affectionDelta: Int,
        val newAffection: Int,
        val newProgress: Int
    )

    suspend fun awardMinigameAffection(
        personaId: String,
        affectionGain: Int = 10
    ): MinigameRewardResult {
        val profile = getProfileOrDefault(personaId)
        val currentSnap = RelationshipStatsLogic.snapshotFromProfile(profile)
        val deltaResult = RelationshipStatsLogic.applyTurnDelta(
            current = currentSnap,
            rawAffectionDelta = affectionGain.coerceAtLeast(1),
            rawDisgustDelta = 0,
            rawProgressDelta = 0
        )
        val nextStage = RelationshipStatsLogic.inferCalendarStageFromStats(deltaResult.updated)
        chatDao.updateAiRelationshipStats(
            personaId = profile.id,
            affection = deltaResult.updated.affection,
            disgust = deltaResult.updated.disgust,
            relationshipProgress = deltaResult.updated.relationshipProgress,
            stage = nextStage
        )
        recordMilestoneCalendarMemoriesIfCrossed(
            profile = profile,
            previousStats = currentSnap,
            updatedStats = deltaResult.updated
        )
        return MinigameRewardResult(
            personaId = profile.id,
            personaName = profile.displayName(),
            affectionDelta = deltaResult.affectionDelta,
            newAffection = deltaResult.updated.affection,
            newProgress = deltaResult.updated.relationshipProgress
        )
    }
}
