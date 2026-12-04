package com.example.ui.minigames

import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.random.Random

internal const val TETRIS_COLS = 10
internal const val TETRIS_ROWS = 20

internal enum class TetrominoType(val colorId: Int, val blockColor: Color) {
    I(1, Color(0xFF38BDF8)),
    O(2, Color(0xFFFACC15)),
    T(3, Color(0xFFC084FC)),
    S(4, Color(0xFF4ADE80)),
    Z(5, Color(0xFFF87171)),
    J(6, Color(0xFF60A5FA)),
    L(7, Color(0xFFFB923C));

    companion object {
        fun colorForId(id: Int): Color? = entries.firstOrNull { it.colorId == id }?.blockColor
    }
}

internal data class TetrisCellOffset(val r: Int, val c: Int)

internal data class ActiveTetromino(
    val type: TetrominoType,
    val rotation: Int = 0,
    val row: Int = 0,
    val col: Int = 3
)

internal data class TetrisLockResult(
    val grid: List<Int>,
    val linesCleared: Int,
    val pointsAwarded: Int
)

internal data class TetrisAiTarget(
    val targetRotation: Int,
    val targetCol: Int
)

internal object TetrisEngine {

    private val shapes: Map<TetrominoType, List<List<TetrisCellOffset>>> = mapOf(
        TetrominoType.I to listOf(
            listOf(TetrisCellOffset(1, 0), TetrisCellOffset(1, 1), TetrisCellOffset(1, 2), TetrisCellOffset(1, 3)),
            listOf(TetrisCellOffset(0, 2), TetrisCellOffset(1, 2), TetrisCellOffset(2, 2), TetrisCellOffset(3, 2)),
            listOf(TetrisCellOffset(2, 0), TetrisCellOffset(2, 1), TetrisCellOffset(2, 2), TetrisCellOffset(2, 3)),
            listOf(TetrisCellOffset(0, 1), TetrisCellOffset(1, 1), TetrisCellOffset(2, 1), TetrisCellOffset(3, 1))
        ),
        TetrominoType.O to listOf(
            listOf(TetrisCellOffset(0, 1), TetrisCellOffset(0, 2), TetrisCellOffset(1, 1), TetrisCellOffset(1, 2)),
            listOf(TetrisCellOffset(0, 1), TetrisCellOffset(0, 2), TetrisCellOffset(1, 1), TetrisCellOffset(1, 2)),
            listOf(TetrisCellOffset(0, 1), TetrisCellOffset(0, 2), TetrisCellOffset(1, 1), TetrisCellOffset(1, 2)),
            listOf(TetrisCellOffset(0, 1), TetrisCellOffset(0, 2), TetrisCellOffset(1, 1), TetrisCellOffset(1, 2))
        ),
        TetrominoType.T to listOf(
            listOf(TetrisCellOffset(0, 1), TetrisCellOffset(1, 0), TetrisCellOffset(1, 1), TetrisCellOffset(1, 2)),
            listOf(TetrisCellOffset(0, 1), TetrisCellOffset(1, 1), TetrisCellOffset(1, 2), TetrisCellOffset(2, 1)),
            listOf(TetrisCellOffset(1, 0), TetrisCellOffset(1, 1), TetrisCellOffset(1, 2), TetrisCellOffset(2, 1)),
            listOf(TetrisCellOffset(0, 1), TetrisCellOffset(1, 0), TetrisCellOffset(1, 1), TetrisCellOffset(2, 1))
        ),
        TetrominoType.S to listOf(
            listOf(TetrisCellOffset(0, 1), TetrisCellOffset(0, 2), TetrisCellOffset(1, 0), TetrisCellOffset(1, 1)),
            listOf(TetrisCellOffset(0, 1), TetrisCellOffset(1, 1), TetrisCellOffset(1, 2), TetrisCellOffset(2, 2)),
            listOf(TetrisCellOffset(1, 1), TetrisCellOffset(1, 2), TetrisCellOffset(2, 0), TetrisCellOffset(2, 1)),
            listOf(TetrisCellOffset(0, 0), TetrisCellOffset(1, 0), TetrisCellOffset(1, 1), TetrisCellOffset(2, 1))
        ),
        TetrominoType.Z to listOf(
            listOf(TetrisCellOffset(0, 0), TetrisCellOffset(0, 1), TetrisCellOffset(1, 1), TetrisCellOffset(1, 2)),
            listOf(TetrisCellOffset(0, 2), TetrisCellOffset(1, 1), TetrisCellOffset(1, 2), TetrisCellOffset(2, 1)),
            listOf(TetrisCellOffset(1, 0), TetrisCellOffset(1, 1), TetrisCellOffset(2, 1), TetrisCellOffset(2, 2)),
            listOf(TetrisCellOffset(0, 1), TetrisCellOffset(1, 0), TetrisCellOffset(1, 1), TetrisCellOffset(2, 0))
        ),
        TetrominoType.J to listOf(
            listOf(TetrisCellOffset(0, 0), TetrisCellOffset(1, 0), TetrisCellOffset(1, 1), TetrisCellOffset(1, 2)),
            listOf(TetrisCellOffset(0, 1), TetrisCellOffset(0, 2), TetrisCellOffset(1, 1), TetrisCellOffset(2, 1)),
            listOf(TetrisCellOffset(1, 0), TetrisCellOffset(1, 1), TetrisCellOffset(1, 2), TetrisCellOffset(2, 2)),
            listOf(TetrisCellOffset(0, 1), TetrisCellOffset(1, 1), TetrisCellOffset(2, 0), TetrisCellOffset(2, 1))
        ),
        TetrominoType.L to listOf(
            listOf(TetrisCellOffset(0, 2), TetrisCellOffset(1, 0), TetrisCellOffset(1, 1), TetrisCellOffset(1, 2)),
            listOf(TetrisCellOffset(0, 1), TetrisCellOffset(1, 1), TetrisCellOffset(2, 1), TetrisCellOffset(2, 2)),
            listOf(TetrisCellOffset(1, 0), TetrisCellOffset(1, 1), TetrisCellOffset(1, 2), TetrisCellOffset(2, 0)),
            listOf(TetrisCellOffset(0, 0), TetrisCellOffset(0, 1), TetrisCellOffset(1, 1), TetrisCellOffset(2, 1))
        )
    )

