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
    val messageCount: Int
)

enum class LaunchEasterEggType {
    NONE,
    JUST_AI,
    STAY_IN_CHARACTER
}

object EasterEggLogic {
    const val JUST_AI_LAUNCH_ODDS = 20
    const val STAY_IN_CHARACTER_LAUNCH_ODDS = 20

    fun shouldTriggerJustAiOnLaunch(
        forceOnLaunch: Boolean,
        random: Random = Random.Default
    ): Boolean {
        if (forceOnLaunch) return true
        return random.nextInt(JUST_AI_LAUNCH_ODDS) == 0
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
        return when (random.nextInt(JUST_AI_LAUNCH_ODDS)) {
            0 -> LaunchEasterEggType.JUST_AI
            1 -> LaunchEasterEggType.STAY_IN_CHARACTER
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
                messageCount = bestActiveUsage.messageCount
            )
        }

        val conversationsByPersona = conversations.associateBy { it.personaId }
        val bestLegacyUsage = rankedUsage.firstOrNull { usage ->
            conversationsByPersona[usage.personaId]?.personaName?.isNotBlank() == true
        }
        if (bestLegacyUsage != null) {
            val convName = conversationsByPersona.getValue(bestLegacyUsage.personaId)
                .personaName
                .trim()
                .ifBlank { fallbackName }
            return MostUsedAiInfo(
                personaId = bestLegacyUsage.personaId,
                displayName = convName,
                messageCount = bestLegacyUsage.messageCount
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
                messageCount = 0
            )
        }

        val defaultProfile = profiles.firstOrNull()
        if (defaultProfile != null) {
            return MostUsedAiInfo(
                personaId = defaultProfile.id,
                displayName = defaultProfile.displayName().ifBlank { fallbackName },
                messageCount = 0
            )
        }

        return MostUsedAiInfo(
            personaId = "nexo",
            displayName = fallbackName,
            messageCount = 0
        )
    }
}
