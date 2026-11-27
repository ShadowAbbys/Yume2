package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.RectF as AndroidRectF
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.BabyGeneticsEngine
import com.example.data.local.SpriteCharacterDna
import com.example.data.local.VirtualSpriteStyle
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun VirtualCharacterSprite(
    spritePath: String?,
    dna: SpriteCharacterDna,
    style: VirtualSpriteStyle,
    isWalking: Boolean,
    facingLeft: Boolean,
    isBaby: Boolean = false,
    size: Dp = if (isBaby) 64.dp else 94.dp,
    modifier: Modifier = Modifier
) {
    val isAiCutoutBitmap = remember(spritePath) {
        !spritePath.isNullOrBlank() &&
            File(spritePath).exists() &&
            File(spritePath).name.startsWith("ai_sprite_")
    }

    val loadedImageBitmap = remember(spritePath, isAiCutoutBitmap) {
        if (isAiCutoutBitmap && !spritePath.isNullOrBlank()) {
            runCatching {
                BitmapFactory.decodeFile(spritePath)?.asImageBitmap()
            }.getOrNull()
        } else {
            null
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "sprite_anim")
    val animPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "walk_phase"
    )
    val blinkTick by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "blink_tick"
    )

    val walkWave = if (isWalking) sin(animPhase * 2f) else 0f
    val idleBreath = sin(animPhase) * 1.4f
    val bobY = if (isWalking) -abs(walkWave) * 5.5f else idleBreath
    val tiltDeg = if (isWalking) walkWave * 4.5f else 0f
    val isBlinking = blinkTick > 0.94f

    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = modifier.size(size)
    ) {
        // Soft ground shadow
        Canvas(
            modifier = Modifier
                .fillMaxSize()
        ) {
            val shadowW = this.size.width * if (isBaby) 0.56f else 0.62f
            val shadowH = this.size.height * 0.11f
            drawOval(
                color = Color.Black.copy(alpha = if (isWalking) 0.16f else 0.22f),
                topLeft = Offset((this.size.width - shadowW) / 2f, this.size.height - shadowH * 1.15f),
                size = Size(shadowW, shadowH)
            )
        }

        if (loadedImageBitmap != null) {
            Image(
                bitmap = loadedImageBitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .offset(y = (-4).dp)
                    .graphicsLayer {
                        translationY = bobY
                        rotationZ = tiltDeg
                        scaleX = if (facingLeft) -1f else 1f
                    }
            )
        } else {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = bobY * 0.65f
                    }
            ) {
                withTransform({
                    if (facingLeft) {
                        scale(scaleX = -1f, scaleY = 1f, pivot = center)
                    }
                }) {
                    drawProcedural2DSprite(
                        dna = dna,
                        style = style,
                        isBaby = isBaby,
                        walkPhase = if (isWalking) animPhase * 2f else 0f,
                        isWalking = isWalking,
                        isBlinking = isBlinking
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawProcedural2DSprite(
    dna: SpriteCharacterDna,
    style: VirtualSpriteStyle,
    isBaby: Boolean,
    walkPhase: Float,
    isWalking: Boolean,
    isBlinking: Boolean
) {
    val w = size.width
    val h = size.height

    val outlineColor = when (style) {
        VirtualSpriteStyle.PIXEL_RETRO -> Color(0xFF1F1D2B)
        VirtualSpriteStyle.ANIME_PASTEL -> Color(0xFF3E2D38)
        VirtualSpriteStyle.CHIBI_COZY -> Color(0xFF382622)
    }
    val strokeW = (w * if (style == VirtualSpriteStyle.PIXEL_RETRO) 0.032f else 0.025f).coerceAtLeast(1.8f)

    val hairColor = Color(BabyGeneticsEngine.parseColorSafe(dna.hairColorHex, 0xFF3D2B24.toInt()))
    val hairHighlight = hairColor.copy(
        red = (hairColor.red + 0.16f).coerceAtMost(1f),
        green = (hairColor.green + 0.14f).coerceAtMost(1f),
        blue = (hairColor.blue + 0.14f).coerceAtMost(1f)
    )
    val skinColor = Color(BabyGeneticsEngine.parseColorSafe(dna.skinColorHex, 0xFFF2C9AC.toInt()))
    val eyeColor = Color(BabyGeneticsEngine.parseColorSafe(dna.eyeColorHex, 0xFF4E6E8E.toInt()))
    val topColor = Color(BabyGeneticsEngine.parseColorSafe(dna.outfitTopColorHex, 0xFFE57399.toInt()))
    val bottomColor = Color(BabyGeneticsEngine.parseColorSafe(dna.outfitBottomColorHex, 0xFF4B5D7A.toInt()))
    val shoeColor = Color(BabyGeneticsEngine.parseColorSafe(dna.shoeColorHex, 0xFF33333D.toInt()))

    val legSwing = if (isWalking) sin(walkPhase) * (h * 0.045f) else 0f
    val armSwing = if (isWalking) cos(walkPhase) * (h * 0.035f) else 0f

    val cx = w * 0.5f
    val headRadius = w * if (isBaby) 0.27f else 0.24f
    val headCy = h * if (isBaby) 0.38f else 0.31f

    val torsoTop = headCy + headRadius * 0.78f
    val torsoH = h * if (isBaby) 0.24f else 0.25f
    val torsoW = w * if (isBaby) 0.30f else 0.27f
    val legsTop = torsoTop + torsoH * 0.85f
    val legH = h * if (isBaby) 0.14f else 0.21f
    val legW = w * 0.085f

    // Back hair for long/bob/curly styles
    if (dna.hairStyle in setOf("long", "bob", "curly", "ponytail")) {
        val backHairBottom = if (dna.hairStyle == "long") torsoTop + torsoH * 0.75f else headCy + headRadius * 1.15f
        val backRadius = headRadius * 1.14f
        drawRoundRect(
            color = hairColor,
            topLeft = Offset(cx - backRadius, headCy - headRadius * 0.9f),
            size = Size(backRadius * 2f, backHairBottom - (headCy - headRadius * 0.9f)),
            cornerRadius = CornerRadius(backRadius * 0.85f, backRadius * 0.85f)
        )
        drawRoundRect(
            color = outlineColor,
            topLeft = Offset(cx - backRadius, headCy - headRadius * 0.9f),
            size = Size(backRadius * 2f, backHairBottom - (headCy - headRadius * 0.9f)),
            cornerRadius = CornerRadius(backRadius * 0.85f, backRadius * 0.85f),
            style = Stroke(width = strokeW)
        )
        if (dna.hairStyle == "ponytail") {
            drawOval(
                color = hairColor,
                topLeft = Offset(cx + headRadius * 0.78f, headCy - headRadius * 0.45f),
                size = Size(w * 0.16f, h * 0.22f)
            )
            drawOval(
                color = outlineColor,
                topLeft = Offset(cx + headRadius * 0.78f, headCy - headRadius * 0.45f),
                size = Size(w * 0.16f, h * 0.22f),
                style = Stroke(width = strokeW)
            )
        }
    }

    // Legs & Shoes
    val leftLegX = cx - torsoW * 0.36f - legW / 2f
    val rightLegX = cx + torsoW * 0.36f - legW / 2f
    val legColor = if (dna.outfitStyle == "dress") skinColor else bottomColor

    // Left leg
    drawRoundRect(
        color = legColor,
        topLeft = Offset(leftLegX, legsTop + legSwing * 0.5f),
        size = Size(legW, legH),
        cornerRadius = CornerRadius(legW * 0.45f, legW * 0.45f)
    )
    drawRoundRect(
        color = outlineColor,
        topLeft = Offset(leftLegX, legsTop + legSwing * 0.5f),
        size = Size(legW, legH),
        cornerRadius = CornerRadius(legW * 0.45f, legW * 0.45f),
        style = Stroke(width = strokeW)
    )
    // Left shoe
    drawOval(
        color = shoeColor,
        topLeft = Offset(leftLegX - legW * 0.12f, legsTop + legH - legW * 0.32f + legSwing * 0.5f),
        size = Size(legW * 1.28f, legW * 0.72f)
    )

    // Right leg
    drawRoundRect(
        color = legColor,
        topLeft = Offset(rightLegX, legsTop - legSwing * 0.5f),
        size = Size(legW, legH),
        cornerRadius = CornerRadius(legW * 0.45f, legW * 0.45f)
    )
    drawRoundRect(
        color = outlineColor,
        topLeft = Offset(rightLegX, legsTop - legSwing * 0.5f),
        size = Size(legW, legH),
        cornerRadius = CornerRadius(legW * 0.45f, legW * 0.45f),
        style = Stroke(width = strokeW)
    )
    // Right shoe
    drawOval(
        color = shoeColor,
        topLeft = Offset(rightLegX - legW * 0.12f, legsTop + legH - legW * 0.32f - legSwing * 0.5f),
        size = Size(legW * 1.28f, legW * 0.72f)
    )

    // Arms (behind/beside torso)
    val armW = w * 0.08f
    val armH = torsoH * 0.72f
    // Left arm
    drawRoundRect(
        color = topColor,
        topLeft = Offset(cx - torsoW * 0.68f, torsoTop + torsoH * 0.08f - armSwing),
        size = Size(armW, armH),
        cornerRadius = CornerRadius(armW * 0.5f, armW * 0.5f)
    )
    drawCircle(
        color = skinColor,
        radius = armW * 0.46f,
        center = Offset(cx - torsoW * 0.68f + armW / 2f, torsoTop + torsoH * 0.08f + armH - armSwing)
    )
    // Right arm
    drawRoundRect(
        color = topColor,
        topLeft = Offset(cx + torsoW * 0.68f - armW, torsoTop + torsoH * 0.08f + armSwing),
        size = Size(armW, armH),
        cornerRadius = CornerRadius(armW * 0.5f, armW * 0.5f)
    )
    drawCircle(
        color = skinColor,
        radius = armW * 0.46f,
        center = Offset(cx + torsoW * 0.68f - armW / 2f, torsoTop + torsoH * 0.08f + armH + armSwing)
    )

    // Torso / Outfit
    if (dna.outfitStyle == "dress" && !isBaby) {
        val skirtPath = Path().apply {
            moveTo(cx - torsoW * 0.45f, torsoTop)
            lineTo(cx + torsoW * 0.45f, torsoTop)
            lineTo(cx + torsoW * 0.72f, torsoTop + torsoH * 1.08f)
            lineTo(cx - torsoW * 0.72f, torsoTop + torsoH * 1.08f)
            close()
        }
        drawPath(path = skirtPath, color = topColor)
        drawPath(
            path = skirtPath,
            color = outlineColor,
            style = Stroke(width = strokeW, join = StrokeJoin.Round)
        )
    } else {
        // Top shirt/hoodie/romper
        drawRoundRect(
            color = topColor,
            topLeft = Offset(cx - torsoW / 2f, torsoTop),
            size = Size(torsoW, torsoH * if (isBaby) 0.92f else 0.72f),
            cornerRadius = CornerRadius(torsoW * 0.35f, torsoW * 0.35f)
        )
        drawRoundRect(
            color = outlineColor,
            topLeft = Offset(cx - torsoW / 2f, torsoTop),
            size = Size(torsoW, torsoH * if (isBaby) 0.92f else 0.72f),
            cornerRadius = CornerRadius(torsoW * 0.35f, torsoW * 0.35f),
            style = Stroke(width = strokeW)
        )
        if (!isBaby) {
            drawRoundRect(
                color = bottomColor,
                topLeft = Offset(cx - torsoW * 0.47f, torsoTop + torsoH * 0.56f),
                size = Size(torsoW * 0.94f, torsoH * 0.38f),
                cornerRadius = CornerRadius(torsoW * 0.2f, torsoW * 0.2f)
            )
            drawRoundRect(
                color = outlineColor,
                topLeft = Offset(cx - torsoW * 0.47f, torsoTop + torsoH * 0.56f),
                size = Size(torsoW * 0.94f, torsoH * 0.38f),
                cornerRadius = CornerRadius(torsoW * 0.2f, torsoW * 0.2f),
                style = Stroke(width = strokeW)
            )
        } else {
            // Cute baby bib / star emblem on romper
            drawCircle(
                color = Color.White.copy(alpha = 0.78f),
                radius = torsoW * 0.20f,
                center = Offset(cx, torsoTop + torsoH * 0.38f)
            )
            drawCircle(
                color = bottomColor,
                radius = torsoW * 0.11f,
                center = Offset(cx, torsoTop + torsoH * 0.38f)
            )
        }
    }

    // Scarf accessory around neck
    if (dna.accessory == "scarf") {
        drawRoundRect(
            color = bottomColor.copy(alpha = 0.95f),
            topLeft = Offset(cx - torsoW * 0.42f, torsoTop - h * 0.02f),
            size = Size(torsoW * 0.84f, h * 0.065f),
            cornerRadius = CornerRadius(12f, 12f)
        )
        drawRoundRect(
            color = outlineColor,
            topLeft = Offset(cx - torsoW * 0.42f, torsoTop - h * 0.02f),
            size = Size(torsoW * 0.84f, h * 0.065f),
            cornerRadius = CornerRadius(12f, 12f),
            style = Stroke(width = strokeW * 0.8f)
        )
    }

    // Head
    drawCircle(
        color = skinColor,
        radius = headRadius,
        center = Offset(cx, headCy)
    )
    drawCircle(
        color = outlineColor,
        radius = headRadius,
        center = Offset(cx, headCy),
        style = Stroke(width = strokeW)
    )

    // Rosy cheeks
    val cheekY = headCy + headRadius * 0.24f
    val cheekOffset = headRadius * 0.46f
    drawOval(
        color = Color(0xFFFF7A96).copy(alpha = if (isBaby) 0.45f else 0.32f),
        topLeft = Offset(cx - cheekOffset - headRadius * 0.16f, cheekY - headRadius * 0.08f),
        size = Size(headRadius * 0.30f, headRadius * 0.16f)
    )
    drawOval(
        color = Color(0xFFFF7A96).copy(alpha = if (isBaby) 0.45f else 0.32f),
        topLeft = Offset(cx + cheekOffset - headRadius * 0.14f, cheekY - headRadius * 0.08f),
        size = Size(headRadius * 0.30f, headRadius * 0.16f)
    )

    // Eyes
    val eyeY = headCy + headRadius * 0.05f
    val eyeSpread = headRadius * 0.37f
    val eyeR = headRadius * if (isBaby) 0.19f else 0.165f
    if (isBlinking) {
        drawLine(
            color = outlineColor,
            start = Offset(cx - eyeSpread - eyeR, eyeY),
            end = Offset(cx - eyeSpread + eyeR, eyeY),
            strokeWidth = strokeW * 1.15f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = outlineColor,
            start = Offset(cx + eyeSpread - eyeR, eyeY),
            end = Offset(cx + eyeSpread + eyeR, eyeY),
            strokeWidth = strokeW * 1.15f,
            cap = StrokeCap.Round
        )
    } else {
        for (sign in listOf(-1f, 1f)) {
            val ex = cx + sign * eyeSpread
            drawCircle(color = Color.White, radius = eyeR, center = Offset(ex, eyeY))
            drawCircle(color = eyeColor, radius = eyeR * 0.78f, center = Offset(ex, eyeY))
            drawCircle(color = Color(0xFF1F1B24), radius = eyeR * 0.42f, center = Offset(ex, eyeY))
            drawCircle(
                color = Color.White,
                radius = eyeR * 0.25f,
                center = Offset(ex - eyeR * 0.24f, eyeY - eyeR * 0.24f)
            )
        }
    }

    // Glasses accessory
    if (dna.accessory == "glasses") {
        val glassR = eyeR * 1.38f
        drawCircle(
            color = outlineColor,
            radius = glassR,
            center = Offset(cx - eyeSpread, eyeY),
            style = Stroke(width = strokeW * 0.85f)
        )
        drawCircle(
            color = outlineColor,
            radius = glassR,
            center = Offset(cx + eyeSpread, eyeY),
            style = Stroke(width = strokeW * 0.85f)
        )
        drawLine(
            color = outlineColor,
            start = Offset(cx - eyeSpread + glassR, eyeY),
            end = Offset(cx + eyeSpread - glassR, eyeY),
            strokeWidth = strokeW * 0.85f
        )
    }

    // Cute Smile
    drawArc(
        color = outlineColor,
        startAngle = 20f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(cx - headRadius * 0.14f, headCy + headRadius * 0.30f),
        size = Size(headRadius * 0.28f, headRadius * 0.18f),
        style = Stroke(width = strokeW * 0.85f, cap = StrokeCap.Round)
    )

    // Front hair crown + bangs
    val crownRectTop = headCy - headRadius * 1.12f
    drawArc(
        color = hairColor,
        startAngle = 175f,
        sweepAngle = 190f,
        useCenter = true,
        topLeft = Offset(cx - headRadius * 1.08f, crownRectTop),
        size = Size(headRadius * 2.16f, headRadius * 1.46f)
    )
    drawArc(
        color = outlineColor,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(cx - headRadius * 1.08f, crownRectTop),
        size = Size(headRadius * 2.16f, headRadius * 1.46f),
        style = Stroke(width = strokeW)
    )
    // Bang tufts
    val bangPath = Path().apply {
        moveTo(cx - headRadius * 0.92f, headCy - headRadius * 0.35f)
        lineTo(cx - headRadius * 0.45f, headCy - headRadius * 0.08f)
        lineTo(cx - headRadius * 0.12f, headCy - headRadius * 0.32f)
        lineTo(cx + headRadius * 0.18f, headCy - headRadius * 0.06f)
        lineTo(cx + headRadius * 0.56f, headCy - headRadius * 0.30f)
        lineTo(cx + headRadius * 0.92f, headCy - headRadius * 0.14f)
        lineTo(cx + headRadius * 0.95f, headCy - headRadius * 0.56f)
        lineTo(cx - headRadius * 0.95f, headCy - headRadius * 0.56f)
        close()
    }
    drawPath(path = bangPath, color = hairColor)
    // Shine strip on hair
    drawArc(
        color = hairHighlight.copy(alpha = 0.55f),
        startAngle = 215f,
        sweepAngle = 70f,
        useCenter = false,
        topLeft = Offset(cx - headRadius * 0.72f, headCy - headRadius * 0.88f),
        size = Size(headRadius * 1.44f, headRadius * 0.85f),
        style = Stroke(width = strokeW * 1.3f, cap = StrokeCap.Round)
    )

    if (isBaby) {
        // Cute baby ahoge / curl on top
        drawCircle(
            color = hairColor,
            radius = headRadius * 0.22f,
            center = Offset(cx + headRadius * 0.10f, headCy - headRadius * 1.06f)
        )
        drawCircle(
            color = outlineColor,
            radius = headRadius * 0.22f,
            center = Offset(cx + headRadius * 0.10f, headCy - headRadius * 1.06f),
            style = Stroke(width = strokeW * 0.85f)
        )
    }

    // Accessories on head
    when (dna.accessory) {
        "ears" -> {
            for (sign in listOf(-1f, 1f)) {
                val earPath = Path().apply {
                    moveTo(cx + sign * headRadius * 0.42f, headCy - headRadius * 0.78f)
                    lineTo(cx + sign * headRadius * 0.86f, headCy - headRadius * 1.32f)
                    lineTo(cx + sign * headRadius * 0.92f, headCy - headRadius * 0.56f)
                    close()
                }
                drawPath(path = earPath, color = hairColor)
                drawPath(path = earPath, color = outlineColor, style = Stroke(width = strokeW * 0.9f))
            }
        }
        "bow" -> {
            val bowX = cx + headRadius * 0.55f
            val bowY = headCy - headRadius * 0.86f
            drawCircle(color = topColor, radius = headRadius * 0.18f, center = Offset(bowX - headRadius * 0.14f, bowY))
            drawCircle(color = topColor, radius = headRadius * 0.18f, center = Offset(bowX + headRadius * 0.14f, bowY))
            drawCircle(color = Color.White, radius = headRadius * 0.08f, center = Offset(bowX, bowY))
        }
        "hat" -> {
            drawRoundRect(
                color = topColor,
                topLeft = Offset(cx - headRadius * 0.92f, headCy - headRadius * 1.18f),
                size = Size(headRadius * 1.84f, headRadius * 0.42f),
                cornerRadius = CornerRadius(14f, 14f)
            )
            drawRoundRect(
                color = outlineColor,
                topLeft = Offset(cx - headRadius * 0.92f, headCy - headRadius * 1.18f),
                size = Size(headRadius * 1.84f, headRadius * 0.42f),
                cornerRadius = CornerRadius(14f, 14f),
                style = Stroke(width = strokeW * 0.9f)
            )
        }
    }
}

/**
 * Exports a clean PNG thumbnail sprite matching the character's DNA so setup previews
 * and saved sprite files are persisted to internal storage even offline.
 */
fun renderProceduralSpriteBitmap(
    dna: SpriteCharacterDna,
    isBaby: Boolean = false,
    widthPx: Int = 256,
    heightPx: Int = 320
): Bitmap {
    val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val fillPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        style = AndroidPaint.Style.FILL
    }
    val strokePaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        style = AndroidPaint.Style.STROKE
        strokeWidth = (widthPx * 0.025f).coerceAtLeast(3f)
        color = AndroidColor.parseColor("#382622")
        strokeCap = AndroidPaint.Cap.ROUND
        strokeJoin = AndroidPaint.Join.ROUND
    }

    val hairColor = BabyGeneticsEngine.parseColorSafe(dna.hairColorHex, AndroidColor.DKGRAY)
    val skinColor = BabyGeneticsEngine.parseColorSafe(dna.skinColorHex, AndroidColor.parseColor("#F2C9AC"))
    val eyeColor = BabyGeneticsEngine.parseColorSafe(dna.eyeColorHex, AndroidColor.parseColor("#4E6E8E"))
    val topColor = BabyGeneticsEngine.parseColorSafe(dna.outfitTopColorHex, AndroidColor.parseColor("#E57399"))
    val bottomColor = BabyGeneticsEngine.parseColorSafe(dna.outfitBottomColorHex, AndroidColor.parseColor("#4B5D7A"))
    val shoeColor = BabyGeneticsEngine.parseColorSafe(dna.shoeColorHex, AndroidColor.parseColor("#33333D"))

    val cx = widthPx * 0.5f
    val headR = widthPx * if (isBaby) 0.27f else 0.24f
    val headCy = heightPx * if (isBaby) 0.39f else 0.32f
    val torsoTop = headCy + headR * 0.78f
    val torsoH = heightPx * if (isBaby) 0.24f else 0.25f
    val torsoW = widthPx * if (isBaby) 0.31f else 0.28f
    val legsTop = torsoTop + torsoH * 0.84f
    val legH = heightPx * if (isBaby) 0.14f else 0.20f
    val legW = widthPx * 0.085f

    // Shadow
    fillPaint.color = AndroidColor.argb(48, 0, 0, 0)
    canvas.drawOval(
        AndroidRectF(cx - widthPx * 0.26f, heightPx * 0.87f, cx + widthPx * 0.26f, heightPx * 0.94f),
        fillPaint
    )

    // Back hair
    if (dna.hairStyle in setOf("long", "bob", "curly", "ponytail")) {
        fillPaint.color = hairColor
        val backBottom = if (dna.hairStyle == "long") torsoTop + torsoH * 0.7f else headCy + headR * 1.15f
        val rect = AndroidRectF(cx - headR * 1.12f, headCy - headR * 0.9f, cx + headR * 1.12f, backBottom)
        canvas.drawRoundRect(rect, headR * 0.8f, headR * 0.8f, fillPaint)
        canvas.drawRoundRect(rect, headR * 0.8f, headR * 0.8f, strokePaint)
    }

    // Legs & shoes
    val legColor = if (dna.outfitStyle == "dress") skinColor else bottomColor
    for (sign in listOf(-1f, 1f)) {
        val lx = cx + sign * torsoW * 0.35f - legW / 2f
        val legRect = AndroidRectF(lx, legsTop, lx + legW, legsTop + legH)
        fillPaint.color = legColor
        canvas.drawRoundRect(legRect, legW * 0.45f, legW * 0.45f, fillPaint)
        canvas.drawRoundRect(legRect, legW * 0.45f, legW * 0.45f, strokePaint)
        fillPaint.color = shoeColor
        canvas.drawOval(
            AndroidRectF(lx - legW * 0.1f, legsTop + legH - legW * 0.3f, lx + legW * 1.1f, legsTop + legH + legW * 0.38f),
            fillPaint
        )
    }

    // Arms
    val armW = widthPx * 0.08f
    val armH = torsoH * 0.7f
    for (sign in listOf(-1f, 1f)) {
        val ax = if (sign < 0) cx - torsoW * 0.68f else cx + torsoW * 0.68f - armW
        val armRect = AndroidRectF(ax, torsoTop + torsoH * 0.08f, ax + armW, torsoTop + torsoH * 0.08f + armH)
        fillPaint.color = topColor
        canvas.drawRoundRect(armRect, armW * 0.5f, armW * 0.5f, fillPaint)
        fillPaint.color = skinColor
        canvas.drawCircle(ax + armW / 2f, torsoTop + torsoH * 0.08f + armH, armW * 0.45f, fillPaint)
    }

    // Torso
    fillPaint.color = topColor
    val topRect = AndroidRectF(
        cx - torsoW / 2f,
        torsoTop,
        cx + torsoW / 2f,
        torsoTop + torsoH * if (isBaby) 0.92f else 0.72f
    )
    canvas.drawRoundRect(topRect, torsoW * 0.3f, torsoW * 0.3f, fillPaint)
    canvas.drawRoundRect(topRect, torsoW * 0.3f, torsoW * 0.3f, strokePaint)

    if (!isBaby) {
        fillPaint.color = bottomColor
        val botRect = AndroidRectF(
            cx - torsoW * 0.46f,
            torsoTop + torsoH * 0.56f,
            cx + torsoW * 0.46f,
            torsoTop + torsoH * 0.94f
        )
        canvas.drawRoundRect(botRect, torsoW * 0.18f, torsoW * 0.18f, fillPaint)
        canvas.drawRoundRect(botRect, torsoW * 0.18f, torsoW * 0.18f, strokePaint)
    }

    // Head
    fillPaint.color = skinColor
    canvas.drawCircle(cx, headCy, headR, fillPaint)
    canvas.drawCircle(cx, headCy, headR, strokePaint)

    // Eyes
    val eyeY = headCy + headR * 0.05f
    val spread = headR * 0.37f
    val eyeR = headR * if (isBaby) 0.19f else 0.165f
    for (sign in listOf(-1f, 1f)) {
        val ex = cx + sign * spread
        fillPaint.color = AndroidColor.WHITE
        canvas.drawCircle(ex, eyeY, eyeR, fillPaint)
        fillPaint.color = eyeColor
        canvas.drawCircle(ex, eyeY, eyeR * 0.76f, fillPaint)
        fillPaint.color = AndroidColor.parseColor("#1F1B24")
        canvas.drawCircle(ex, eyeY, eyeR * 0.4f, fillPaint)
        fillPaint.color = AndroidColor.WHITE
        canvas.drawCircle(ex - eyeR * 0.24f, eyeY - eyeR * 0.24f, eyeR * 0.22f, fillPaint)
    }

    // Crown hair
    fillPaint.color = hairColor
    val hairArc = AndroidRectF(
        cx - headR * 1.08f,
        headCy - headR * 1.12f,
        cx + headR * 1.08f,
        headCy + headR * 0.32f
    )
    canvas.drawArc(hairArc, 175f, 190f, true, fillPaint)
    canvas.drawArc(hairArc, 180f, 180f, false, strokePaint)

    return bmp
}