    fun emptyGrid(): List<Int> = List(TETRIS_ROWS * TETRIS_COLS) { 0 }

    fun nextBag(random: Random = Random): List<TetrominoType> =
        TetrominoType.entries.shuffled(random)

    fun cellsOf(type: TetrominoType, rotation: Int): List<TetrisCellOffset> {
        val rotIndex = ((rotation % 4) + 4) % 4
        return shapes.getValue(type)[rotIndex]
    }

    fun isValidPosition(grid: List<Int>, piece: ActiveTetromino): Boolean {
        val cells = cellsOf(piece.type, piece.rotation)
        for (cell in cells) {
            val r = piece.row + cell.r
            val c = piece.col + cell.c
            if (c < 0 || c >= TETRIS_COLS || r >= TETRIS_ROWS) return false
            if (r >= 0 && grid[r * TETRIS_COLS + c] != 0) return false
        }
        return true
    }

    fun spawnPiece(type: TetrominoType): ActiveTetromino =
        ActiveTetromino(type = type, rotation = 0, row = 0, col = 3)

    fun tryMove(grid: List<Int>, piece: ActiveTetromino, dRow: Int, dCol: Int): ActiveTetromino? {
        val candidate = piece.copy(row = piece.row + dRow, col = piece.col + dCol)
        return if (isValidPosition(grid, candidate)) candidate else null
    }

    fun tryRotate(grid: List<Int>, piece: ActiveTetromino): ActiveTetromino? {
        if (piece.type == TetrominoType.O) return piece
        val nextRot = (piece.rotation + 1) % 4
        val kicks = intArrayOf(0, -1, 1, -2, 2)
        for (dx in kicks) {
            val candidate = piece.copy(rotation = nextRot, col = piece.col + dx)
            if (isValidPosition(grid, candidate)) return candidate
        }
        return null
    }

    fun ghostRow(grid: List<Int>, piece: ActiveTetromino): Int {
        var r = piece.row
        while (isValidPosition(grid, piece.copy(row = r + 1))) {
            r++
        }
        return r
    }

