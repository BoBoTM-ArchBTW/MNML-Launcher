package com.mnml.launcher.data.pages

import kotlin.random.Random

enum class MiniGameType(val id: String, val labelEn: String, val labelCs: String) {
    GAME_2048("2048", "2048", "2048"),
    SNAKE("snake", "Snake", "Had"),
    MINESWEEPER("mines", "Mines", "Miny"),
    TIC_TAC_TOE("ttt", "Tic-Tac-Toe", "Piškvorky");

    fun label(isCzech: Boolean): String = if (isCzech) labelCs else labelEn
}

enum class GridDirection {
    UP,
    DOWN,
    LEFT,
    RIGHT;

    fun isOpposite(other: GridDirection): Boolean = when (this) {
        UP -> other == DOWN
        DOWN -> other == UP
        LEFT -> other == RIGHT
        RIGHT -> other == LEFT
    }
}

// ---------------------------------------------------------------------------
// 1) 2048 Engine
// ---------------------------------------------------------------------------

data class Tile2048(
    val id: Int,
    val value: Int,
    val row: Int,
    val col: Int,
    val fromRow: Int = row,
    val fromCol: Int = col,
    val isNew: Boolean = false,
    val isMerged: Boolean = false
)

data class Game2048State(
    val board: List<Int>, // 16 cells, row-major
    val score: Int = 0,
    val isGameOver: Boolean = false,
    val hasWon: Boolean = false,
    val previousBoard: List<Int>? = null,
    val previousScore: Int = 0,
    val tiles: List<Tile2048> = Game2048Engine.tilesFromBoard(board),
    val ghostTiles: List<Tile2048> = emptyList(),
    val moveSeq: Int = 0,
    val nextTileId: Int = 100
)

object Game2048Engine {
    const val SIZE = 4

    fun tilesFromBoard(board: List<Int>, startId: Int = 1): List<Tile2048> {
        var id = startId
        return buildList {
            for (idx in board.indices) {
                val v = board[idx]
                if (v > 0) {
                    val r = idx / SIZE
                    val c = idx % SIZE
                    add(Tile2048(id = id++, value = v, row = r, col = c))
                }
            }
        }
    }

    fun newGame(random: Random = Random.Default): Game2048State {
        var board = List(SIZE * SIZE) { 0 }
        var nextId = 1
        val spawned = mutableListOf<Tile2048>()
        repeat(2) {
            val (nextBoard, tile) = spawnTileWithMeta(board, nextId++, random)
            board = nextBoard
            if (tile != null) spawned += tile
        }
        return Game2048State(
            board = board,
            tiles = spawned,
            ghostTiles = emptyList(),
            moveSeq = 1,
            nextTileId = nextId
        )
    }

