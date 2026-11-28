package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object MessageRole {
    const val USER = "user"
    const val ASSISTANT = "assistant"
    const val ERROR = "error"
}

object AvatarPreset {
    const val ORB = "preset_orb"
    const val DEV = "preset_dev"
    const val PLUMA = "preset_pluma"
    const val MENTORA = "preset_mentora"
    const val AURORA = "preset_aurora"
    const val CORAL = "preset_coral"
    const val EMERALD = "preset_emerald"
    const val PHOTO = "photo"
}

object ResponseStyle {
    const val CONCISE = "Conciso"
    const val BALANCED = "Equilibrado"
    const val DETAILED = "Detallado"
}

object VoiceConfigMode {
    const val BANK = "bank"
    const val PROMPT = "prompt"
}

object RelationshipStage {
    const val ACQUAINTANCES = "conocidos"
    const val FRIENDS = "amigos"
    const val MORE_THAN_FRIENDS = "algo_mas"
}

@Entity(tableName = "ai_profiles")
data class AiProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val nickname: String = "",
    val tagline: String,
    val appearance: String = "",
    val personality: String,
    val behaviorInstructions: String,
    val responseStyle: String = ResponseStyle.BALANCED,
    val avatarType: String = AvatarPreset.ORB,
    val avatarPath: String? = null,
    val openingPrompt: String = "",
    val voiceMode: String = VoiceConfigMode.BANK,
    val voicePresetId: String = "sweet_soft",
    val voicePrompt: String = "",
    val relationshipStage: String = RelationshipStage.ACQUAINTANCES,
    val affection: Int = 20,
    val disgust: Int = 0,
    val relationshipProgress: Int = 10,
    val botUserPerception: String = "",
    val isNsfwAllowed: Boolean = false,
    val isBuiltIn: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun displayName(): String = nickname.trim().ifBlank { name }
}

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val personaId: String,
    val personaName: String,
    val personaTagline: String,
    val lastMessagePreview: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val isGroup: Boolean = false,
    val participantIds: String = "",
    val isOfflineOnly: Boolean = false,
    val isVisualNovel: Boolean = false
) {
    fun parsedParticipantIds(): List<String> =
        participantIds.split(",").map { it.trim() }.filter { it.isNotEmpty() }
}

@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["conversationId"])]
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val conversationId: Long,
    val role: String,
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val modelUsed: String = "",
    val isEdited: Boolean = false,
    val senderPersonaId: String? = null,
    val statAffectionDelta: Int = 0,
    val statDisgustDelta: Int = 0,
    val statProgressDelta: Int = 0,
    val hasStatDelta: Boolean = false,
    val imagePath: String? = null,
    val audioPath: String? = null,
    val audioDurationMs: Long = 0L,
    val audioWaveform: String = "",
    val choicesJson: String = "[]",
    val sceneMood: String = "",
    val sceneLocation: String = ""
)

data class HistoryMessageItem(
    @Embedded val message: MessageEntity,
    val conversationTitle: String,
    val personaId: String,
    val personaName: String,
    val personaAvatarType: String?,
    val personaAvatarPath: String?,
    val isOfflineOnly: Boolean = false
)

object MacroTriggerType {
    const val APP_OPENED = "app_opened"
}

object MacroCategory {
    const val GENERAL = "General"
    const val SOCIAL = "Social"
    const val ROLEPLAY = "Roleplay"
    const val PRODUCTIVITY = "Productividad"
    const val WELLNESS = "Bienestar"

    val defaults = listOf(GENERAL, SOCIAL, ROLEPLAY, PRODUCTIVITY, WELLNESS)

    fun normalize(raw: String): String = raw.trim().ifBlank { GENERAL }
}

@Entity(
    tableName = "ai_macros",
    foreignKeys = [
        ForeignKey(
            entity = AiProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["personaId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["personaId"]),
        Index(value = ["category"])
    ]
)
data class AiMacroEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personaId: String? = null,
    val title: String,
    val triggerType: String = MacroTriggerType.APP_OPENED,
    val targetPackage: String,
    val targetAppName: String,
    val triggerContext: String,
    val cooldownMinutes: Int = 5,
    val isEnabled: Boolean = true,
    val lastTriggeredAt: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val isGlobal: Boolean = false,
    val category: String = MacroCategory.GENERAL,
    val assignedPersonaIds: String = "",
    val allowReply: Boolean = true,
    val maxReplyTurns: Int = 1
) {
    fun parsedAssignedPersonaIds(): List<String> =
        assignedPersonaIds.split(",").map { it.trim() }.filter { it.isNotEmpty() }

    fun appliesToPersona(targetPersonaId: String): Boolean {
        if (targetPersonaId.isBlank()) return false
        if (!isGlobal) return personaId == targetPersonaId
        val assigned = parsedAssignedPersonaIds()
        return assigned.isEmpty() || assigned.contains(targetPersonaId)
    }

    fun isAllChatsScope(): Boolean = isGlobal && parsedAssignedPersonaIds().isEmpty()
}

object CalendarEventAuthor {
    const val SHARED = "shared"
    const val AI = "ai"
}

@Entity(
    tableName = "calendar_events",
    foreignKeys = [
        ForeignKey(
            entity = AiProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["personaId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["personaId"]), Index(value = ["dateKey"])]
)
data class CalendarEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personaId: String,
    val dateKey: String,
    val title: String,
    val description: String,
    val authorType: String = CalendarEventAuthor.SHARED,
    val moodTag: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "user_notebook_pages")
data class UserNotebookPageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val pageOrder: Int = 0,
    val title: String = "",
    val noteText: String = "",
    val coverColorId: String = NotebookCoverStyle.ROSE,
    val paperStyle: String = NotebookPaperStyle.LINED,
    val strokesJson: String = "[]",
    val stickersJson: String = "[]",
    val updatedAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "ai_diary_pages",
    foreignKeys = [
        ForeignKey(
            entity = AiProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["personaId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["personaId"]),
        Index(value = ["personaId", "dateKey"], unique = true)
    ]
)
data class AiDiaryPageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personaId: String,
    val dateKey: String,
    val pageNumber: Int = 1,
    val isOriginPage: Boolean = false,
    val title: String,
    val content: String,
    val moodTag: String = "",
    val revisionCount: Int = 1,
    val lastSyncedMsgTimestamp: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "virtual_home_companions",
    foreignKeys = [
        ForeignKey(
            entity = AiProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["personaId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["personaId"])]
)
data class VirtualHomeCompanionEntity(
    @PrimaryKey val personaId: String,
    val aiFullBodyPhotoPath: String? = null,
    val aiSpritePath: String? = null,
    val aiSpriteDnaJson: String = "",
    val spriteStyleId: String = "chibi_cozy",
    val userPosX: Float = 0.28f,
    val userPosY: Float = 0.68f,
    val aiPosX: Float = 0.68f,
    val aiPosY: Float = 0.58f,
    val hasBaby: Boolean = false,
    val babyName: String = "",
    val babySpritePath: String? = null,
    val babyDnaJson: String = "",
    val babyTraitsSummary: String = "",
    val babyArrivedAt: Long = 0L,
    val totalInteractions: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

