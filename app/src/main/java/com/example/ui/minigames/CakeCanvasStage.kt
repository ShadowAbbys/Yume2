package com.example.ui.minigames

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal enum class CakeEditorTab {
    BASE,
    FROSTING,
    TOPPINGS
}

internal enum class SpongeFlavor(
    val label: String,
    val lightColor: Color,
    val bodyColor: Color,
    val shadeColor: Color
) {
    VANILLA("Vainilla", Color(0xFFFFF0CE), Color(0xFFF6DCA8), Color(0xFFDFBE7D)),
    CHOCOLATE("Chocolate", Color(0xFF885337), Color(0xFF6B3E26), Color(0xFF4B2817)),
    STRAWBERRY("Fresa", Color(0xFFFFD1DF), Color(0xFFF7B2C6), Color(0xFFE088A2)),
    MATCHA("Matcha", Color(0xFFC6E2A8), Color(0xFFA2C982), Color(0xFF7FA660)),
    RED_VELVET("Red Velvet", Color(0xFFD94A60), Color(0xFFB53247), Color(0xFF8A1F31))
}

internal enum class FrostingFlavor(
    val label: String,
    val highlightColor: Color,
    val color: Color,
    val shadowColor: Color
) {
    CREAM("Crema", Color(0xFFFFFFFF), Color(0xFFFFF7EA), Color(0xFFF0E0C8)),
    PASTEL_PINK("Rosa", Color(0xFFFFE1EC), Color(0xFFFFBED5), Color(0xFFEE97B6)),
    DARK_CHOC("Cacao", Color(0xFF6B4232), Color(0xFF4F2E21), Color(0xFF361D14)),
    MINT("Menta", Color(0xFFDAF9EA), Color(0xFFB5EAD1), Color(0xFF8DD0B1)),
    LAVENDER("Lavanda", Color(0xFFF0E7FF), Color(0xFFD8C4FA), Color(0xFFB99CEB))
}

internal enum class DripFlavor(
    val label: String,
    val color: Color?,
    val highlightColor: Color?
) {
    NONE("Sin glaseado", null, null),
    CHOCOLATE("Choco", Color(0xFF3D2115), Color(0xFF6B4230)),
    STRAWBERRY("Fresa", Color(0xFFEC4899), Color(0xFFF9A8D4)),
    CARAMEL("Caramelo", Color(0xFFD97706), Color(0xFFFBBF24)),
    WHITE_CHOC("Crema blanca", Color(0xFFFFFBEB), Color(0xFFFFFFFF))
}

internal enum class CakeToppingType(val label: String, val badgeColor: Color) {
    STRAWBERRY("Fresa", Color(0xFFE11D48)),
    CHERRY("Cereza", Color(0xFFB91C1C)),
    BLUEBERRY("Arándano", Color(0xFF3B4CCA)),
    MACARON("Macaron", Color(0xFFF472B6)),
    FLOWER("Flor", Color(0xFFFB923C)),
    SPRINKLES("Chispas", Color(0xFF0EA5E9)),
    CANDLE("Velita", Color(0xFFF59E0B)),
    HEART("Corazón", Color(0xFFFB7185))
}

internal data class PlacedTopping(
    val type: CakeToppingType,
    val nx: Float,
    val ny: Float
)

private object BakeryStagePalette {
    val BackdropTopLight = Color(0xFFFFF5F8)
    val BackdropBottomLight = Color(0xFFFFEBF0)
    val CounterLight = Color(0xFFF5E6DA)
    val CounterEdgeLight = Color(0xFFE7CFC0)
    val SpotlightGlow = Color(0x88FFFFFF)
    val PlateHighlight = Color(0xFFFFFFFF)
    val PlateBody = Color(0xFFF1F5F9)
    val PlateShadow = Color(0xFFCBD5E1)
    val PlateGoldRim = Color(0xFFE2B86B)
    val DropShadow = Color(0x283B232B)
    val LeafGreen = Color(0xFF22A05B)
    val SeedGold = Color(0xFFFDE68A)
    val FlameOuter = Color(0xFFFF9800)
    val FlameInner = Color(0xFFFFF59D)
    val CandleStripe = Color(0xFFF472B6)
    val CandleWax = Color(0xFFFFFBEB)
    val SparkleTint = Color(0x66FBBF24)
    val HeartCelebration = Color(0xFFF43F5E)
    val SprinkleColors = listOf(
        Color(0xFFF43F5E),
        Color(0xFF38BDF8),
        Color(0xFFFBBF24),
        Color(0xFF34D399),
        Color(0xFFA78BFA)
    )
}

