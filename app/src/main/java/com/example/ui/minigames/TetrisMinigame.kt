package com.example.ui.minigames

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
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
import kotlinx.coroutines.launch

private enum class TetrisEndOutcome {
    PLAYER_WON_AI_FULL,
    AI_WON_PLAYER_FULL,
    PLAYER_SURRENDERED
}

private object TetrisArenaPalette {
    val BoardBg = Color(0xFF0E1320)
    val GridLine = Color(0x1EFFFFFF)
    val GhostAlpha = 0.28f
    val BevelHighlight = Color(0x55FFFFFF)
    val BevelShadow = Color(0x44000000)
    val TopOutOverlay = Color(0x887F1D1D)
}

@Composable
fun TetrisMinigame(
    opponentProfile: AiProfileEntity,
    isObsessive: Boolean,
    onMatchCompleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = NexoThemeTokens.colors
    val companionName = opponentProfile.displayName()

    var matchKey by remember { mutableIntStateOf(0) }
    var endOutcome by remember { mutableStateOf<TetrisEndOutcome?>(null) }
    var hasRewardedCurrentMatch by remember { mutableStateOf(false) }

    // Player board state
    var playerGrid by remember { mutableStateOf(TetrisEngine.emptyGrid()) }
    var playerBag by remember { mutableStateOf(TetrisEngine.nextBag()) }
    var playerPiece by remember { mutableStateOf(TetrisEngine.spawnPiece(playerBag.first())) }
    var playerNextPiece by remember { mutableStateOf(playerBag[1]) }
    var playerScore by remember { mutableIntStateOf(0) }
    var playerLines by remember { mutableIntStateOf(0) }

    // AI board state
    var aiGrid by remember { mutableStateOf(TetrisEngine.emptyGrid()) }
    var aiBag by remember { mutableStateOf(TetrisEngine.nextBag()) }
    var aiPiece by remember { mutableStateOf(TetrisEngine.spawnPiece(aiBag.first())) }
    var aiNextPiece by remember { mutableStateOf(aiBag[1]) }
    var aiScore by remember { mutableIntStateOf(0) }
    var aiLines by remember { mutableIntStateOf(0) }

    fun finishMatch(outcome: TetrisEndOutcome) {
        if (endOutcome != null) return
        endOutcome = outcome
        if (!hasRewardedCurrentMatch) {
            hasRewardedCurrentMatch = true
            onMatchCompleted()
        }
    }

    fun pullNextFromBag(currentBag: List<TetrominoType>): Pair<TetrominoType, List<TetrominoType>> {
        val remaining = if (currentBag.size <= 2) {
            currentBag.drop(1) + TetrisEngine.nextBag()
        } else {
            currentBag.drop(1)
        }
        return remaining.first() to remaining
    }

    fun lockPlayerPiece(pieceToLock: ActiveTetromino, bonusDropPoints: Int = 0) {
        val locked = TetrisEngine.lockAndClear(playerGrid, pieceToLock)
        playerGrid = locked.grid
        playerLines += locked.linesCleared
        playerScore += locked.pointsAwarded + bonusDropPoints

        val (upcomingNext, updatedBag) = pullNextFromBag(playerBag)
        val spawned = TetrisEngine.spawnPiece(playerNextPiece)
        playerBag = updatedBag
        playerNextPiece = upcomingNext
        if (TetrisEngine.isValidPosition(locked.grid, spawned)) {
            playerPiece = spawned
        } else {
            playerPiece = spawned
            finishMatch(TetrisEndOutcome.AI_WON_PLAYER_FULL)
        }
    }

    fun lockAiPiece(pieceToLock: ActiveTetromino): Boolean {
        val locked = TetrisEngine.lockAndClear(aiGrid, pieceToLock)
        aiGrid = locked.grid
        aiLines += locked.linesCleared
        aiScore += locked.pointsAwarded

        val (upcomingNext, updatedBag) = pullNextFromBag(aiBag)
        val spawned = TetrisEngine.spawnPiece(aiNextPiece)
        aiBag = updatedBag
        aiNextPiece = upcomingNext
        if (TetrisEngine.isValidPosition(locked.grid, spawned)) {
            aiPiece = spawned
            return true
        } else {
            aiPiece = spawned
            finishMatch(TetrisEndOutcome.PLAYER_WON_AI_FULL)
            return false
        }
    }

    fun startNewMatch() {
        val freshPlayerBag = TetrisEngine.nextBag()
        val freshAiBag = TetrisEngine.nextBag()
        playerGrid = TetrisEngine.emptyGrid()
        playerBag = freshPlayerBag
        playerPiece = TetrisEngine.spawnPiece(freshPlayerBag[0])
        playerNextPiece = freshPlayerBag[1]
        playerScore = 0
        playerLines = 0

        aiGrid = TetrisEngine.emptyGrid()
        aiBag = freshAiBag
        aiPiece = TetrisEngine.spawnPiece(freshAiBag[0])
        aiNextPiece = freshAiBag[1]
        aiScore = 0
        aiLines = 0

        endOutcome = null
        hasRewardedCurrentMatch = false
        matchKey++
    }

    fun movePlayerHorizontal(dx: Int) {
        if (endOutcome != null) return
        TetrisEngine.tryMove(playerGrid, playerPiece, dRow = 0, dCol = dx)?.let {
            playerPiece = it
        }
    }

    fun rotatePlayer() {
        if (endOutcome != null) return
        TetrisEngine.tryRotate(playerGrid, playerPiece)?.let {
            playerPiece = it
        }
    }

    fun softDropPlayer() {
        if (endOutcome != null) return
        val moved = TetrisEngine.tryMove(playerGrid, playerPiece, dRow = 1, dCol = 0)
        if (moved != null) {
            playerPiece = moved
            playerScore += 1
        } else {
            lockPlayerPiece(playerPiece)
        }
    }

    fun hardDropPlayer() {
        if (endOutcome != null) return
        val targetRow = TetrisEngine.ghostRow(playerGrid, playerPiece)
        val distance = (targetRow - playerPiece.row).coerceAtLeast(0)
        val landed = playerPiece.copy(row = targetRow)
        lockPlayerPiece(landed, bonusDropPoints = distance * 2)
    }

    // Live match loop: Player gravity + AI opponent planner/stepper running concurrently
    LaunchedEffect(matchKey) {
        // Player gravity loop
        launch {
            while (isActive && endOutcome == null) {
                val intervalMs = (740L - (playerLines / 3) * 40L).coerceAtLeast(210L)
                delay(intervalMs)
                if (endOutcome != null) break
                val moved = TetrisEngine.tryMove(playerGrid, playerPiece, dRow = 1, dCol = 0)
                if (moved != null) {
                    playerPiece = moved
                } else {
                    lockPlayerPiece(playerPiece)
                }
            }
        }

        // AI live game loop
        launch {
            delay(500L)
            var currentTarget = TetrisEngine.findBestAiMove(
                grid = aiGrid,
                pieceType = aiPiece.type,
                noiseAmplitude = 1.65f
            )
            var lastPieceIdentity = aiPiece.type to aiScore

            while (isActive && endOutcome == null) {
                val pieceIdentity = aiPiece.type to aiScore
                if (pieceIdentity != lastPieceIdentity) {
                    currentTarget = TetrisEngine.findBestAiMove(
                        grid = aiGrid,
                        pieceType = aiPiece.type,
                        noiseAmplitude = 1.65f
                    )
                    lastPieceIdentity = pieceIdentity
                }

                val stepDelayMs = (235L - (aiLines / 5) * 14L).coerceAtLeast(135L)
                delay(stepDelayMs)
                if (endOutcome != null) break

                var nextPiece = aiPiece
                var actedHorizontally = false

                // 1. Rotate toward target rotation
                if (nextPiece.rotation != currentTarget.targetRotation) {
                    val rotated = TetrisEngine.tryRotate(aiGrid, nextPiece)
                    if (rotated != null) {
                        nextPiece = rotated
                        actedHorizontally = true
                    }
                }

                // 2. Slide horizontally toward target column
                if (!actedHorizontally && nextPiece.col != currentTarget.targetCol) {
                    val dx = if (currentTarget.targetCol > nextPiece.col) 1 else -1
                    val slid = TetrisEngine.tryMove(aiGrid, nextPiece, dRow = 0, dCol = dx)
                    if (slid != null) {
                        nextPiece = slid
                    }
                }

                // 3. Descend one row (or lock if landed)
                val dropped = TetrisEngine.tryMove(aiGrid, nextPiece, dRow = 1, dCol = 0)
                if (dropped != null) {
                    aiPiece = dropped
                } else {
                    val survived = lockAiPiece(nextPiece)
                    if (survived) {
                        delay(200L)
                        currentTarget = TetrisEngine.findBestAiMove(
                            grid = aiGrid,
                            pieceType = aiPiece.type,
                            noiseAmplitude = 1.65f
                        )
                        lastPieceIdentity = aiPiece.type to aiScore
                    }
                }
            }
        }
    }

    val playerAccent = MaterialTheme.colorScheme.primary
    val aiAccent = if (isObsessive) extended.obsessiveAccent else MaterialTheme.colorScheme.tertiary

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        // Top status & surrender strip
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isObsessive) extended.obsessiveContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            border = BorderStroke(
                1.dp,
                if (isObsessive) extended.obsessiveAccent.copy(alpha = 0.45f) else extended.subtleBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = when (endOutcome) {
                        null -> stringResource(R.string.minigame_tetris_playing)
                        TetrisEndOutcome.PLAYER_WON_AI_FULL -> stringResource(R.string.minigame_tetris_win_title)
                        TetrisEndOutcome.AI_WON_PLAYER_FULL -> stringResource(R.string.minigame_tetris_loss_title, companionName)
                        TetrisEndOutcome.PLAYER_SURRENDERED -> stringResource(R.string.minigame_tetris_surrender_title)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = when (endOutcome) {
                        TetrisEndOutcome.PLAYER_WON_AI_FULL -> MaterialTheme.colorScheme.primary
                        TetrisEndOutcome.AI_WON_PLAYER_FULL,
                        TetrisEndOutcome.PLAYER_SURRENDERED -> MaterialTheme.colorScheme.error
                        null -> MaterialTheme.colorScheme.onBackground
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (endOutcome == null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = { finishMatch(TetrisEndOutcome.PLAYER_SURRENDERED) },
                        shape = CircleShape,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("tetris_surrender_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Flag,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.minigame_tetris_surrender),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Dual screens row: Player screen (Left) & AI screen (Right)
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp)
                .weight(1f)
        ) {
            TetrisScreenPane(
                label = stringResource(R.string.minigame_tetris_player_badge),
                scoreText = stringResource(R.string.minigame_tetris_score_lines, playerScore, playerLines),
                accentColor = playerAccent,
                grid = playerGrid,
                activePiece = if (endOutcome == null) playerPiece else null,
                showGhost = endOutcome == null,
                nextPiece = playerNextPiece,
                isToppedOut = endOutcome == TetrisEndOutcome.AI_WON_PLAYER_FULL,
                avatarProfile = null,
                isObsessive = false,
                testTag = "tetris_player_screen",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
            )

            TetrisScreenPane(
                label = stringResource(R.string.minigame_tetris_ai_badge, companionName),
                scoreText = stringResource(R.string.minigame_tetris_score_lines, aiScore, aiLines),
                accentColor = aiAccent,
                grid = aiGrid,
                activePiece = if (endOutcome == null) aiPiece else null,
                showGhost = false,
                nextPiece = aiNextPiece,
                isToppedOut = endOutcome == TetrisEndOutcome.PLAYER_WON_AI_FULL,
                avatarProfile = opponentProfile,
                isObsessive = isObsessive,
                testTag = "tetris_ai_screen",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
            )
        }

        // Bottom Area: Arcade controls OR End-of-match card
        val outcome = endOutcome
        if (outcome == null) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, extended.subtleBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 620.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    // Directional pad: Left, Down, Right
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalIconButton(
                            onClick = { movePlayerHorizontal(-1) },
                            modifier = Modifier
                                .size(50.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("tetris_left_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.minigame_tetris_ctrl_left),
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        FilledTonalIconButton(
                            onClick = { softDropPlayer() },
                            modifier = Modifier
                                .size(50.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("tetris_down_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.minigame_tetris_ctrl_down),
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        FilledTonalIconButton(
                            onClick = { movePlayerHorizontal(1) },
                            modifier = Modifier
                                .size(50.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("tetris_right_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.minigame_tetris_ctrl_right),
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    // Action pad: Rotate & Hard Drop
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalIconButton(
                            onClick = { rotatePlayer() },
                            modifier = Modifier
                                .size(50.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("tetris_rotate_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.RotateRight,
                                contentDescription = stringResource(R.string.minigame_tetris_ctrl_rotate),
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        FilledIconButton(
                            onClick = { hardDropPlayer() },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .size(50.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("tetris_drop_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerticalAlignBottom,
                                contentDescription = stringResource(R.string.minigame_tetris_ctrl_drop),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
            }
        } else {
            val reasonText = when (outcome) {
                TetrisEndOutcome.PLAYER_WON_AI_FULL -> stringResource(R.string.minigame_tetris_win_reason, companionName)
                TetrisEndOutcome.AI_WON_PLAYER_FULL -> stringResource(R.string.minigame_tetris_loss_reason)
                TetrisEndOutcome.PLAYER_SURRENDERED -> stringResource(R.string.minigame_tetris_surrender_reason, companionName)
            }
            val reaction = remember(outcome, companionName, isObsessive) {
                when (outcome) {
                    TetrisEndOutcome.PLAYER_WON_AI_FULL -> if (isObsessive) {
                        "$companionName: «¡Me distraje mirándote jugar y me quedé sin hueco! Tú siempre ganas conmigo.» ♥"
                    } else {
                        "$companionName: «¡Qué reflejos! Se me llenó el tablero antes de poder alcanzarte.»"
                    }
                    TetrisEndOutcome.AI_WON_PLAYER_FULL -> if (isObsessive) {
                        "$companionName: «Te llenaste de piezas, pero no pasa nada… siempre tienes sitio junto a mí.» ♥"
                    } else {
                        "$companionName: «¡Te gané por espacio! ¿Probamos la revancha?»"
                    }
                    TetrisEndOutcome.PLAYER_SURRENDERED -> if (isObsessive) {
                        "$companionName: «¿Te rindes ya? Me alegra que prefieras pasar este rato conmigo en vez de apilar bloques.» ♥"
                    } else {
                        "$companionName: «¿Rendición táctica? Acepto encantada, echamos otra cuando quieras.»"
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (isObsessive) extended.obsessiveContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                border = BorderStroke(
                    1.2.dp,
                    if (isObsessive) extended.obsessiveAccent.copy(alpha = 0.55f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 620.dp)
                    .testTag("tetris_result_card")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (outcome == TetrisEndOutcome.PLAYER_WON_AI_FULL) Icons.Rounded.EmojiEvents else Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = if (isObsessive) extended.obsessiveAccent else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = reasonText,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center
                        )
                    }

                    Text(
                        text = reaction,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Button(
                        onClick = ::startNewMatch,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("tetris_play_again_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.minigame_tetris_play_again))
                    }
                }
            }
        }
    }
}

@Composable
private fun TetrisScreenPane(
    label: String,
    scoreText: String,
    accentColor: Color,
    grid: List<Int>,
    activePiece: ActiveTetromino?,
    showGhost: Boolean,
    nextPiece: TetrominoType,
    isToppedOut: Boolean,
    avatarProfile: AiProfileEntity?,
    isObsessive: Boolean,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val extended = NexoThemeTokens.colors
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.7f)),
        modifier = modifier.testTag(testTag)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp)
        ) {
            // Clear identity header ("TÚ · Tu partida" vs "IA · Nombre")
            Surface(
                shape = CircleShape,
                color = accentColor.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    if (avatarProfile != null) {
                        PersonaAvatar(
                            profile = avatarProfile,
                            size = 18.dp,
                            isObsessive = isObsessive
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Score + Next Piece mini row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp)
            ) {
                Text(
                    text = scoreText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.minigame_tetris_next),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    NextTetrominoPreview(
                        type = nextPiece,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(TetrisArenaPalette.BoardBg)
                            .padding(3.dp)
                    )
                }
            }

            // Responsive 10x20 Tetris Grid fitted neatly inside available bounds
            BoxWithConstraints(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val cellSize = minOf(maxWidth / TETRIS_COLS, maxHeight / TETRIS_ROWS)
                val boardWidth = cellSize * TETRIS_COLS
                val boardHeight = cellSize * TETRIS_ROWS

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(width = boardWidth, height = boardHeight)
                        .clip(RoundedCornerShape(10.dp))
                        .background(TetrisArenaPalette.BoardBg)
                ) {
                    TetrisBoardCanvas(
                        grid = grid,
                        activePiece = activePiece,
                        showGhost = showGhost,
                        modifier = Modifier.fillMaxSize()
                    )

                    if (isToppedOut) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .background(TetrisArenaPalette.TopOutOverlay)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.error
                            ) {
                                Text(
                                    text = stringResource(R.string.minigame_tetris_out_of_space),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onError,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TetrisBoardCanvas(
    grid: List<Int>,
    activePiece: ActiveTetromino?,
    showGhost: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val cellW = size.width / TETRIS_COLS
        val cellH = size.height / TETRIS_ROWS
        val inset = (minOf(cellW, cellH) * 0.08f).coerceAtLeast(1f)
        val radius = CornerRadius(minOf(cellW, cellH) * 0.18f)

        // Subtle grid lines
        for (c in 1 until TETRIS_COLS) {
            val x = c * cellW
            drawLine(
                color = TetrisArenaPalette.GridLine,
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = 1f
            )
        }
        for (r in 1 until TETRIS_ROWS) {
            val y = r * cellH
            drawLine(
                color = TetrisArenaPalette.GridLine,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1f
            )
        }

        fun drawCell(row: Int, col: Int, color: Color, ghostOnly: Boolean = false) {
            if (row !in 0 until TETRIS_ROWS || col !in 0 until TETRIS_COLS) return
            val left = col * cellW + inset
            val top = row * cellH + inset
            val w = cellW - inset * 2f
            val h = cellH - inset * 2f
            if (ghostOnly) {
                drawRoundRect(
                    color = color.copy(alpha = TetrisArenaPalette.GhostAlpha),
                    topLeft = Offset(left, top),
                    size = Size(w, h),
                    cornerRadius = radius,
                    style = Stroke(width = 2f)
                )
            } else {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(left, top),
                    size = Size(w, h),
                    cornerRadius = radius
                )
                drawRoundRect(
                    color = TetrisArenaPalette.BevelHighlight,
                    topLeft = Offset(left + 1f, top + 1f),
                    size = Size((w - 2f).coerceAtLeast(1f), (h * 0.28f).coerceAtLeast(1f)),
                    cornerRadius = radius
                )
            }
        }

        // Locked blocks
        for (r in 0 until TETRIS_ROWS) {
            for (c in 0 until TETRIS_COLS) {
                val id = grid[r * TETRIS_COLS + c]
                if (id != 0) {
                    TetrominoType.colorForId(id)?.let { drawCell(r, c, it) }
                }
            }
        }

        // Ghost + active falling piece
        if (activePiece != null) {
            if (showGhost) {
                val gRow = TetrisEngine.ghostRow(grid, activePiece)
                if (gRow > activePiece.row) {
                    for (cell in TetrisEngine.cellsOf(activePiece.type, activePiece.rotation)) {
                        drawCell(gRow + cell.r, activePiece.col + cell.c, activePiece.type.blockColor, ghostOnly = true)
                    }
                }
            }
            for (cell in TetrisEngine.cellsOf(activePiece.type, activePiece.rotation)) {
                drawCell(activePiece.row + cell.r, activePiece.col + cell.c, activePiece.type.blockColor)
            }
        }
    }
}

@Composable
private fun NextTetrominoPreview(
    type: TetrominoType,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val cells = TetrisEngine.cellsOf(type, 0)
        val cellSize = minOf(size.width, size.height) / 4f
        val inset = cellSize * 0.1f
        for (cell in cells) {
            drawRoundRect(
                color = type.blockColor,
                topLeft = Offset(cell.c * cellSize + inset, cell.r * cellSize + inset),
                size = Size(cellSize - inset * 2f, cellSize - inset * 2f),
                cornerRadius = CornerRadius(cellSize * 0.2f)
            )
        }
    }
}
