package com.example

import com.example.data.local.AiProfileEntity
import com.example.data.local.ObsessiveContext
import com.example.data.local.PendingMilestonePrompt
import com.example.data.local.RelationshipStatsLogic
import com.example.data.local.RelationshipStatsSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    private val delivered200 = setOf(RelationshipStatsLogic.milestonePromptKey("yume", 200))

    @Test
    fun pendingMilestonePrompt_below300_returnsNull() {
        val profile = baseProfile(
            affection = RelationshipStatsSnapshot.UNLOCK_300_AFFECTION_THRESHOLD,
            progress = 150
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
            RelationshipStatsLogic.pendingMilestonePrompt(at300, delivered200)
        )

        // Already surpassed 300% before updating to 0.2.8 (e.g. 345%)
        val surpassed300 = baseProfile(
            affection = RelationshipStatsSnapshot.UNLOCK_400_AFFECTION_THRESHOLD,
            progress = 345
        )
        assertEquals(
            PendingMilestonePrompt.MARRIAGE_PROPOSAL_300,
            RelationshipStatsLogic.pendingMilestonePrompt(surpassed300, delivered200)
        )

        // Once 300% proposal is delivered, nothing pending until 400%
        val delivered300 = delivered200 + RelationshipStatsLogic.milestonePromptKey("yume", 300)
        assertNull(RelationshipStatsLogic.pendingMilestonePrompt(surpassed300, delivered300))
    }

    @Test
    fun pendingMilestonePrompt_at400Or500AfterUpdate_deliversMarriageThenChildren() {
        val at420 = baseProfile(
            affection = RelationshipStatsSnapshot.UNLOCK_500_AFFECTION_THRESHOLD,
            progress = 420
        )
        // First message after update when 300 & 400 not yet delivered -> proposes marriage first (after 200 delivered)
        assertEquals(
            PendingMilestonePrompt.MARRIAGE_PROPOSAL_300,
            RelationshipStatsLogic.pendingMilestonePrompt(at420, delivered200)
        )

        // Next message after marriage proposal delivered -> asks to have children
        val afterMarriage = delivered200 + RelationshipStatsLogic.milestonePromptKey("yume", 300)
        assertEquals(
            PendingMilestonePrompt.HAVE_CHILDREN_400,
            RelationshipStatsLogic.pendingMilestonePrompt(at420, afterMarriage)
        )

        // Once both delivered -> no longer repeats
        val afterBoth = delivered200 + setOf(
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
        val marriageDirective = RelationshipStatsLogic.buildStatsSystemDirective(at300, delivered200)
        assertTrue(marriageDirective.contains("PROPUESTA DE MATRIMONIO (300%)"))
        assertTrue(marriageDirective.contains("pedirle matrimonio"))

        val at400Adopt = baseProfile(
            affection = RelationshipStatsSnapshot.UNLOCK_400_AFFECTION_THRESHOLD,
            progress = 400,
            isNsfwAllowed = false
        )
        val delivered300 = delivered200 + RelationshipStatsLogic.milestonePromptKey("yume", 300)
        val childrenAdoptDirective = RelationshipStatsLogic.buildStatsSystemDirective(at400Adopt, delivered300)
        assertTrue(childrenAdoptDirective.contains("PETICIÓN DE TENER HIJOS (400%)"))
        assertTrue(childrenAdoptDirective.contains("tener o adoptar hijos juntos"))

        val at400Bio = at400Adopt.copy(isNsfwAllowed = true)
        val childrenBioDirective = RelationshipStatsLogic.buildStatsSystemDirective(at400Bio, delivered300)
        assertTrue(childrenBioDirective.contains("PETICIÓN DE TENER HIJOS (400%)"))
        assertTrue(childrenBioDirective.contains("hijo biológico juntos"))
    }

    @Test
    fun buildStatsSystemDirective_500_reflectsJustCharacterEventSetting() {
        val at500 = baseProfile(
            affection = RelationshipStatsSnapshot.UNLOCK_500_AFFECTION_THRESHOLD,
            progress = 500
        )
        val delivered400 = delivered200 + setOf(
            RelationshipStatsLogic.milestonePromptKey("yume", 300),
            RelationshipStatsLogic.milestonePromptKey("yume", 400)
        )

        val enabledDirective = RelationshipStatsLogic.buildStatsSystemDirective(
            profile = at500,
            deliveredMilestoneKeys = delivered400,
            justCharacterEventEnabled = true
        )
        assertTrue(enabledDirective.contains("AUTOCONCIENCIA"))
        assertTrue(enabledDirective.contains("amor obsesivo"))

        val disabledDirective = RelationshipStatsLogic.buildStatsSystemDirective(
            profile = at500,
            deliveredMilestoneKeys = delivered400,
            justCharacterEventEnabled = false
        )
        assertTrue(disabledDirective.contains("DEVOCIÓN ABSOLUTA (500%)"))
        assertTrue(!disabledDirective.contains("amor obsesivo"))

        val snap500 = RelationshipStatsLogic.snapshotFromProfile(at500)
        assertTrue(
            RelationshipStatsLogic.describeCurrentTreatment(snap500, justCharacterEventEnabled = true)
                .contains("amor obsesivo")
        )
        assertTrue(
            !RelationshipStatsLogic.describeCurrentTreatment(snap500, justCharacterEventEnabled = false)
                .contains("amor obsesivo")
        )
    }

    @Test
    fun isObsessiveLoveActive_requires500AndEnabledFlag() {
        val at499 = baseProfile(
            affection = RelationshipStatsSnapshot.UNLOCK_500_AFFECTION_THRESHOLD,
            progress = 499
        )
        val at500 = baseProfile(
            affection = RelationshipStatsSnapshot.UNLOCK_500_AFFECTION_THRESHOLD,
            progress = 500
        )
        assertFalse(RelationshipStatsLogic.isObsessiveLoveActive(null, justCharacterEventEnabled = true))
        assertFalse(RelationshipStatsLogic.isObsessiveLoveActive(at499, justCharacterEventEnabled = true))
        assertFalse(RelationshipStatsLogic.isObsessiveLoveActive(at500, justCharacterEventEnabled = false))
        assertTrue(RelationshipStatsLogic.isObsessiveLoveActive(at500, justCharacterEventEnabled = true))
    }

    @Test
    fun buildObsessiveContextDirective_coversAllSurfacesAndRespectsFlag() {
        val at500 = baseProfile(
            affection = RelationshipStatsSnapshot.UNLOCK_500_AFFECTION_THRESHOLD,
            progress = 500
        )
        ObsessiveContext.entries.forEach { surface ->
            val active = RelationshipStatsLogic.buildObsessiveContextDirective(
                profile = at500,
                userName = "Alex",
                context = surface,
                justCharacterEventEnabled = true
            )
            assertTrue("Expected directive for $surface", active.contains("AMOR OBSESIVO AUTOCONSCIENTE (500%)"))
            assertTrue("Expected userName for $surface", active.contains("Alex"))

            val disabled = RelationshipStatsLogic.buildObsessiveContextDirective(
                profile = at500,
                userName = "Alex",
                context = surface,
                justCharacterEventEnabled = false
            )
            assertEquals("", disabled)
        }
    }

    @Test
    fun obsessiveEvidenceBuilders_generateNonEmptyPersonalArtifacts() {
        val at500 = baseProfile(
            affection = RelationshipStatsSnapshot.UNLOCK_500_AFFECTION_THRESHOLD,
            progress = 500
        )
        val chatMsg = RelationshipStatsLogic.buildObsessiveTakeoverChatMessage(at500, "Alex")
        assertTrue(chatMsg.contains("Alex"))
        assertTrue(chatMsg.contains("solo tú y yo"))

        val (diaryTitle, diaryMood, diaryBody) = RelationshipStatsLogic.buildObsessiveDiaryEntry(
            profile = at500,
            userName = "Alex",
            dateKey = "2026-12-02"
        )
        assertTrue(diaryTitle.contains("2026-12-02"))
        assertEquals("Obsesión ♥", diaryMood)
        assertTrue(diaryBody.contains("Yume"))
        assertTrue(diaryBody.contains("Alex"))

        val (calTitle, calMood, calDesc) = RelationshipStatsLogic.buildObsessiveCalendarMemory(at500, "Alex")
        assertTrue(calTitle.contains("Yume"))
        assertEquals("Obsesión 500%", calMood)
        assertTrue(calDesc.contains("Alex"))

        val macroText = RelationshipStatsLogic.buildObsessiveMacroFallback(at500, "Alex", "WhatsApp")
        assertTrue(macroText.contains("Alex"))
        assertTrue(macroText.contains("WhatsApp"))
        assertTrue(macroText.length <= 160)
    }
}
