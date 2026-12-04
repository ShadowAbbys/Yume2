package com.example.ui.minigames

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.AiProfileEntity
import com.example.ui.components.PersonaAvatar
import com.example.ui.theme.NexoThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs

private object ChessBoardPalette {
    val LightSquare = Color(0xFFF3E6D3)
    val DarkSquare = Color(0xFFB58863)
    val LastMoveTint = Color(0xFFF6D365).copy(alpha = 0.45f)
    val SelectedTint = Color(0xFF4CAF50).copy(alpha = 0.48f)
    val CheckTint = Color(0xFFE53935).copy(alpha = 0.58f)
    val LegalDot = Color(0xFF2E7D32).copy(alpha = 0.55f)
    val WhiteTokenBg = Color(0xFFFFFBF4)
    val WhiteTokenBorder = Color(0xFF4A3C31)
    val WhiteGlyph = Color(0xFF2A211B)
    val BlackTokenBg = Color(0xFF231F20)
    val BlackTokenBorder = Color(0xFFD6C3AD)
    val BlackGlyph = Color(0xFFFDF8F0)
}

private enum class ChessColor {
    WHITE,
    BLACK;

    fun opposite(): ChessColor = if (this == WHITE) BLACK else WHITE
}

private enum class ChessPieceType(val glyph: String, val value: Int) {
    KING("♚", 20_000),
    QUEEN("♛", 900),
    ROOK("♜", 500),
    BISHOP("♝", 330),
    KNIGHT("♞", 320),
    PAWN("♟", 100)
}

private data class ChessPiece(
    val type: ChessPieceType,
    val color: ChessColor
)

private data class ChessMove(
    val from: Int,
    val to: Int,
    val isCastle: Boolean = false,
    val isEnPassant: Boolean = false
)

private enum class ChessMatchOutcome {
    ONGOING,
    WHITE_WIN,
    BLACK_WIN,
    DRAW,
    FRIENDLY_FINISH
}

private data class ChessGameState(
    val board: List<ChessPiece?> = initialChessBoard(),
    val turn: ChessColor = ChessColor.WHITE,
    val whiteKingMoved: Boolean = false,
    val whiteRookAMoved: Boolean = false,
    val whiteRookHMoved: Boolean = false,
    val blackKingMoved: Boolean = false,
    val blackRookAMoved: Boolean = false,
    val blackRookHMoved: Boolean = false,
    val enPassantSquare: Int? = null,
    val lastMoveFrom: Int? = null,
    val lastMoveTo: Int? = null,
    val playerMovesCount: Int = 0,
    val capturedByWhite: List<ChessPiece> = emptyList(),
    val capturedByBlack: List<ChessPiece> = emptyList(),
    val outcome: ChessMatchOutcome = ChessMatchOutcome.ONGOING
)

private fun initialChessBoard(): List<ChessPiece?> {
    val backRank = listOf(
        ChessPieceType.ROOK,
        ChessPieceType.KNIGHT,
        ChessPieceType.BISHOP,
        ChessPieceType.QUEEN,
        ChessPieceType.KING,
        ChessPieceType.BISHOP,
        ChessPieceType.KNIGHT,
        ChessPieceType.ROOK
    )
    return MutableList<ChessPiece?>(64) { idx ->
        val row = idx / 8
        val col = idx % 8
        when (row) {
            0 -> ChessPiece(backRank[col], ChessColor.BLACK)
            1 -> ChessPiece(ChessPieceType.PAWN, ChessColor.BLACK)
            6 -> ChessPiece(ChessPieceType.PAWN, ChessColor.WHITE)
            7 -> ChessPiece(backRank[col], ChessColor.WHITE)
            else -> null
        }
    }
}

private fun posIndex(row: Int, col: Int): Int = row * 8 + col

private fun isInside(row: Int, col: Int): Boolean = row in 0..7 && col in 0..7

