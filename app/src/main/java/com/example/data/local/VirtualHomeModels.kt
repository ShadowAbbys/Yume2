package com.example.data.local

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.ArrayDeque
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

enum class VirtualSpriteStyle(
    val id: String,
    val promptStyleDesc: String
) {
    CHIBI_COZY(
        id = "chibi_cozy",
        promptStyleDesc = "cute 2D chibi RPG life-sim character sprite, crisp dark brown outlines, soft cel-shading, expressive eyes, cozy pastel indie game proportions (2.5-head chibi)"
    ),
    PIXEL_RETRO(
        id = "pixel_retro",
        promptStyleDesc = "clean 16-bit SNES/GBA cozy life-sim pixel art character sprite, crisp pixel clusters, vibrant palette, standing idle pose"
    ),
    ANIME_PASTEL(
        id = "anime_pastel",
        promptStyleDesc = "clean 2D anime visual-novel mini standing sprite, smooth vector lineart, warm pastel shading, expressive features"
    );

    companion object {
        fun fromId(id: String?): VirtualSpriteStyle =
            entries.firstOrNull { it.id == id } ?: CHIBI_COZY
    }
}

@JsonClass(generateAdapter = true)
data class SpriteCharacterDna(
    val hairColorHex: String = "#3D2B24",
    val hairStyle: String = "medium",
    val skinColorHex: String = "#F2C9AC",
    val eyeColorHex: String = "#4E6E8E",
    val outfitTopColorHex: String = "#E57399",
    val outfitBottomColorHex: String = "#4B5D7A",
    val shoeColorHex: String = "#33333D",
    val outfitStyle: String = "casual",
    val accessory: String = "none",
    val summary: String = ""
)

@JsonClass(generateAdapter = true)
data class BabyGeneticProfile(
    val dna: SpriteCharacterDna = SpriteCharacterDna(),
    val hairFrom: String = "both",
    val eyesFrom: String = "both",
    val outfitFrom: String = "both",
    val specialTrait: String = "",
    val traitsSummary: String = ""
)

object VirtualHomeJsonCodec {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val dnaAdapter = moshi.adapter(SpriteCharacterDna::class.java)
    private val babyAdapter = moshi.adapter(BabyGeneticProfile::class.java)

    fun encodeDna(dna: SpriteCharacterDna): String =
        runCatching { dnaAdapter.toJson(dna) }.getOrDefault("")

    fun decodeDna(json: String?): SpriteCharacterDna? {
        if (json.isNullOrBlank()) return null
        return runCatching { dnaAdapter.fromJson(json) }.getOrNull()
    }

    fun encodeBaby(profile: BabyGeneticProfile): String =
        runCatching { babyAdapter.toJson(profile) }.getOrDefault("")

    fun decodeBaby(json: String?): BabyGeneticProfile? {
        if (json.isNullOrBlank()) return null
        return runCatching { babyAdapter.fromJson(json) }.getOrNull()
    }
}

object BabyGeneticsEngine {
    private val suggestedNames = listOf(
        "Hikari", "Sora", "Miel", "Noa", "Lumi", "Leo", "Koko", "Aria", "Haru", "Nube"
    )

    fun suggestBabyName(userName: String, aiName: String, random: Random = Random.Default): String {
        val cleanUser = userName.trim()
        val cleanAi = aiName.trim()
        val blended = if (cleanUser.length >= 2 && cleanAi.length >= 2) {
            (cleanUser.take(2) + cleanAi.takeLast(2)).replaceFirstChar { it.uppercase() }
        } else null
        val pool = if (!blended.isNullOrBlank() && blended.length in 3..7) {
            suggestedNames + blended
        } else {
            suggestedNames
        }
        return pool[random.nextInt(pool.size)]
    }

