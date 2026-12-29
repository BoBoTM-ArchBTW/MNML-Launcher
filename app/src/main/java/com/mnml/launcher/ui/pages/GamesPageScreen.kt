package com.mnml.launcher.ui.pages

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.mnml.launcher.data.pages.Game2048Engine
import com.mnml.launcher.data.pages.GameBestScores
import com.mnml.launcher.data.pages.GridDirection
import com.mnml.launcher.data.pages.MinesStatus
import com.mnml.launcher.data.pages.MinesweeperEngine
import com.mnml.launcher.data.pages.MiniGameType
import com.mnml.launcher.data.pages.SnakeEngine
import com.mnml.launcher.data.pages.TicTacToeEngine
import com.mnml.launcher.data.pages.TicTacToeState
import com.mnml.launcher.data.pages.TttMark
import com.mnml.launcher.data.pages.TttMode
import com.mnml.launcher.ui.theme.LocalStrings
import com.mnml.launcher.ui.theme.MnmlColors
import com.mnml.launcher.ui.theme.WallpaperTextShadow
import com.mnml.launcher.ui.theme.rememberMnmlWindowLayout
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * Shared in-memory session state across embedded pager mode and Fullscreen Focus Mode,
 * so locking/unlocking fullscreen never resets your active game board.
 */
@Stable
class MiniGamesSessionState {
    var selectedGame by mutableStateOf(MiniGameType.GAME_2048)
    var game2048 by mutableStateOf(Game2048Engine.newGame())
    var snake by mutableStateOf(SnakeEngine.newGame())
    var mines by mutableStateOf(MinesweeperEngine.newGame())
    var minesFlagMode by mutableStateOf(false)
    var ttt by mutableStateOf(TicTacToeState())
}