    fun move(state: Game2048State, direction: GridDirection, random: Random = Random.Default): Game2048State {
        if (state.isGameOver) return state
        val result = IntArray(SIZE * SIZE)
        var gained = 0
        var nextId = state.nextTileId.coerceAtLeast(100)

        // Map current tiles by index, falling back cleanly if constructed directly from board in tests
        val existingByIndex = HashMap<Int, Tile2048>(16)
        state.tiles.forEach { t ->
            existingByIndex[t.row * SIZE + t.col] = t
        }

        val nextTiles = mutableListOf<Tile2048>()
        val ghosts = mutableListOf<Tile2048>()

        for (i in 0 until SIZE) {
            val lineTiles = mutableListOf<Tile2048>()
            for (j in 0 until SIZE) {
                val srcIndex = cellIndexForLine(i, j, direction)
                val v = state.board[srcIndex]
                if (v != 0) {
                    val srcRow = srcIndex / SIZE
                    val srcCol = srcIndex % SIZE
                    val existing = existingByIndex[srcIndex]
                    lineTiles += if (existing != null && existing.value == v) {
                        existing
                    } else {
                        Tile2048(id = nextId++, value = v, row = srcRow, col = srcCol)
                    }
                }
            }

            var writeIdx = 0
            var readIdx = 0
            while (readIdx < lineTiles.size) {
                val dstIndex = cellIndexForLine(i, writeIdx, direction)
                val dstRow = dstIndex / SIZE
                val dstCol = dstIndex % SIZE

                if (readIdx + 1 < lineTiles.size && lineTiles[readIdx].value == lineTiles[readIdx + 1].value) {
                    val first = lineTiles[readIdx]
                    val second = lineTiles[readIdx + 1]
                    val sum = first.value * 2
                    result[dstIndex] = sum
                    gained += sum

                    // Both source halves slide smoothly into the destination cell before the merged tile pops
                    ghosts += Tile2048(
                        id = first.id,
                        value = first.value,
                        row = dstRow,
                        col = dstCol,
                        fromRow = first.row,
                        fromCol = first.col
                    )
                    ghosts += Tile2048(
                        id = second.id,
                        value = second.value,
                        row = dstRow,
                        col = dstCol,
                        fromRow = second.row,
                        fromCol = second.col
                    )
                    nextTiles += Tile2048(
                        id = nextId++,
                        value = sum,
                        row = dstRow,
                        col = dstCol,
                        fromRow = dstRow,
                        fromCol = dstCol,
                        isNew = false,
                        isMerged = true
                    )
                    writeIdx += 1
                    readIdx += 2
                } else {
                    val tile = lineTiles[readIdx]
                    result[dstIndex] = tile.value
                    nextTiles += Tile2048(
                        id = tile.id,
                        value = tile.value,
                        row = dstRow,
                        col = dstCol,
                        fromRow = tile.row,
                        fromCol = tile.col,
                        isNew = false,
                        isMerged = false
                    )
                    writeIdx += 1
                    readIdx += 1
                }
            }
        }

        val nextBoardList = result.toList()
        if (nextBoardList == state.board) return state

        val (withSpawn, spawnedTile) = spawnTileWithMeta(nextBoardList, nextId++, random)
        if (spawnedTile != null) {
            nextTiles += spawnedTile
        }
        val newScore = state.score + gained
        return Game2048State(
            board = withSpawn,
            score = newScore,
            isGameOver = !canMove(withSpawn),
            hasWon = state.hasWon || withSpawn.any { it >= 2048 },
            previousBoard = state.board,
            previousScore = state.score,
            tiles = nextTiles,
            ghostTiles = ghosts,
            moveSeq = state.moveSeq + 1,
            nextTileId = nextId
        )
    }

    fun undo(state: Game2048State): Game2048State {
        val prev = state.previousBoard ?: return state
        return Game2048State(
            board = prev,
            score = state.previousScore,
            isGameOver = false,
            hasWon = state.hasWon,
            tiles = tilesFromBoard(prev, startId = state.nextTileId),
            ghostTiles = emptyList(),
            moveSeq = 0,
            nextTileId = state.nextTileId + 20
        )
    }

    private fun cellIndexForLine(line: Int, pos: Int, direction: GridDirection): Int = when (direction) {
        GridDirection.LEFT -> line * SIZE + pos
        GridDirection.RIGHT -> line * SIZE + (SIZE - 1 - pos)
        GridDirection.UP -> pos * SIZE + line
        GridDirection.DOWN -> (SIZE - 1 - pos) * SIZE + line
    }

    fun slideAndMergeLine(line: IntArray): Pair<IntArray, Int> {
        val nonZero = line.filter { it != 0 }
        val merged = IntArray(SIZE)
        var writeIdx = 0
        var readIdx = 0
        var scoreGain = 0

        while (readIdx < nonZero.size) {
            if (readIdx + 1 < nonZero.size && nonZero[readIdx] == nonZero[readIdx + 1]) {
                val sum = nonZero[readIdx] * 2
                merged[writeIdx++] = sum
                scoreGain += sum
                readIdx += 2
            } else {
                merged[writeIdx++] = nonZero[readIdx]
                readIdx += 1
            }
        }
        return merged to scoreGain
    }

    fun canMove(board: List<Int>): Boolean {
        if (board.any { it == 0 }) return true
        for (r in 0 until SIZE) {
            for (c in 0 until SIZE) {
                val v = board[r * SIZE + c]
                if (c + 1 < SIZE && board[r * SIZE + c + 1] == v) return true
                if (r + 1 < SIZE && board[(r + 1) * SIZE + c] == v) return true
            }
        }
        return false
    }

    private fun spawnTileWithMeta(board: List<Int>, id: Int, random: Random): Pair<List<Int>, Tile2048?> {
        val empties = board.indices.filter { board[it] == 0 }
        if (empties.isEmpty()) return board to null
        val chosen = empties[random.nextInt(empties.size)]
        val value = if (random.nextFloat() < 0.9f) 2 else 4
        val next = board.toMutableList()
        next[chosen] = value
        val r = chosen / SIZE
        val c = chosen % SIZE
        return next to Tile2048(id = id, value = value, row = r, col = c, isNew = true)
    }
}

// ---------------------------------------------------------------------------
// 2) Snake Engine
// ---------------------------------------------------------------------------

