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
            pitch = 1.18f,
            speechRate = 0.94f,
            preferMale = false,
            deliveryHint = "Voz dulce, tierna, cercana y con calidez emocional."
        ),
        VoiceBankPreset(
            id = "cheerful_youth",
            label = "Alegre y juvenil",
            subtitle = "Expresiva, rápida y con chispa",
            pitch = 1.28f,
            speechRate = 1.11f,
            preferMale = false,
            deliveryHint = "Voz alegre, animada, juvenil y expresiva."
        ),
        VoiceBankPreset(
            id = "calm_warm",
            label = "Cálida y serena",
            subtitle = "Pausada, natural y reconfortante",
            pitch = 0.96f,
            speechRate = 0.89f,
            preferMale = false,
            deliveryHint = "Voz cálida, serena, natural y reconfortante."
        ),
        VoiceBankPreset(
            id = "male_warm",
            label = "Masculina cercana",
            subtitle = "Tono medio-grave, amigable y seguro",
            pitch = 0.80f,
            speechRate = 0.97f,
            preferMale = true,
            deliveryHint = "Voz masculina cercana, segura y natural."
        ),
        VoiceBankPreset(
            id = "deep_mysterious",
            label = "Grave y misteriosa",
            subtitle = "Profunda, pausada y envolvente",
            pitch = 0.68f,
            speechRate = 0.85f,
            preferMale = true,
            deliveryHint = "Voz profunda, grave, pausada e intrigante."
        ),
        VoiceBankPreset(
            id = "ethereal_dreamy",
            label = "Etérea y pausada",
            subtitle = "Suave, soñadora y calmada",
            pitch = 1.10f,
            speechRate = 0.80f,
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
        } else if (voiceMode == VoiceConfigMode.PROMPT) {
            "Prompt de voz"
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
        if (voiceMode == VoiceConfigMode.PROMPT) {
            val trimmedPrompt = voicePrompt.trim()
            if (trimmedPrompt.isBlank()) {
                val matchedDevice = pickMatchingDeviceVoice(availableVoices, preferMale = null)
                return ResolvedTtsVoice(
                    pitch = 1.0f,
                    speechRate = 0.98f,
                    deviceVoiceName = matchedDevice?.voiceName,
                    preferMale = null,
                    displayLabel = "Prompt de voz",
                    deliveryDirective = "Habla con naturalidad y expresividad en conversación."
                )
            }

            val lower = trimmedPrompt.lowercase(Locale.getDefault())
            val hasMale = listOf(
                "masculin", "hombre", "chico", "varonil", "caballero", "barítono", "baritono",
                "bajo", "señor", "senor", "padr", "abuelo", "male", "man", "boy", "guy"
            ).any { lower.contains(it) }
            val hasFemale = listOf(
                "femenin", "mujer", "chica", "femenina", "soprano", "dulce", "tierna",
                "anime", "kawaii", "señora", "senora", "niña", "nina", "female", "woman", "girl"
            ).any { lower.contains(it) }

            val preferMale: Boolean? = when {
                hasMale && !hasFemale -> true
                hasFemale && !hasMale -> false
                else -> null
            }

            var pitch = when {
                listOf("muy grave", "ultra grave", "profund", "oscur", "demon", "monstru", "deep", "bass")
                    .any { lower.contains(it) } -> 0.70f
                listOf("grave", "ronc", "varonil", "serio", "seria", "autoritari", "low")
                    .any { lower.contains(it) } -> 0.80f
                hasMale && !hasFemale -> 0.84f
                listOf("muy agud", "chill", "kawaii", "anime", "infantil", "pequeñ", "niña", "nina", "high pitch")
                    .any { lower.contains(it) } -> 1.28f
                listOf("agud", "juvenil", "alegre", "chispa", "brillante", "bright")
                    .any { lower.contains(it) } -> 1.20f
                listOf("dulce", "tiern", "suave", "cálid", "calid", "soft", "sweet")
                    .any { lower.contains(it) } -> 1.14f
                hasFemale && !hasMale -> 1.12f
                else -> 1.0f
            }

            if (listOf("susurr", "íntim", "intim", "whisper").any { lower.contains(it) } && pitch > 1.0f) {
                pitch = (pitch - 0.06f).coerceAtLeast(1.02f)
            }

            val speechRate = when {
                listOf("muy lent", "susurr", "etérea", "eterea", "hipnótic", "hipnotic", "soñador", "slowly")
                    .any { lower.contains(it) } -> 0.80f
                listOf("lent", "pausad", "calmad", "seren", "tranquil", "relaj", "calm", "slow", "soft")
                    .any { lower.contains(it) } -> 0.88f
                listOf("muy rápid", "muy rapid", "aceler", "hiper", "nervios", "eufor", "fast")
                    .any { lower.contains(it) } -> 1.18f
                listOf("rápid", "rapid", "enérgic", "energic", "alegre", "animad", "chispa", "dinámic", "energetic")
                    .any { lower.contains(it) } -> 1.09f
                else -> 0.98f
            }

            val matchedDevice = pickMatchingDeviceVoice(availableVoices, preferMale)
            return ResolvedTtsVoice(
                pitch = pitch.coerceIn(0.6f, 1.5f),
                speechRate = speechRate.coerceIn(0.65f, 1.4f),
                deviceVoiceName = matchedDevice?.voiceName,
                preferMale = preferMale,
                displayLabel = "Prompt: ${trimmedPrompt.take(36)}",
                deliveryDirective = "Adapta tu manera de hablar en la llamada a esta descripción vocal: $trimmedPrompt."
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

        val presetIndex = presets.indexOfFirst { it.id == voicePresetId }.let { if (it >= 0) it else 0 }
        val preset = presets[presetIndex]
        val matchedDevice = pickMatchingDeviceVoice(
            voices = availableVoices,
            preferMale = preset.preferMale,
            variantIndex = presetIndex
        )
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
        preferMale: Boolean?,
        variantIndex: Int = 0
    ): DeviceVoiceOption? {
        if (voices.isEmpty()) return null
        if (preferMale == null) {
            return voices[variantIndex.mod(voices.size)]
        }
        val exactMatches = voices.filter { it.preferMale == preferMale }
        if (exactMatches.isNotEmpty()) {
            return exactMatches[variantIndex.mod(exactMatches.size)]
        }
        val neutralMatches = voices.filter { it.preferMale == null }
        if (neutralMatches.isNotEmpty()) {
            return neutralMatches[variantIndex.mod(neutralMatches.size)]
        }
        return voices.first()
    }

    fun inferPreferMaleFromVoice(voice: Voice): Boolean? {
        return inferPreferMaleFromVoiceMetadata(
            voiceName = voice.name,
            features = voice.features.orEmpty()
        )
    }

    fun inferPreferMaleFromVoiceMetadata(
        voiceName: String,
        features: Set<String> = emptySet()
    ): Boolean? {
        val nameLower = voiceName.lowercase(Locale.ROOT)
        val featuresLower = features.joinToString(" ").lowercase(Locale.ROOT)
        val combined = "$nameLower $featuresLower"
        val femaleMarkers = listOf(
            "female", "woman", "mujer", "femenin",
            "es-es-x-ana", "es-es-x-eea", "es-es-x-eec", "es-es-x-eee",
            "es-us-x-sfb", "es-us-x-sfc", "es-us-x-esc",
            "conchita", "lucia", "elena", "laura", "carmen", "paloma", "lupe", "penelope",
            "-f-", "_f_", "#female", "f00"
        )
        val maleMarkers = listOf(
            "male", "man", "hombre", "masculin",
            "es-es-x-eed", "es-es-x-eef",
            "es-us-x-sfd", "es-us-x-esd", "es-us-x-esf",
            "enrique", "sergio", "miguel", "jorge", "diego", "carlos",
            "-m-", "_m_", "#male", "m00"
        )
        return when {
            femaleMarkers.any { combined.contains(it) } -> false
            maleMarkers.any { combined.contains(it) } -> true
            else -> null
        }
    }

    fun sanitizeForSpeech(rawText: String): String {
        return rawText
            .replace(Regex("\\[STATS:[^\\]]+\\]", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\[([^\\]]+)]\\(([^)]+)\\)"), "$1")
            .replace(Regex("\\*+"), "")
            .replace(Regex("(?<=\\p{L}|\\p{N})_(?=\\p{L}|\\p{N})"), " ")
            .replace("_", "")
            .replace("`", "")
            .replace("#", "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
