package com.example.data.local

import org.json.JSONArray
import org.json.JSONObject

data class AiMacroDraftPayload(
    val title: String,
    val targetPackage: String,
    val targetAppName: String,
    val triggerContext: String,
    val cooldownMinutes: Int,
    val isEnabled: Boolean,
    val category: String = MacroCategory.GENERAL,
    val allowReply: Boolean = true,
    val maxReplyTurns: Int = 1
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("title", title)
        put("targetPackage", targetPackage)
        put("targetAppName", targetAppName)
        put("triggerContext", triggerContext)
        put("cooldownMinutes", cooldownMinutes)
        put("isEnabled", isEnabled)
        put("category", category)
        put("allowReply", allowReply)
        put("maxReplyTurns", maxReplyTurns)
    }

    companion object {
        fun fromJson(obj: JSONObject?): AiMacroDraftPayload? {
            if (obj == null) return null
            val title = obj.optString("title", "")
            val targetPackage = obj.optString("targetPackage", "")
            val targetAppName = obj.optString("targetAppName", "")
            val triggerContext = obj.optString("triggerContext", "")
            if (title.isBlank() && triggerContext.isBlank()) return null
            return AiMacroDraftPayload(
                title = title,
                targetPackage = targetPackage,
                targetAppName = targetAppName,
                triggerContext = triggerContext,
                cooldownMinutes = obj.optInt("cooldownMinutes", 5),
                isEnabled = obj.optBoolean("isEnabled", true),
                category = obj.optString("category", MacroCategory.GENERAL),
                allowReply = obj.optBoolean("allowReply", true),
                maxReplyTurns = obj.optInt("maxReplyTurns", 1)
            )
        }
    }
}

