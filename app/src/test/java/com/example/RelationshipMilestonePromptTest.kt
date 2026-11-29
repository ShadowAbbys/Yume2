package com.example

import com.example.data.local.AiProfileEntity
import com.example.data.local.PendingMilestonePrompt
import com.example.data.local.RelationshipStatsLogic
import com.example.data.local.RelationshipStatsSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RelationshipMilestonePromptTest {

    private fun baseProfile(
        id: String = "yume",
        affection: Int,
        progress: Int,
        disgust: Int = 0,
        isNsfwAllowed: Boolean = false
    ): AiProfileEntity = AiProfileEntity(
        id = id,
        name = "Yume",
        tagline = "Compañera",
        personality = "Cálida",
        behaviorInstructions = "",
        affection = affection,
        disgust = disgust,
        relationshipProgress = progress,
        isNsfwAllowed = isNsfwAllowed
    )

    @Test
    fun pendingMilestonePrompt_below300_returnsNull() {
        val profile = baseProfile(
            affection = RelationshipStatsSnapshot.UNLOCK_300_AFFECTION_THRESHOLD,
            progress = 299
        )
        assertNull(RelationshipStatsLogic.pendingMilestonePrompt(profile, emptySet()))
    }

    @Test
    fun pendingMilestonePrompt_at300OrSurpassedAfterUpdate_returnsMarriageProposalUntilDelivered() {
        // Newly reached 300%
        val at300 = baseProfile(
            affection = RelationshipStatsSnapshot.UNLOCK_300_AFFECTION_THRESHOLD,
            progress = 300
        )
        assertEquals(
            PendingMilestonePrompt.MARRIAGE_PROPOSAL_300,
            RelationshipStatsLogic.pendingMilestonePrompt(at300, emptySet())
        )

        // Already surpassed 300% before updating to 0.2.8 (e.g. 345%)
        val surpassed300 = baseProfile(
            affection = RelationshipStatsSnapshot.UNLOCK_400_AFFECTION_THRESHOLD,
            progress = 345
        )
        assertEquals(
            PendingMilestonePrompt.MARRIAGE_PROPOSAL_300,
            RelationshipStatsLogic.pendingMilestonePrompt(surpassed300, emptySet())
        )

        // Once 300% proposal is delivered, nothing pending until 400%
        val delivered300 = setOf(RelationshipStatsLogic.milestonePromptKey("yume", 300))
        assertNull(RelationshipStatsLogic.pendingMilestonePrompt(surpassed300, delivered300))
    }

    @Test
    fun pendingMilestonePrompt_at400Or500AfterUpdate_deliversMarriageThenChildren() {
        val at420 = baseProfile(
            affection = RelationshipStatsSnapshot.UNLOCK_500_AFFECTION_THRESHOLD,
            progress = 420
        )
        // First message after update when 300 & 400 not yet delivered -> proposes marriage first
        assertEquals(
            PendingMilestonePrompt.MARRIAGE_PROPOSAL_300,
            RelationshipStatsLogic.pendingMilestonePrompt(at420, emptySet())
        )

        // Next message after marriage proposal delivered -> asks to have children
        val afterMarriage = setOf(RelationshipStatsLogic.milestonePromptKey("yume", 300))
        assertEquals(
            PendingMilestonePrompt.HAVE_CHILDREN_400,
            RelationshipStatsLogic.pendingMilestonePrompt(at420, afterMarriage)
        )

        // Once both delivered -> no longer repeats
        val afterBoth = setOf(
            RelationshipStatsLogic.milestonePromptKey("yume", 300),
            RelationshipStatsLogic.milestonePromptKey("yume", 400)
        )
        assertNull(RelationshipStatsLogic.pendingMilestonePrompt(at420, afterBoth))
    }

    @Test
    fun pendingMilestonePrompt_blockedWhenDisgustHigh() {
        val blocked = baseProfile(
            affection = RelationshipStatsSnapshot.UNLOCK_400_AFFECTION_THRESHOLD,
            progress = 400,
            disgust = 40
        )
        assertNull(RelationshipStatsLogic.pendingMilestonePrompt(blocked, emptySet()))
    }

    @Test
    fun buildStatsSystemDirective_includesMandatoryMarriageAndChildrenPrompts() {
        val at300 = baseProfile(
            affection = RelationshipStatsSnapshot.UNLOCK_300_AFFECTION_THRESHOLD,
            progress = 300
        )
        val marriageDirective = RelationshipStatsLogic.buildStatsSystemDirective(at300, emptySet())
        assertTrue(marriageDirective.contains("PROPUESTA DE MATRIMONIO (300%)"))
        assertTrue(marriageDirective.contains("pedirle matrimonio"))

        val at400Adopt = baseProfile(
            affection = RelationshipStatsSnapshot.UNLOCK_400_AFFECTION_THRESHOLD,
            progress = 400,
            isNsfwAllowed = false
        )
        val delivered300 = setOf(RelationshipStatsLogic.milestonePromptKey("yume", 300))
        val childrenAdoptDirective = RelationshipStatsLogic.buildStatsSystemDirective(at400Adopt, delivered300)
        assertTrue(childrenAdoptDirective.contains("PETICIÓN DE TENER HIJOS (400%)"))
        assertTrue(childrenAdoptDirective.contains("tener o adoptar hijos juntos"))

        val at400Bio = at400Adopt.copy(isNsfwAllowed = true)
        val childrenBioDirective = RelationshipStatsLogic.buildStatsSystemDirective(at400Bio, delivered300)
        assertTrue(childrenBioDirective.contains("PETICIÓN DE TENER HIJOS (400%)"))
        assertTrue(childrenBioDirective.contains("hijo biológico juntos"))
    }
}