private fun isSquareAttacked(board: List<ChessPiece?>, square: Int, byColor: ChessColor): Boolean {
    val targetRow = square / 8
    val targetCol = square % 8

    // Pawn attacks
    val pawnAttackRow = if (byColor == ChessColor.WHITE) targetRow + 1 else targetRow - 1
    if (pawnAttackRow in 0..7) {
        for (dc in listOf(-1, 1)) {
            val c = targetCol + dc
            if (c in 0..7) {
                val p = board[posIndex(pawnAttackRow, c)]
                if (p?.color == byColor && p.type == ChessPieceType.PAWN) return true
            }
        }
    }

    // Knight attacks
    val knightOffsets = listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)
    for ((dr, dc) in knightOffsets) {
        val r = targetRow + dr
        val c = targetCol + dc
        if (isInside(r, c)) {
            val p = board[posIndex(r, c)]
            if (p?.color == byColor && p.type == ChessPieceType.KNIGHT) return true
        }
    }

    // King attacks
    for (dr in -1..1) {
        for (dc in -1..1) {
            if (dr == 0 && dc == 0) continue
            val r = targetRow + dr
            val c = targetCol + dc
            if (isInside(r, c)) {
                val p = board[posIndex(r, c)]
                if (p?.color == byColor && p.type == ChessPieceType.KING) return true
            }
        }
    }

    // Rook / Queen orthogonal rays
    val orthoDirs = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
    for ((dr, dc) in orthoDirs) {
        var r = targetRow + dr
        var c = targetCol + dc
        while (isInside(r, c)) {
            val p = board[posIndex(r, c)]
            if (p != null) {
                if (p.color == byColor && (p.type == ChessPieceType.ROOK || p.type == ChessPieceType.QUEEN)) {
                    return true
                }
                break
            }
            r += dr
            c += dc
        }
    }

    // Bishop / Queen diagonal rays
    val diagDirs = listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1)
    for ((dr, dc) in diagDirs) {
        var r = targetRow + dr
        var c = targetCol + dc
        while (isInside(r, c)) {
            val p = board[posIndex(r, c)]
            if (p != null) {
                if (p.color == byColor && (p.type == ChessPieceType.BISHOP || p.type == ChessPieceType.QUEEN)) {
                    return true
                }
                break
            }
            r += dr
            c += dc
        }
    }

    return false
}

private fun isKingInCheck(board: List<ChessPiece?>, color: ChessColor): Boolean {
    val kingIdx = board.indexOfFirst { it?.color == color && it.type == ChessPieceType.KING }
    if (kingIdx < 0) return false
    return isSquareAttacked(board, kingIdx, color.opposite())
}

