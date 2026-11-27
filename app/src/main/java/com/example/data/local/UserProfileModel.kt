package com.example.data.local

data class UserProfileModel(
    val userId: String = "",
    val displayName: String = "Usuario",
    val email: String = "",
    val photoUrl: String? = null,
    val bannerPath: String? = null,
    val aboutForAi: String = "",
    val followersCount: Int = 0,
    val followingCount: Int = 0,
    val followersList: List<String> = emptyList(),
    val followingList: List<String> = emptyList()
) {
    fun toFriendAiProfile(): AiProfileEntity {
        return AiProfileEntity(
            id = "friend_$userId",
            name = displayName.ifBlank { "Amigo" },
            nickname = displayName.ifBlank { "Amigo" },
            tagline = "Amigo mutuo • Usuario",
            personality = if (aboutForAi.isNotBlank()) aboutForAi else "Amigo humano de la comunidad.",
            behaviorInstructions = "Es un usuario real de la aplicación participante en el chat o grupo.",
            avatarType = AvatarPreset.PHOTO,
            avatarPath = photoUrl,
            isBuiltIn = false
        )
    }
}