@Composable
internal fun CakeCanvasStage(
    tiers: Int,
    spongeFlavor: SpongeFlavor,
    frostingFlavor: FrostingFlavor,
    dripFlavor: DripFlavor,
    placedToppings: List<PlacedTopping>,
    isServed: Boolean,
    isObsessive: Boolean,
    onTapCake: (nx: Float, ny: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "cake_ambience")
    val shimmerPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shimmer_phase"
    )
    val floatPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float_phase"
    )

    Canvas(
        modifier = modifier.pointerInput(isServed) {
            if (!isServed) {
                detectTapGestures { tap ->
                    val nx = (tap.x / size.width.toFloat()).coerceIn(0.16f, 0.84f)
                    val ny = (tap.y / size.height.toFloat()).coerceIn(0.12f, 0.84f)
                    onTapCake(nx, ny)
                }
            }
        }
    ) {
        val w = size.width
        val h = size.height

        // Cozy patisserie backdrop & counter
        drawRect(
            brush = Brush.verticalGradient(
                listOf(BakeryStagePalette.BackdropTopLight, BakeryStagePalette.BackdropBottomLight)
            )
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(BakeryStagePalette.SpotlightGlow, Color.Transparent),
                center = Offset(w * 0.5f, h * 0.44f),
                radius = w * 0.48f
            ),
            radius = w * 0.48f,
            center = Offset(w * 0.5f, h * 0.44f)
        )

        // Marble / bakery counter table
        val counterTopY = h * 0.86f
        drawRect(
            color = BakeryStagePalette.CounterLight,
            topLeft = Offset(0f, counterTopY),
            size = Size(w, h - counterTopY)
        )
        drawRect(
            color = BakeryStagePalette.CounterEdgeLight,
            topLeft = Offset(0f, counterTopY),
            size = Size(w, 3.dp.toPx())
        )

        // Subtle ambient sparkles
        val sparkleSpots = listOf(
            0.16f to 0.22f,
            0.84f to 0.20f,
            0.22f to 0.56f,
            0.80f to 0.52f
        )
        sparkleSpots.forEachIndexed { idx, (sx, sy) ->
            val pulse = if (idx % 2 == 0) shimmerPhase else 1f - shimmerPhase
            drawSparkleStar(
                center = Offset(w * sx, h * (sy - pulse * 0.015f)),
                radius = (4.dp.toPx()) * (0.7f + pulse * 0.5f),
                color = BakeryStagePalette.SparkleTint.copy(alpha = 0.35f + pulse * 0.45f)
            )
        }

        // Pedestal drop shadow
        val plateY = h * 0.79f
        drawOval(
            color = BakeryStagePalette.DropShadow,
            topLeft = Offset(w * 0.28f, h * 0.905f),
            size = Size(w * 0.44f, h * 0.055f)
        )

        // Porcelain Pedestal Stem & Base
        val stemPath = Path().apply {
            moveTo(w * 0.44f, plateY + h * 0.04f)
            cubicTo(w * 0.45f, plateY + h * 0.09f, w * 0.39f, h * 0.91f, w * 0.32f, h * 0.93f)
            lineTo(w * 0.68f, h * 0.93f)
            cubicTo(w * 0.61f, h * 0.91f, w * 0.55f, plateY + h * 0.09f, w * 0.56f, plateY + h * 0.04f)
            close()
        }
        drawPath(
            path = stemPath,
            brush = Brush.horizontalGradient(
                listOf(BakeryStagePalette.PlateShadow, BakeryStagePalette.PlateHighlight, BakeryStagePalette.PlateShadow),
                startX = w * 0.32f,
                endX = w * 0.68f
            )
        )

        // Porcelain Plate Dish with Gold Rim
        drawRoundRect(
            color = BakeryStagePalette.PlateGoldRim,
            topLeft = Offset(w * 0.145f, plateY + 1.dp.toPx()),
            size = Size(w * 0.71f, h * 0.054f),
            cornerRadius = CornerRadius(32f, 32f)
        )
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(BakeryStagePalette.PlateHighlight, BakeryStagePalette.PlateBody, BakeryStagePalette.PlateShadow),
                startY = plateY,
                endY = plateY + h * 0.05f
            ),
            topLeft = Offset(w * 0.155f, plateY),
            size = Size(w * 0.69f, h * 0.046f),
            cornerRadius = CornerRadius(30f, 30f)
        )

        // Tiers bottom-to-top
        val tierWidthFracs = when (tiers) {
            1 -> listOf(0.50f)
            2 -> listOf(0.55f, 0.39f)
            else -> listOf(0.60f, 0.45f, 0.31f)
        }
        val tierHeight = h * when (tiers) {
            1 -> 0.25f
            2 -> 0.205f
            else -> 0.16f
        }
        var currentBottomY = plateY

        tierWidthFracs.forEach { widthFrac ->
            val tierW = w * widthFrac
            val leftX = (w - tierW) / 2f
            val topY = currentBottomY - tierHeight

            // Tier shadow on lower surface
            drawOval(
                color = BakeryStagePalette.DropShadow,
                topLeft = Offset(leftX + tierW * 0.03f, currentBottomY - 5.dp.toPx()),
                size = Size(tierW * 0.94f, 9.dp.toPx())
            )

            // 3D Cylindrical Sponge Tier
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(spongeFlavor.shadeColor, spongeFlavor.lightColor, spongeFlavor.bodyColor, spongeFlavor.shadeColor),
                    startX = leftX,
                    endX = leftX + tierW
                ),
                topLeft = Offset(leftX, topY),
                size = Size(tierW, tierHeight),
                cornerRadius = CornerRadius(22f, 22f)
            )

            // Cream filling center ribbon
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(frostingFlavor.shadowColor, frostingFlavor.highlightColor, frostingFlavor.shadowColor),
                    startX = leftX,
                    endX = leftX + tierW
                ),
                topLeft = Offset(leftX + 3.dp.toPx(), topY + tierHeight * 0.52f),
                size = Size(tierW - 6.dp.toPx(), tierHeight * 0.13f)
            )

            // Thick Piped Buttercream Cap
            val frostH = tierHeight * 0.34f
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(frostingFlavor.shadowColor, frostingFlavor.highlightColor, frostingFlavor.color, frostingFlavor.shadowColor),
                    startX = leftX - 4.dp.toPx(),
                    endX = leftX + tierW + 4.dp.toPx()
                ),
                topLeft = Offset(leftX - 3.dp.toPx(), topY - 3.dp.toPx()),
                size = Size(tierW + 6.dp.toPx(), frostH),
                cornerRadius = CornerRadius(20f, 20f)
            )

            // Scalloped pearl piping along bottom edge of tier
            val pearlCount = (widthFrac * 18).toInt().coerceAtLeast(6)
            val pearlRadius = (tierW / (pearlCount * 2.15f)).coerceIn(3.dp.toPx(), 6.dp.toPx())
            for (i in 0 until pearlCount) {
                val px = leftX + pearlRadius * 1.3f + i * ((tierW - pearlRadius * 2.6f) / (pearlCount - 1).coerceAtLeast(1))
                val py = currentBottomY - pearlRadius * 0.7f
                drawCircle(
                    color = frostingFlavor.shadowColor,
                    radius = pearlRadius,
                    center = Offset(px, py + 1.dp.toPx())
                )
                drawCircle(
                    color = frostingFlavor.highlightColor,
                    radius = pearlRadius * 0.92f,
                    center = Offset(px, py)
                )
            }

            // Smooth Organic Bezier Drip
            dripFlavor.color?.let { dColor ->
                val dropCount = (widthFrac * 10).toInt().coerceAtLeast(4)
                val segW = tierW / dropCount
                val dripTop = topY + frostH * 0.55f
                val dripPath = Path().apply {
                    moveTo(leftX - 2.dp.toPx(), topY + 2.dp.toPx())
                    lineTo(leftX + tierW + 2.dp.toPx(), topY + 2.dp.toPx())
                    lineTo(leftX + tierW + 2.dp.toPx(), dripTop)
                    for (i in dropCount - 1 downTo 0) {
                        val segRight = leftX + (i + 1) * segW
                        val segLeft = leftX + i * segW
                        val segMid = (segLeft + segRight) / 2f
                        val dropDepth = if (i % 2 == 0) tierHeight * 0.36f else tierHeight * 0.21f
                        cubicTo(
                            segRight - segW * 0.15f, dripTop + dropDepth,
                            segMid + segW * 0.15f, dripTop + dropDepth,
                            segMid, dripTop + dropDepth
                        )
                        cubicTo(
                            segMid - segW * 0.15f, dripTop + dropDepth,
                            segLeft + segW * 0.15f, dripTop,
                            segLeft, dripTop
                        )
                    }
                    close()
                }
                drawPath(path = dripPath, color = dColor)

                // Specular highlight drops
                dripFlavor.highlightColor?.let { hl ->
                    for (i in 0 until dropCount) {
                        val dropDepth = if (i % 2 == 0) tierHeight * 0.36f else tierHeight * 0.21f
                        val cx = leftX + i * segW + segW * 0.45f
                        drawCircle(
                            color = hl.copy(alpha = 0.48f),
                            radius = (segW * 0.11f).coerceAtLeast(2.dp.toPx()),
                            center = Offset(cx, dripTop + dropDepth * 0.65f)
                        )
                    }
                }
            }

            currentBottomY = topY + 2.dp.toPx()
        }

        // Render user-placed artisan toppings
        placedToppings.forEachIndexed { idx, topping ->
            val cx = w * topping.nx
            val cy = h * topping.ny
            drawArtisanTopping(
                type = topping.type,
                cx = cx,
                cy = cy,
                scaleRef = w,
                heightRef = h,
                seedIdx = idx,
                flamePulse = shimmerPhase
            )
        }

        // Celebratory floating hearts when cake is served
        if (isServed) {
            val heartSpots = listOf(0.22f to 0.26f, 0.78f to 0.24f, 0.30f to 0.14f, 0.72f to 0.16f)
            val tint = if (isObsessive) BakeryStagePalette.HeartCelebration else BakeryStagePalette.CandleStripe
            heartSpots.forEachIndexed { i, (hx, hy) ->
                val drift = if (i % 2 == 0) floatPhase else 1f - floatPhase
                drawArtisanHeart(
                    center = Offset(w * hx, h * (hy - drift * 0.05f)),
                    radius = w * (0.020f + (i % 2) * 0.005f),
                    color = tint.copy(alpha = 0.65f + drift * 0.3f)
                )
            }
        }
    }
}

