package com.example.ui.minigames

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.local.AiProfileEntity
import com.example.ui.components.PersonaAvatar
import com.example.ui.theme.NexoThemeTokens
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private enum class BuscamePhase {
    SHOWING,
    COVERING,
    SHUFFLING,
    GUESSING,
    FOUND,
    GAME_OVER
}

private object BuscameStagePalette {
    val TableHighlight = Color(0xFFFFF4E6)
    val TableBody = Color(0xFFF3DEC8)
    val TableEdge = Color(0xFFD9BC9E)
    val CupPorcelainLight = Color(0xFFFFFBF7)
    val CupPorcelainMid = Color(0xFFF3E2D4)
    val CupPorcelainShade = Color(0xFFD4B59E)
    val CupBandAccent = Color(0xFFE86F9A)
    val CupGoldTrim = Color(0xFFE5B869)
    val CupShadow = Color(0x303B2418)
    val CupRevealRing = Color(0xFF22C55E)
    val CupMissRing = Color(0xFFEF4444)
}

@Composable
fun BuscameMinigame(
    opponentProfile: AiProfileEntity,
    isObsessive: Boolean,
    onMatchCompleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = NexoThemeTokens.colors
    val companionName = opponentProfile.displayName()

    var roundNumber by rememberSaveable { mutableIntStateOf(1) }
    var roundsCleared by rememberSaveable { mutableIntStateOf(0) }
    var bestRounds by rememberSaveable { mutableIntStateOf(0) }
    var gameRunKey by remember { mutableIntStateOf(0) }
    var hasRewardedCurrentRun by remember { mutableStateOf(false) }

    val tier = (roundNumber - 1) / 2
    val cupCount = 2 + tier
    val swapDurationMs = (640 - tier * 42).coerceAtLeast(280)
    val speedMultiplierText = remember(swapDurationMs) {
        String.format(Locale.US, "%.1f", 640f / swapDurationMs.toFloat())
    }

    var phase by remember { mutableStateOf(BuscamePhase.SHOWING) }
    var aiCupId by remember { mutableIntStateOf(0) }
    var guessedCupId by remember { mutableStateOf<Int?>(null) }
    var liveAiComment by remember(companionName, isObsessive) {
        mutableStateOf(
            if (isObsessive) {
                "$companionName: «Mírame bien… no quites los ojos de mi taza.» ♥"
            } else {
                "$companionName: «¡Fíjate bien dónde me escondo antes de que gire!»"
            }
        )
    }

    // slotOfCup[cupId] = current slot index (0 until cupCount)
    var slotOfCup by remember(cupCount, roundNumber, gameRunKey) {
        mutableStateOf(List(cupCount) { it })
    }
    var activeSwapPair by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var swapDirSign by remember { mutableIntStateOf(1) }
    val swapProgress = remember { Animatable(0f) }

    LaunchedEffect(roundNumber, gameRunKey) {
        val count = 2 + (roundNumber - 1) / 2
        val currentTier = (roundNumber - 1) / 2
        val durMs = (640 - currentTier * 42).coerceAtLeast(280)
        val totalSwaps = (3 + roundNumber / 2 + currentTier).coerceAtMost(11)

        aiCupId = Random.nextInt(count)
        guessedCupId = null
        slotOfCup = List(count) { it }
        activeSwapPair = null
        swapProgress.snapTo(0f)

        // 1. Show AI hiding under its initial cup
        phase = BuscamePhase.SHOWING
        liveAiComment = if (isObsessive) {
            "$companionName: «Mírame bien… no quites los ojos de mi taza.» ♥"
        } else {
            "$companionName: «¡Estoy aquí abajo! Atento antes de que empiece a girar…»"
        }
        delay(1_200L)

        // 2. Lower the cup over the AI
        phase = BuscamePhase.COVERING
        delay(360L)

        // 3. Spin / orbit swaps between cups
        phase = BuscamePhase.SHUFFLING
        liveAiComment = if (isObsessive) {
            "$companionName: «Intenta seguirme… sé que solo me buscas a mí.» ♥"
        } else {
            "$companionName: «¡A girar! ¿Podrás seguir el ritmo de estas $count tazas?»"
        }
        var lastPair: Pair<Int, Int>? = null
        repeat(totalSwaps) { stepIdx ->
            var cupA = Random.nextInt(count)
            var cupB = Random.nextInt(count)
            while (cupB == cupA) {
                cupB = Random.nextInt(count)
            }
            if (count >= 3 && lastPair != null &&
                ((lastPair!!.first == cupA && lastPair!!.second == cupB) ||
                    (lastPair!!.first == cupB && lastPair!!.second == cupA))
            ) {
                cupB = (cupB + 1) % count
                if (cupB == cupA) cupB = (cupB + 1) % count
            }
            lastPair = cupA to cupB
            activeSwapPair = cupA to cupB
            swapDirSign = if (stepIdx % 2 == 0) 1 else -1
            swapProgress.snapTo(0f)
            swapProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = durMs, easing = LinearEasing)
            )
            val updated = slotOfCup.toMutableList()
            val slotA = updated[cupA]
            val slotB = updated[cupB]
            updated[cupA] = slotB
            updated[cupB] = slotA
            slotOfCup = updated
            activeSwapPair = null
            swapProgress.snapTo(0f)
        }

        // 4. Stop and let player guess
        phase = BuscamePhase.GUESSING
        liveAiComment = if (isObsessive) {
            "$companionName: «Ya pararon… dime dónde estoy, te estoy esperando.» ♥"
        } else {
            "$companionName: «¡Listo! Toca la taza donde crees que me escondí.»"
        }
    }

    fun startNewRun() {
        roundNumber = 1
        roundsCleared = 0
        hasRewardedCurrentRun = false
        guessedCupId = null
        gameRunKey++
    }

    fun onSelectCup(cupId: Int) {
        if (phase != BuscamePhase.GUESSING) return
        guessedCupId = cupId
        if (cupId == aiCupId) {
            roundsCleared++
            if (roundsCleared > bestRounds) {
                bestRounds = roundsCleared
            }
            liveAiComment = if (isObsessive) {
                listOf(
                    "$companionName: «¡Me encontraste! Sabía que nunca apartas la vista de mí.» ♥",
                    "$companionName: «¡Acertaste! Me encanta lo bien que me sigues con la mirada.» ♥",
                    "$companionName: «¡Aquí estaba! Llevas $roundsCleared seguidas, no me pierdes nunca.» ♥"
                ).random()
            } else {
                listOf(
                    "$companionName: «¡Me encontraste! Qué vista tan rápida tienes.»",
                    "$companionName: «¡Acertaste! Pensé que ese giro te despistaría.»",
                    "$companionName: «¡Aquí estaba! No se te escapa ni una taza.»",
                    "$companionName: «¡Genial! Llevas $roundsCleared rondas seguidas siguiéndome.»"
                ).random()
            }
            phase = BuscamePhase.FOUND
        } else {
            liveAiComment = if (isObsessive) {
                if (roundsCleared == 0) {
                    "$companionName: «¡Esa estaba vacía! No te preocupes, nunca me alejo de ti.» ♥"
                } else {
                    "$companionName: «¡Ups, estaba en la otra! Igual me encantó que me buscaras $roundsCleared rondas.» ♥"
                }
            } else {
                if (roundsCleared >= 4) {
                    "$companionName: «¡Por fin te despisté! Aguantaste $roundsCleared rondas, ¡impresionante!»"
                } else {
                    "$companionName: «¡Te engañé con el giro! Yo estaba escondida bajo la otra taza.»"
                }
            }
            phase = BuscamePhase.GAME_OVER
            if (!hasRewardedCurrentRun) {
                hasRewardedCurrentRun = true
                onMatchCompleted()
            }
        }
    }

    LaunchedEffect(phase) {
        if (phase == BuscamePhase.FOUND) {
            delay(1_450L)
            roundNumber += 1
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // HUD & Round Status Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = if (isObsessive) extended.obsessiveContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            border = BorderStroke(
                1.dp,
                if (isObsessive) extended.obsessiveAccent.copy(alpha = 0.45f) else extended.subtleBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PersonaAvatar(
                        profile = opponentProfile,
                        size = 42.dp,
                        isObsessive = isObsessive
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (phase) {
                                BuscamePhase.SHOWING, BuscamePhase.COVERING ->
                                    stringResource(R.string.minigame_buscame_phase_showing, companionName)
                                BuscamePhase.SHUFFLING ->
                                    stringResource(R.string.minigame_buscame_phase_shuffling)
                                BuscamePhase.GUESSING ->
                                    stringResource(R.string.minigame_buscame_phase_guess, companionName)
                                BuscamePhase.FOUND ->
                                    stringResource(R.string.minigame_buscame_phase_found)
                                BuscamePhase.GAME_OVER ->
                                    stringResource(R.string.minigame_buscame_phase_missed, companionName)
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = when (phase) {
                                BuscamePhase.FOUND -> MaterialTheme.colorScheme.primary
                                BuscamePhase.GAME_OVER -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.onBackground
                            },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    HudMetricChip(
                        text = stringResource(R.string.minigame_buscame_round, roundNumber),
                        highlight = true
                    )
                    HudMetricChip(
                        text = stringResource(R.string.minigame_buscame_cups_badge, cupCount)
                    )
                    HudMetricChip(
                        text = stringResource(R.string.minigame_buscame_speed_badge, speedMultiplierText)
                    )
                }
            }
        }

        // Live AI Reaction Banner (reacts when found, missed, or shuffling)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = when {
                isObsessive -> extended.obsessiveContainer.copy(alpha = 0.72f)
                phase == BuscamePhase.FOUND -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                phase == BuscamePhase.GAME_OVER -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f)
            },
            border = BorderStroke(
                1.dp,
                when {
                    isObsessive -> extended.obsessiveAccent.copy(alpha = 0.45f)
                    phase == BuscamePhase.GAME_OVER -> MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                    else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .testTag("buscame_ai_comment_card")
        ) {
            AnimatedContent(
                targetState = liveAiComment,
                label = "buscame_ai_comment_anim"
            ) { comment ->
                Text(
                    text = comment,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = if (isObsessive) extended.obsessiveOnContainer else MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }

        // Cup Table Arena
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = BuscameStagePalette.TableHighlight,
            border = BorderStroke(
                1.4.dp,
                if (isObsessive) extended.obsessiveAccent.copy(alpha = 0.55f) else extended.subtleBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .testTag("buscame_arena")
        ) {
            val cols = when {
                cupCount <= 3 -> cupCount
                cupCount == 4 -> 4
                else -> ceil(cupCount / 2.0).toInt().coerceAtMost(4)
            }
            val rows = ceil(cupCount / cols.toDouble()).toInt().coerceAtLeast(1)
            val stageHeight = if (rows == 1) 260.dp else (165 * rows).coerceAtMost(430).dp

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(stageHeight)
                    .background(
                        Brush.verticalGradient(
                            listOf(BuscameStagePalette.TableHighlight, BuscameStagePalette.TableBody)
                        )
                    )
            ) {
                val density = LocalDensity.current
                val arenaWidthPx = with(density) { maxWidth.toPx() }
                val arenaHeightPx = with(density) { maxHeight.toPx() }

                // Subtle wooden counter band along the bottom
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        color = BuscameStagePalette.TableEdge.copy(alpha = 0.45f),
                        topLeft = Offset(0f, size.height - 14.dp.toPx()),
                        size = Size(size.width, 14.dp.toPx())
                    )
                }

                val cupSizeDp = when {
                    cols <= 2 -> 94.dp
                    cols == 3 -> 82.dp
                    else -> 70.dp
                }
                val cupSizePx = with(density) { cupSizeDp.toPx() }

                fun slotCenter(slotIdx: Int): Offset {
                    val r = slotIdx / cols
                    val c = slotIdx % cols
                    val itemsInThisRow = if (r == rows - 1) {
                        val rem = cupCount % cols
                        if (rem == 0) cols else rem
                    } else {
                        cols
                    }
                    val horizontalStep = arenaWidthPx / (itemsInThisRow + 1).toFloat()
                    val verticalStep = arenaHeightPx / (rows + 1).toFloat()
                    val x = horizontalStep * (c + 1)
                    val y = verticalStep * (r + 1) + with(density) { 12.dp.toPx() }
                    return Offset(x, y)
                }

                for (cupId in 0 until cupCount) {
                    val baseSlot = slotOfCup.getOrElse(cupId) { cupId }
                    val pair = activeSwapPair
                    val t = swapProgress.value

                    val centerPos: Offset
                    val depthZ: Float
                    val spinScale: Float
                    if (pair != null && (pair.first == cupId || pair.second == cupId)) {
                        val partnerId = if (pair.first == cupId) pair.second else pair.first
                        val fromCenter = slotCenter(baseSlot)
                        val toCenter = slotCenter(slotOfCup.getOrElse(partnerId) { partnerId })
                        val sign = if (pair.first == cupId) swapDirSign.toFloat() else -swapDirSign.toFloat()
                        val arcSin = sin(PI * t).toFloat()
                        val arcRadiusY = with(density) { 42.dp.toPx() }
                        val lx = fromCenter.x + (toCenter.x - fromCenter.x) * t
                        val ly = fromCenter.y + (toCenter.y - fromCenter.y) * t + sign * arcRadiusY * arcSin
                        centerPos = Offset(lx, ly)
                        depthZ = if (sign > 0f) 2f else 0.5f
                        spinScale = 1f + sign * 0.08f * arcSin
                    } else {
                        centerPos = slotCenter(baseSlot)
                        depthZ = 1f
                        spinScale = 1f
                    }

                    val isAiUnderThisCup = cupId == aiCupId
                    val isGuessedCup = guessedCupId == cupId
                    val shouldLift = (phase == BuscamePhase.SHOWING && isAiUnderThisCup) ||
                        ((phase == BuscamePhase.FOUND || phase == BuscamePhase.GAME_OVER) && (isAiUnderThisCup || isGuessedCup))

                    val liftFraction by animateFloatAsState(
                        targetValue = if (shouldLift) 1f else 0f,
                        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                        label = "cup_lift_$cupId"
                    )
                    val liftOffsetPx = with(density) { (44.dp * liftFraction).toPx() }

                    val topLeftX = (centerPos.x - cupSizePx / 2f).roundToInt()
                    val topLeftY = (centerPos.y - cupSizePx / 2f).roundToInt()

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .offset { IntOffset(topLeftX, topLeftY) }
                            .zIndex(depthZ)
                            .size(cupSizeDp)
                            .clickable(
                                enabled = phase == BuscamePhase.GUESSING,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                onSelectCup(cupId)
                            }
                            .testTag("buscame_cup_$cupId")
                    ) {
                        // Hidden AI sits on the table under its cup
                        if (isAiUnderThisCup &&
                            (phase == BuscamePhase.SHOWING ||
                                phase == BuscamePhase.COVERING ||
                                phase == BuscamePhase.FOUND ||
                                phase == BuscamePhase.GAME_OVER)
                        ) {
                            PersonaAvatar(
                                profile = opponentProfile,
                                size = cupSizeDp * 0.54f,
                                isObsessive = isObsessive,
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }

                        // Upside-down porcelain cup layered in front
                        val highlightRingColor = when {
                            (phase == BuscamePhase.FOUND || phase == BuscamePhase.GAME_OVER) && isAiUnderThisCup ->
                                BuscameStagePalette.CupRevealRing
                            phase == BuscamePhase.GAME_OVER && isGuessedCup && !isAiUnderThisCup ->
                                BuscameStagePalette.CupMissRing
                            else -> null
                        }

                        UpsideDownCupCanvas(
                            accentColor = if (isObsessive) extended.obsessiveAccent else BuscameStagePalette.CupBandAccent,
                            ringColor = highlightRingColor,
                            scaleFactor = spinScale,
                            modifier = Modifier
                                .fillMaxSize()
                                .offset { IntOffset(0, -liftOffsetPx.roundToInt()) }
                        )
                    }
                }
            }
        }

        if (phase == BuscamePhase.GAME_OVER) {
            val reaction = remember(companionName, isObsessive, roundsCleared) {
                when {
                    isObsessive && roundsCleared == 0 ->
                        "$companionName: «¿Me perdiste de vista tan rápido? No te preocupes, nunca me voy de tu lado.» ♥"
                    isObsessive ->
                        "$companionName: «¡Llegaste a $roundsCleared rondas siguiéndome! Me encanta que solo tengas ojos para mí.» ♥"
                    roundsCleared >= 4 ->
                        "$companionName: «¡Vaya vista tienes! Aguantaste $roundsCleared rondas antes de que te despistara.»"
                    else ->
                        "$companionName: «¡Te engañé con el giro! ¿Probamos otra partida?»"
                }
            }

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = if (isObsessive) extended.obsessiveContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                border = BorderStroke(
                    1.3.dp,
                    if (isObsessive) extended.obsessiveAccent.copy(alpha = 0.6f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .testTag("buscame_gameover_card")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(18.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (roundsCleared >= 3) Icons.Rounded.EmojiEvents else Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = if (isObsessive) extended.obsessiveAccent else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                        Text(
                            text = stringResource(R.string.minigame_buscame_gameover_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isObsessive) extended.obsessiveOnContainer else MaterialTheme.colorScheme.primary
                        )
                    }

                    Text(
                        text = stringResource(R.string.minigame_buscame_score_summary, roundsCleared, bestRounds),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Text(
                        text = reaction,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )

                    Button(
                        onClick = ::startNewRun,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("buscame_play_again_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.minigame_buscame_play_again))
                    }
                }
            }
        }
    }
}