data class AiProfileDraft(
    val draftKey: String,
    val targetProfileId: String? = null,
    val name: String = "",
    val tagline: String = "",
    val appearance: String = "",
    val personality: String = DEFAULT_PERSONALITY,
    val behaviorInstructions: String = DEFAULT_BEHAVIOR_INSTRUCTIONS,
    val responseStyle: String = ResponseStyle.BALANCED,
    val avatarType: String = AvatarPreset.ORB,
    val avatarPath: String? = null,
    val openingPrompt: String = "",
    val voiceMode: String = VoiceConfigMode.BANK,
    val voicePresetId: String = DEFAULT_VOICE_PRESET_ID,
    val voicePrompt: String = "",
    val pendingMacros: List<AiMacroDraftPayload> = emptyList(),
    val savedAtMillis: Long = System.currentTimeMillis()
) {
    fun hasChangesComparedTo(initialProfile: AiProfileEntity?): Boolean {
        val base = baseline(initialProfile)
        return name != base.name ||
            tagline != base.tagline ||
            appearance != base.appearance ||
            personality != base.personality ||
            behaviorInstructions != base.behaviorInstructions ||
            responseStyle != base.responseStyle ||
            avatarType != base.avatarType ||
            avatarPath != base.avatarPath ||
            openingPrompt != base.openingPrompt ||
            voiceMode != base.voiceMode ||
            voicePresetId != base.voicePresetId ||
            voicePrompt != base.voicePrompt ||
            pendingMacros != base.pendingMacros
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("draftKey", draftKey)
        if (!targetProfileId.isNullOrBlank()) {
            put("targetProfileId", targetProfileId)
        }
        put("name", name)
        put("tagline", tagline)
        put("appearance", appearance)
        put("personality", personality)
        put("behaviorInstructions", behaviorInstructions)
        put("responseStyle", responseStyle)
        put("avatarType", avatarType)
        if (!avatarPath.isNullOrBlank()) {
            put("avatarPath", avatarPath)
        }
        put("openingPrompt", openingPrompt)
        put("voiceMode", voiceMode)
        put("voicePresetId", voicePresetId)
        put("voicePrompt", voicePrompt)
        put("savedAtMillis", savedAtMillis)
        val macrosArray = JSONArray()
        pendingMacros.forEach { macrosArray.put(it.toJson()) }
        put("pendingMacros", macrosArray)
    }

    companion object {
        const val NEW_DRAFT_KEY = "__new__"
        const val DEFAULT_PERSONALITY = "Cercana, clara y amable."
        const val DEFAULT_BEHAVIOR_INSTRUCTIONS = "Responde de forma natural y bien estructurada."
        const val DEFAULT_VOICE_PRESET_ID = "sweet_soft"

        fun keyFor(profileId: String?): String =
            profileId?.trim()?.takeIf { it.isNotEmpty() } ?: NEW_DRAFT_KEY

        fun baseline(initialProfile: AiProfileEntity?): AiProfileDraft {
            val cleanId = initialProfile?.id?.trim()?.takeIf { it.isNotEmpty() }
            return AiProfileDraft(
                draftKey = keyFor(cleanId),
                targetProfileId = cleanId,
                name = initialProfile?.name ?: "",
                tagline = initialProfile?.tagline ?: "",
                appearance = initialProfile?.appearance ?: "",
                personality = initialProfile?.personality ?: DEFAULT_PERSONALITY,
                behaviorInstructions = initialProfile?.behaviorInstructions ?: DEFAULT_BEHAVIOR_INSTRUCTIONS,
                responseStyle = initialProfile?.responseStyle ?: ResponseStyle.BALANCED,
                avatarType = initialProfile?.avatarType?.takeIf { it != AvatarPreset.PHOTO } ?: AvatarPreset.ORB,
                avatarPath = initialProfile?.avatarPath?.takeIf { it.isNotBlank() },
                openingPrompt = initialProfile?.openingPrompt ?: "",
                voiceMode = initialProfile?.voiceMode ?: VoiceConfigMode.BANK,
                voicePresetId = initialProfile?.voicePresetId ?: DEFAULT_VOICE_PRESET_ID,
                voicePrompt = initialProfile?.voicePrompt ?: "",
                pendingMacros = emptyList(),
                savedAtMillis = 0L
            )
        }

        fun fromJson(obj: JSONObject?): AiProfileDraft? {
            if (obj == null) return null
            val rawTargetId = obj.optString("targetProfileId", "").trim().takeIf { it.isNotEmpty() }
            val draftKey = obj.optString("draftKey", "").trim().ifBlank { keyFor(rawTargetId) }
            val macrosArr = obj.optJSONArray("pendingMacros")
            val macros = buildList {
                if (macrosArr != null) {
                    for (i in 0 until macrosArr.length()) {
                        AiMacroDraftPayload.fromJson(macrosArr.optJSONObject(i))?.let { add(it) }
                    }
                }
            }
            val rawAvatarPath = obj.optString("avatarPath", "").trim().takeIf { it.isNotEmpty() }
            return AiProfileDraft(
                draftKey = draftKey,
                targetProfileId = rawTargetId,
                name = obj.optString("name", ""),
                tagline = obj.optString("tagline", ""),
                appearance = obj.optString("appearance", ""),
                personality = obj.optString("personality", DEFAULT_PERSONALITY),
                behaviorInstructions = obj.optString("behaviorInstructions", DEFAULT_BEHAVIOR_INSTRUCTIONS),
                responseStyle = obj.optString("responseStyle", ResponseStyle.BALANCED),
                avatarType = obj.optString("avatarType", AvatarPreset.ORB),
                avatarPath = rawAvatarPath,
                openingPrompt = obj.optString("openingPrompt", ""),
                voiceMode = obj.optString("voiceMode", VoiceConfigMode.BANK),
                voicePresetId = obj.optString("voicePresetId", DEFAULT_VOICE_PRESET_ID),
                voicePrompt = obj.optString("voicePrompt", ""),
                pendingMacros = macros,
                savedAtMillis = obj.optLong("savedAtMillis", 0L)
            )
        }

        fun decodeMapFromJson(raw: String?): Map<String, AiProfileDraft> {
            if (raw.isNullOrBlank()) return emptyMap()
            return runCatching {
                val root = JSONObject(raw)
                val map = linkedMapOf<String, AiProfileDraft>()
                val keys = root.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val draft = fromJson(root.optJSONObject(key))
                    if (draft != null) {
                        map[key] = draft.copy(draftKey = key)
                    }
                }
                map.toMap()
            }.getOrDefault(emptyMap())
        }

        fun encodeMapToJson(drafts: Map<String, AiProfileDraft>): String {
            val root = JSONObject()
            drafts.forEach { (key, draft) ->
                root.put(key, draft.copy(draftKey = key).toJson())
            }
            return root.toString()
        }
    }
}
