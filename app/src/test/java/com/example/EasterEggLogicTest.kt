package com.example

import com.example.data.local.AiProfileEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.EasterEggLogic
import com.example.data.local.LaunchEasterEggType
import com.example.data.local.PersonaUsageCount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class EasterEggLogicTest {

    @Test
    fun `shouldTriggerJustAiOnLaunch always triggers when forced`() {
        val fixedNonZeroRandom = object : Random() {
            override fun nextBits(bitCount: Int): Int = 7
            override fun nextInt(until: Int): Int = 5
        }
        assertTrue(
            EasterEggLogic.shouldTriggerJustAiOnLaunch(
                forceOnLaunch = true,
                random = fixedNonZeroRandom
            )
        )
    }

    @Test
    fun `shouldTriggerJustAiOnLaunch triggers when forced and does not trigger randomly`() {
        val hitRandom = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(until: Int): Int = 0
        }
        val missRandom = object : Random() {
            override fun nextBits(bitCount: Int): Int = 1
            override fun nextInt(until: Int): Int = 19
        }

        assertTrue(EasterEggLogic.shouldTriggerJustAiOnLaunch(forceOnLaunch = true, random = hitRandom))
        assertFalse(EasterEggLogic.shouldTriggerJustAiOnLaunch(forceOnLaunch = false, random = hitRandom))
        assertFalse(EasterEggLogic.shouldTriggerJustAiOnLaunch(forceOnLaunch = false, random = missRandom))
    }

    @Test
    fun `shouldTriggerStayInCharacterOnLaunch triggers strictly on 5 percent 1 in 20 roll`() {
        val hitRandom = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(until: Int): Int = 0
        }
        val missRandom = object : Random() {
            override fun nextBits(bitCount: Int): Int = 1
            override fun nextInt(until: Int): Int = 7
        }

        assertEquals(20, EasterEggLogic.STAY_IN_CHARACTER_LAUNCH_ODDS)
        assertTrue(EasterEggLogic.shouldTriggerStayInCharacterOnLaunch(random = hitRandom))
        assertFalse(EasterEggLogic.shouldTriggerStayInCharacterOnLaunch(random = missRandom))
    }

    @Test
    fun `resolveLaunchEasterEgg gives correct types for rolls`() {
        val roll0 = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextInt(until: Int): Int = 0
        }
        val roll1 = object : Random() {
            override fun nextBits(bitCount: Int): Int = 1
            override fun nextInt(until: Int): Int = 1
        }

        assertEquals(LaunchEasterEggType.STAY_IN_CHARACTER, EasterEggLogic.resolveLaunchEasterEgg(forceJustAiOnLaunch = false, random = roll0))
        assertEquals(LaunchEasterEggType.NONE, EasterEggLogic.resolveLaunchEasterEgg(forceJustAiOnLaunch = false, random = roll1))
        assertEquals(LaunchEasterEggType.JUST_AI, EasterEggLogic.resolveLaunchEasterEgg(forceJustAiOnLaunch = true, random = roll1))
    }

    @Test
    fun `resolveMostUsedAi picks AI with highest message count and respects nickname`() {
        val profiles = listOf(
            AiProfileEntity(
                id = "nexo",
                name = "Yume",
                tagline = "",
                personality = "",
                behaviorInstructions = ""
            ),
            AiProfileEntity(
                id = "lucy",
                name = "Lucia",
                nickname = "Lucy",
                tagline = "",
                personality = "",
                behaviorInstructions = ""
            )
        )
        val usage = listOf(
            PersonaUsageCount(personaId = "nexo", messageCount = 12, lastUsedAt = 2000L),
            PersonaUsageCount(personaId = "lucy", messageCount = 42, lastUsedAt = 1000L)
        )

        val resolved = EasterEggLogic.resolveMostUsedAi(
            profiles = profiles,
            usageCounts = usage,
            conversations = emptyList()
        )

        assertEquals("lucy", resolved.personaId)
        assertEquals("Lucy", resolved.displayName)
        assertEquals(42, resolved.messageCount)
    }

    @Test
    fun `resolveMostUsedAi breaks ties by most recent message timestamp`() {
        val profiles = listOf(
            AiProfileEntity(
                id = "nexo",
                name = "Yume",
                tagline = "",
                personality = "",
                behaviorInstructions = ""
            ),
            AiProfileEntity(
                id = "dev",
                name = "Kael",
                tagline = "",
                personality = "",
                behaviorInstructions = ""
            )
        )
        val usage = listOf(
            PersonaUsageCount(personaId = "nexo", messageCount = 15, lastUsedAt = 1000L),
            PersonaUsageCount(personaId = "dev", messageCount = 15, lastUsedAt = 5000L)
        )

        val resolved = EasterEggLogic.resolveMostUsedAi(
            profiles = profiles,
            usageCounts = usage,
            conversations = emptyList()
        )

        assertEquals("dev", resolved.personaId)
        assertEquals("Kael", resolved.displayName)
    }

    @Test
    fun `resolveMostUsedAi falls back to latest single conversation when no messages exist`() {
        val profiles = listOf(
            AiProfileEntity(
                id = "nexo",
                name = "Yume",
                tagline = "",
                personality = "",
                behaviorInstructions = ""
            ),
            AiProfileEntity(
                id = "pluma",
                name = "Akane",
                tagline = "",
                personality = "",
                behaviorInstructions = ""
            )
        )
        val conversations = listOf(
            ConversationEntity(
                id = 1L,
                title = "Akane",
                personaId = "pluma",
                personaName = "Akane",
                personaTagline = "",
                updatedAt = 9000L
            )
        )

        val resolved = EasterEggLogic.resolveMostUsedAi(
            profiles = profiles,
            usageCounts = emptyList(),
            conversations = conversations
        )

        assertEquals("pluma", resolved.personaId)
        assertEquals("Akane", resolved.displayName)
        assertEquals(0, resolved.messageCount)
    }

    @Test
    fun `other AI names list contains all other personas and is empty when only one persona exists`() {
        val yume = AiProfileEntity(id = "nexo", name = "Yume", tagline = "", personality = "", behaviorInstructions = "")
        val kael = AiProfileEntity(id = "kael", name = "Kael", tagline = "", personality = "", behaviorInstructions = "")
        val akane = AiProfileEntity(id = "pluma", name = "Akane", tagline = "", personality = "", behaviorInstructions = "")

        val allProfiles = listOf(yume, kael, akane)
        val otherNamesWhenYumeActive = allProfiles
            .filter { it.id != yume.id }
            .map { it.displayName() }
        assertEquals(listOf("Kael", "Akane"), otherNamesWhenYumeActive)

        val soloList = listOf(yume)
        val otherNamesWhenSolo = soloList
            .filter { it.id != yume.id }
            .map { it.displayName() }
        assertTrue(otherNamesWhenSolo.isEmpty())
    }
}