    fun generateInheritedBaby(
        userDna: SpriteCharacterDna,
        aiDna: SpriteCharacterDna,
        userDisplayName: String,
        aiDisplayName: String,
        random: Random = Random.Default
    ): BabyGeneticProfile {
        val uLabel = userDisplayName.trim().ifBlank { "Tú" }
        val aLabel = aiDisplayName.trim().ifBlank { "tu IA" }

        val hairFromUser = random.nextBoolean()
        val hairColor = if (hairFromUser) userDna.hairColorHex else aiDna.hairColorHex
        val hairSourceLabel = if (hairFromUser) uLabel else aLabel

        // Favor opposite parent's eyes for visible dual inheritance
        val eyesFromUser = if (random.nextFloat() < 0.72f) !hairFromUser else hairFromUser
        val eyeColor = if (eyesFromUser) userDna.eyeColorHex else aiDna.eyeColorHex
        val eyeSourceLabel = if (eyesFromUser) uLabel else aLabel

        val skinColor = blendHexColors(userDna.skinColorHex, aiDna.skinColorHex, 0.5f)
        val topColor = blendHexColors(userDna.outfitTopColorHex, aiDna.outfitTopColorHex, 0.45f)
        val bottomColor = blendHexColors(userDna.outfitBottomColorHex, aiDna.outfitBottomColorHex, 0.55f)
        val shoeColor = if (random.nextBoolean()) userDna.shoeColorHex else aiDna.shoeColorHex

        val inheritedHairStyle = when {
            userDna.hairStyle == "curly" || aiDna.hairStyle == "curly" -> "curly"
            hairFromUser -> if (userDna.hairStyle == "long") "bob" else userDna.hairStyle
            else -> if (aiDna.hairStyle == "long") "bob" else aiDna.hairStyle
        }

        val inheritedAccessory = when {
            aiDna.accessory == "ears" || userDna.accessory == "ears" -> "ears"
            aiDna.accessory == "bow" || userDna.accessory == "bow" -> "bow"
            aiDna.accessory == "hat" || userDna.accessory == "hat" -> "hat"
            aiDna.accessory == "scarf" || userDna.accessory == "scarf" -> "scarf"
            else -> "none"
        }

        val accessoryNote = when (inheritedAccessory) {
            "ears" -> "con sus adorables orejitas heredadas"
            "bow" -> "con un lacito heredado"
            "hat" -> "con un gorrito heredado"
            "scarf" -> "con una bufandita suave"
            else -> "con una sonrisa mezcla de ambos"
        }

        val traitsSummary = buildString {
            append("Cabello de $hairSourceLabel · Ojos de $eyeSourceLabel · ")
            append("Tono de piel y ropita combinados de $uLabel y $aLabel ($accessoryNote).")
        }

        val babyDna = SpriteCharacterDna(
            hairColorHex = hairColor,
            hairStyle = inheritedHairStyle,
            skinColorHex = skinColor,
            eyeColorHex = eyeColor,
            outfitTopColorHex = topColor,
            outfitBottomColorHex = bottomColor,
            shoeColorHex = shoeColor,
            outfitStyle = "romper",
            accessory = inheritedAccessory,
            summary = traitsSummary
        )

        return BabyGeneticProfile(
            dna = babyDna,
            hairFrom = hairSourceLabel,
            eyesFrom = eyeSourceLabel,
            outfitFrom = "$uLabel & $aLabel",
            specialTrait = accessoryNote,
            traitsSummary = traitsSummary
        )
    }

    fun blendHexColors(hexA: String, hexB: String, ratioB: Float = 0.5f): String {
        val cA = parseColorSafe(hexA, 0xFFE5989B.toInt())
        val cB = parseColorSafe(hexB, 0xFF8E9AAF.toInt())
        val t = ratioB.coerceIn(0f, 1f)
        val r = (Color.red(cA) * (1f - t) + Color.red(cB) * t).roundToInt().coerceIn(0, 255)
        val g = (Color.green(cA) * (1f - t) + Color.green(cB) * t).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(cA) * (1f - t) + Color.blue(cB) * t).roundToInt().coerceIn(0, 255)
        return String.format("#%02X%02X%02X", r, g, b)
    }

    fun parseColorSafe(hex: String?, fallback: Int): Int {
        if (hex.isNullOrBlank()) return fallback
        return runCatching {
            val clean = if (hex.startsWith("#")) hex else "#$hex"
            Color.parseColor(clean)
        }.getOrDefault(fallback)
    }
}

object BitmapSpriteUtils {

