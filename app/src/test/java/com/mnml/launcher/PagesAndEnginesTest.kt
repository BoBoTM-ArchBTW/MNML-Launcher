package com.mnml.launcher

import com.mnml.launcher.data.pages.CalculatorEngine
import com.mnml.launcher.data.pages.ConverterCategory
import com.mnml.launcher.data.pages.Game2048Engine
import com.mnml.launcher.data.pages.Game2048State
import com.mnml.launcher.data.pages.GridDirection
import com.mnml.launcher.data.pages.GridPoint
import com.mnml.launcher.data.pages.HabitItem
import com.mnml.launcher.data.pages.HabitsLogic
import com.mnml.launcher.data.pages.LauncherPage
import com.mnml.launcher.data.pages.MinesStatus
import com.mnml.launcher.data.pages.MinesweeperEngine
import com.mnml.launcher.data.pages.PagerLoopMath
import com.mnml.launcher.data.pages.SnakeEngine
import com.mnml.launcher.data.pages.SnakeGameState
import com.mnml.launcher.data.pages.TicTacToeEngine
import com.mnml.launcher.data.pages.TicTacToeState
import com.mnml.launcher.data.pages.TttMark
import com.mnml.launcher.data.pages.TttMode
import com.mnml.launcher.data.pages.UnitConverterEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.random.Random

class PagesAndEnginesTest {

    // --- LauncherPage & PagerLoopMath ---

    @Test
    fun launcherPageCodecAlwaysPreservesHomeAndOrder() {
        assertEquals(LauncherPage.DEFAULT_PAGES, LauncherPage.decodeList(null))
        assertEquals(LauncherPage.DEFAULT_PAGES, LauncherPage.decodeList(""))

        val custom = listOf(
            LauncherPage.CALCULATOR,
            LauncherPage.HOME,
            LauncherPage.GAMES,
            LauncherPage.COMPASS
        )
        val encoded = LauncherPage.encodeList(custom)
        assertEquals(custom, LauncherPage.decodeList(encoded))

        // If HOME is missing in raw data, decoder injects HOME automatically
        val missingHome = LauncherPage.decodeList("notes,calculator")
        assertTrue(LauncherPage.HOME in missingHome)
    }

    @Test
    fun pagerLoopMathWrapsAndFindsShortestPath() {
        val pages = listOf(LauncherPage.WIDGETS, LauncherPage.HOME, LauncherPage.NOTES, LauncherPage.CALCULATOR)
        val initIdx = PagerLoopMath.initialVirtualIndex(pages, loopRequested = true)
        assertEquals(LauncherPage.HOME, PagerLoopMath.actualPage(initIdx, pages))

        // Swiping past CALCULATOR wraps back to WIDGETS
        assertEquals(LauncherPage.WIDGETS, PagerLoopMath.actualPage(initIdx + 3, pages))
        assertEquals(LauncherPage.CALCULATOR, PagerLoopMath.actualPage(initIdx - 2, pages))

        // Shortest path from CALCULATOR (index 3) to WIDGETS (index 0) is +1 step forward in loop mode
        val calcVirtual = initIdx + 2
        val nearestWidgets = PagerLoopMath.nearestVirtualIndexFor(calcVirtual, pages, LauncherPage.WIDGETS, true)
        assertEquals(calcVirtual + 1, nearestWidgets)

        // Finite mode returns exact index
        assertEquals(
            1,
            PagerLoopMath.nearestVirtualIndexFor(3, pages, LauncherPage.HOME, loopRequested = false)
        )
    }

    // --- CalculatorEngine ---

    @Test
    fun calculatorEvaluatesPrecedenceParensPercentAndDivisionByZero() {
        assertEquals("14", CalculatorEngine.evaluateFormatted("2+3×4"))
        assertEquals("20", CalculatorEngine.evaluateFormatted("(2+3)×4"))
        assertEquals("12", CalculatorEngine.evaluateFormatted("2(3+3)"))
        assertEquals("0.5", CalculatorEngine.evaluateFormatted("50%"))
        assertEquals("15", CalculatorEngine.evaluateFormatted("30÷2"))
        assertEquals("-7", CalculatorEngine.evaluateFormatted("-3-4"))
        assertNull(CalculatorEngine.evaluateFormatted("10÷0"))
    }

    // --- UnitConverterEngine ---

    @Test
    fun unitConverterHandlesAllCategoriesAccurately() {
        val lengthUnits = UnitConverterEngine.unitsFor(ConverterCategory.LENGTH)
        val km = lengthUnits.first { it.id == "km" }
        val m = lengthUnits.first { it.id == "m" }
        assertEquals("1500", UnitConverterEngine.formatResult(UnitConverterEngine.convert(1.5, km, m)))

        val tempUnits = UnitConverterEngine.unitsFor(ConverterCategory.TEMPERATURE)
        val c = tempUnits.first { it.id == "c" }
        val f = tempUnits.first { it.id == "f" }
        val k = tempUnits.first { it.id == "k" }
        assertEquals("212", UnitConverterEngine.formatResult(UnitConverterEngine.convert(100.0, c, f)))
        assertEquals("0", UnitConverterEngine.formatResult(UnitConverterEngine.convert(32.0, f, c)))
        assertEquals("273.15", UnitConverterEngine.formatResult(UnitConverterEngine.convert(0.0, c, k)))

        val massUnits = UnitConverterEngine.unitsFor(ConverterCategory.MASS)
        val kg = massUnits.first { it.id == "kg" }
        val g = massUnits.first { it.id == "g" }
        assertEquals("2500", UnitConverterEngine.formatResult(UnitConverterEngine.convert(2.5, kg, g)))
    }