@Composable
internal fun ToppingMiniBadge(
    type: CakeToppingType,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        drawArtisanTopping(
            type = type,
            cx = size.width / 2f,
            cy = size.height / 2f,
            scaleRef = size.width * 5.2f,
            heightRef = size.height * 4.5f,
            seedIdx = type.ordinal,
            flamePulse = 0.6f
        )
    }
}

private fun DrawScope.drawSparkleStar(center: Offset, radius: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + radius * 0.28f, center.y - radius * 0.28f)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + radius * 0.28f, center.y + radius * 0.28f)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - radius * 0.28f, center.y + radius * 0.28f)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - radius * 0.28f, center.y - radius * 0.28f)
        close()
    }
    drawPath(path, color = color)
}

private fun DrawScope.drawArtisanHeart(center: Offset, radius: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x, center.y + radius * 1.1f)
        cubicTo(
            center.x - radius * 1.4f, center.y + radius * 0.15f,
            center.x - radius * 0.95f, center.y - radius * 1.05f,
            center.x, center.y - radius * 0.35f
        )
        cubicTo(
            center.x + radius * 0.95f, center.y - radius * 1.05f,
            center.x + radius * 1.4f, center.y + radius * 0.15f,
            center.x, center.y + radius * 1.1f
        )
        close()
    }
    drawPath(path, color = color)
    drawCircle(
        color = Color.White.copy(alpha = 0.45f),
        radius = radius * 0.24f,
        center = Offset(center.x - radius * 0.42f, center.y - radius * 0.36f)
    )
}

