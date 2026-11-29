package com.example

import com.example.data.local.AiMacroDraftPayload
import com.example.data.local.AiProfileDraft
import com.example.data.local.AiProfileEntity
import com.example.data.local.AvatarPreset
import com.example.data.local.MacroCategory
import com.example.data.local.ResponseStyle
import com.example.data.local.VoiceConfigMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AiProfileDraftTest {

    @Test
    fun keyFor_returnsNewDraftKeyWhenNullOrBlankAndTrimmedIdOtherwise() {
        assertEquals(AiProfileDraft.NEW_DRAFT_KEY, AiProfileDraft.keyFor(null))
        assertEquals(AiProfileDraft.NEW_DRAFT_KEY, AiProfileDraft.keyFor("   "))
        assertEquals("yume", AiProfileDraft.keyFor(" yume "))
    }

    @Test
    fun hasChangesComparedTo_nullProfile_detectsDefaultVsEditedFields() {
        val untouched = AiProfileDraft.baseline(null)
        assertFalse(untouched.hasChangesComparedTo(null))

        assertTrue(untouched.copy(name = "Sora").hasChangesComparedTo(null))
        assertTrue(untouched.copy(tagline = "Astrónoma curiosa").hasChangesComparedTo(null))
        assertTrue(untouched.copy(appearance = "Cabello azul corto").hasChangesComparedTo(null))
        assertTrue(untouched.copy(personality = "Serena y directa").hasChangesComparedTo(null))
        assertTrue(untouched.copy(behaviorInstructions = "Habla en tono poético").hasChangesComparedTo(null))
        assertTrue(untouched.copy(responseStyle = ResponseStyle.CONCISE).hasChangesComparedTo(null))
        assertTrue(untouched.copy(avatarType = AvatarPreset.AURORA).hasChangesComparedTo(null))
        assertTrue(untouched.copy(avatarPath = "/data/user/0/avatar.png").hasChangesComparedTo(null))
        assertTrue(untouched.copy(openingPrompt = "Hola bajo las estrellas").hasChangesComparedTo(null))
        assertTrue(untouched.copy(voiceMode = VoiceConfigMode.PROMPT).hasChangesComparedTo(null))
        assertTrue(untouched.copy(voicePresetId = "warm_bright").hasChangesComparedTo(null))
        assertTrue(untouched.copy(voicePrompt = "Voz suave y pausada").hasChangesComparedTo(null))
        assertTrue(
            untouched.copy(
                pendingMacros = listOf(
                    AiMacroDraftPayload(
                        title = "Saludo matutino",
                        targetPackage = "com.whatsapp",
                        targetAppName = "WhatsApp",
                        triggerContext = "Al recibir mensaje por la mañana",
                        cooldownMinutes = 10,
                        isEnabled = true
                    )
                )
            ).hasChangesComparedTo(null)
        )
    }

    @Test
    fun hasChangesComparedTo_existingProfile_detectsMatchingVsModified() {
        val profile = AiProfileEntity(
            id = "bot_42",
            name = "Kaito",
            tagline = "Barista nocturno",
            appearance = "Delantal oscuro y gafas",
            personality = "Tranquilo e irónico",
            behaviorInstructions = "Usa metáforas de café",
            responseStyle = ResponseStyle.DETAILED,
            avatarType = AvatarPreset.EMERALD,
            avatarPath = "/files/avatars/kaito.jpg",
            openingPrompt = "¿Qué te sirvo esta noche?",
            voiceMode = VoiceConfigMode.PROMPT,
            voicePresetId = "deep_calm",
            voicePrompt = "Tono grave y relajado"
        )

        val baseline = AiProfileDraft.baseline(profile)
        assertFalse(baseline.hasChangesComparedTo(profile))
        assertEquals("bot_42", baseline.draftKey)
        assertEquals("/files/avatars/kaito.jpg", baseline.avatarPath)

        val edited = baseline.copy(tagline = "Barista de medianoche")
        assertTrue(edited.hasChangesComparedTo(profile))
    }

    @Test
    fun encodeAndDecodeMapFromJson_preservesAllFieldsAndPendingMacros() {
        val macro = AiMacroDraftPayload(
            title = "Resumen",
            targetPackage = "com.example.mail",
            targetAppName = "Mail",
            triggerContext = "Cuando llegue correo urgente",
            cooldownMinutes = 15,
            isEnabled = false,
            category = MacroCategory.PRODUCTIVITY,
            allowReply = false,
            maxReplyTurns = 2
        )
        val newDraft = AiProfileDraft(
            draftKey = AiProfileDraft.NEW_DRAFT_KEY,
            targetProfileId = null,
            name = "Noa",
            tagline = "Compañera de estudio",
            appearance = "Suéter beige",
            personality = "Paciente y metódica",
            behaviorInstructions = "Explica paso a paso",
            responseStyle = ResponseStyle.BALANCED,
            avatarType = AvatarPreset.CORAL,
            avatarPath = "/tmp/noa.png",
            openingPrompt = "¿Empezamos con el tema de hoy?",
            voiceMode = VoiceConfigMode.BANK,
            voicePresetId = "sweet_soft",
            voicePrompt = "Ritmo claro",
            pendingMacros = listOf(macro),
            savedAtMillis = 1_764_428_000_000L
        )
        val editDraft = AiProfileDraft(
            draftKey = "yume",
            targetProfileId = "yume",
            name = "Yume",
            tagline = "Editado",
            savedAtMillis = 1_764_428_111_000L
        )

        val encoded = AiProfileDraft.encodeMapToJson(
            mapOf(
                AiProfileDraft.NEW_DRAFT_KEY to newDraft,
                "yume" to editDraft
            )
        )
        val decoded = AiProfileDraft.decodeMapFromJson(encoded)

        assertEquals(2, decoded.size)
        assertEquals(newDraft, decoded[AiProfileDraft.NEW_DRAFT_KEY])
        assertEquals(editDraft, decoded["yume"])
    }
}
