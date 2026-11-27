package com.example.voice

import android.speech.tts.Voice
import com.example.data.local.VoiceConfigMode
import java.util.Locale

data class VoiceBankPreset(
    val id: String,
    val label: String,
    val subtitle: String,
    val pitch: Float,
    val speechRate: Float,
    val preferMale: Boolean,
    val deliveryHint: String
)

data class DeviceVoiceOption(
    val voiceName: String,
    val displayLabel: String,
    val localeTag: String,
    val preferMale: Boolean?
)

data class ResolvedTtsVoice(
    val pitch: Float,
    val speechRate: Float,
    val deviceVoiceName: String?,
    val preferMale: Boolean?,
    val displayLabel: String,
    val deliveryDirective: String
)

object VoiceBank {
    const val DEVICE_VOICE_PREFIX = "device:"

    val presets: List<VoiceBankPreset> = listOf(
        VoiceBankPreset(
            id = "sweet_soft",
            label = "Dulce y suave",
            subtitle = "Tono tierno, cercano y delicado",
            pitch = 1.14f,
            speechRate = 0.95f,
            preferMale = false,
            deliveryHint = "Voz dulce, tierna, cercana y con calidez emocional."
        ),
        VoiceBankPreset(
            id = "cheerful_youth",
            label = "Alegre y juvenil",
            subtitle = "Expresiva, rápida y con chispa",
            pitch = 1.22f,
            speechRate = 1.07f,
            preferMale = false,
            deliveryHint = "Voz alegre, animada, juvenil y expresiva."
        ),
        VoiceBankPreset(
            id = "calm_warm",
            label = "Cálida y serena",
            subtitle = "Pausada, natural y reconfortante",
            pitch = 1.00f,
            speechRate = 0.92f,
            preferMale = false,
            deliveryHint = "Voz cálida, serena, natural y reconfortante."
        ),
        VoiceBankPreset(
            id = "male_warm",
            label = "Masculina cercana",
            subtitle = "Tono medio-grave, amigable y seguro",
            pitch = 0.84f,
            speechRate = 0.98f,
            preferMale = true,
            deliveryHint = "Voz masculina cercana, segura y natural."
        ),
        VoiceBankPreset(
            id = "deep_mysterious",
            label = "Grave y misteriosa",
            subtitle = "Profunda, pausada y envolvente",
            pitch = 0.74f,
            speechRate = 0.89f,
            preferMale = true,
            deliveryHint = "Voz profunda, grave, pausada e intrigante."
        ),
        VoiceBankPreset(
            id = "ethereal_dreamy",
            label = "Etérea y pausada",
            subtitle = "Suave, soñadora y calmada",
            pitch = 1.08f,
            speechRate = 0.84f,
            preferMale = false,
            deliveryHint = "Voz suave, pausada, soñadora y envolvente."
        )
    )

    fun defaultPresetForProfile(profileId: String): String = when (profileId) {
        "dev" -> "deep_mysterious"
        "pluma" -> "cheerful_youth"
        "mentora" -> "calm_warm"
        else -> "sweet_soft"
    }

    fun getVoiceSummaryLabel(voiceMode: String, voicePresetId: String, voicePrompt: String): String {
        return if (voiceMode == VoiceConfigMode.PROMPT && voicePrompt.isNotBlank()) {
            "Prompt de voz personalizado"
        } else if (voicePresetId.startsWith(DEVICE_VOICE_PREFIX)) {
            "Voz del dispositivo"
        } else {
            presets.firstOrNull { it.id == voicePresetId }?.label ?: presets.first().label
        }
    }

