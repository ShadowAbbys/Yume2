package com.example

import com.example.data.local.AiProfileEntity
import com.example.data.local.ProfileAchievements
import com.example.data.local.RelationshipStatsSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileAchievementsTest {

    @Test
    fun evaluateEarnedIds_below100_returnsEmpty() {
        val snapshot = RelationshipStatsSnapshot(
            affection = 120,
            disgust = 0,
            relationshipProgress = 85
        )
        assertTrue(ProfileAchievements.evaluateEarnedIds(snapshot).isEmpty())
    }

    @Test
    fun evaluateEarnedIds_at100Progress_unlocks100Only() {
        val snapshot = RelationshipStatsSnapshot(
            affection = 200,
            disgust = 0,
            relationshipProgress = 100
        )
        assertEquals(setOf(ProfileAchievements.ID_100), ProfileAchievements.evaluateEarnedIds(snapshot))
    }

    @Test
    fun evaluateEarnedIds_at200Threshold_unlocks100And200() {
        val snapshot = RelationshipStatsSnapshot(
            affection = RelationshipStatsSnapshot.UNLOCK_200_AFFECTION_THRESHOLD,
            disgust = 0,
            relationshipProgress = 120
        )
        assertEquals(
            setOf(ProfileAchievements.ID_100, ProfileAchievements.ID_200),
            ProfileAchievements.evaluateEarnedIds(snapshot)
        )
    }

    @Test
    fun evaluateEarnedIds_at300Threshold_unlocksUpTo300() {
        val snapshot = RelationshipStatsSnapshot(
            affection = RelationshipStatsSnapshot.UNLOCK_300_AFFECTION_THRESHOLD,
            disgust = 0,
            relationshipProgress = 250
        )
        assertEquals(
            setOf(ProfileAchievements.ID_100, ProfileAchievements.ID_200, ProfileAchievements.ID_300),
            ProfileAchievements.evaluateEarnedIds(snapshot)
        )
    }

    @Test
    fun evaluateEarnedIds_at400Threshold_unlocksUpTo400() {
        val snapshot = RelationshipStatsSnapshot(
            affection = RelationshipStatsSnapshot.UNLOCK_400_AFFECTION_THRESHOLD,
            disgust = 0,
            relationshipProgress = 340
        )
        assertEquals(
            setOf(
                ProfileAchievements.ID_100,
                ProfileAchievements.ID_200,
                ProfileAchievements.ID_300,
                ProfileAchievements.ID_400
            ),
            ProfileAchievements.evaluateEarnedIds(snapshot)
        )
    }

    @Test
    fun evaluateEarnedIds_at500Threshold_unlocksAll5() {
        val snapshot = RelationshipStatsSnapshot(
            affection = RelationshipStatsSnapshot.UNLOCK_500_AFFECTION_THRESHOLD,
            disgust = 0,
            relationshipProgress = 500
        )
        assertEquals(
            setOf(
                ProfileAchievements.ID_100,
                ProfileAchievements.ID_200,
                ProfileAchievements.ID_300,
                ProfileAchievements.ID_400,
                ProfileAchievements.ID_500
            ),
            ProfileAchievements.evaluateEarnedIds(snapshot)
        )
    }

    @Test
    fun evaluateEarnedIds_whenDisgustBlockingWarmth_returnsEmpty() {
        val snapshot = RelationshipStatsSnapshot(
            affection = RelationshipStatsSnapshot.UNLOCK_500_AFFECTION_THRESHOLD,
            disgust = 35,
            relationshipProgress = 500
        )
        assertTrue(ProfileAchievements.evaluateEarnedIds(snapshot).isEmpty())
    }

    @Test
    fun evaluateEarnedIds_acrossMultipleProfiles_unionsAndOrdersIds() {
        val profiles = listOf(
            AiProfileEntity(
                id = "ai_1",
                name = "Mika",
                tagline = "",
                personality = "",
                behaviorInstructions = "",
                affection = 200,
                disgust = 0,
                relationshipProgress = 100
            ),
            AiProfileEntity(
                id = "ai_2",
                name = "Ren",
                tagline = "",
                personality = "",
                behaviorInstructions = "",
                affection = RelationshipStatsSnapshot.UNLOCK_400_AFFECTION_THRESHOLD,
                disgust = 0,
                relationshipProgress = 310
            ),
            AiProfileEntity(
                id = "ai_3",
                name = "Blocked",
                tagline = "",
                personality = "",
                behaviorInstructions = "",
                affection = RelationshipStatsSnapshot.UNLOCK_500_AFFECTION_THRESHOLD,
                disgust = 40,
                relationshipProgress = 500
            )
        )

        assertEquals(
            listOf("100", "200", "300", "400"),
            ProfileAchievements.evaluateEarnedIds(profiles)
        )
    }

    @Test
    fun normalizeIds_filtersInvalidDeduplicatesAndPreservesOrder() {
        val normalized = ProfileAchievements.normalizeIds(
            listOf("500", "unknown", "100", " 300 ", "100", "")
        )
        assertEquals(listOf("100", "300", "500"), normalized)
    }
}
