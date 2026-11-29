package com.example.data.local

import java.text.Normalizer
import java.util.Locale

data class UserProfileModel(
    val userId: String = "",
    val displayName: String = "Usuario",
    val username: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val bannerPath: String? = null,
    val aboutForAi: String = "",
    val followersCount: Int = 0,
    val followingCount: Int = 0,
    val followersList: List<String> = emptyList(),
    val followingList: List<String> = emptyList(),
    val isDeveloper: Boolean = false,
    val unlockedAchievements: List<String> = emptyList()
) {
    fun effectiveHandle(): String =
        username.trim().removePrefix("@").ifBlank {
            email.substringBefore("@").trim()
        }

    fun toFriendAiProfile(): AiProfileEntity {
        val handleTag = effectiveHandle().takeIf { it.isNotBlank() }?.let { "@$it" }
        return AiProfileEntity(
            id = "friend_$userId",
            name = displayName.ifBlank { "Amigo" },
            nickname = displayName.ifBlank { "Amigo" },
            tagline = if (handleTag != null) "Amigo mutuo • $handleTag" else "Amigo mutuo • Usuario",
            personality = if (aboutForAi.isNotBlank()) aboutForAi else "Amigo humano de la comunidad.",
            behaviorInstructions = "Es un usuario real de la aplicación participante en el chat o grupo.",
            avatarType = AvatarPreset.PHOTO,
            avatarPath = photoUrl,
            isBuiltIn = false
        )
    }
}

object ProfileSearchMatcher {
    private val combiningMarksRegex = Regex("\\p{Mn}+")
    private val multiSpaceRegex = Regex("\\s+")

    fun normalizeQuery(raw: String): String {
        val stripped = raw.trim().trimStart('@').trim()
        if (stripped.isEmpty()) return ""
        val decomposed = Normalizer.normalize(stripped, Normalizer.Form.NFD)
        return combiningMarksRegex
            .replace(decomposed, "")
            .replace(multiSpaceRegex, " ")
            .lowercase(Locale.ROOT)
    }

    fun matches(profile: UserProfileModel, rawQuery: String): Boolean {
        val needle = normalizeQuery(rawQuery)
        if (needle.isEmpty()) return true
        val normDisplay = normalizeQuery(profile.displayName)
        val normUsername = normalizeQuery(profile.username)
        val normHandle = normalizeQuery(profile.effectiveHandle())
        return normDisplay.contains(needle) ||
            (normUsername.isNotEmpty() && normUsername.contains(needle)) ||
            (normHandle.isNotEmpty() && normHandle.contains(needle))
    }

    fun filterAndSort(
        profiles: List<UserProfileModel>,
        rawQuery: String,
        limit: Int = 25
    ): List<UserProfileModel> {
        val deduped = profiles
            .filter { it.userId.isNotBlank() }
            .distinctBy { it.userId }
        val needle = normalizeQuery(rawQuery)
        if (needle.isEmpty()) {
            return deduped
                .sortedWith(
                    compareByDescending<UserProfileModel> { it.followersCount }
                        .thenBy { normalizeQuery(it.displayName) }
                )
                .take(limit)
        }

        return deduped
            .filter { matches(it, rawQuery) }
            .sortedWith(
                compareByDescending<UserProfileModel> { profile ->
                    val normDisplay = normalizeQuery(profile.displayName)
                    val normUsername = normalizeQuery(profile.username)
                    val normHandle = normalizeQuery(profile.effectiveHandle())
                    when {
                        normUsername == needle || normHandle == needle || normDisplay == needle -> 4
                        normUsername.startsWith(needle) || normHandle.startsWith(needle) || normDisplay.startsWith(needle) -> 3
                        normDisplay.split(' ').any { it.startsWith(needle) } -> 2
                        else -> 1
                    }
                }.thenByDescending { it.followersCount }
                    .thenBy { normalizeQuery(it.displayName) }
            )
            .take(limit)
    }

    fun mergeKnownProfiles(
        directoryProfiles: List<UserProfileModel>,
        authorProfiles: Map<String, UserProfileModel>,
        posts: List<ForumPost>,
        currentUserId: String,
        currentUserName: String = "",
        currentUserUsername: String = "",
        currentUserAvatar: String? = null,
        isCurrentUserDeveloper: Boolean = false
    ): List<UserProfileModel> {
        val byId = LinkedHashMap<String, UserProfileModel>()
        directoryProfiles.forEach { profile ->
            if (profile.userId.isNotBlank()) {
                byId[profile.userId] = profile
            }
        }
        authorProfiles.values.forEach { profile ->
            if (profile.userId.isNotBlank() && !byId.containsKey(profile.userId)) {
                byId[profile.userId] = profile
            }
        }
        posts.forEach { post ->
            if (post.authorId.isNotBlank() && !byId.containsKey(post.authorId)) {
                byId[post.authorId] = UserProfileModel(
                    userId = post.authorId,
                    displayName = post.authorName.ifBlank { "Usuario" },
                    username = post.authorUsername.trim().removePrefix("@"),
                    photoUrl = post.authorAvatarPath
                )
            }
        }
        if (currentUserId.isNotBlank()) {
            val existing = byId[currentUserId]
            val resolvedName = currentUserName.trim().ifBlank { existing?.displayName ?: "Usuario" }
            val resolvedUsername = currentUserUsername.trim().removePrefix("@")
                .ifBlank { existing?.username.orEmpty() }
            val resolvedPhoto = currentUserAvatar?.takeIf { it.isNotBlank() } ?: existing?.photoUrl
            byId[currentUserId] = (existing ?: UserProfileModel(userId = currentUserId)).copy(
                displayName = resolvedName,
                username = resolvedUsername,
                photoUrl = resolvedPhoto,
                isDeveloper = existing?.isDeveloper ?: isCurrentUserDeveloper
            )
        }
        return byId.values.toList()
    }
}