    // --- MiniGamesEngine ---

    @Test
    fun game2048MergesLineAndTracksScoreAndUndo() {
        val (merged, points) = Game2048Engine.slideAndMergeLine(intArrayOf(2, 2, 4, 4))
        assertEquals(listOf(4, 8, 0, 0), merged.toList())
        assertEquals(12, points)

        val initial = Game2048State(
            board = listOf(
                2, 2, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0
            )
        )
        val moved = Game2048Engine.move(initial, GridDirection.LEFT, Random(42))
        assertEquals(4, moved.board[0])
        assertEquals(4, moved.score)
        assertEquals(1, moved.moveSeq)
        assertEquals(2, moved.ghostTiles.size)
        assertTrue(moved.tiles.any { it.isMerged && it.value == 4 && it.row == 0 && it.col == 0 })
        assertTrue(moved.tiles.any { it.isNew })
        val undone = Game2048Engine.undo(moved)
        assertEquals(initial.board, undone.board)
        assertEquals(0, undone.score)
        assertTrue(undone.ghostTiles.isEmpty())
    }

    @Test
    fun snakeEatsFoodAndDetectsWallCollision() {
        val state = SnakeGameState(
            width = 6,
            height = 6,
            snake = listOf(GridPoint(2, 2), GridPoint(1, 2), GridPoint(0, 2)),
            direction = GridDirection.RIGHT,
            pendingDirection = GridDirection.RIGHT,
            food = GridPoint(3, 2),
            isRunning = true
        )
        val afterEat = SnakeEngine.step(state, Random(7))
        assertEquals(1, afterEat.score)
        assertEquals(4, afterEat.snake.size)
        assertFalse(afterEat.isGameOver)

        val edgeState = state.copy(
            snake = listOf(GridPoint(5, 2), GridPoint(4, 2)),
            food = GridPoint(0, 0)
        )
        val crashed = SnakeEngine.step(edgeState, Random(7))
        assertTrue(crashed.isGameOver)
    }

    @Test
    fun minesweeperFirstClickIsAlwaysSafeAndFlagWorks() {
        val fresh = MinesweeperEngine.newGame(rows = 9, cols = 9, mineCount = 10)
        val flagged = MinesweeperEngine.toggleFlag(fresh, 0)
        assertTrue(flagged.cells[0].isFlagged)
        assertEquals(9, flagged.remainingMines)

        val revealed = MinesweeperEngine.reveal(fresh, index = 40, nowMillis = 1000L, random = Random(99))
        assertFalse(revealed.cells[40].isMine)
        assertTrue(revealed.cells[40].isRevealed)
        assertEquals(MinesStatus.PLAYING, revealed.status)
    }

    @Test
    fun ticTacToeAiBlocksWinningThreatAndDetectsWins() {
        // Human X threatens top row (0, 1) -> AI O must play index 2
        val board = listOf(
            TttMark.X, TttMark.X, null,
            null, TttMark.O, null,
            null, null, null
        )
        assertEquals(2, TicTacToeEngine.bestAiMove(board, aiMark = TttMark.O))

        var twoPlayer = TicTacToeState(mode = TttMode.TWO_PLAYERS)
        twoPlayer = TicTacToeEngine.playMove(twoPlayer, 0) // X
        twoPlayer = TicTacToeEngine.playMove(twoPlayer, 3) // O
        twoPlayer = TicTacToeEngine.playMove(twoPlayer, 1) // X
        twoPlayer = TicTacToeEngine.playMove(twoPlayer, 4) // O
        twoPlayer = TicTacToeEngine.playMove(twoPlayer, 2) // X wins!
        assertEquals(TttMark.X, twoPlayer.winner)
        assertEquals(listOf(0, 1, 2), twoPlayer.winningLine)
    }

    // --- HabitsLogic ---

    @Test
    fun habitsStreakAndJsonCodecRoundTrip() {
        val today = LocalDate.of(2026, 12, 2)
        val habit = HabitItem(
            id = "h1",
            title = "Water",
            completedDays = setOf("2026-11-30", "2026-12-01", "2026-12-02"),
            createdAt = 123L
        )
        assertEquals(3, HabitsLogic.calculateStreak(habit.completedDays, today))

        // Still keeps streak of 2 if today isn't checked yet
        val yesterdayOnly = HabitsLogic.toggleDate(habit, "2026-12-02")
        assertEquals(2, HabitsLogic.calculateStreak(yesterdayOnly.completedDays, today))

        val encoded = HabitsLogic.encodeHabits(listOf(habit))
        val decoded = HabitsLogic.decodeHabits(encoded)
        assertNotNull(decoded.firstOrNull())
        assertEquals(habit, decoded.first())
    }
}