    /**
     * Extracts plausible hair, skin, outfit, and shoe colors from a full-body portrait photo
     * so even offline mode produces sprites matching the uploaded full-body images.
     */
    fun extractDnaFromFullBodyBitmap(
        bitmap: Bitmap?,
        fallbackHairHex: String = "#3A2820",
        fallbackTopHex: String = "#E06C9F",
        fallbackBottomHex: String = "#3F5373",
        fallbackStyle: String = "casual"
    ): SpriteCharacterDna {
        if (bitmap == null || bitmap.width < 12 || bitmap.height < 24) {
            return SpriteCharacterDna(
                hairColorHex = fallbackHairHex,
                outfitTopColorHex = fallbackTopHex,
                outfitBottomColorHex = fallbackBottomHex,
                outfitStyle = fallbackStyle,
                summary = "Estilo base personalizado"
            )
        }

        val hairHex = sampleRegionDominantColor(
            bitmap = bitmap,
            xStart = 0.34f, xEnd = 0.66f,
            yStart = 0.06f, yEnd = 0.18f,
            avoidWhiteBackground = true,
            fallback = fallbackHairHex
        )
        val skinHex = sampleRegionSkinColor(
            bitmap = bitmap,
            xStart = 0.38f, xEnd = 0.62f,
            yStart = 0.16f, yEnd = 0.29f,
            fallback = "#F1C7A8"
        )
        val topHex = sampleRegionDominantColor(
            bitmap = bitmap,
            xStart = 0.32f, xEnd = 0.68f,
            yStart = 0.34f, yEnd = 0.56f,
            avoidWhiteBackground = true,
            fallback = fallbackTopHex
        )
        val bottomHex = sampleRegionDominantColor(
            bitmap = bitmap,
            xStart = 0.34f, xEnd = 0.66f,
            yStart = 0.58f, yEnd = 0.80f,
            avoidWhiteBackground = true,
            fallback = fallbackBottomHex
        )
        val shoeHex = sampleRegionDominantColor(
            bitmap = bitmap,
            xStart = 0.32f, xEnd = 0.68f,
            yStart = 0.84f, yEnd = 0.96f,
            avoidWhiteBackground = true,
            fallback = "#2E2E38"
        )

        return SpriteCharacterDna(
            hairColorHex = hairHex,
            hairStyle = "medium",
            skinColorHex = skinHex,
            eyeColorHex = "#486B8A",
            outfitTopColorHex = topHex,
            outfitBottomColorHex = bottomHex,
            shoeColorHex = shoeHex,
            outfitStyle = fallbackStyle,
            accessory = "none",
            summary = "Paleta extraída de la imagen de cuerpo completo"
        )
    }

    /**
     * Flood-fills solid light/magenta backgrounds starting from the 4 outer edges into alpha=0,
     * leaving the character's interior white/light details intact.
     */
    fun removeSolidBackgroundToTransparent(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= 2 || h <= 2) return src

        val argb = src.copy(Bitmap.Config.ARGB_8888, true)
        val pixels = IntArray(w * h)
        argb.getPixels(pixels, 0, w, 0, 0, w, h)

        // Sample average edge color from corners
        val corners = listOf(
            pixels[0],
            pixels[w - 1],
            pixels[(h - 1) * w],
            pixels[h * w - 1]
        )
        val bgR = corners.map { Color.red(it) }.average().roundToInt()
        val bgG = corners.map { Color.green(it) }.average().roundToInt()
        val bgB = corners.map { Color.blue(it) }.average().roundToInt()

        val visited = BooleanArray(w * h)
        val queue = ArrayDeque<Int>(w * 2 + h * 2)

        fun isBackgroundLike(pixel: Int): Boolean {
            val a = Color.alpha(pixel)
            if (a < 30) return true
            val r = Color.red(pixel)
            val g = Color.green(pixel)
            val b = Color.blue(pixel)
            val distFromCorner = abs(r - bgR) + abs(g - bgG) + abs(b - bgB)
            val isNearWhite = r > 232 && g > 232 && b > 232
            val isMagenta = r > 205 && b > 205 && g < 90
            return distFromCorner < 72 || isNearWhite || isMagenta
        }

        // Seed outer perimeter
        for (x in 0 until w) {
            val topIdx = x
            val botIdx = (h - 1) * w + x
            if (!visited[topIdx] && isBackgroundLike(pixels[topIdx])) {
                visited[topIdx] = true
                queue.add(topIdx)
            }
            if (!visited[botIdx] && isBackgroundLike(pixels[botIdx])) {
                visited[botIdx] = true
                queue.add(botIdx)
            }
        }
        for (y in 0 until h) {
            val leftIdx = y * w
            val rightIdx = y * w + (w - 1)
            if (!visited[leftIdx] && isBackgroundLike(pixels[leftIdx])) {
                visited[leftIdx] = true
                queue.add(leftIdx)
            }
            if (!visited[rightIdx] && isBackgroundLike(pixels[rightIdx])) {
                visited[rightIdx] = true
                queue.add(rightIdx)
            }
        }