data class GridPoint(val x: Int, val y: Int)

data class SnakeGameState(
    val width: Int = 15,
    val height: Int = 15,
    val snake: List<GridPoint>,
    val direction: GridDirection = GridDirection.RIGHT,
    val pendingDirection: GridDirection = GridDirection.RIGHT,
    val food: GridPoint,
    val score: Int = 0,
    val isRunning: Boolean = false,
    val isGameOver: Boolean = false
)

object SnakeEngine {

    fun newGame(width: Int = 15, height: Int = 15, random: Random = Random.Default): SnakeGameState {
        val cy = height / 2
        val cx = width / 2
        val initialSnake = listOf(
            GridPoint(cx, cy),
            GridPoint(cx - 1, cy),
            GridPoint(cx - 2, cy)
        )
        return SnakeGameState(
            width = width,
            height = height,
            snake = initialSnake,
            direction = GridDirection.RIGHT,
            pendingDirection = GridDirection.RIGHT,
            food = spawnFood(width, height, initialSnake, random),
            score = 0,
            isRunning = false,
            isGameOver = false
        )
    }

    fun queueDirection(state: SnakeGameState, desired: GridDirection): SnakeGameState {
        if (state.isGameOver) return state
        if (desired.isOpposite(state.direction)) return state
        return state.copy(pendingDirection = desired, isRunning = true)
    }

    fun step(state: SnakeGameState, random: Random = Random.Default): SnakeGameState {
        if (state.isGameOver || !state.isRunning) return state
        val dir = if (state.pendingDirection.isOpposite(state.direction)) {
            state.direction
        } else {
            state.pendingDirection
        }
        val head = state.snake.first()
        val nextHead = when (dir) {
            GridDirection.UP -> GridPoint(head.x, head.y - 1)
            GridDirection.DOWN -> GridPoint(head.x, head.y + 1)
            GridDirection.LEFT -> GridPoint(head.x - 1, head.y)
            GridDirection.RIGHT -> GridPoint(head.x + 1, head.y)
        }

        if (nextHead.x !in 0 until state.width || nextHead.y !in 0 until state.height) {
            return state.copy(direction = dir, isRunning = false, isGameOver = true)
        }

        val ateFood = nextHead == state.food
        val bodyToCheck = if (ateFood) state.snake else state.snake.dropLast(1)
        if (nextHead in bodyToCheck) {
            return state.copy(direction = dir, isRunning = false, isGameOver = true)
        }

        val nextSnake = buildList(state.snake.size + if (ateFood) 1 else 0) {
            add(nextHead)
            addAll(if (ateFood) state.snake else state.snake.dropLast(1))
        }

        val nextFood = if (ateFood) {
            spawnFood(state.width, state.height, nextSnake, random)
        } else {
            state.food
        }
        val filledBoard = nextSnake.size >= state.width * state.height

        return state.copy(
            snake = nextSnake,
            direction = dir,
            pendingDirection = dir,
            food = nextFood,
            score = if (ateFood) state.score + 1 else state.score,
            isRunning = !filledBoard,
            isGameOver = filledBoard
        )
    }

    fun tickDelayMs(score: Int): Long = (165L - score * 3L).coerceAtLeast(85L)

    private fun spawnFood(
        width: Int,
        height: Int,
        occupied: List<GridPoint>,
        random: Random
    ): GridPoint {
        val occupiedSet = occupied.toHashSet()
        val free = buildList {
            for (y in 0 until height) {
                for (x in 0 until width) {
                    val p = GridPoint(x, y)
                    if (p !in occupiedSet) add(p)
                }
            }
        }
        if (free.isEmpty()) return GridPoint(0, 0)
        return free[random.nextInt(free.size)]
    }
}

// ---------------------------------------------------------------------------
// 3) Minesweeper Engine
// ---------------------------------------------------------------------------

data class MineCell(
    val isMine: Boolean = false,
    val isRevealed: Boolean = false,
    val isFlagged: Boolean = false,
    val adjacentMines: Int = 0
)

enum class MinesStatus {
    READY,
    PLAYING,
    WON,
    LOST
}

data class MinesweeperState(
    val rows: Int = 9,
    val cols: Int = 9,
    val mineCount: Int = 10,
    val cells: List<MineCell> = List(81) { MineCell() },
    val status: MinesStatus = MinesStatus.READY,
    val startedAtMillis: Long? = null,
    val elapsedSeconds: Int = 0
) {
    val flagsUsed: Int
        get() = cells.count { it.isFlagged }

    val remainingMines: Int
        get() = mineCount - flagsUsed
}

