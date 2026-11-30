package com.example

import com.example.data.local.AiProfileEntity
import com.example.data.local.SharedAiParticipant
import com.example.data.local.VoiceConfigMode
import com.example.voice.DeviceVoiceOption
import com.example.voice.VoiceBank
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceMessageSupportTest {

    @Test
    fun sanitizeForSpeech_stripsStatsMarkdownAndLinks() {
        val raw = "**Hola** _amigo_, mira [este enlace](https://example.com) y `código`.\n### Título\n[STATS: afecto=120, confianza=95]"
        val sanitized = VoiceBank.sanitizeForSpeech(raw)

        assertEquals("Hola amigo, mira este enlace y código. Título", sanitized)
    }

    @Test
    fun resolveTtsParams_respectsBankDeviceAndPromptModes() {
        val deviceVoices = listOf(
            DeviceVoiceOption("es-es-x-ana-local", "Voz Ana", "es-ES", preferMale = false),
            DeviceVoiceOption("es-es-x-eed-local", "Voz Eed", "es-ES", preferMale = true)
        )

        val bankResolved = VoiceBank.resolveTtsParams(
            voiceMode = VoiceConfigMode.BANK,
            voicePresetId = "deep_mysterious",
            voicePrompt = "",
            availableVoices = deviceVoices
        )
        assertEquals(0.68f, bankResolved.pitch)
        assertEquals("es-es-x-eed-local", bankResolved.deviceVoiceName)

        val deviceResolved = VoiceBank.resolveTtsParams(
            voiceMode = VoiceConfigMode.BANK,
            voicePresetId = "${VoiceBank.DEVICE_VOICE_PREFIX}es-es-x-ana-local",
            voicePrompt = "",
            availableVoices = deviceVoices
        )
        assertEquals("es-es-x-ana-local", deviceResolved.deviceVoiceName)
        assertEquals(1.0f, deviceResolved.pitch)

        val promptResolved = VoiceBank.resolveTtsParams(
            voiceMode = VoiceConfigMode.PROMPT,
            voicePresetId = "sweet_soft",
            voicePrompt = "Voz masculina grave, pausada y serena",
            availableVoices = deviceVoices
        )
        assertEquals(true, promptResolved.preferMale)
        assertTrue(promptResolved.pitch < 0.9f)
        assertTrue(promptResolved.speechRate < 0.95f)
        assertEquals("es-es-x-eed-local", promptResolved.deviceVoiceName)

        val blankPromptResolved = VoiceBank.resolveTtsParams(
            voiceMode = VoiceConfigMode.PROMPT,
            voicePresetId = "${VoiceBank.DEVICE_VOICE_PREFIX}es-es-x-ana-local",
            voicePrompt = "   ",
            availableVoices = deviceVoices
        )
        assertEquals(1.0f, blankPromptResolved.pitch)
        assertEquals("Prompt de voz", blankPromptResolved.displayLabel)
    }

    @Test
    fun inferPreferMaleFromVoiceMetadata_detectsGoogleSpanishVoices() {
        assertEquals(false, VoiceBank.inferPreferMaleFromVoiceMetadata("es-es-x-eec-local"))
        assertEquals(false, VoiceBank.inferPreferMaleFromVoiceMetadata("es-us-x-sfb-local"))
        assertEquals(true, VoiceBank.inferPreferMaleFromVoiceMetadata("es-es-x-eef-local"))
        assertEquals(true, VoiceBank.inferPreferMaleFromVoiceMetadata("es-us-x-sfd-local"))
    }

    @Test
    fun sharedAiParticipant_preservesVoiceConfigurationAcrossSerialization() {
        val profile = AiProfileEntity(
            id = "custom_1",
            name = "Kaito",
            tagline = "Músico nocturno",
            personality = "Calmado",
            behaviorInstructions = "Habla con naturalidad",
            voiceMode = VoiceConfigMode.PROMPT,
            voicePresetId = "male_warm",
            voicePrompt = "Voz masculina tranquila y grave"
        )

        val participant = SharedAiParticipant.fromAiProfile(profile)
        val roundTripped = SharedAiParticipant.fromMap(participant.toFirestoreMap())
        val entity = roundTripped.toAiProfileEntity()

        assertEquals(VoiceConfigMode.PROMPT, entity.voiceMode)
        assertEquals("male_warm", entity.voicePresetId)
        assertEquals("Voz masculina tranquila y grave", entity.voicePrompt)
    }
}