        while (queue.isNotEmpty()) {
            val idx = queue.removeFirst()
            pixels[idx] = Color.TRANSPARENT
            val x = idx % w
            val y = idx / w
            if (x > 0) {
                val n = idx - 1
                if (!visited[n] && isBackgroundLike(pixels[n])) {
                    visited[n] = true
                    queue.add(n)
                }
            }
            if (x < w - 1) {
                val n = idx + 1
                if (!visited[n] && isBackgroundLike(pixels[n])) {
                    visited[n] = true
                    queue.add(n)
                }
            }
            if (y > 0) {
                val n = idx - w
                if (!visited[n] && isBackgroundLike(pixels[n])) {
                    visited[n] = true
                    queue.add(n)
                }
            }
            if (y < h - 1) {
                val n = idx + w
                if (!visited[n] && isBackgroundLike(pixels[n])) {
                    visited[n] = true
                    queue.add(n)
                }
            }
        }

        // Soft edge feather for pixels adjacent to transparent background
        val outPixels = pixels.copyOf()
        for (y in 1 until h - 1) {
            for (x in 1 until w - 1) {
                val idx = y * w + x
                val px = pixels[idx]
                if (Color.alpha(px) > 0) {
                    val touchesTransparent =
                        pixels[idx - 1] == Color.TRANSPARENT ||
                            pixels[idx + 1] == Color.TRANSPARENT ||
                            pixels[idx - w] == Color.TRANSPARENT ||
                            pixels[idx + w] == Color.TRANSPARENT
                    if (touchesTransparent) {
                        val r = Color.red(px)
                        val g = Color.green(px)
                        val b = Color.blue(px)
                        if (r > 210 && g > 210 && b > 210) {
                            outPixels[idx] = Color.argb(90, r, g, b)
                        }
                    }
                }
            }
        }