object MinesweeperEngine {

    fun newGame(rows: Int = 9, cols: Int = 9, mineCount: Int = 10): MinesweeperState =
        MinesweeperState(
            rows = rows,
            cols = cols,
            mineCount = mineCount,
            cells = List(rows * cols) { MineCell() },
            status = MinesStatus.READY
        )

    fun toggleFlag(state: MinesweeperState, index: Int): MinesweeperState {
        if (state.status == MinesStatus.WON || state.status == MinesStatus.LOST) return state
        val cell = state.cells.getOrNull(index) ?: return state
        if (cell.isRevealed) return state
        val updated = state.cells.toMutableList()
        updated[index] = cell.copy(isFlagged = !cell.isFlagged)
        return state.copy(cells = updated)
    }

    fun reveal(
        state: MinesweeperState,
        index: Int,
        nowMillis: Long = System.currentTimeMillis(),
        random: Random = Random.Default
    ): MinesweeperState {
        if (state.status == MinesStatus.WON || state.status == MinesStatus.LOST) return state
        if (index !in state.cells.indices) return state
        if (state.cells[index].isFlagged || state.cells[index].isRevealed) return state

        val initialized = if (state.status == MinesStatus.READY) {
            placeMinesSafe(state, safeIndex = index, nowMillis = nowMillis, random = random)
        } else {
            state
        }

        val cells = initialized.cells.toMutableList()
        if (cells[index].isMine) {
            // Reveal all mines on loss
            for (i in cells.indices) {
                if (cells[i].isMine) {
                    cells[i] = cells[i].copy(isRevealed = true)
                }
            }
            return initialized.copy(cells = cells, status = MinesStatus.LOST)
        }

        // BFS flood fill for 0-adjacent cells
        val queue = ArrayDeque<Int>()
        queue.add(index)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            val c = cells[cur]
            if (c.isRevealed || c.isFlagged || c.isMine) continue
            cells[cur] = c.copy(isRevealed = true)
            if (c.adjacentMines == 0) {
                for (n in neighbors(cur, initialized.rows, initialized.cols)) {
                    if (!cells[n].isRevealed && !cells[n].isMine && !cells[n].isFlagged) {
                        queue.add(n)
                    }
                }
            }
        }

        val won = cells.none { !it.isMine && !it.isRevealed }
        val finalCells = if (won) {
            cells.map { if (it.isMine) it.copy(isFlagged = true) else it }
        } else {
            cells
        }

        return initialized.copy(
            cells = finalCells,
            status = if (won) MinesStatus.WON else MinesStatus.PLAYING
        )
    }

    private fun placeMinesSafe(
        state: MinesweeperState,
        safeIndex: Int,
        nowMillis: Long,
        random: Random
    ): MinesweeperState {
        val excluded = neighbors(safeIndex, state.rows, state.cols).toMutableSet().apply {
            add(safeIndex)
        }
        val candidates = state.cells.indices.filter { it !in excluded }.toMutableList()
        val chosenMines = mutableSetOf<Int>()
        val targetMines = state.mineCount.coerceAtMost(candidates.size)
        repeat(targetMines) {
            val pick = candidates.removeAt(random.nextInt(candidates.size))
            chosenMines.add(pick)
        }
        val built = List(state.rows * state.cols) { idx ->
            val isMine = idx in chosenMines
            val adj = neighbors(idx, state.rows, state.cols).count { it in chosenMines }
            MineCell(
                isMine = isMine,
                isFlagged = state.cells[idx].isFlagged,
                adjacentMines = adj
            )
        }
        return state.copy(
            cells = built,
            status = MinesStatus.PLAYING,
            startedAtMillis = nowMillis,
            elapsedSeconds = 0
        )
    }

    private fun neighbors(index: Int, rows: Int, cols: Int): List<Int> {
        val r = index / cols
        val c = index % cols
        val out = ArrayList<Int>(8)
        for (dr in -1..1) {
            for (dc in -1..1) {
                if (dr == 0 && dc == 0) continue
                val nr = r + dr
                val nc = c + dc
                if (nr in 0 until rows && nc in 0 until cols) {
                    out.add(nr * cols + nc)
                }
            }
        }
        return out
    }
}

// ---------------------------------------------------------------------------
// 4) Tic-Tac-Toe Engine (Minimax AI + 2-player)
// ---------------------------------------------------------------------------

enum class TttMark {
    X,
    O
}

enum class TttMode {
    VS_AI,
    TWO_PLAYERS
}

