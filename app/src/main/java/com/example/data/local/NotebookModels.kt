package com.example.data.local

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

object NotebookPaperStyle {
    const val LINED = "lined"
    const val GRID = "grid"
    const val DOTTED = "dotted"
    const val BLANK = "blank"
    const val PARCHMENT = "parchment"
    const val NIGHT = "night"

    val all = listOf(LINED, GRID, DOTTED, BLANK, PARCHMENT, NIGHT)
}

object NotebookCoverStyle {
    const val ROSE = "rose"
    const val LAVENDER = "lavender"
    const val MIDNIGHT = "midnight"
    const val SAGE = "sage"
    const val AMBER = "amber"
    const val COCOA = "cocoa"

    val all = listOf(ROSE, LAVENDER, MIDNIGHT, SAGE, AMBER, COCOA)
}

@JsonClass(generateAdapter = true)
data class CanvasPoint(
    val x: Float,
    val y: Float
)

@JsonClass(generateAdapter = true)
data class CanvasStroke(
    val id: String,
    val colorArgb: Long,
    val widthRatio: Float,
    val isHighlighter: Boolean = false,
    val points: List<CanvasPoint>
)

@JsonClass(generateAdapter = true)
data class CanvasSticker(
    val id: String,
    val emoji: String,
    val xNorm: Float,
    val yNorm: Float,
    val scale: Float = 1f
)

object NotebookJsonCodec {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val strokeListType = Types.newParameterizedType(List::class.java, CanvasStroke::class.java)
    private val stickerListType = Types.newParameterizedType(List::class.java, CanvasSticker::class.java)

    private val strokesAdapter = moshi.adapter<List<CanvasStroke>>(strokeListType)
    private val stickersAdapter = moshi.adapter<List<CanvasSticker>>(stickerListType)

    fun decodeStrokes(raw: String): List<CanvasStroke> {
        if (raw.isBlank() || raw == "[]") return emptyList()
        return runCatching { strokesAdapter.fromJson(raw).orEmpty() }.getOrDefault(emptyList())
    }

    fun encodeStrokes(strokes: List<CanvasStroke>): String {
        if (strokes.isEmpty()) return "[]"
        return runCatching { strokesAdapter.toJson(strokes) }.getOrDefault("[]")
    }

    fun decodeStickers(raw: String): List<CanvasSticker> {
        if (raw.isBlank() || raw == "[]") return emptyList()
        return runCatching { stickersAdapter.fromJson(raw).orEmpty() }.getOrDefault(emptyList())
    }

    fun encodeStickers(stickers: List<CanvasSticker>): String {
        if (stickers.isEmpty()) return "[]"
        return runCatching { stickersAdapter.toJson(stickers) }.getOrDefault("[]")
    }
}