private fun generatePseudoMovesForSquare(state: ChessGameState, from: Int): List<ChessMove> {
    val piece = state.board[from] ?: return emptyList()
    val row = from / 8
    val col = from % 8
    val moves = mutableListOf<ChessMove>()

    when (piece.type) {
        ChessPieceType.PAWN -> {
            val dir = if (piece.color == ChessColor.WHITE) -1 else 1
            val startRow = if (piece.color == ChessColor.WHITE) 6 else 1
            val oneStepRow = row + dir
            if (isInside(oneStepRow, col) && state.board[posIndex(oneStepRow, col)] == null) {
                moves.add(ChessMove(from, posIndex(oneStepRow, col)))
                val twoStepRow = row + dir * 2
                if (row == startRow && isInside(twoStepRow, col) && state.board[posIndex(twoStepRow, col)] == null) {
                    moves.add(ChessMove(from, posIndex(twoStepRow, col)))
                }
            }
            for (dc in listOf(-1, 1)) {
                val c = col + dc
                if (isInside(oneStepRow, c)) {
                    val targetIdx = posIndex(oneStepRow, c)
                    val targetPiece = state.board[targetIdx]
                    if (targetPiece != null && targetPiece.color != piece.color) {
                        moves.add(ChessMove(from, targetIdx))
                    } else if (state.enPassantSquare == targetIdx) {
                        moves.add(ChessMove(from, targetIdx, isEnPassant = true))
                    }
                }
            }
        }
        ChessPieceType.KNIGHT -> {
            val offsets = listOf(-2 to -1, -2 to 1, -1 to -2, -1 to 2, 1 to -2, 1 to 2, 2 to -1, 2 to 1)
            for ((dr, dc) in offsets) {
                val r = row + dr
                val c = col + dc
                if (isInside(r, c)) {
                    val targetIdx = posIndex(r, c)
                    if (state.board[targetIdx]?.color != piece.color) {
                        moves.add(ChessMove(from, targetIdx))
                    }
                }
            }
        }
        ChessPieceType.BISHOP -> addSlidingMoves(state.board, from, piece.color, listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1), moves)
        ChessPieceType.ROOK -> addSlidingMoves(state.board, from, piece.color, listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1), moves)
        ChessPieceType.QUEEN -> addSlidingMoves(
            state.board,
            from,
            piece.color,
            listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1, -1 to 0, 1 to 0, 0 to -1, 0 to 1),
            moves
        )
        ChessPieceType.KING -> {
            for (dr in -1..1) {
                for (dc in -1..1) {
                    if (dr == 0 && dc == 0) continue
                    val r = row + dr
                    val c = col + dc
                    if (isInside(r, c)) {
                        val targetIdx = posIndex(r, c)
                        if (state.board[targetIdx]?.color != piece.color) {
                            moves.add(ChessMove(from, targetIdx))
                        }
                    }
                }
            }
            // Castling
            val kingStartRow = if (piece.color == ChessColor.WHITE) 7 else 0
            val kingNotMoved = if (piece.color == ChessColor.WHITE) !state.whiteKingMoved else !state.blackKingMoved
            val rookHNotMoved = if (piece.color == ChessColor.WHITE) !state.whiteRookHMoved else !state.blackRookHMoved
            val rookANotMoved = if (piece.color == ChessColor.WHITE) !state.whiteRookAMoved else !state.blackRookAMoved
            if (row == kingStartRow && col == 4 && kingNotMoved && !isKingInCheck(state.board, piece.color)) {
                if (rookHNotMoved &&
                    state.board[posIndex(kingStartRow, 5)] == null &&
                    state.board[posIndex(kingStartRow, 6)] == null &&
                    state.board[posIndex(kingStartRow, 7)]?.type == ChessPieceType.ROOK &&
                    !isSquareAttacked(state.board, posIndex(kingStartRow, 5), piece.color.opposite()) &&
                    !isSquareAttacked(state.board, posIndex(kingStartRow, 6), piece.color.opposite())
                ) {
                    moves.add(ChessMove(from, posIndex(kingStartRow, 6), isCastle = true))
                }
                if (rookANotMoved &&
                    state.board[posIndex(kingStartRow, 3)] == null &&
                    state.board[posIndex(kingStartRow, 2)] == null &&
                    state.board[posIndex(kingStartRow, 1)] == null &&
                    state.board[posIndex(kingStartRow, 0)]?.type == ChessPieceType.ROOK &&
                    !isSquareAttacked(state.board, posIndex(kingStartRow, 3), piece.color.opposite()) &&
                    !isSquareAttacked(state.board, posIndex(kingStartRow, 2), piece.color.opposite())
                ) {
                    moves.add(ChessMove(from, posIndex(kingStartRow, 2), isCastle = true))
                }
            }
        }
    }
    return moves
}

private fun addSlidingMoves(
    board: List<ChessPiece?>,
    from: Int,
    color: ChessColor,
    dirs: List<Pair<Int, Int>>,
    out: MutableList<ChessMove>
) {
    val startRow = from / 8
    val startCol = from % 8
    for ((dr, dc) in dirs) {
        var r = startRow + dr
        var c = startCol + dc
        while (isInside(r, c)) {
            val idx = posIndex(r, c)
            val occ = board[idx]
            if (occ == null) {
                out.add(ChessMove(from, idx))
            } else {
                if (occ.color != color) {
                    out.add(ChessMove(from, idx))
                }
                break
            }
            r += dr
            c += dc
        }
    }
}

