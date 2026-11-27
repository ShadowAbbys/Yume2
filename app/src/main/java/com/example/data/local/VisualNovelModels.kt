package com.example.data.local

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

@JsonClass(generateAdapter = true)
data class VisualNovelChoice(
    val id: String,
    val text: String,
    val tone: String = ""
)

object VisualNovelJsonCodec {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val choiceListType =
        Types.newParameterizedType(List::class.java, VisualNovelChoice::class.java)
    private val choicesAdapter = moshi.adapter<List<VisualNovelChoice>>(choiceListType)

    fun decodeChoices(raw: String): List<VisualNovelChoice> {
        if (raw.isBlank() || raw == "[]") return emptyList()
        return runCatching { choicesAdapter.fromJson(raw).orEmpty() }.getOrDefault(emptyList())
    }

    fun encodeChoices(choices: List<VisualNovelChoice>): String {
        if (choices.isEmpty()) return "[]"
        return runCatching { choicesAdapter.toJson(choices) }.getOrDefault("[]")
    }
}