private fun DrawScope.drawArtisanTopping(
    type: CakeToppingType,
    cx: Float,
    cy: Float,
    scaleRef: Float,
    heightRef: Float,
    seedIdx: Int,
    flamePulse: Float
) {
    when (type) {
        CakeToppingType.STRAWBERRY -> {
            val r = scaleRef * 0.030f
            drawOval(
                color = BakeryStagePalette.DropShadow,
                topLeft = Offset(cx - r * 0.85f, cy + r * 0.85f),
                size = Size(r * 1.7f, r * 0.45f)
            )
            val berryPath = Path().apply {
                moveTo(cx, cy + r * 1.15f)
                cubicTo(cx - r * 1.25f, cy + r * 0.2f, cx - r * 0.95f, cy - r * 0.95f, cx, cy - r * 0.72f)
                cubicTo(cx + r * 0.95f, cy - r * 0.95f, cx + r * 1.25f, cy + r * 0.2f, cx, cy + r * 1.15f)
                close()
            }
            drawPath(berryPath, color = type.badgeColor)
            listOf(-0.32f to -0.15f, 0.28f to -0.10f, 0f to 0.22f, -0.22f to 0.42f, 0.20f to 0.40f).forEach { (sx, sy) ->
                drawCircle(BakeryStagePalette.SeedGold, radius = r * 0.08f, center = Offset(cx + r * sx, cy + r * sy))
            }
            val leafPath = Path().apply {
                moveTo(cx - r * 0.65f, cy - r * 0.65f)
                lineTo(cx, cy - r * 0.95f)
                lineTo(cx + r * 0.65f, cy - r * 0.65f)
                lineTo(cx, cy - r * 0.48f)
                close()
            }
            drawPath(leafPath, color = BakeryStagePalette.LeafGreen)
        }
        CakeToppingType.CHERRY -> {
            val r = scaleRef * 0.024f
            drawOval(
                color = BakeryStagePalette.DropShadow,
                topLeft = Offset(cx - r * 0.8f, cy + r * 0.72f),
                size = Size(r * 1.6f, r * 0.45f)
            )
            val stemPath = Path().apply {
                moveTo(cx, cy - r * 0.55f)
                quadraticTo(cx + r * 0.35f, cy - r * 1.55f, cx + r * 0.85f, cy - r * 1.95f)
            }
            drawPath(stemPath, color = BakeryStagePalette.LeafGreen, style = Stroke(width = 2.4f, cap = StrokeCap.Round))
            drawCircle(color = type.badgeColor, radius = r, center = Offset(cx, cy))
            drawCircle(color = Color.White.copy(alpha = 0.65f), radius = r * 0.28f, center = Offset(cx - r * 0.34f, cy - r * 0.34f))
        }
        CakeToppingType.BLUEBERRY -> {
            val r = scaleRef * 0.020f
            drawOval(
                color = BakeryStagePalette.DropShadow,
                topLeft = Offset(cx - r * 0.8f, cy + r * 0.7f),
                size = Size(r * 1.6f, r * 0.4f)
            )
            drawCircle(color = type.badgeColor, radius = r, center = Offset(cx, cy))
            drawCircle(color = Color.White.copy(alpha = 0.42f), radius = r * 0.28f, center = Offset(cx - r * 0.3f, cy - r * 0.3f))
        }
        CakeToppingType.MACARON -> {
            val mw = scaleRef * 0.064f
            val mh = heightRef * 0.056f
            drawOval(
                color = BakeryStagePalette.DropShadow,
                topLeft = Offset(cx - mw * 0.52f, cy + mh * 0.35f),
                size = Size(mw * 1.04f, mh * 0.28f)
            )
            drawRoundRect(
                color = type.badgeColor,
                topLeft = Offset(cx - mw / 2f, cy - mh / 2f),
                size = Size(mw, mh * 0.42f),
                cornerRadius = CornerRadius(18f, 18f)
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.35f),
                topLeft = Offset(cx - mw * 0.32f, cy - mh * 0.42f),
                size = Size(mw * 0.42f, mh * 0.14f),
                cornerRadius = CornerRadius(10f, 10f)
            )
            drawRect(
                color = BakeryStagePalette.CandleWax,
                topLeft = Offset(cx - mw * 0.48f, cy - mh * 0.08f),
                size = Size(mw * 0.96f, mh * 0.18f)
            )
            drawRoundRect(
                color = type.badgeColor,
                topLeft = Offset(cx - mw / 2f, cy + mh * 0.08f),
                size = Size(mw, mh * 0.40f),
                cornerRadius = CornerRadius(18f, 18f)
            )
        }
        CakeToppingType.FLOWER -> {
            val r = scaleRef * 0.017f
            for (i in 0 until 5) {
                val angle = (i * 72.0) * PI / 180.0
                val px = cx + (cos(angle) * r * 1.15f).toFloat()
                val py = cy + (sin(angle) * r * 1.15f).toFloat()
                drawCircle(color = Color.White, radius = r * 0.85f, center = Offset(px, py))
                drawCircle(color = type.badgeColor.copy(alpha = 0.28f), radius = r * 0.65f, center = Offset(px, py))
            }
            drawCircle(color = BakeryStagePalette.SeedGold, radius = r * 0.68f, center = Offset(cx, cy))
        }
        CakeToppingType.SPRINKLES -> {
            val pieces = listOf(
                Triple(-0.022f, -0.008f, 0.014f to 0.004f),
                Triple(0.002f, 0.010f, -0.012f to 0.008f),
                Triple(0.020f, -0.006f, 0.010f to -0.008f),
                Triple(-0.012f, 0.014f, 0.013f to -0.003f),
                Triple(0.014f, 0.014f, -0.010f to 0.009f)
            )
            pieces.forEachIndexed { j, (ox, oy, dir) ->
                val x1 = cx + ox * scaleRef
                val y1 = cy + oy * scaleRef
                drawLine(
                    color = BakeryStagePalette.SprinkleColors[(seedIdx + j) % BakeryStagePalette.SprinkleColors.size],
                    start = Offset(x1, y1),
                    end = Offset(x1 + dir.first * scaleRef, y1 + dir.second * scaleRef),
                    strokeWidth = (scaleRef * 0.009f).coerceAtLeast(3f),
                    cap = StrokeCap.Round
                )
            }
        }
        CakeToppingType.CANDLE -> {
            val cw = scaleRef * 0.022f
            val ch = heightRef * 0.12f
            drawRoundRect(
                color = BakeryStagePalette.CandleWax,
                topLeft = Offset(cx - cw / 2f, cy - ch * 0.65f),
                size = Size(cw, ch),
                cornerRadius = CornerRadius(6f, 6f)
            )
            drawLine(
                color = BakeryStagePalette.CandleStripe,
                start = Offset(cx - cw * 0.35f, cy - ch * 0.40f),
                end = Offset(cx + cw * 0.35f, cy - ch * 0.22f),
                strokeWidth = 2.5f
            )
            drawLine(
                color = BakeryStagePalette.CandleStripe,
                start = Offset(cx - cw * 0.35f, cy - ch * 0.08f),
                end = Offset(cx + cw * 0.35f, cy + ch * 0.10f),
                strokeWidth = 2.5f
            )
            val haloRadius = cw * (1.25f + flamePulse * 0.35f)
            drawCircle(
                color = BakeryStagePalette.FlameOuter.copy(alpha = 0.28f),
                radius = haloRadius,
                center = Offset(cx, cy - ch * 0.88f)
            )
            drawOval(
                color = BakeryStagePalette.FlameOuter,
                topLeft = Offset(cx - cw * 0.48f, cy - ch * 1.12f),
                size = Size(cw * 0.96f, ch * 0.36f)
            )
            drawOval(
                color = BakeryStagePalette.FlameInner,
                topLeft = Offset(cx - cw * 0.24f, cy - ch * 1.02f),
                size = Size(cw * 0.48f, ch * 0.22f)
            )
        }
        CakeToppingType.HEART -> {
            drawArtisanHeart(
                center = Offset(cx, cy),
                radius = scaleRef * 0.024f,
                color = type.badgeColor
            )
        }
    }
}
