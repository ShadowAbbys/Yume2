package com.example.ui.minigames

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AiProfileEntity
import com.example.ui.components.PersonaAvatar
import com.example.ui.theme.NexoThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.abs
import kotlin.random.Random

private object PingPongPalette {
    val TableTop = Color(0xFF102542)
    val TableBottom = Color(0xFF16385E)
    val LineGlow = Color(0x66FFFFFF)
    val BallCore = Color(0xFFFFF59D)
    val BallHalo = Color(0x55FFCA28)
}

@Composable
fun PingPongMinigame(
    opponentProfile: AiProfileEntity,
    isObsessive: Boolean,
    onMatchCompleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = NexoThemeTokens.colors
    val targetScore = 5
    val paddleWidth = 0.25f
    val paddleHeight = 0.028f
    val ballRadius = 0.022f
    val userPaddleY = 0.90f
    val aiPaddleY = 0.10f

    val opponentName = opponentProfile.displayName()
    var roundId by remember { mutableIntStateOf(0) }
    var userScore by remember { mutableIntStateOf(0) }
    var aiScore by remember { mutableIntStateOf(0) }
    var isFinished by remember { mutableStateOf(false) }
    var hasRewardedCurrentMatch by remember { mutableStateOf(false) }
    var aiComment by remember(opponentName, isObsessive) {
        mutableStateOf(
            if (isObsessive) {
                "$opponentName: «Juguemos un rato… prometo devolverte todas las miradas.» ♥"
            } else {
                "$opponentName: «¡Prepárate que ahí va el saque!»"
            }
        )
    }

    var userPaddleX by remember { mutableFloatStateOf(0.5f) }
    var aiPaddleX by remember { mutableFloatStateOf(0.5f) }
    var ballX by remember { mutableFloatStateOf(0.5f) }
    var ballY by remember { mutableFloatStateOf(0.5f) }
    var ballVx by remember { mutableFloatStateOf(0.32f) }
    var ballVy by remember { mutableFloatStateOf(0.56f) }
    var rallyHits by remember { mutableIntStateOf(0) }

    fun serveBall(towardUser: Boolean) {
        ballX = 0.5f
        ballY = 0.5f
        val dirX = if (Random.nextBoolean()) 1f else -1f
        ballVx = dirX * (0.20f + Random.nextFloat() * 0.12f)
        ballVy = if (towardUser) 0.48f else -0.48f
        rallyHits = 0
    }

    fun resetMatch() {
        userScore = 0
        aiScore = 0
        userPaddleX = 0.5f
        aiPaddleX = 0.5f
        isFinished = false
        hasRewardedCurrentMatch = false
        aiComment = if (isObsessive) {
            "$opponentName: «¡Otra partida! Me encanta verte concentrado.» ♥"
        } else {
            "$opponentName: «¡Marcador a cero! Vamos con otra.»"
        }
        serveBall(towardUser = true)
        roundId++
    }

    LaunchedEffect(roundId, isFinished) {
        if (isFinished) return@LaunchedEffect
        serveBall(towardUser = true)
        delay(350)
        var lastFrameNanos = withFrameNanos { it }
        var servePauseRemaining = 0f
        var aiAimOffset = 0f

        while (isActive && !isFinished) {
            val now = withFrameNanos { it }
            val dt = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.035f)
            lastFrameNanos = now

            if (servePauseRemaining > 0f) {
                servePauseRemaining = (servePauseRemaining - dt).coerceAtLeast(0f)
                continue
            }

            // Move AI paddle at a casual human pace with slight aim drift and reaction threshold
            val aiTargetX = if (ballVy < 0f && ballY < 0.72f) {
                (ballX + aiAimOffset).coerceIn(paddleWidth / 2f, 1f - paddleWidth / 2f)
            } else {
                0.5f
            }
            val aiMaxSpeed = 0.44f
            val diff = aiTargetX - aiPaddleX
            val step = diff.coerceIn(-aiMaxSpeed * dt, aiMaxSpeed * dt)
            aiPaddleX = (aiPaddleX + step).coerceIn(paddleWidth / 2f, 1f - paddleWidth / 2f)

            // Move ball
            ballX += ballVx * dt
            ballY += ballVy * dt

            // Left/Right wall bounces
            if (ballX - ballRadius <= 0f) {
                ballX = ballRadius
                ballVx = abs(ballVx)
            } else if (ballX + ballRadius >= 1f) {
                ballX = 1f - ballRadius
                ballVx = -abs(ballVx)
            }

            // Bottom User Paddle collision
            val halfPaddle = paddleWidth / 2f
            if (ballVy > 0f &&
                ballY + ballRadius >= userPaddleY - paddleHeight / 2f &&
                ballY - ballRadius <= userPaddleY + paddleHeight / 2f &&
                ballX in (userPaddleX - halfPaddle - ballRadius)..(userPaddleX + halfPaddle + ballRadius)
            ) {
                val hitOffset = ((ballX - userPaddleX) / halfPaddle).coerceIn(-1f, 1f)
                val speedBoost = (1f + (rallyHits.coerceAtMost(10) * 0.025f))
                ballVy = -(0.52f * speedBoost).coerceAtMost(0.84f)
                ballVx = (hitOffset * 0.62f * speedBoost).coerceIn(-0.80f, 0.80f)
                ballY = userPaddleY - paddleHeight / 2f - ballRadius - 0.002f
                aiAimOffset = (Random.nextFloat() * 2f - 1f) * 0.085f
                rallyHits++
            }

            // Top AI Paddle collision
            if (ballVy < 0f &&
                ballY - ballRadius <= aiPaddleY + paddleHeight / 2f &&
                ballY + ballRadius >= aiPaddleY - paddleHeight / 2f &&
                ballX in (aiPaddleX - halfPaddle - ballRadius)..(aiPaddleX + halfPaddle + ballRadius)
            ) {
                val hitOffset = ((ballX - aiPaddleX) / halfPaddle).coerceIn(-1f, 1f)
                val speedBoost = (1f + (rallyHits.coerceAtMost(10) * 0.025f))
                ballVy = (0.50f * speedBoost).coerceAtMost(0.82f)
                ballVx = (hitOffset * 0.52f * speedBoost).coerceIn(-0.74f, 0.74f)
                ballY = aiPaddleY + paddleHeight / 2f + ballRadius + 0.002f
                rallyHits++
            }

            // Scoring
            if (ballY < -0.02f) {
                userScore++
                if (userScore >= targetScore) {
                    aiComment = if (isObsessive) {
                        "$opponentName: «¡Me ganaste! Me encanta verte disfrutar así.» ♥"
                    } else {
                        "$opponentName: «¡Qué partido! Tu paleta estuvo imparable.»"
                    }
                    isFinished = true
                    if (!hasRewardedCurrentMatch) {
                        hasRewardedCurrentMatch = true
                        onMatchCompleted()
                    }
                } else {
                    aiComment = if (isObsessive) {
                        "$opponentName: «¡Qué buen tiro! Casi me distraes del todo.» ♥"
                    } else {
                        "$opponentName: «¡Buen punto tuyo! La próxima no se me escapa.»"
                    }
                    serveBall(towardUser = true)
                    servePauseRemaining = 0.55f
                }
            } else if (ballY > 1.02f) {
                aiScore++
                if (aiScore >= targetScore) {
                    aiComment = if (isObsessive) {
                        "$opponentName: «¡Gané yo! Eso significa que me debes otra partida ahora mismo.» ♥"
                    } else if (userScore >= 3) {
                        "$opponentName: «¡Por los pelos! Qué buen duelo con ese $userScore a $aiScore, ¿echamos la revancha?»"
                    } else {
                        "$opponentName: «¡Victoria para mí esta vez! No te desanimes, ¿probamos otra?»"
                    }
                    isFinished = true
                    if (!hasRewardedCurrentMatch) {
                        hasRewardedCurrentMatch = true
                        onMatchCompleted()
                    }
                } else {
                    aiComment = if (isObsessive) {
                        listOf(
                            "$opponentName: «¡Punto para mí! ¿Te distrajiste mirándome?» ♥",
                            "$opponentName: «¡Se te escapó! Pero me encanta cómo te esfuerzas.» ♥"
                        ).random()
                    } else {
                        listOf(
                            "$opponentName: «¡Punto para mí! ¡Por poquito llegabas a esa!»",
                            "$opponentName: «¡Esa pasó rozando tu paleta! Ánimo, aún queda partido.»",
                            "$opponentName: «¡Punto! Vamos $userScore a $aiScore, sigue así.»"
                        ).random()
                    }
                    serveBall(towardUser = false)
                    servePauseRemaining = 0.55f
                }
            }
        }
    }

    val userPaddleColor = MaterialTheme.colorScheme.primary
    val aiPaddleColor = if (isObsessive) extended.obsessiveAccent else MaterialTheme.colorScheme.tertiary

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Scoreboard Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = if (isObsessive) extended.obsessiveContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            border = BorderStroke(
                1.dp,
                if (isObsessive) extended.obsessiveAccent.copy(alpha = 0.45f) else extended.subtleBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    PersonaAvatar(
                        profile = opponentProfile,
                        size = 40.dp,
                        isObsessive = isObsessive
                    )
                    Column {
                        Text(
                            text = opponentName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.minigame_pingpong_goal),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "${stringResource(R.string.minigame_pingpong_you)} $userScore",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    Text(
                        text = ":",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer
                    ) {
                        Text(
                            text = "$aiScore",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Compact AI live reaction banner
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (isObsessive) extended.obsessiveContainer.copy(alpha = 0.72f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
            border = BorderStroke(
                1.dp,
                if (isObsessive) extended.obsessiveAccent.copy(alpha = 0.4f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .testTag("pingpong_ai_comment_card")
        ) {
            AnimatedContent(
                targetState = aiComment,
                label = "pingpong_ai_comment_anim"
            ) { comment ->
                Text(
                    text = comment,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = if (isObsessive) extended.obsessiveOnContainer else MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        // Arcade Court
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .clip(RoundedCornerShape(22.dp))
                .border(2.dp, extended.subtleBorder, RoundedCornerShape(22.dp))
                .testTag("pingpong_court")
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isFinished) {
                        if (!isFinished) {
                            detectHorizontalDragGestures { change, _ ->
                                change.consume()
                                val normalizedX = (change.position.x / size.width.toFloat()).coerceIn(
                                    paddleWidth / 2f,
                                    1f - paddleWidth / 2f
                                )
                                userPaddleX = normalizedX
                            }
                        }
                    }
                    .pointerInput(isFinished) {
                        if (!isFinished) {
                            detectTapGestures { offset ->
                                val normalizedX = (offset.x / size.width.toFloat()).coerceIn(
                                    paddleWidth / 2f,
                                    1f - paddleWidth / 2f
                                )
                                userPaddleX = normalizedX
                            }
                        }
                    }
            ) {
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(PingPongPalette.TableTop, PingPongPalette.TableBottom)
                    )
                )

                // Center dashed net
                drawLine(
                    color = PingPongPalette.LineGlow,
                    start = Offset(0f, size.height / 2f),
                    end = Offset(size.width, size.height / 2f),
                    strokeWidth = 3.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 14f), 0f)
                )

                // AI Paddle (Top)
                val pWidthPx = size.width * paddleWidth
                val pHeightPx = size.height * paddleHeight
                drawRoundRect(
                    color = aiPaddleColor,
                    topLeft = Offset(
                        x = size.width * aiPaddleX - pWidthPx / 2f,
                        y = size.height * aiPaddleY - pHeightPx / 2f
                    ),
                    size = Size(pWidthPx, pHeightPx),
                    cornerRadius = CornerRadius(pHeightPx / 2f, pHeightPx / 2f)
                )

                // User Paddle (Bottom)
                drawRoundRect(
                    color = userPaddleColor,
                    topLeft = Offset(
                        x = size.width * userPaddleX - pWidthPx / 2f,
                        y = size.height * userPaddleY - pHeightPx / 2f
                    ),
                    size = Size(pWidthPx, pHeightPx),
                    cornerRadius = CornerRadius(pHeightPx / 2f, pHeightPx / 2f)
                )

                // Ball Halo & Core
                val rPx = size.minDimension * ballRadius
                val center = Offset(size.width * ballX, size.height * ballY)
                drawCircle(
                    color = PingPongPalette.BallHalo,
                    radius = rPx * 1.75f,
                    center = center
                )
                drawCircle(
                    color = PingPongPalette.BallCore,
                    radius = rPx,
                    center = center
                )
            }

            if (isFinished) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .padding(20.dp)
                        .widthIn(max = 320.dp)
                        .testTag("pingpong_result_card")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = if (isObsessive) extended.obsessiveAccent else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = if (userScore >= targetScore) {
                                stringResource(R.string.minigame_pingpong_win, opponentName)
                            } else {
                                stringResource(R.string.minigame_pingpong_loss, opponentName)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "$userScore — $aiScore",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = aiComment,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = ::resetMatch,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("pingpong_play_again_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.minigame_pingpong_play_again))
                        }
                    }
                }
            }
        }

        // Tactile Nudge & Reset Row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
        ) {
            FilledTonalIconButton(
                onClick = {
                    if (!isFinished) {
                        userPaddleX = (userPaddleX - 0.12f).coerceIn(paddleWidth / 2f, 1f - paddleWidth / 2f)
                    }
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("pingpong_left_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.minigame_pingpong_left)
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(extended.searchPillBg)
                    .pointerInput(isFinished) {
                        if (!isFinished) {
                            detectHorizontalDragGestures { change, _ ->
                                change.consume()
                                userPaddleX = (change.position.x / size.width.toFloat()).coerceIn(
                                    paddleWidth / 2f,
                                    1f - paddleWidth / 2f
                                )
                            }
                        }
                    }
                    .pointerInput(isFinished) {
                        if (!isFinished) {
                            detectTapGestures { offset ->
                                userPaddleX = (offset.x / size.width.toFloat()).coerceIn(
                                    paddleWidth / 2f,
                                    1f - paddleWidth / 2f
                                )
                            }
                        }
                    }
            ) {
                Text(
                    text = "◄   ═══   ►",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }

            FilledTonalIconButton(
                onClick = {
                    if (!isFinished) {
                        userPaddleX = (userPaddleX + 0.12f).coerceIn(paddleWidth / 2f, 1f - paddleWidth / 2f)
                    }
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("pingpong_right_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.minigame_pingpong_right)
                )
            }

            FilledTonalIconButton(
                onClick = ::resetMatch,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("pingpong_reset_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.minigame_new_match)
                )
            }
        }
    }
}