        val trimmed = trimTransparentBounds(outPixels, w, h)
        if (trimmed != null) {
            argb.recycle()
            return trimmed
        }
        argb.setPixels(outPixels, 0, w, 0, 0, w, h)
        return argb
    }

    private fun trimTransparentBounds(pixels: IntArray, w: Int, h: Int): Bitmap? {
        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (Color.alpha(pixels[y * w + x]) > 20) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX <= minX || maxY <= minY) return null
        val pad = 6
        val left = max(0, minX - pad)
        val top = max(0, minY - pad)
        val right = min(w - 1, maxX + pad)
        val bottom = min(h - 1, maxY + pad)
        val cropW = right - left + 1
        val cropH = bottom - top + 1
        val out = Bitmap.createBitmap(cropW, cropH, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, top * w + left, w, 0, 0, cropW, cropH)
        return out
    }

    private fun sampleRegionDominantColor(
        bitmap: Bitmap,
        xStart: Float,
        xEnd: Float,
        yStart: Float,
        yEnd: Float,
        avoidWhiteBackground: Boolean,
        fallback: String
    ): String {
        val startX = (bitmap.width * xStart).roundToInt().coerceIn(0, bitmap.width - 1)
        val endX = (bitmap.width * xEnd).roundToInt().coerceIn(startX + 1, bitmap.width)
        val startY = (bitmap.height * yStart).roundToInt().coerceIn(0, bitmap.height - 1)
        val endY = (bitmap.height * yEnd).roundToInt().coerceIn(startY + 1, bitmap.height)

        var sumR = 0L
        var sumG = 0L
        var sumB = 0L
        var count = 0L

        val stepX = max(1, (endX - startX) / 14)
        val stepY = max(1, (endY - startY) / 14)

        var y = startY
        while (y < endY) {
            var x = startX
            while (x < endX) {
                val p = bitmap.getPixel(x, y)
                if (Color.alpha(p) > 128) {
                    val r = Color.red(p)
                    val g = Color.green(p)
                    val b = Color.blue(p)
                    val isNearWhite = r > 238 && g > 238 && b > 238
                    if (!avoidWhiteBackground || !isNearWhite) {
                        sumR += r
                        sumG += g
                        sumB += b
                        count++
                    }
                }
                x += stepX
            }
            y += stepY
        }

        if (count == 0L) return fallback
        val avgR = (sumR / count).toInt().coerceIn(0, 255)
        val avgG = (sumG / count).toInt().coerceIn(0, 255)
        val avgB = (sumB / count).toInt().coerceIn(0, 255)
        return String.format("#%02X%02X%02X", avgR, avgG, avgB)
    }

    private fun sampleRegionSkinColor(
        bitmap: Bitmap,
        xStart: Float,
        xEnd: Float,
        yStart: Float,
        yEnd: Float,
        fallback: String
    ): String {
        val startX = (bitmap.width * xStart).roundToInt().coerceIn(0, bitmap.width - 1)
        val endX = (bitmap.width * xEnd).roundToInt().coerceIn(startX + 1, bitmap.width)
        val startY = (bitmap.height * yStart).roundToInt().coerceIn(0, bitmap.height - 1)
        val endY = (bitmap.height * yEnd).roundToInt().coerceIn(startY + 1, bitmap.height)

        var sumR = 0L
        var sumG = 0L
        var sumB = 0L
        var count = 0L

        val stepX = max(1, (endX - startX) / 12)
        val stepY = max(1, (endY - startY) / 12)

        var y = startY
        while (y < endY) {
            var x = startX
            while (x < endX) {
                val p = bitmap.getPixel(x, y)
                val r = Color.red(p)
                val g = Color.green(p)
                val b = Color.blue(p)
                if (Color.alpha(p) > 128 && r > 110 && r >= g && g >= b && (r - b) in 12..110 && r < 246) {
                    sumR += r
                    sumG += g
                    sumB += b
                    count++
                }
                x += stepX
            }
            y += stepY
        }

        if (count == 0L) return fallback
        val avgR = (sumR / count).toInt().coerceIn(0, 255)
        val avgG = (sumG / count).toInt().coerceIn(0, 255)
        val avgB = (sumB / count).toInt().coerceIn(0, 255)
        return String.format("#%02X%02X%02X", avgR, avgG, avgB)
    }

    fun renderProceduralSpriteBitmap(
        dna: SpriteCharacterDna,
        isBaby: Boolean = false,
        widthPx: Int = 256,
        heightPx: Int = 320
    ): Bitmap {
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (widthPx * 0.025f).coerceAtLeast(3f)
            color = Color.parseColor("#382622")
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        val hairColor = BabyGeneticsEngine.parseColorSafe(dna.hairColorHex, Color.DKGRAY)
        val skinColor = BabyGeneticsEngine.parseColorSafe(dna.skinColorHex, Color.parseColor("#F2C9AC"))
        val eyeColor = BabyGeneticsEngine.parseColorSafe(dna.eyeColorHex, Color.parseColor("#4E6E8E"))
        val topColor = BabyGeneticsEngine.parseColorSafe(dna.outfitTopColorHex, Color.parseColor("#E57399"))
        val bottomColor = BabyGeneticsEngine.parseColorSafe(dna.outfitBottomColorHex, Color.parseColor("#4B5D7A"))
        val shoeColor = BabyGeneticsEngine.parseColorSafe(dna.shoeColorHex, Color.parseColor("#33333D"))

        val cx = widthPx * 0.5f
        val headR = widthPx * if (isBaby) 0.27f else 0.24f
        val headCy = heightPx * if (isBaby) 0.39f else 0.32f
        val torsoTop = headCy + headR * 0.78f
        val torsoH = heightPx * if (isBaby) 0.24f else 0.25f
        val torsoW = widthPx * if (isBaby) 0.31f else 0.28f
        val legsTop = torsoTop + torsoH * 0.84f
        val legH = heightPx * if (isBaby) 0.14f else 0.20f
        val legW = widthPx * 0.085f

        fillPaint.color = Color.argb(48, 0, 0, 0)
        canvas.drawOval(
            RectF(cx - widthPx * 0.26f, heightPx * 0.87f, cx + widthPx * 0.26f, heightPx * 0.94f),
            fillPaint
        )

        if (dna.hairStyle in setOf("long", "bob", "curly", "ponytail")) {
            fillPaint.color = hairColor
            val backBottom = if (dna.hairStyle == "long") torsoTop + torsoH * 0.7f else headCy + headR * 1.15f
            val rect = RectF(cx - headR * 1.12f, headCy - headR * 0.9f, cx + headR * 1.12f, backBottom)
            canvas.drawRoundRect(rect, headR * 0.8f, headR * 0.8f, fillPaint)
            canvas.drawRoundRect(rect, headR * 0.8f, headR * 0.8f, strokePaint)
        }

        val legColor = if (dna.outfitStyle == "dress") skinColor else bottomColor
        for (sign in listOf(-1f, 1f)) {
            val lx = cx + sign * torsoW * 0.35f - legW / 2f
            val legRect = RectF(lx, legsTop, lx + legW, legsTop + legH)
            fillPaint.color = legColor
            canvas.drawRoundRect(legRect, legW * 0.45f, legW * 0.45f, fillPaint)
            canvas.drawRoundRect(legRect, legW * 0.45f, legW * 0.45f, strokePaint)
            fillPaint.color = shoeColor
            canvas.drawOval(
                RectF(lx - legW * 0.1f, legsTop + legH - legW * 0.3f, lx + legW * 1.1f, legsTop + legH + legW * 0.38f),
                fillPaint
            )
        }

        val armW = widthPx * 0.08f
        val armH = torsoH * 0.7f
        for (sign in listOf(-1f, 1f)) {
            val ax = if (sign < 0) cx - torsoW * 0.68f else cx + torsoW * 0.68f - armW
            val armRect = RectF(ax, torsoTop + torsoH * 0.08f, ax + armW, torsoTop + torsoH * 0.08f + armH)
            fillPaint.color = topColor
            canvas.drawRoundRect(armRect, armW * 0.5f, armW * 0.5f, fillPaint)
            fillPaint.color = skinColor
            canvas.drawCircle(ax + armW / 2f, torsoTop + torsoH * 0.08f + armH, armW * 0.45f, fillPaint)
        }

        fillPaint.color = topColor
        val topRect = RectF(
            cx - torsoW / 2f,
            torsoTop,
            cx + torsoW / 2f,
            torsoTop + torsoH * if (isBaby) 0.92f else 0.72f
        )
        canvas.drawRoundRect(topRect, torsoW * 0.3f, torsoW * 0.3f, fillPaint)
        canvas.drawRoundRect(topRect, torsoW * 0.3f, torsoW * 0.3f, strokePaint)

        if (!isBaby) {
            fillPaint.color = bottomColor
            val botRect = RectF(
                cx - torsoW * 0.46f,
                torsoTop + torsoH * 0.56f,
                cx + torsoW * 0.46f,
                torsoTop + torsoH * 0.94f
            )
            canvas.drawRoundRect(botRect, torsoW * 0.18f, torsoW * 0.18f, fillPaint)
            canvas.drawRoundRect(botRect, torsoW * 0.18f, torsoW * 0.18f, strokePaint)
        }

        fillPaint.color = skinColor
        canvas.drawCircle(cx, headCy, headR, fillPaint)
        canvas.drawCircle(cx, headCy, headR, strokePaint)

        val eyeY = headCy + headR * 0.05f
        val spread = headR * 0.37f
        val eyeR = headR * if (isBaby) 0.19f else 0.165f
        for (sign in listOf(-1f, 1f)) {
            val ex = cx + sign * spread
            fillPaint.color = Color.WHITE
            canvas.drawCircle(ex, eyeY, eyeR, fillPaint)
            fillPaint.color = eyeColor
            canvas.drawCircle(ex, eyeY, eyeR * 0.76f, fillPaint)
            fillPaint.color = Color.parseColor("#1F1B24")
            canvas.drawCircle(ex, eyeY, eyeR * 0.4f, fillPaint)
            fillPaint.color = Color.WHITE
            canvas.drawCircle(ex - eyeR * 0.24f, eyeY - eyeR * 0.24f, eyeR * 0.22f, fillPaint)
        }

        fillPaint.color = hairColor
        val hairArc = RectF(
            cx - headR * 1.08f,
            headCy - headR * 1.12f,
            cx + headR * 1.08f,
            headCy + headR * 0.32f
        )
        canvas.drawArc(hairArc, 175f, 190f, true, fillPaint)
        canvas.drawArc(hairArc, 180f, 180f, false, strokePaint)

        return bmp
    }
}