    fun resolveTtsParams(
        voiceMode: String,
        voicePresetId: String,
        voicePrompt: String,
        availableVoices: List<DeviceVoiceOption>
    ): ResolvedTtsVoice {
        if (voiceMode == VoiceConfigMode.PROMPT && voicePrompt.isNotBlank()) {
            val lower = voicePrompt.lowercase(Locale.getDefault())
            val hasMale = listOf(
                "masculin", "hombre", "chico", "varonil", "caballero", "barítono", "baritono", "bajo"
            ).any { lower.contains(it) }
            val hasFemale = listOf(
                "femenin", "mujer", "chica", "femenina", "soprano", "dulce", "tierna", "anime", "kawaii"
            ).any { lower.contains(it) }

            val preferMale: Boolean? = when {
                hasMale && !hasFemale -> true
                hasFemale && !hasMale -> false
                else -> null
            }

            var pitch = when {
                listOf("grave", "profund", "ronc", "oscur", "varonil").any { lower.contains(it) } -> 0.78f
                hasMale && !hasFemale -> 0.85f
                listOf("agud", "chill", "kawaii", "anime", "infantil", "pequeñ").any { lower.contains(it) } -> 1.22f
                listOf("dulce", "tiern", "suave", "alegre", "juvenil").any { lower.contains(it) } -> 1.13f
                else -> 1.0f
            }

            if (listOf("susurr", "cálid", "calid").any { lower.contains(it) } && pitch > 1.0f) {
                pitch = 1.06f
            }

            val speechRate = when {
                listOf("muy lent", "susurr", "etérea", "eterea", "hipnótic").any { lower.contains(it) } -> 0.83f
                listOf("lent", "pausad", "calmad", "seren", "tranquil", "relaj").any { lower.contains(it) } -> 0.90f
                listOf("rápid", "rapid", "enérgic", "energic", "nervios", "aceler").any { lower.contains(it) } -> 1.12f
                listOf("alegre", "animad", "chispa", "dinámic").any { lower.contains(it) } -> 1.05f
                else -> 0.98f
            }

            val matchedDevice = pickMatchingDeviceVoice(availableVoices, preferMale)
            return ResolvedTtsVoice(
                pitch = pitch.coerceIn(0.6f, 1.5f),
                speechRate = speechRate.coerceIn(0.65f, 1.4f),
                deviceVoiceName = matchedDevice?.voiceName,
                preferMale = preferMale,
                displayLabel = "Prompt: ${voicePrompt.trim().take(36)}",
                deliveryDirective = "Adapta tu manera de hablar en la llamada a esta descripción vocal: ${voicePrompt.trim()}."
            )
        }

        if (voicePresetId.startsWith(DEVICE_VOICE_PREFIX)) {
            val rawName = voicePresetId.removePrefix(DEVICE_VOICE_PREFIX)
            val found = availableVoices.firstOrNull { it.voiceName == rawName }
            return ResolvedTtsVoice(
                pitch = 1.0f,
                speechRate = 1.0f,
                deviceVoiceName = found?.voiceName ?: rawName,
                preferMale = found?.preferMale,
                displayLabel = found?.displayLabel ?: "Voz del dispositivo",
                deliveryDirective = "Habla con naturalidad, fluidez y calidez en conversación telefónica."
            )
        }

        val preset = presets.firstOrNull { it.id == voicePresetId } ?: presets.first()
        val matchedDevice = pickMatchingDeviceVoice(availableVoices, preset.preferMale)
        return ResolvedTtsVoice(
            pitch = preset.pitch,
            speechRate = preset.speechRate,
            deviceVoiceName = matchedDevice?.voiceName,
            preferMale = preset.preferMale,
            displayLabel = preset.label,
            deliveryDirective = preset.deliveryHint
        )
    }

    private fun pickMatchingDeviceVoice(
        voices: List<DeviceVoiceOption>,
        preferMale: Boolean?
    ): DeviceVoiceOption? {
        if (voices.isEmpty() || preferMale == null) return voices.firstOrNull()
        return voices.firstOrNull { it.preferMale == preferMale } ?: voices.firstOrNull()
    }

    fun inferPreferMaleFromVoice(voice: Voice): Boolean? {
        val nameLower = voice.name.lowercase(Locale.ROOT)
        val featuresLower = voice.features.joinToString(" ").lowercase(Locale.ROOT)
        val combined = "$nameLower $featuresLower"
        return when {
            combined.contains("female") || combined.contains("woman") ||
                combined.contains("es-es-x-ana") || combined.contains("es-us-x-sfb") ||
                combined.contains("-f-") || combined.contains("f00") -> false
            combined.contains("male") || combined.contains("man") ||
                combined.contains("es-es-x-eed") || combined.contains("es-us-x-esd") ||
                combined.contains("-m-") || combined.contains("m00") -> true
            else -> null
        }
    }

    fun sanitizeForSpeech(rawText: String): String {
        return rawText
            .replace(Regex("\\*+"), "")
            .replace(Regex("_+"), " ")
            .replace("`", "")
            .replace("#", "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
