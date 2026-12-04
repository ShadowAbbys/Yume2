package com.example.data.remote

import com.squareup.moshi.JsonClass
import com.squareup.moshi.JsonWriter
import com.squareup.moshi.ToJson

// --- Gemini REST API DTOs ---

@JsonClass(generateAdapter = true)
data class GeminiInlineData(
    val mimeType: String,
    val data: String
)

@JsonClass(generateAdapter = true)
data class GeminiPart(
    val text: String? = null,
    val inlineData: GeminiInlineData? = null
)

@JsonClass(generateAdapter = true)
data class GeminiContent(
    val role: String? = null,
    val parts: List<GeminiPart> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GeminiSystemInstruction(
    val parts: List<GeminiPart>
)

@JsonClass(generateAdapter = true)
data class GeminiGenerationConfig(
    val responseModalities: List<String>? = null,
    val maxOutputTokens: Int? = null
)

@JsonClass(generateAdapter = true)
data class GeminiRequest(
    val contents: List<GeminiContent>,
    val systemInstruction: GeminiSystemInstruction? = null,
    val generationConfig: GeminiGenerationConfig? = null
)

@JsonClass(generateAdapter = true)
data class GeminiCandidate(
    val content: GeminiContent? = null
)

@JsonClass(generateAdapter = true)
data class GeminiApiError(
    val code: Int? = null,
    val message: String? = null,
    val status: String? = null
)

@JsonClass(generateAdapter = true)
data class GeminiResponse(
    val candidates: List<GeminiCandidate>? = null,
    val error: GeminiApiError? = null
)

// --- OpenAI / Compatible REST API DTOs ---

@JsonClass(generateAdapter = true)
data class OpenAiImageUrl(
    val url: String
)

@JsonClass(generateAdapter = true)
data class OpenAiContentPart(
    val type: String,
    val text: String? = null,
    val image_url: OpenAiImageUrl? = null
)

data class OpenAiOutgoingMessage(
    val role: String,
    val text: String?,
    val parts: List<OpenAiContentPart>? = null
)

@JsonClass(generateAdapter = true)
data class OpenAiOutgoingRequest(
    val model: String,
    val messages: List<OpenAiOutgoingMessage>,
    val temperature: Double = 0.7,
    val max_tokens: Int? = null
)

class OpenAiOutgoingMessageAdapter {
    @ToJson
    fun toJson(writer: JsonWriter, value: OpenAiOutgoingMessage) {
        writer.beginObject()
        writer.name("role").value(value.role)
        writer.name("content")
        val parts = value.parts
        if (!parts.isNullOrEmpty()) {
            writer.beginArray()
            parts.forEach { part ->
                writer.beginObject()
                writer.name("type").value(part.type)
                part.text?.let { writer.name("text").value(it) }
                part.image_url?.let { img ->
                    writer.name("image_url")
                    writer.beginObject()
                    writer.name("url").value(img.url)
                    writer.endObject()
                }
                writer.endObject()
            }
            writer.endArray()
        } else {
            writer.value(value.text ?: "")
        }
        writer.endObject()
    }
}

@JsonClass(generateAdapter = true)
data class OpenAiMessage(
    val role: String,
    val content: String? = null
)

@JsonClass(generateAdapter = true)
data class OpenAiChoice(
    val message: OpenAiMessage? = null
)

@JsonClass(generateAdapter = true)
data class OpenAiApiError(
    val message: String? = null,
    val type: String? = null,
    val code: String? = null
)

@JsonClass(generateAdapter = true)
data class OpenAiResponse(
    val choices: List<OpenAiChoice>? = null,
    val error: OpenAiApiError? = null
)
