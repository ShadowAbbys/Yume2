package com.example.data.local

data class SharedMemberInfo(
    val uid: String = "",
    val displayName: String = "Usuario",
    val photoUrl: String? = null
)

data class SharedAiParticipant(
    val id: String = "",
    val name: String = "",
    val nickname: String = "",
    val tagline: String = "",
    val appearance: String = "",
    val personality: String = "",
    val behaviorInstructions: String = "",
    val responseStyle: String = ResponseStyle.BALANCED,
    val avatarType: String = AvatarPreset.ORB,
    val avatarPath: String? = null,
    val voiceMode: String = VoiceConfigMode.BANK,
    val voicePresetId: String = "sweet_soft",
    val voicePrompt: String = ""
) {
    fun displayName(): String = nickname.trim().ifBlank { name }

    private fun String?.takePortableAvatar(): String? = this?.trim()?.takeIf {
        it.startsWith("http://", ignoreCase = true) ||
            it.startsWith("https://", ignoreCase = true) ||
            (it.startsWith("data:image/", ignoreCase = true) && it.length <= 130_000)
    }

    fun toAiProfileEntity(): AiProfileEntity {
        val safeRemoteAvatar = avatarPath.takePortableAvatar()
        val safeAvatarType = if (avatarType == AvatarPreset.PHOTO && safeRemoteAvatar == null) {
            AvatarPreset.ORB
        } else {
            avatarType.ifBlank { AvatarPreset.ORB }
        }
        return AiProfileEntity(
            id = id,
            name = name.ifBlank { "Personaje IA" },
            nickname = nickname,
            tagline = tagline,
            appearance = appearance,
            personality = personality,
            behaviorInstructions = behaviorInstructions,
            responseStyle = responseStyle.ifBlank { ResponseStyle.BALANCED },
            avatarType = safeAvatarType,
            avatarPath = safeRemoteAvatar,
            voiceMode = voiceMode.ifBlank { VoiceConfigMode.BANK },
            voicePresetId = voicePresetId.ifBlank { "sweet_soft" },
            voicePrompt = voicePrompt,
            isBuiltIn = false
        )
    }

    fun toFirestoreMap(): Map<String, Any> = buildMap {
        put("id", id)
        put("name", name)
        put("nickname", nickname)
        put("tagline", tagline)
        put("appearance", appearance)
        put("personality", personality)
        put("behaviorInstructions", behaviorInstructions)
        put("responseStyle", responseStyle)
        put("avatarType", avatarType)
        put("voiceMode", voiceMode)
        put("voicePresetId", voicePresetId)
        put("voicePrompt", voicePrompt)
        avatarPath.takePortableAvatar()?.let {
            put("avatarPath", it)
        }
    }

    companion object {
        fun fromAiProfile(profile: AiProfileEntity): SharedAiParticipant = SharedAiParticipant(
            id = profile.id,
            name = profile.name,
            nickname = profile.nickname,
            tagline = profile.tagline,
            appearance = profile.appearance,
            personality = profile.personality,
            behaviorInstructions = profile.behaviorInstructions,
            responseStyle = profile.responseStyle,
            avatarType = profile.avatarType,
            avatarPath = profile.avatarPath?.trim()?.takeIf {
                it.startsWith("http://", ignoreCase = true) ||
                    it.startsWith("https://", ignoreCase = true) ||
                    (it.startsWith("data:image/", ignoreCase = true) && it.length <= 130_000)
            },
            voiceMode = profile.voiceMode,
            voicePresetId = profile.voicePresetId,
            voicePrompt = profile.voicePrompt
        )

        fun fromMap(map: Map<*, *>): SharedAiParticipant = SharedAiParticipant(
            id = map["id"] as? String ?: "",
            name = map["name"] as? String ?: "IA",
            nickname = map["nickname"] as? String ?: "",
            tagline = map["tagline"] as? String ?: "",
            appearance = map["appearance"] as? String ?: "",
            personality = map["personality"] as? String ?: "",
            behaviorInstructions = map["behaviorInstructions"] as? String ?: "",
            responseStyle = map["responseStyle"] as? String ?: ResponseStyle.BALANCED,
            avatarType = map["avatarType"] as? String ?: AvatarPreset.ORB,
            avatarPath = map["avatarPath"] as? String,
            voiceMode = (map["voiceMode"] as? String)?.takeIf { it.isNotBlank() } ?: VoiceConfigMode.BANK,
            voicePresetId = (map["voicePresetId"] as? String)?.takeIf { it.isNotBlank() } ?: "sweet_soft",
            voicePrompt = map["voicePrompt"] as? String ?: ""
        )
    }
}

data class SharedChatRoom(
    val chatId: String = "",
    val chatType: String = TYPE_DIRECT,
    val title: String = "",
    val memberUids: List<String> = emptyList(),
    val hiddenForUids: List<String> = emptyList(),
    val members: Map<String, SharedMemberInfo> = emptyMap(),
    val aiParticipants: List<SharedAiParticipant> = emptyList(),
    val createdBy: String = "",
    val lastMessagePreview: String = "",
    val lastSenderName: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val isGroup: Boolean
        get() = chatType == TYPE_GROUP

    fun otherMember(myUid: String): SharedMemberInfo? =
        members.entries.firstOrNull { it.key != myUid }?.value
            ?: memberUids.firstOrNull { it != myUid }?.let { uid -> SharedMemberInfo(uid = uid, displayName = "Amigo") }

    fun displayTitle(myUid: String): String {
        return if (isGroup) {
            title.ifBlank {
                val names = members.values.filter { it.uid != myUid }.map { it.displayName } +
                    aiParticipants.map { it.displayName() }
                names.joinToString(", ").ifBlank { "Grupo compartido" }
            }
        } else {
            otherMember(myUid)?.displayName?.ifBlank { title } ?: title.ifBlank { "Amigo" }
        }
    }

    companion object {
        const val TYPE_DIRECT = "direct"
        const val TYPE_GROUP = "group"

        fun directChatIdFor(uidA: String, uidB: String): String {
            val sorted = listOf(uidA, uidB).sorted()
            return "dm_${sorted[0]}_${sorted[1]}"
        }
    }
}

data class SharedChatMessage(
    val id: String = "",
    val chatId: String = "",
    val senderUid: String = "",
    val senderType: String = SENDER_USER,
    val senderName: String = "",
    val senderPersonaId: String = "",
    val senderAvatarType: String = AvatarPreset.ORB,
    val senderAvatarUrl: String? = null,
    val content: String = "",
    val modelUsed: String = "",
    val edited: Boolean = false,
    val createdAt: Long = 0L
) {
    val isAi: Boolean
        get() = senderType == SENDER_AI

    companion object {
        const val SENDER_USER = "user"
        const val SENDER_AI = "ai"
    }
}
