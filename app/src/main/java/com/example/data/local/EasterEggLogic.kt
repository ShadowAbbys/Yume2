package com.example.data.local

import kotlin.random.Random

data class PersonaUsageCount(
    val personaId: String,
    val messageCount: Int,
    val lastUsedAt: Long
)

data class MostUsedAiInfo(
    val personaId: String,
    val displayName: String,
    val messageCount: Int,
    val avatarType: String = AvatarPreset.ORB,
    val avatarPath: String? = null
)

enum class LaunchEasterEggType {
    NONE,
    JUST_AI,
    JUST_CHARACTER_2,
    STAY_IN_CHARACTER
}

object EasterEggLogic {
    const val JUST_AI_LAUNCH_ODDS = 20
    const val STAY_IN_CHARACTER_LAUNCH_ODDS = 20

    fun shouldTriggerJustAiOnLaunch(
        forceOnLaunch: Boolean,
        random: Random = Random.Default
    ): Boolean {
        return forceOnLaunch
    }

    fun shouldTriggerStayInCharacterOnLaunch(
        random: Random = Random.Default
    ): Boolean {
        return random.nextInt(STAY_IN_CHARACTER_LAUNCH_ODDS) == 0
    }

    fun resolveLaunchEasterEgg(
        forceJustAiOnLaunch: Boolean,
        random: Random = Random.Default
    ): LaunchEasterEggType {
        if (forceJustAiOnLaunch) return LaunchEasterEggType.JUST_AI
        return when (random.nextInt(30)) {
            0 -> LaunchEasterEggType.STAY_IN_CHARACTER
            else -> LaunchEasterEggType.NONE
        }
    }

    fun resolveMostUsedAi(
        profiles: List<AiProfileEntity>,
        usageCounts: List<PersonaUsageCount>,
        conversations: List<ConversationEntity>,
        fallbackName: String = "Yume"
    ): MostUsedAiInfo {
        val profilesById = profiles.associateBy { it.id }

        val rankedUsage = usageCounts
            .filter { it.personaId.isNotBlank() && it.messageCount > 0 }
            .sortedWith(
                compareByDescending<PersonaUsageCount> { it.messageCount }
                    .thenByDescending { it.lastUsedAt }
            )

        val bestActiveUsage = rankedUsage.firstOrNull { it.personaId in profilesById }
        if (bestActiveUsage != null) {
            val profile = profilesById.getValue(bestActiveUsage.personaId)
            return MostUsedAiInfo(
                personaId = profile.id,
                displayName = profile.displayName().ifBlank { fallbackName },
                messageCount = bestActiveUsage.messageCount,
                avatarType = profile.avatarType,
                avatarPath = profile.avatarPath
            )
        }

        val conversationsByPersona = conversations.associateBy { it.personaId }
        val bestLegacyUsage = rankedUsage.firstOrNull { usage ->
            conversationsByPersona[usage.personaId]?.personaName?.isNotBlank() == true
        }
        if (bestLegacyUsage != null) {
            val profile = profilesById[bestLegacyUsage.personaId]
            val convName = conversationsByPersona.getValue(bestLegacyUsage.personaId)
                .personaName
                .trim()
                .ifBlank { fallbackName }
            return MostUsedAiInfo(
                personaId = bestLegacyUsage.personaId,
                displayName = convName,
                messageCount = bestLegacyUsage.messageCount,
                avatarType = profile?.avatarType ?: AvatarPreset.ORB,
                avatarPath = profile?.avatarPath
            )
        }

        val recentSingleConv = conversations
            .filter { !it.isGroup && it.personaId.isNotBlank() }
            .sortedWith(
                compareByDescending<ConversationEntity> { it.updatedAt }
                    .thenByDescending { it.id }
            )
            .firstOrNull { conv ->
                conv.personaId in profilesById || conv.personaName.isNotBlank()
            }
        if (recentSingleConv != null) {
            val profile = profilesById[recentSingleConv.personaId]
            val resolvedName = profile?.displayName()?.ifBlank { null }
                ?: recentSingleConv.personaName.trim().ifBlank { fallbackName }
            return MostUsedAiInfo(
                personaId = recentSingleConv.personaId,
                displayName = resolvedName,
                messageCount = 0,
                avatarType = profile?.avatarType ?: AvatarPreset.ORB,
                avatarPath = profile?.avatarPath
            )
        }

        val defaultProfile = profiles.firstOrNull()
        if (defaultProfile != null) {
            return MostUsedAiInfo(
                personaId = defaultProfile.id,
                displayName = defaultProfile.displayName().ifBlank { fallbackName },
                messageCount = 0,
                avatarType = defaultProfile.avatarType,
                avatarPath = defaultProfile.avatarPath
            )
        }

        return MostUsedAiInfo(
            personaId = "nexo",
            displayName = fallbackName,
            messageCount = 0,
            avatarType = AvatarPreset.ORB,
            avatarPath = null
        )
    }

    fun resolveSecondMostUsedAi(
        profiles: List<AiProfileEntity>,
        usageCounts: List<PersonaUsageCount>,
        conversations: List<ConversationEntity>,
        fallbackName: String = "Kael"
    ): MostUsedAiInfo {
        val primary = resolveMostUsedAi(profiles, usageCounts, conversations, "Yume")
        val altProfiles = profiles.filter { it.id != primary.personaId }
        val altUsage = usageCounts.filter { it.personaId != primary.personaId }
        val altConversations = conversations.filter { it.personaId != primary.personaId }
        
        if (altProfiles.isNotEmpty()) {
            return resolveMostUsedAi(altProfiles, altUsage, altConversations, fallbackName)
        }
        val fallbackProfile = profiles.getOrNull(1) ?: profiles.firstOrNull()
        if (fallbackProfile != null) {
            return MostUsedAiInfo(
                personaId = fallbackProfile.id,
                displayName = fallbackProfile.displayName().ifBlank { fallbackName },
                messageCount = 0,
                avatarType = fallbackProfile.avatarType,
                avatarPath = fallbackProfile.avatarPath
            )
        }
        return MostUsedAiInfo(
            personaId = "kael",
            displayName = fallbackName,
            messageCount = 0,
            avatarType = AvatarPreset.ORB,
            avatarPath = null
        )
    }
}