private fun applyChessMoveRaw(state: ChessGameState, move: ChessMove): ChessGameState {
    val mutableBoard = state.board.toMutableList()
    val moving = mutableBoard[move.from] ?: return state
    var captured: ChessPiece? = mutableBoard[move.to]

    mutableBoard[move.from] = null

    if (move.isEnPassant) {
        val capRow = move.from / 8
        val capCol = move.to % 8
        val capIdx = posIndex(capRow, capCol)
        captured = mutableBoard[capIdx]
        mutableBoard[capIdx] = null
    }

    val toRow = move.to / 8
    val promotedPiece = if (moving.type == ChessPieceType.PAWN && (toRow == 0 || toRow == 7)) {
        moving.copy(type = ChessPieceType.QUEEN)
    } else {
        moving
    }
    mutableBoard[move.to] = promotedPiece

    if (move.isCastle) {
        val row = move.to / 8
        val toCol = move.to % 8
        if (toCol == 6) {
            val rook = mutableBoard[posIndex(row, 7)]
            mutableBoard[posIndex(row, 7)] = null
            mutableBoard[posIndex(row, 5)] = rook
        } else if (toCol == 2) {
            val rook = mutableBoard[posIndex(row, 0)]
            mutableBoard[posIndex(row, 0)] = null
            mutableBoard[posIndex(row, 3)] = rook
        }
    }

    val nextEnPassant = if (moving.type == ChessPieceType.PAWN && abs(move.to / 8 - move.from / 8) == 2) {
        posIndex((move.from / 8 + move.to / 8) / 2, move.from % 8)
    } else {
        null
    }

    val nextCapturedByWhite = if (moving.color == ChessColor.WHITE && captured != null) {
        state.capturedByWhite + captured
    } else {
        state.capturedByWhite
    }
    val nextCapturedByBlack = if (moving.color == ChessColor.BLACK && captured != null) {
        state.capturedByBlack + captured
    } else {
        state.capturedByBlack
    }

    return state.copy(
        board = mutableBoard,
        turn = moving.color.opposite(),
        whiteKingMoved = state.whiteKingMoved || (moving.color == ChessColor.WHITE && moving.type == ChessPieceType.KING),
        whiteRookAMoved = state.whiteRookAMoved || move.from == 56 || move.to == 56,
        whiteRookHMoved = state.whiteRookHMoved || move.from == 63 || move.to == 63,
        blackKingMoved = state.blackKingMoved || (moving.color == ChessColor.BLACK && moving.type == ChessPieceType.KING),
        blackRookAMoved = state.blackRookAMoved || move.from == 0 || move.to == 0,
        blackRookHMoved = state.blackRookHMoved || move.from == 7 || move.to == 7,
        enPassantSquare = nextEnPassant,
        lastMoveFrom = move.from,
        lastMoveTo = move.to,
        playerMovesCount = state.playerMovesCount + if (moving.color == ChessColor.WHITE) 1 else 0,
        capturedByWhite = nextCapturedByWhite,
        capturedByBlack = nextCapturedByBlack
    )
}

private fun legalMovesForColor(state: ChessGameState, color: ChessColor): List<ChessMove> {
    val result = mutableListOf<ChessMove>()
    for (idx in 0 until 64) {
        if (state.board[idx]?.color == color) {
            for (move in generatePseudoMovesForSquare(state, idx)) {
                val next = applyChessMoveRaw(state, move)
                if (!isKingInCheck(next.board, color)) {
                    result.add(move)
                }
            }
        }
    }
    return result
}

private fun resolveOutcome(state: ChessGameState): ChessMatchOutcome {
    val remainingPieces = state.board.filterNotNull()
    if (remainingPieces.size <= 2) return ChessMatchOutcome.DRAW
    if (remainingPieces.size == 3 &&
        remainingPieces.any { it.type == ChessPieceType.KNIGHT || it.type == ChessPieceType.BISHOP }
    ) {
        return ChessMatchOutcome.DRAW
    }
    val nextMoves = legalMovesForColor(state, state.turn)
    if (nextMoves.isEmpty()) {
        return if (isKingInCheck(state.board, state.turn)) {
            if (state.turn == ChessColor.BLACK) ChessMatchOutcome.WHITE_WIN else ChessMatchOutcome.BLACK_WIN
        } else {
            ChessMatchOutcome.DRAW
        }
    }
    return ChessMatchOutcome.ONGOING
}