@Composable
fun GamesPageScreen(
    session: MiniGamesSessionState,
    bestScores: GameBestScores,
    isActivePage: Boolean,
    isFullscreenFocus: Boolean,
    onToggleFullscreenFocus: () -> Unit,
    onRecord2048Score: (Int) -> Unit,
    onRecordSnakeScore: (Int) -> Unit,
    onRecordMinesWinTime: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val isCz = LocalStrings.current.isCzech
    val layout = rememberMnmlWindowLayout()
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Pause Snake automatically if user swipes away from Games page
    LaunchedEffect(isActivePage, isFullscreenFocus) {
        if (!isActivePage && !isFullscreenFocus && session.snake.isRunning) {
            session.snake = session.snake.copy(isRunning = false)
        }
    }

    // Snake foreground game loop
    LaunchedEffect(
        lifecycleOwner,
        isActivePage,
        isFullscreenFocus,
        session.selectedGame,
        session.snake.isRunning,
        session.snake.isGameOver
    ) {
        val visible = isActivePage || isFullscreenFocus
        if (!visible || session.selectedGame != MiniGameType.SNAKE || !session.snake.isRunning || session.snake.isGameOver) {
            return@LaunchedEffect
        }
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (session.snake.isRunning && !session.snake.isGameOver) {
                delay(SnakeEngine.tickDelayMs(session.snake.score))
                val prevScore = session.snake.score
                val next = SnakeEngine.step(session.snake)
                session.snake = next
                if (next.score > prevScore) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onRecordSnakeScore(next.score)
                } else if (next.isGameOver) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onRecordSnakeScore(next.score)
                }
            }
        }
    }

    // Minesweeper elapsed timer
    LaunchedEffect(
        lifecycleOwner,
        isActivePage,
        isFullscreenFocus,
        session.selectedGame,
        session.mines.status
    ) {
        val visible = isActivePage || isFullscreenFocus
        if (!visible || session.selectedGame != MiniGameType.MINESWEEPER || session.mines.status != MinesStatus.PLAYING) {
            return@LaunchedEffect
        }
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (session.mines.status == MinesStatus.PLAYING) {
                val started = session.mines.startedAtMillis ?: System.currentTimeMillis()
                val sec = ((System.currentTimeMillis() - started) / 1000L).toInt().coerceAtLeast(0)
                if (sec != session.mines.elapsedSeconds) {
                    session.mines = session.mines.copy(elapsedSeconds = sec)
                }
                delay(500L)
            }
        }
    }

    val containerBg = if (isFullscreenFocus) MnmlColors.OledBlack else Color.Transparent

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(containerBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = if (layout.isExpandedLandscape) 980.dp else 560.dp)
                .fillMaxSize()
                .padding(horizontal = if (layout.isExpandedLandscape) 24.dp else 18.dp)
                .padding(bottom = 12.dp)
        ) {
            // Centered header matching Widgets & Notes with Focus Lock pill pinned to the end
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp, bottom = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isCz) "Mini hry" else "Mini Games",
                    color = MnmlColors.PureWhite,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isFullscreenFocus) MnmlColors.PureWhite else MnmlColors.FrostedCardStrong)
                        .border(
                            0.85.dp,
                            if (isFullscreenFocus) Color.Transparent else Color(0x40FFFFFF),
                            RoundedCornerShape(12.dp)
                        )
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggleFullscreenFocus()
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isFullscreenFocus) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = if (isCz) "Fokus režim" else "Focus Lock",
                            tint = if (isFullscreenFocus) MnmlColors.OnLight else MnmlColors.PureWhite,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isFullscreenFocus) {
                                if (isCz) "Zamčeno" else "Locked"
                            } else {
                                if (isCz) "Fokus" else "Focus"
                            },
                            color = if (isFullscreenFocus) MnmlColors.OnLight else MnmlColors.PureWhite,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            Text(
                text = if (isFullscreenFocus) {
                    if (isCz) "Zamčený fullscreen fokus · gesta jen pro hru" else "Fullscreen focus locked · swipes stay in game"
                } else {
                    if (isCz) "Klepni na Fokus pro fullscreen bez přepnutí stránky" else "Tap Focus for fullscreen without accidental swipes"
                },
                color = MnmlColors.MutedWhite,
                fontSize = 11.5.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
            )

            // Top game switcher bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                MiniGameType.entries.forEach { game ->
                    val selected = session.selectedGame == game
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) MnmlColors.PureWhite else MnmlColors.FrostedCardStrong)
                            .border(
                                0.75.dp,
                                if (selected) Color.Transparent else MnmlColors.SubtleBorder,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (session.selectedGame == MiniGameType.SNAKE && game != MiniGameType.SNAKE) {
                                    session.snake = session.snake.copy(isRunning = false)
                                }
                                session.selectedGame = game
                            }
                            .padding(horizontal = 13.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = game.label(isCz),
                            color = if (selected) MnmlColors.OnLight else MnmlColors.SoftWhite,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Active game content
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when (session.selectedGame) {
                    MiniGameType.GAME_2048 -> Game2048View(
                        session = session,
                        bestScore = bestScores.best2048,
                        isCzech = isCz,
                        isFullscreenFocus = isFullscreenFocus,
                        isExpandedLandscape = layout.isExpandedLandscape,
                        onRecordScore = onRecord2048Score
                    )
                    MiniGameType.SNAKE -> SnakeGameView(
                        session = session,
                        bestScore = bestScores.bestSnake,
                        isCzech = isCz,
                        isFullscreenFocus = isFullscreenFocus,
                        isExpandedLandscape = layout.isExpandedLandscape
                    )
                    MiniGameType.MINESWEEPER -> MinesweeperView(
                        session = session,
                        bestSeconds = bestScores.bestMinesSeconds,
                        isCzech = isCz,
                        isExpandedLandscape = layout.isExpandedLandscape,
                        onWinTime = onRecordMinesWinTime
                    )
                    MiniGameType.TIC_TAC_TOE -> TicTacToeView(
                        session = session,
                        isCzech = isCz,
                        isExpandedLandscape = layout.isExpandedLandscape
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 1) 2048 View
// ---------------------------------------------------------------------------

@Composable
private fun Game2048View(
    session: MiniGamesSessionState,
    bestScore: Int,
    isCzech: Boolean,
    isFullscreenFocus: Boolean,
    isExpandedLandscape: Boolean,
    onRecordScore: (Int) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val state = session.game2048
    val displayBest = maxOf(bestScore, state.score)

    // Single snappy 0 -> 1 timeline per move (0..0.65 slide, 0.55..1.0 merge pop & spawn)
    val animProgress = remember { Animatable(1f) }
    LaunchedEffect(state.moveSeq) {
        if (state.moveSeq == 0) {
            animProgress.snapTo(1f)
        } else {
            animProgress.snapTo(0f)
            animProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 165, easing = LinearEasing)
            )
        }
    }

    fun doMove(dir: GridDirection) {
        val next = Game2048Engine.move(session.game2048, dir)
        if (next != session.game2048) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            session.game2048 = next
            if (next.score > bestScore) {
                onRecordScore(next.score)
            }
        }
    }

    @Composable
    fun ScoreAndActionsBar() {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ScoreBadge(
                label = if (isCzech) "SKÓRE" else "SCORE",
                value = state.score.toString(),
                modifier = Modifier.weight(1f)
            )
            ScoreBadge(
                label = if (isCzech) "REKORD" else "BEST",
                value = displayBest.toString(),
                modifier = Modifier.weight(1f)
            )
            SmallIconAction(
                icon = Icons.AutoMirrored.Rounded.Undo,
                enabled = state.previousBoard != null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    session.game2048 = Game2048Engine.undo(session.game2048)
                }
            )
            SmallIconAction(
                icon = Icons.Rounded.Refresh,
                enabled = true,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    session.game2048 = Game2048Engine.newGame()
                }
            )
        }
    }

    @Composable
    fun Board2048(boardModifier: Modifier) {
        var dragX = 0f
        var dragY = 0f
        var consumedSwipe = false

        Box(
            modifier = boardModifier
                .clip(RoundedCornerShape(20.dp))
                .background(MnmlColors.FrostedCardStrong)
                .border(0.85.dp, MnmlColors.SubtleBorder, RoundedCornerShape(20.dp))
                .then(
                    if (isFullscreenFocus) {
                        Modifier.pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = {
                                    dragX = 0f
                                    dragY = 0f
                                    consumedSwipe = false
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    if (consumedSwipe) return@detectDragGestures
                                    dragX += dragAmount.x
                                    dragY += dragAmount.y
                                    val threshold = 42f
                                    if (abs(dragX) > threshold || abs(dragY) > threshold) {
                                        consumedSwipe = true
                                        val dir = if (abs(dragX) > abs(dragY)) {
                                            if (dragX > 0) GridDirection.RIGHT else GridDirection.LEFT
                                        } else {
                                            if (dragY > 0) GridDirection.DOWN else GridDirection.UP
                                        }
                                        doMove(dir)
                                    }
                                }
                            )
                        }
                    } else {
                        Modifier
                    }
                )
                .padding(10.dp)
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val gapDp = 8.dp
                val cellSizeDp = (maxWidth - gapDp * 3) / 4f
                val density = LocalDensity.current
                val cellPx = with(density) { cellSizeDp.toPx() }
                val gapPx = with(density) { gapDp.toPx() }
                val stepPx = cellPx + gapPx

                // Static empty 4x4 background slots
                for (r in 0 until 4) {
                    for (c in 0 until 4) {
                        Box(
                            modifier = Modifier
                                .offset { IntOffset((c * stepPx).roundToInt(), (r * stepPx).roundToInt()) }
                                .size(cellSizeDp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x16FFFFFF))
                                .border(0.5.dp, Color(0x1EFFFFFF), RoundedCornerShape(12.dp))
                        )
                    }
                }

                val p = animProgress.value
                val slideT = FastOutSlowInEasing.transform((p / 0.65f).coerceIn(0f, 1f))

                // Sliding halves of merging tiles (visible until merge pops)
                if (p < 0.68f && state.ghostTiles.isNotEmpty()) {
                    state.ghostTiles.forEach { ghost ->
                        val curX = (ghost.fromCol + (ghost.col - ghost.fromCol) * slideT) * stepPx
                        val curY = (ghost.fromRow + (ghost.row - ghost.fromRow) * slideT) * stepPx
                        Tile2048Box(
                            value = ghost.value,
                            cellSizeDp = cellSizeDp,
                            offsetX = curX.roundToInt(),
                            offsetY = curY.roundToInt(),
                            scale = 1f,
                            alpha = 1f
                        )
                    }
                }

                // Active tiles (sliding, merging with crisp pop, and newly spawned)
                state.tiles.forEach { tile ->
                    val curX = (tile.fromCol + (tile.col - tile.fromCol) * slideT) * stepPx
                    val curY = (tile.fromRow + (tile.row - tile.fromRow) * slideT) * stepPx

                    val scale: Float
                    val alpha: Float
                    when {
                        tile.isMerged -> {
                            if (p < 0.55f) {
                                scale = 0f
                                alpha = 0f
                            } else {
                                val popT = ((p - 0.55f) / 0.45f).coerceIn(0f, 1f)
                                scale = if (popT < 0.5f) {
                                    0.84f + (1.13f - 0.84f) * (popT * 2f)
                                } else {
                                    1.13f - (1.13f - 1.0f) * ((popT - 0.5f) * 2f)
                                }
                                alpha = 1f
                            }
                        }
                        tile.isNew -> {
                            if (p < 0.42f) {
                                scale = 0f
                                alpha = 0f
                            } else {
                                val spawnT = FastOutSlowInEasing.transform(((p - 0.42f) / 0.58f).coerceIn(0f, 1f))
                                scale = 0.25f + 0.75f * spawnT
                                alpha = spawnT
                            }
                        }
                        else -> {
                            scale = 1f
                            alpha = 1f
                        }
                    }

                    if (alpha > 0.01f) {
                        Tile2048Box(
                            value = tile.value,
                            cellSizeDp = cellSizeDp,
                            offsetX = curX.roundToInt(),
                            offsetY = curY.roundToInt(),
                            scale = scale,
                            alpha = alpha
                        )
                    }
                }
            }

            if (state.isGameOver) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black.copy(alpha = 0.78f))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            session.game2048 = Game2048Engine.newGame()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (isCzech) "Konec hry" else "Game Over",
                            color = MnmlColors.PureWhite,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (isCzech) "Klepni pro novou hru" else "Tap to play again",
                            color = MnmlColors.MutedWhite,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }

    if (isExpandedLandscape) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                val side = minOf(maxWidth, maxHeight)
                Board2048(Modifier.size(side))
            }

            Column(
                modifier = Modifier
                    .weight(0.85f)
                    .widthIn(max = 360.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                ScoreAndActionsBar()
                if (!isFullscreenFocus) {
                    CompactDPad(onDirection = ::doMove)
                } else {
                    Text(
                        text = if (isCzech) "Přejížděj prstem po desce pro posun dlaždic" else "Swipe anywhere on the board to slide tiles",
                        color = MnmlColors.MutedWhite,
                        fontSize = 12.5.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ScoreAndActionsBar()
            Spacer(modifier = Modifier.height(12.dp))
            Board2048(
                Modifier
                    .weight(1f, fill = false)
                    .aspectRatio(1f)
            )
            Spacer(modifier = Modifier.height(14.dp))
            if (!isFullscreenFocus) {
                CompactDPad(onDirection = ::doMove)
            } else {
                Text(
                    text = if (isCzech) "Přejížděj prstem po desce pro posun dlaždic" else "Swipe anywhere on the board to slide tiles",
                    color = MnmlColors.MutedWhite,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun Tile2048Box(
    value: Int,
    cellSizeDp: androidx.compose.ui.unit.Dp,
    offsetX: Int,
    offsetY: Int,
    scale: Float,
    alpha: Float
) {
    val (bg, fg) = tile2048Colors(value)
    Box(
        modifier = Modifier
            .offset { IntOffset(offsetX, offsetY) }
            .size(cellSizeDp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            }
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(
                if (value >= 128) 1.dp else 0.5.dp,
                if (value >= 128) Color.White else Color(0x1EFFFFFF),
                RoundedCornerShape(12.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = value.toString(),
            color = fg,
            fontSize = when {
                value >= 1024 -> 20.sp
                value >= 128 -> 24.sp
                else -> 28.sp
            },
            fontWeight = FontWeight.Bold,
            style = androidx.compose.material3.LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
        )
    }
}

private fun tile2048Colors(value: Int): Pair<Color, Color> = when (value) {
    0 -> Color(0x16FFFFFF) to Color.Transparent
    2 -> Color(0xFF1C1C20) to MnmlColors.SoftWhite
    4 -> Color(0xFF28282E) to MnmlColors.PureWhite
    8 -> Color(0xFF3A3A42) to MnmlColors.PureWhite
    16 -> Color(0xFF52525C) to MnmlColors.PureWhite
    32 -> Color(0xFF71717A) to MnmlColors.PureWhite
    64 -> Color(0xFFA1A1AA) to MnmlColors.OnLight
    128 -> Color(0xFFD4D4D8) to MnmlColors.OnLight
    256 -> Color(0xFFE4E4E7) to MnmlColors.OnLight
    512 -> Color(0xFFF4F4F5) to MnmlColors.OnLight
    else -> MnmlColors.PureWhite to MnmlColors.OnLight
}

// ---------------------------------------------------------------------------
// 2) Snake View
// ---------------------------------------------------------------------------

@Composable
private fun SnakeGameView(
    session: MiniGamesSessionState,
    bestScore: Int,
    isCzech: Boolean,
    isFullscreenFocus: Boolean,
    isExpandedLandscape: Boolean
) {
    val haptic = LocalHapticFeedback.current
    val state = session.snake
    val displayBest = maxOf(bestScore, state.score)

    fun steer(dir: GridDirection) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        session.snake = SnakeEngine.queueDirection(session.snake, dir)
    }

    @Composable
    fun ScoreAndActionsBar() {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ScoreBadge(
                label = if (isCzech) "SKÓRE" else "SCORE",
                value = state.score.toString(),
                modifier = Modifier.weight(1f)
            )
            ScoreBadge(
                label = if (isCzech) "REKORD" else "BEST",
                value = displayBest.toString(),
                modifier = Modifier.weight(1f)
            )
            SmallIconAction(
                icon = if (state.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                enabled = !state.isGameOver,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    session.snake = state.copy(isRunning = !state.isRunning)
                }
            )
            SmallIconAction(
                icon = Icons.Rounded.Refresh,
                enabled = true,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    session.snake = SnakeEngine.newGame()
                }
            )
        }
    }

    @Composable
    fun SnakeBoard(boardModifier: Modifier) {
        var dragX = 0f
        var dragY = 0f

        Box(
            modifier = boardModifier
                .clip(RoundedCornerShape(18.dp))
                .background(MnmlColors.FrostedCardStrong)
                .border(0.85.dp, MnmlColors.SubtleBorder, RoundedCornerShape(18.dp))
                .then(
                    if (isFullscreenFocus) {
                        Modifier.pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = {
                                    dragX = 0f
                                    dragY = 0f
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragX += dragAmount.x
                                    dragY += dragAmount.y
                                    val threshold = 34f
                                    if (abs(dragX) > threshold || abs(dragY) > threshold) {
                                        val dir = if (abs(dragX) > abs(dragY)) {
                                            if (dragX > 0) GridDirection.RIGHT else GridDirection.LEFT
                                        } else {
                                            if (dragY > 0) GridDirection.DOWN else GridDirection.UP
                                        }
                                        dragX = 0f
                                        dragY = 0f
                                        steer(dir)
                                    }
                                }
                            )
                        }
                    } else {
                        Modifier
                    }
                )
                .padding(8.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cellW = size.width / state.width
                val cellH = size.height / state.height
                val pad = 1.5.dp.toPx()

                // Subtle grid dots
                for (y in 0 until state.height) {
                    for (x in 0 until state.width) {
                        drawCircle(
                            color = Color(0x14FFFFFF),
                            radius = 1.dp.toPx(),
                            center = Offset(x * cellW + cellW / 2f, y * cellH + cellH / 2f)
                        )
                    }
                }

                // Food (crisp white ring + core)
                val fx = state.food.x * cellW + cellW / 2f
                val fy = state.food.y * cellH + cellH / 2f
                drawCircle(
                    color = Color.White,
                    radius = (minOf(cellW, cellH) * 0.34f),
                    center = Offset(fx, fy)
                )

                // Snake segments
                state.snake.forEachIndexed { idx, pt ->
                    val alpha = if (idx == 0) 1f else (0.85f - idx * 0.015f).coerceAtLeast(0.45f)
                    drawRoundRect(
                        color = Color.White.copy(alpha = alpha),
                        topLeft = Offset(pt.x * cellW + pad, pt.y * cellH + pad),
                        size = Size((cellW - pad * 2).coerceAtLeast(2f), (cellH - pad * 2).coerceAtLeast(2f)),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
            }

            if (state.isGameOver || (!state.isRunning && state.score == 0)) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            session.snake = if (state.isGameOver) {
                                SnakeEngine.newGame().copy(isRunning = true)
                            } else {
                                state.copy(isRunning = true)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (state.isGameOver) {
                                if (isCzech) "Konec hry · ${state.score}" else "Game Over · ${state.score}"
                            } else {
                                if (isCzech) "Klepni pro start" else "Tap to start"
                            },
                            color = MnmlColors.PureWhite,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isFullscreenFocus) {
                                if (isCzech) "Ovládání gesty i šipkami" else "Swipe or use arrows"
                            } else {
                                if (isCzech) "Ovládej šipkami · nebo zapni Fokus pro gesta" else "Use arrows · or tap Focus for swipes"
                            },
                            color = MnmlColors.MutedWhite,
                            fontSize = 11.5.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }

    if (isExpandedLandscape) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                val side = minOf(maxWidth, maxHeight)
                SnakeBoard(Modifier.size(side))
            }

            Column(
                modifier = Modifier
                    .weight(0.85f)
                    .widthIn(max = 360.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                ScoreAndActionsBar()
                CompactDPad(onDirection = ::steer)
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ScoreAndActionsBar()
            Spacer(modifier = Modifier.height(12.dp))
            SnakeBoard(
                Modifier
                    .weight(1f, fill = false)
                    .aspectRatio(1f)
            )
            Spacer(modifier = Modifier.height(10.dp))
            CompactDPad(onDirection = ::steer)
        }
    }
}

// ---------------------------------------------------------------------------
// 3) Minesweeper View
// ---------------------------------------------------------------------------

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MinesweeperView(
    session: MiniGamesSessionState,
    bestSeconds: Int?,
    isCzech: Boolean,
    isExpandedLandscape: Boolean,
    onWinTime: (Int) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val state = session.mines
    val flagMode = session.minesFlagMode

    fun handleCellTap(index: Int) {
        if (flagMode) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            session.mines = MinesweeperEngine.toggleFlag(session.mines, index)
        } else {
            val prevStatus = session.mines.status
            val next = MinesweeperEngine.reveal(session.mines, index)
            session.mines = next
            if (next.status == MinesStatus.LOST) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            } else {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            if (prevStatus != MinesStatus.WON && next.status == MinesStatus.WON) {
                val started = next.startedAtMillis ?: System.currentTimeMillis()
                val elapsed = ((System.currentTimeMillis() - started) / 1000L).toInt().coerceAtLeast(1)
                session.mines = next.copy(elapsedSeconds = elapsed)
                onWinTime(elapsed)
            }
        }
    }

    @Composable
    fun MinesHeaderBar() {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ScoreBadge(
                label = if (isCzech) "MINY" else "MINES",
                value = state.remainingMines.toString(),
                modifier = Modifier.weight(1f)
            )
            ScoreBadge(
                label = if (isCzech) "ČAS" else "TIME",
                value = "${state.elapsedSeconds}s",
                modifier = Modifier.weight(1f)
            )
            if (bestSeconds != null) {
                ScoreBadge(
                    label = if (isCzech) "REKORD" else "BEST",
                    value = "${bestSeconds}s",
                    modifier = Modifier.weight(1f)
                )
            }
            // Flag mode toggle
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (flagMode) MnmlColors.PureWhite else MnmlColors.FrostedCardStrong)
                    .border(
                        0.75.dp,
                        if (flagMode) Color.Transparent else MnmlColors.SubtleBorder,
                        RoundedCornerShape(12.dp)
                    )
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        session.minesFlagMode = !flagMode
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Flag,
                    contentDescription = if (isCzech) "Režim vlajky" else "Flag mode",
                    tint = if (flagMode) MnmlColors.OnLight else MnmlColors.SoftWhite,
                    modifier = Modifier.size(19.dp)
                )
            }
            SmallIconAction(
                icon = Icons.Rounded.Refresh,
                enabled = true,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    session.mines = MinesweeperEngine.newGame()
                }
            )
        }
    }

    @Composable
    fun MinesBoard(boardModifier: Modifier) {
        Box(
            modifier = boardModifier
                .clip(RoundedCornerShape(18.dp))
                .background(MnmlColors.FrostedCardStrong)
                .border(0.85.dp, MnmlColors.SubtleBorder, RoundedCornerShape(18.dp))
                .padding(7.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                for (r in 0 until state.rows) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        for (c in 0 until state.cols) {
                            val idx = r * state.cols + c
                            val cell = state.cells[idx]
                            val bg = when {
                                cell.isRevealed && cell.isMine -> MnmlColors.PureWhite
                                cell.isRevealed -> Color(0x10FFFFFF)
                                cell.isFlagged -> Color(0x36FFFFFF)
                                else -> Color(0x24FFFFFF)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(bg)
                                    .combinedClickable(
                                        onClick = { handleCellTap(idx) },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            session.mines = MinesweeperEngine.toggleFlag(session.mines, idx)
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                when {
                                    cell.isRevealed && cell.isMine -> {
                                        Text(
                                            text = "●",
                                            color = MnmlColors.OnLight,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    cell.isRevealed && cell.adjacentMines > 0 -> {
                                        Text(
                                            text = cell.adjacentMines.toString(),
                                            color = if (cell.adjacentMines >= 3) MnmlColors.PureWhite else MnmlColors.SoftWhite,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            style = androidx.compose.material3.LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
                                        )
                                    }
                                    !cell.isRevealed && cell.isFlagged -> {
                                        Icon(
                                            imageVector = Icons.Rounded.Flag,
                                            contentDescription = null,
                                            tint = MnmlColors.PureWhite,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val statusText = when (state.status) {
        MinesStatus.WON -> if (isCzech) "Výhra za ${state.elapsedSeconds}s! Klepni na ↻ pro další hru" else "You won in ${state.elapsedSeconds}s! Tap ↻ to play again"
        MinesStatus.LOST -> if (isCzech) "Bum! Klepni na ↻ pro novou hru" else "Boom! Tap ↻ to restart"
        else -> if (flagMode) {
            if (isCzech) "Režim vlajky zapnut · klepnutím označuj miny" else "Flag mode active · tap cells to flag mines"
        } else {
            if (isCzech) "Klepnutím odkryj · dlouhým podržením dej vlajku" else "Tap to reveal · long-press to place flag"
        }
    }

    if (isExpandedLandscape) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                val side = minOf(maxWidth, maxHeight)
                MinesBoard(Modifier.size(side))
            }

            Column(
                modifier = Modifier
                    .weight(0.85f)
                    .widthIn(max = 360.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                MinesHeaderBar()
                Text(
                    text = statusText,
                    color = if (state.status == MinesStatus.WON) MnmlColors.PureWhite else MnmlColors.MutedWhite,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            MinesHeaderBar()
            Spacer(modifier = Modifier.height(12.dp))
            MinesBoard(
                Modifier
                    .weight(1f, fill = false)
                    .aspectRatio(1f)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = statusText,
                color = if (state.status == MinesStatus.WON) MnmlColors.PureWhite else MnmlColors.MutedWhite,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 4) Tic-Tac-Toe View
// ---------------------------------------------------------------------------

@Composable
private fun TicTacToeView(
    session: MiniGamesSessionState,
    isCzech: Boolean,
    isExpandedLandscape: Boolean
) {
    val haptic = LocalHapticFeedback.current
    val state = session.ttt

    @Composable
    fun ModeAndScoreControls() {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MnmlColors.FrostedCardStrong)
                    .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(12.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    TttMode.VS_AI to if (isCzech) "Proti AI" else "vs. AI",
                    TttMode.TWO_PLAYERS to if (isCzech) "2 hráči" else "2 Players"
                ).forEach { (mode, label) ->
                    val selected = state.mode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) MnmlColors.PureWhite else Color.Transparent)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                session.ttt = TicTacToeEngine.switchMode(state, mode)
                            }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (selected) MnmlColors.OnLight else MnmlColors.MutedWhite,
                            fontSize = 12.5.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ScoreBadge("X", state.xWins.toString(), Modifier.weight(1f))
                ScoreBadge(if (isCzech) "REMÍZA" else "DRAW", state.draws.toString(), Modifier.weight(1f))
                ScoreBadge(if (state.mode == TttMode.VS_AI) "AI (O)" else "O", state.oWins.toString(), Modifier.weight(1f))
                SmallIconAction(
                    icon = Icons.Rounded.Refresh,
                    enabled = true,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        session.ttt = TicTacToeEngine.resetRound(state)
                    }
                )
            }
        }
    }

    @Composable
    fun TttBoard(boardModifier: Modifier) {
        Box(
            modifier = boardModifier
                .clip(RoundedCornerShape(22.dp))
                .background(MnmlColors.FrostedCardStrong)
                .border(0.85.dp, MnmlColors.SubtleBorder, RoundedCornerShape(22.dp))
                .padding(12.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                for (r in 0 until 3) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        for (c in 0 until 3) {
                            val idx = r * 3 + c
                            val mark = state.board[idx]
                            val inWinningLine = idx in state.winningLine
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (inWinningLine) MnmlColors.PureWhite else Color(0x18FFFFFF)
                                    )
                                    .border(
                                        0.75.dp,
                                        if (inWinningLine) Color.Transparent else MnmlColors.SubtleBorder,
                                        RoundedCornerShape(16.dp)
                                    )
                                    .clickable {
                                        if (state.isRoundOver) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            session.ttt = TicTacToeEngine.resetRound(state)
                                        } else if (mark == null) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            session.ttt = TicTacToeEngine.playMove(state, idx)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (mark != null) {
                                    Text(
                                        text = if (mark == TttMark.X) "×" else "○",
                                        color = if (inWinningLine) MnmlColors.OnLight else MnmlColors.PureWhite,
                                        fontSize = 44.sp,
                                        fontWeight = FontWeight.Light
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val turnText = when {
        state.winner != null -> {
            val who = if (state.winner == TttMark.O && state.mode == TttMode.VS_AI) "AI (O)" else state.winner.name
            if (isCzech) "Vyhrál $who · klepni na desku pro další kolo" else "$who wins · tap board for next round"
        }
        state.isDraw -> if (isCzech) "Remíza · klepni na desku pro další kolo" else "Draw · tap board for next round"
        else -> if (isCzech) "Na tahu: ${state.currentTurn.name}" else "Turn: ${state.currentTurn.name}"
    }

    if (isExpandedLandscape) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                val side = minOf(maxWidth, maxHeight)
                TttBoard(Modifier.size(side))
            }

            Column(
                modifier = Modifier
                    .weight(0.85f)
                    .widthIn(max = 360.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                ModeAndScoreControls()
                Text(
                    text = turnText,
                    color = if (state.isRoundOver) MnmlColors.PureWhite else MnmlColors.MutedWhite,
                    fontSize = 13.5.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ModeAndScoreControls()
            Spacer(modifier = Modifier.height(16.dp))
            TttBoard(
                Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth(0.86f)
                    .aspectRatio(1f)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = turnText,
                color = if (state.isRoundOver) MnmlColors.PureWhite else MnmlColors.MutedWhite,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Shared Pure B&W Game UI helpers
// ---------------------------------------------------------------------------

@Composable
private fun ScoreBadge(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MnmlColors.FrostedCardStrong)
            .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            color = MnmlColors.MutedWhite,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp
        )
        Text(
            text = value,
            color = MnmlColors.PureWhite,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            style = androidx.compose.material3.LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
        )
    }
}

@Composable
private fun SmallIconAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MnmlColors.FrostedCardStrong)
            .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) MnmlColors.PureWhite else MnmlColors.MutedWhite.copy(alpha = 0.4f),
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun CompactDPad(
    onDirection: (GridDirection) -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        DPadButton(Icons.Rounded.KeyboardArrowUp) { onDirection(GridDirection.UP) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DPadButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft) { onDirection(GridDirection.LEFT) }
            DPadButton(Icons.Rounded.KeyboardArrowDown) { onDirection(GridDirection.DOWN) }
            DPadButton(Icons.AutoMirrored.Rounded.KeyboardArrowRight) { onDirection(GridDirection.RIGHT) }
        }
    }
}

@Composable
private fun DPadButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(width = 96.dp, height = 60.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MnmlColors.FrostedCardStrong)
            .border(0.9.dp, MnmlColors.SubtleBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MnmlColors.PureWhite,
            modifier = Modifier.size(32.dp)
        )
    }
}