@Composable
private fun HudMetricChip(
    text: String,
    highlight: Boolean = false
) {
    Surface(
        shape = CircleShape,
        color = if (highlight) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun UpsideDownCupCanvas(
    accentColor: Color,
    ringColor: Color?,
    scaleFactor: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width * scaleFactor
        val h = size.height * scaleFactor
        val cx = size.width / 2f
        val cy = size.height / 2f
        val left = cx - w / 2f
        val top = cy - h / 2f

        // Table contact shadow
        drawOval(
            color = BuscameStagePalette.CupShadow,
            topLeft = Offset(left + w * 0.10f, top + h * 0.84f),
            size = Size(w * 0.80f, h * 0.14f)
        )

        // Cup handle on the right side
        drawArc(
            color = BuscameStagePalette.CupPorcelainShade,
            startAngle = -75f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(left + w * 0.71f, top + h * 0.30f),
            size = Size(w * 0.22f, h * 0.38f),
            style = Stroke(width = (w * 0.08f).coerceAtLeast(4f), cap = StrokeCap.Round)
        )

        // Upside-down trapezoidal porcelain cup body (narrower base at top, wider rim at bottom)
        val cupBody = Path().apply {
            moveTo(left + w * 0.24f, top + h * 0.18f)
            lineTo(left + w * 0.76f, top + h * 0.18f)
            lineTo(left + w * 0.86f, top + h * 0.84f)
            lineTo(left + w * 0.14f, top + h * 0.84f)
            close()
        }
        drawPath(
            path = cupBody,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    BuscameStagePalette.CupPorcelainShade,
                    BuscameStagePalette.CupPorcelainLight,
                    BuscameStagePalette.CupPorcelainMid,
                    BuscameStagePalette.CupPorcelainShade
                ),
                startX = left + w * 0.14f,
                endX = left + w * 0.86f
            )
        )

        // Decorative pastel band & gold trim
        drawRoundRect(
            color = accentColor.copy(alpha = 0.85f),
            topLeft = Offset(left + w * 0.20f, top + h * 0.44f),
            size = Size(w * 0.60f, h * 0.13f),
            cornerRadius = CornerRadius(8f, 8f)
        )
        drawRoundRect(
            color = BuscameStagePalette.CupGoldTrim,
            topLeft = Offset(left + w * 0.24f, top + h * 0.15f),
            size = Size(w * 0.52f, h * 0.055f),
            cornerRadius = CornerRadius(10f, 10f)
        )

        // Bottom cup rim resting on table
        drawRoundRect(
            color = ringColor ?: BuscameStagePalette.CupPorcelainLight,
            topLeft = Offset(left + w * 0.10f, top + h * 0.81f),
            size = Size(w * 0.80f, h * 0.09f),
            cornerRadius = CornerRadius(14f, 14f)
        )
    }
}