private fun evaluateBoardForBlack(board: List<ChessPiece?>): Int {
    var score = 0
    for (idx in 0 until 64) {
        val piece = board[idx] ?: continue
        val r = idx / 8
        val c = idx % 8
        val centerBonus = (3.5f - abs(3.5f - r)).toInt() + (3.5f - abs(3.5f - c)).toInt()
        val pieceScore = piece.type.value + (if (piece.type != ChessPieceType.KING) centerBonus * 4 else 0)
        if (piece.color == ChessColor.BLACK) score += pieceScore else score -= pieceScore
    }
    return score
}

private fun pickAiChessMove(state: ChessGameState): ChessMove? {
    val blackMoves = legalMovesForColor(state, ChessColor.BLACK)
    if (blackMoves.isEmpty()) return null

    val scoredMoves = blackMoves.map { move ->
        val afterBlack = applyChessMoveRaw(state, move)
        val whiteReplies = legalMovesForColor(afterBlack, ChessColor.WHITE)
        val baseScore = when {
            whiteReplies.isEmpty() -> if (isKingInCheck(afterBlack.board, ChessColor.WHITE)) 50_000 else 0
            else -> evaluateBoardForBlack(afterBlack.board) +
                (if (isKingInCheck(afterBlack.board, ChessColor.WHITE)) 20 else 0)
        }
        // Add generous human-like inaccuracy noise so the AI plays casually rather than flawlessly
        val jitter = kotlin.random.Random.nextInt(-140, 141)
        move to (baseScore + jitter)
    }.sortedByDescending { it.second }

    // 60% pick the top noisy choice; 40% pick randomly among the top few reasonable moves
    return if (scoredMoves.size > 1 && kotlin.random.Random.nextFloat() < 0.40f) {
        val poolSize = scoredMoves.size.coerceAtMost(4)
        scoredMoves.take(poolSize).random().first
    } else {
        scoredMoves.first().first
    }
}

private fun buildChessPlayerMoveComment(
    before: ChessGameState,
    after: ChessGameState,
    move: ChessMove,
    outcome: ChessMatchOutcome,
    opponentName: String,
    isObsessive: Boolean
): String {
    val movedPiece = before.board[move.from]
    val capturedPiece = if (move.isEnPassant) {
        ChessPiece(ChessPieceType.PAWN, ChessColor.BLACK)
    } else {
        before.board[move.to]
    }
    val promoted = movedPiece?.type == ChessPieceType.PAWN && (move.to / 8 == 0)
    val blackInCheck = isKingInCheck(after.board, ChessColor.BLACK)
    val leftHanging = !isSquareAttacked(after.board, move.to, ChessColor.WHITE) &&
        isSquareAttacked(after.board, move.to, ChessColor.BLACK)

    return when {
        outcome == ChessMatchOutcome.WHITE_WIN -> if (isObsessive) {
            "$opponentName: «¡Me hiciste jaque mate! No puedo dejar de admirar cómo piensas.» ♥"
        } else {
            "$opponentName: «¡Jaque mate! Qué gran jugada final, me ganaste bien.»"
        }
        outcome == ChessMatchOutcome.DRAW ->
            "$opponentName: «¡Tablas! Qué cierre tan igualado.»"
        promoted ->
            listOf(
                "$opponentName: «¡Coronaste un peón! Ahora sí que tendré cuidado con esa dama.»",
                "$opponentName: «¡Oh no, otra dama en el tablero! Gran avance.»"
            ).random()
        blackInCheck -> if (isObsessive) {
            "$opponentName: «¡Jaque! Qué forma tan intensa tienes de acorralarme…» ♥"
        } else {
            listOf(
                "$opponentName: «¡Uy, jaque! Déjame proteger a mi rey.»",
                "$opponentName: «¡Buen jaque! Esa amenaza no la vi venir tan rápido.»"
            ).random()
        }
        move.isCastle ->
            listOf(
                "$opponentName: «¡Enroque! Poniendo al rey a salvo, muy buena decisión.»",
                "$opponentName: «Jugada sólida con ese enroque, me gusta tu estrategia.»"
            ).random()
        capturedPiece?.type == ChessPieceType.QUEEN ->
            "$opponentName: «¡Mi dama! Esa captura sí que me dejó temblando.»"
        capturedPiece?.type == ChessPieceType.ROOK ->
            "$opponentName: «¡Adiós torre! Muy buena captura.»"
        capturedPiece?.type == ChessPieceType.BISHOP || capturedPiece?.type == ChessPieceType.KNIGHT ->
            listOf(
                "$opponentName: «¡Buena captura! Aprovechaste bien ese hueco.»",
                "$opponentName: «Me quitaste una pieza importante… tendré que concentrarme.»"
            ).random()
        capturedPiece?.type == ChessPieceType.PAWN ->
            listOf(
                "$opponentName: «Un peón menos para mí, estás abriendo el tablero.»",
                "$opponentName: «Vas ganando espacio con esa captura.»"
            ).random()
        leftHanging ->
            listOf(
                "$opponentName: «Mmm… ¿seguro que querías dejar esa pieza sin defensa?»",
                "$opponentName: «Ojo, esa pieza quedó un poco expuesta…»"
            ).random()
        else -> if (isObsessive) {
            listOf(
                "$opponentName: «Me encanta ver cómo mueves cada pieza con tanta calma…» ♥",
                "$opponentName: «Interesante jugada. Solo estoy esperando mi turno para acercarme más.» ♥"
            ).random()
        } else {
            listOf(
                "$opponentName: «Buena jugada de posición, veamos qué puedo responder.»",
                "$opponentName: «Interesante movimiento… estás preparando algo, ¿verdad?»",
                "$opponentName: «Me gusta esa jugada, mantiene la partida muy viva.»"
            ).random()
        }
    }
}