    fun lockAndClear(grid: List<Int>, piece: ActiveTetromino): TetrisLockResult {
        val mutable = grid.toIntArray()
        for (cell in cellsOf(piece.type, piece.rotation)) {
            val r = piece.row + cell.r
            val c = piece.col + cell.c
            if (r in 0 until TETRIS_ROWS && c in 0 until TETRIS_COLS) {
                mutable[r * TETRIS_COLS + c] = piece.type.colorId
            }
        }

        val remainingRows = ArrayList<IntArray>(TETRIS_ROWS)
        var cleared = 0
        for (r in 0 until TETRIS_ROWS) {
            val start = r * TETRIS_COLS
            var full = true
            for (c in 0 until TETRIS_COLS) {
                if (mutable[start + c] == 0) {
                    full = false
                    break
                }
            }
            if (full) {
                cleared++
            } else {
                remainingRows.add(mutable.copyOfRange(start, start + TETRIS_COLS))
            }
        }

        val newGrid = IntArray(TETRIS_ROWS * TETRIS_COLS)
        val emptyRowOffset = TETRIS_ROWS - remainingRows.size
        for (idx in remainingRows.indices) {
            val targetStart = (emptyRowOffset + idx) * TETRIS_COLS
            System.arraycopy(remainingRows[idx], 0, newGrid, targetStart, TETRIS_COLS)
        }

        val points = when (cleared) {
            1 -> 100
            2 -> 300
            3 -> 500
            4 -> 800
            else -> 10
        }
        return TetrisLockResult(
            grid = newGrid.toList(),
            linesCleared = cleared,
            pointsAwarded = points
        )
    }

    fun findBestAiMove(
        grid: List<Int>,
        pieceType: TetrominoType,
        noiseAmplitude: Float = 1.65f
    ): TetrisAiTarget {
        val maxRot = if (pieceType == TetrominoType.O) 1 else 4
        val candidates = ArrayList<Pair<TetrisAiTarget, Float>>()

        for (rot in 0 until maxRot) {
            for (col in -2 until TETRIS_COLS) {
                val startCandidate = ActiveTetromino(type = pieceType, rotation = rot, row = 0, col = col)
                if (!isValidPosition(grid, startCandidate)) continue
                val landedRow = ghostRow(grid, startCandidate)
                val landed = startCandidate.copy(row = landedRow)
                val locked = lockAndClear(grid, landed)
                val evalScore = evaluateGrid(locked.grid, locked.linesCleared) +
                    (Random.nextFloat() * 2f - 1f) * noiseAmplitude
                candidates.add(TetrisAiTarget(targetRotation = rot, targetCol = col) to evalScore)
            }
        }
        if (candidates.isEmpty()) return TetrisAiTarget(targetRotation = 0, targetCol = 3)
        val sorted = candidates.sortedByDescending { it.second }
        return if (sorted.size > 1 && Random.nextFloat() < 0.30f) {
            sorted.take(sorted.size.coerceAtMost(3)).random().first
        } else {
            sorted.first().first
        }
    }

    private fun evaluateGrid(grid: List<Int>, linesCleared: Int): Float {
        val colHeights = IntArray(TETRIS_COLS)
        var holes = 0
        var maxH = 0

        for (c in 0 until TETRIS_COLS) {
            var foundBlock = false
            for (r in 0 until TETRIS_ROWS) {
                val filled = grid[r * TETRIS_COLS + c] != 0
                if (filled) {
                    if (!foundBlock) {
                        val h = TETRIS_ROWS - r
                        colHeights[c] = h
                        if (h > maxH) maxH = h
                        foundBlock = true
                    }
                } else if (foundBlock) {
                    holes++
                }
            }
        }

        var aggregateHeight = 0
        var bumpiness = 0
        for (c in 0 until TETRIS_COLS) {
            aggregateHeight += colHeights[c]
            if (c < TETRIS_COLS - 1) {
                bumpiness += abs(colHeights[c] - colHeights[c + 1])
            }
        }

        val dangerPenalty = if (maxH >= 16) (maxH - 15) * 2.5f else 0f
        return (linesCleared * 2.0f) -
            (aggregateHeight * 0.32f) -
            (holes * 0.55f) -
            (bumpiness * 0.16f) -
            dangerPenalty
    }
}