data class TicTacToeState(
    val board: List<TttMark?> = List(9) { null },
    val currentTurn: TttMark = TttMark.X,
    val mode: TttMode = TttMode.VS_AI,
    val winner: TttMark? = null,
    val winningLine: List<Int> = emptyList(),
    val isDraw: Boolean = false,
    val xWins: Int = 0,
    val oWins: Int = 0,
    val draws: Int = 0
) {
    val isRoundOver: Boolean
        get() = winner != null || isDraw
}

object TicTacToeEngine {

    private val WIN_LINES = listOf(
        listOf(0, 1, 2),
        listOf(3, 4, 5),
        listOf(6, 7, 8),
        listOf(0, 3, 6),
        listOf(1, 4, 7),
        listOf(2, 5, 8),
        listOf(0, 4, 8),
        listOf(2, 4, 6)
    )

    fun resetRound(state: TicTacToeState, mode: TttMode = state.mode): TicTacToeState =
        state.copy(
            board = List(9) { null },
            currentTurn = TttMark.X,
            mode = mode,
            winner = null,
            winningLine = emptyList(),
            isDraw = false
        )

    fun switchMode(state: TicTacToeState, mode: TttMode): TicTacToeState =
        TicTacToeState(mode = mode)

    fun playMove(state: TicTacToeState, index: Int): TicTacToeState {
        if (state.isRoundOver || index !in 0..8 || state.board[index] != null) return state
        val afterPlayer = applyMark(state, index, state.currentTurn)
        if (afterPlayer.isRoundOver || afterPlayer.mode != TttMode.VS_AI) {
            return afterPlayer
        }
        val aiMove = bestAiMove(afterPlayer.board, aiMark = TttMark.O) ?: return afterPlayer
        return applyMark(afterPlayer, aiMove, TttMark.O)
    }

    fun bestAiMove(board: List<TttMark?>, aiMark: TttMark = TttMark.O): Int? {
        val empties = board.indices.filter { board[it] == null }
        if (empties.isEmpty()) return null
        // Opening optimization: take center if free
        if (empties.size == 8 && board[4] == null) return 4

        val humanMark = if (aiMark == TttMark.O) TttMark.X else TttMark.O
        var bestScore = Int.MIN_VALUE
        var bestIdx = empties.first()
        val mutable = board.toMutableList()
        for (idx in empties) {
            mutable[idx] = aiMark
            val score = minimax(mutable, depth = 0, isMaximizing = false, aiMark = aiMark, humanMark = humanMark)
            mutable[idx] = null
            if (score > bestScore) {
                bestScore = score
                bestIdx = idx
            }
        }
        return bestIdx
    }

    private fun minimax(
        board: MutableList<TttMark?>,
        depth: Int,
        isMaximizing: Boolean,
        aiMark: TttMark,
        humanMark: TttMark
    ): Int {
        val (win, _) = checkWin(board)
        if (win == aiMark) return 10 - depth
        if (win == humanMark) return depth - 10
        if (board.none { it == null }) return 0

        if (isMaximizing) {
            var best = Int.MIN_VALUE
            for (i in 0..8) {
                if (board[i] == null) {
                    board[i] = aiMark
                    best = maxOf(best, minimax(board, depth + 1, false, aiMark, humanMark))
                    board[i] = null
                }
            }
            return best
        } else {
            var best = Int.MAX_VALUE
            for (i in 0..8) {
                if (board[i] == null) {
                    board[i] = humanMark
                    best = minOf(best, minimax(board, depth + 1, true, aiMark, humanMark))
                    board[i] = null
                }
            }
            return best
        }
    }

    private fun applyMark(state: TicTacToeState, index: Int, mark: TttMark): TicTacToeState {
        val nextBoard = state.board.toMutableList().apply { this[index] = mark }
        val (win, line) = checkWin(nextBoard)
        val draw = win == null && nextBoard.none { it == null }
        return state.copy(
            board = nextBoard,
            currentTurn = if (mark == TttMark.X) TttMark.O else TttMark.X,
            winner = win,
            winningLine = line,
            isDraw = draw,
            xWins = state.xWins + if (win == TttMark.X) 1 else 0,
            oWins = state.oWins + if (win == TttMark.O) 1 else 0,
            draws = state.draws + if (draw) 1 else 0
        )
    }

    fun checkWin(board: List<TttMark?>): Pair<TttMark?, List<Int>> {
        for (line in WIN_LINES) {
            val a = board[line[0]] ?: continue
            if (a == board[line[1]] && a == board[line[2]]) {
                return a to line
            }
        }
        return null to emptyList()
    }
}