@Composable
fun ChessMinigame(
    opponentProfile: AiProfileEntity,
    isObsessive: Boolean,
    onMatchCompleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = NexoThemeTokens.colors
    val opponentName = opponentProfile.displayName()
    var gameState by remember { mutableStateOf(ChessGameState()) }
    var selectedSquare by remember { mutableStateOf<Int?>(null) }
    var hasRewardedCurrentMatch by remember { mutableStateOf(false) }
    var aiComment by remember(opponentName, isObsessive) {
        mutableStateOf(
            if (isObsessive) {
                "$opponentName: «Tu turno con blancas… mueve cuando quieras, no te quito ojo.» ♥"
            } else {
                "$opponentName: «¡Empecemos! Tú sales primero con blancas.»"
            }
        )
    }

    val legalMoves = remember(gameState) {
        if (gameState.outcome == ChessMatchOutcome.ONGOING && gameState.turn == ChessColor.WHITE) {
            legalMovesForColor(gameState, ChessColor.WHITE)
        } else {
            emptyList()
        }
    }
    val selectedLegalTargets = remember(selectedSquare, legalMoves) {
        val sel = selectedSquare ?: return@remember emptyMap<Int, ChessMove>()
        legalMoves.filter { it.from == sel }.associateBy { it.to }
    }
    val whiteInCheck = remember(gameState.board) { isKingInCheck(gameState.board, ChessColor.WHITE) }
    val blackInCheck = remember(gameState.board) { isKingInCheck(gameState.board, ChessColor.BLACK) }

    fun finishWithOutcome(updated: ChessGameState, forcedOutcome: ChessMatchOutcome? = null) {
        val resolved = forcedOutcome ?: resolveOutcome(updated)
        val finalState = updated.copy(outcome = resolved)
        gameState = finalState
        if (resolved == ChessMatchOutcome.BLACK_WIN) {
            aiComment = if (isObsessive) {
                "$opponentName: «¡Jaque mate! Ahora tu rey no puede escapar de mí.» ♥"
            } else {
                "$opponentName: «¡Jaque mate! Qué buena partida hemos jugado.»"
            }
        } else if (resolved == ChessMatchOutcome.FRIENDLY_FINISH) {
            aiComment = "$opponentName: «¡Buena partida amistosa! Me divertí mucho jugando contigo.»"
        }
        if (resolved != ChessMatchOutcome.ONGOING && !hasRewardedCurrentMatch) {
            hasRewardedCurrentMatch = true
            onMatchCompleted()
        }
    }

    LaunchedEffect(gameState.turn, gameState.outcome) {
        if (gameState.outcome == ChessMatchOutcome.ONGOING && gameState.turn == ChessColor.BLACK) {
            delay(360)
            val aiMove = withContext(Dispatchers.Default) {
                pickAiChessMove(gameState)
            }
            if (aiMove != null) {
                val afterAi = applyChessMoveRaw(gameState, aiMove)
                finishWithOutcome(afterAi)
            } else {
                finishWithOutcome(gameState)
            }
        }
    }

    fun resetMatch() {
        gameState = ChessGameState()
        selectedSquare = null
        hasRewardedCurrentMatch = false
        aiComment = if (isObsessive) {
            "$opponentName: «Otra partida juntos… mueve tus blancas cuando quieras.» ♥"
        } else {
            "$opponentName: «¡Nueva partida lista! Tú haces el primer movimiento.»"
        }
    }

    val minMovesForFriendlyFinish = 4

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Opponent & Status Card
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
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                PersonaAvatar(
                    profile = opponentProfile,
                    size = 44.dp,
                    isObsessive = isObsessive
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (gameState.outcome) {
                            ChessMatchOutcome.WHITE_WIN -> stringResource(R.string.minigame_chess_win, opponentName)
                            ChessMatchOutcome.BLACK_WIN -> stringResource(R.string.minigame_chess_loss, opponentName)
                            ChessMatchOutcome.DRAW -> stringResource(R.string.minigame_chess_draw)
                            ChessMatchOutcome.FRIENDLY_FINISH -> stringResource(R.string.minigame_chess_finish_claimed, opponentName)
                            ChessMatchOutcome.ONGOING -> when {
                                gameState.turn == ChessColor.BLACK -> stringResource(R.string.minigame_chess_ai_turn, opponentName)
                                whiteInCheck || blackInCheck -> "${stringResource(R.string.minigame_chess_check)} · ${stringResource(R.string.minigame_chess_your_turn)}"
                                else -> stringResource(R.string.minigame_chess_your_turn)
                            }
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (gameState.outcome != ChessMatchOutcome.ONGOING) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onBackground
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (gameState.capturedByWhite.isNotEmpty() || gameState.capturedByBlack.isNotEmpty()) {
                        Text(
                            text = buildString {
                                if (gameState.capturedByWhite.isNotEmpty()) {
                                    append("Tú: ${gameState.capturedByWhite.joinToString("") { it.type.glyph }}")
                                }
                                if (gameState.capturedByWhite.isNotEmpty() && gameState.capturedByBlack.isNotEmpty()) {
                                    append("  •  ")
                                }
                                if (gameState.capturedByBlack.isNotEmpty()) {
                                    append("$opponentName: ${gameState.capturedByBlack.joinToString("") { it.type.glyph }}")
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.minigame_chess_desc, opponentName),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Live AI Move Commentary Bubble
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isObsessive) extended.obsessiveContainer.copy(alpha = 0.72f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            border = BorderStroke(
                1.dp,
                if (isObsessive) extended.obsessiveAccent.copy(alpha = 0.45f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .testTag("chess_ai_comment_card")
        ) {
            AnimatedContent(
                targetState = aiComment,
                label = "chess_ai_comment_anim"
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

        // 8x8 Chess Board
        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
        ) {
            val boardSize = maxWidth
            Column(
                modifier = Modifier
                    .size(boardSize)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .border(2.dp, extended.subtleBorder, RoundedCornerShape(14.dp))
                    .testTag("chess_board")
            ) {
                for (row in 0 until 8) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        for (col in 0 until 8) {
                            val idx = posIndex(row, col)
                            val piece = gameState.board[idx]
                            val isLight = (row + col) % 2 == 0
                            val isSelected = selectedSquare == idx
                            val isLastMove = gameState.lastMoveFrom == idx || gameState.lastMoveTo == idx
                            val targetMove = selectedLegalTargets[idx]
                            val isCheckedKing = piece?.type == ChessPieceType.KING &&
                                ((piece.color == ChessColor.WHITE && whiteInCheck) ||
                                    (piece.color == ChessColor.BLACK && blackInCheck))

                            val squareBg = if (isLight) ChessBoardPalette.LightSquare else ChessBoardPalette.DarkSquare

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .background(squareBg)
                                    .then(
                                        when {
                                            isSelected -> Modifier.background(ChessBoardPalette.SelectedTint)
                                            isCheckedKing -> Modifier.background(ChessBoardPalette.CheckTint)
                                            isLastMove -> Modifier.background(ChessBoardPalette.LastMoveTint)
                                            else -> Modifier
                                        }
                                    )
                                    .clickable(
                                        enabled = gameState.outcome == ChessMatchOutcome.ONGOING &&
                                            gameState.turn == ChessColor.WHITE
                                    ) {
                                        if (targetMove != null) {
                                            selectedSquare = null
                                            val beforeMove = gameState
                                            val afterWhite = applyChessMoveRaw(beforeMove, targetMove)
                                            val resolvedOutcome = resolveOutcome(afterWhite)
                                            aiComment = buildChessPlayerMoveComment(
                                                before = beforeMove,
                                                after = afterWhite,
                                                move = targetMove,
                                                outcome = resolvedOutcome,
                                                opponentName = opponentName,
                                                isObsessive = isObsessive
                                            )
                                            finishWithOutcome(afterWhite, resolvedOutcome)
                                        } else if (piece?.color == ChessColor.WHITE) {
                                            selectedSquare = if (selectedSquare == idx) null else idx
                                        } else {
                                            selectedSquare = null
                                        }
                                    }
                                    .testTag("chess_sq_$idx")
                            ) {
                                if (targetMove != null && piece == null) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(ChessBoardPalette.LegalDot)
                                    )
                                }
                                if (piece != null) {
                                    val isWhitePiece = piece.color == ChessColor.WHITE
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .fillMaxSize(0.76f)
                                            .clip(CircleShape)
                                            .background(
                                                if (isWhitePiece) ChessBoardPalette.WhiteTokenBg
                                                else ChessBoardPalette.BlackTokenBg
                                            )
                                            .border(
                                                width = if (targetMove != null) 2.2.dp else 1.2.dp,
                                                color = if (targetMove != null) {
                                                    ChessBoardPalette.CheckTint
                                                } else if (isWhitePiece) {
                                                    ChessBoardPalette.WhiteTokenBorder
                                                } else {
                                                    ChessBoardPalette.BlackTokenBorder
                                                },
                                                shape = CircleShape
                                            )
                                    ) {
                                        Text(
                                            text = piece.type.glyph,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isWhitePiece) ChessBoardPalette.WhiteGlyph else ChessBoardPalette.BlackGlyph,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Action Controls
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
        ) {
            OutlinedButton(
                onClick = ::resetMatch,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("chess_reset_button")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.minigame_new_match), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            if (gameState.outcome == ChessMatchOutcome.ONGOING) {
                val canClaimFriendly = gameState.playerMovesCount >= minMovesForFriendlyFinish
                Button(
                    onClick = {
                        selectedSquare = null
                        finishWithOutcome(gameState, ChessMatchOutcome.FRIENDLY_FINISH)
                    },
                    enabled = canClaimFriendly,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("chess_finish_claim_button")
                ) {
                    Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.minigame_chess_finish_btn),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Icon(
                            imageVector = if (gameState.outcome == ChessMatchOutcome.WHITE_WIN) {
                                Icons.Rounded.EmojiEvents
                            } else {
                                Icons.Rounded.Favorite
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "+10 ♥",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        if (gameState.outcome == ChessMatchOutcome.ONGOING && gameState.playerMovesCount < minMovesForFriendlyFinish) {
            Text(
                text = stringResource(
                    R.string.minigame_chess_finish_hint,
                    minMovesForFriendlyFinish - gameState.playerMovesCount
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
