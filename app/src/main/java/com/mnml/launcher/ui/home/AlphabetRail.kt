package com.mnml.launcher.ui.home

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.mnml.launcher.ui.theme.LocalAppFontFamily
import com.mnml.launcher.ui.theme.MnmlColors
import com.mnml.launcher.ui.theme.WallpaperTextShadow
import kotlin.math.abs
import kotlin.math.exp

private fun performCrispLetterTick(context: Context, view: View) {
    val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
    if (vibrator != null && vibrator.hasVibrator()) {
        val vibrated = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
            } else {
                vibrator.vibrate(VibrationEffect.createOneShot(10L, 65))
            }
            true
        }.getOrDefault(false)
        if (vibrated) return
    }
    @Suppress("DEPRECATION")
    view.performHapticFeedback(
        HapticFeedbackConstants.CLOCK_TICK,
        HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
    )
}

private sealed interface RailEntry {
    val symbol: String

    data object Favorites : RailEntry {
        override val symbol: String = "☆"
    }

    data class Letter(val char: Char) : RailEntry {
        override val symbol: String = char.toString()
    }

    data object Search : RailEntry {
        override val symbol: String = "○"
    }
}

data class WaveTransform(
    val shiftFraction: Float,
    val scale: Float,
    val alpha: Float
)

/**
 * Pure Gaussian wave math for the Niagara-style alphabet scrubber animation.
 */
object AlphabetWaveMath {
    private const val SIGMA = 2.0f

    fun compute(
        itemIndex: Int,
        fingerIndex: Float,
        waveProgress: Float,
        isExactActive: Boolean
    ): WaveTransform {
        if (waveProgress <= 0.001f) {
            return WaveTransform(shiftFraction = 0f, scale = 1f, alpha = 0.78f)
        }
        val dist = abs(itemIndex - fingerIndex)
        val bell = exp(-(dist * dist) / (2f * SIGMA * SIGMA)) * waveProgress
        val activeBoost = if (isExactActive) 0.30f * waveProgress else 0f
        return WaveTransform(
            shiftFraction = bell,
            scale = 1f + (1.10f * bell) + activeBoost,
            alpha = (0.52f + 0.48f * bell + if (isExactActive) 0.2f * waveProgress else 0f).coerceIn(0.45f, 1f)
        )
    }
}

/**
 * Dual-edge Niagara-style alphabet scrubber supporting:
 * - Both right & left edges with opposite-rail auto-hide while scrubbing
 * - Dynamic horizontal pull: wave starts at 104dp and moves further inward as your finger
 *   moves away from the edge, stopping cleanly before the opposite edge
 * - Crisp tactile micro-vibration on every letter transition
 */
@Composable
fun AlphabetRail(
    letters: List<Char>,
    activeLetter: Char?,
    isFavoritesMode: Boolean,
    isLeftSide: Boolean = false,
    hideWhenIdle: Boolean = false,
    forceHidden: Boolean = false,
    onSelectFavorites: () -> Unit,
    onSelectLetter: (Char) -> Unit,
    onSelectSearch: () -> Unit,
    onScrubbingChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current
    val appFont = LocalAppFontFamily.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp.dp

    val entries = remember(letters) {
        buildList {
            add(RailEntry.Favorites)
            letters.forEach { add(RailEntry.Letter(it)) }
            add(RailEntry.Search)
        }
    }

    var railHeightPx by remember { mutableIntStateOf(1) }
    var isDragging by remember { mutableStateOf(false) }
    var draggedIndex by remember { mutableIntStateOf(-1) }
    var lastDragYPx by remember { mutableFloatStateOf(0f) }
    var extraInwardPullPx by remember { mutableFloatStateOf(0f) }

    val waveProgress by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "niagara_wave_progress"
    )

    val railVisible = !forceHidden && (isDragging || (!hideWhenIdle && (!isLeftSide || !isFavoritesMode)))
    val railVisibilityAlpha by animateFloatAsState(
        targetValue = if (railVisible) 1f else 0f,
        animationSpec = tween(durationMillis = if (isDragging || forceHidden) 90 else 220),
        label = "rail_visibility_alpha"
    )

    val baseShiftPx = with(density) { 104.dp.toPx() }
    val maxAllowedShiftPx = with(density) {
        (screenWidthDp - 44.dp).coerceAtMost(280.dp).toPx()
    }.coerceAtLeast(baseShiftPx)
    val dynamicShiftPx = (baseShiftPx + extraInwardPullPx).coerceIn(baseShiftPx, maxAllowedShiftPx)
    val waveDirection = if (isLeftSide) 1f else -1f
    val fingerIndex = if (entries.isNotEmpty()) {
        ((lastDragYPx / railHeightPx.toFloat()).coerceIn(0f, 1f) * entries.size) - 0.5f
    } else {
        -10f
    }

    Box(
        modifier = modifier.graphicsLayer { clip = false },
        contentAlignment = if (isLeftSide) Alignment.CenterStart else Alignment.CenterEnd
    ) {
        Column(
            modifier = Modifier
                .width(34.dp)
                .fillMaxHeight()
                .graphicsLayer {
                    clip = false
                    alpha = railVisibilityAlpha
                }
                .onSizeChanged { size -> railHeightPx = size.height.coerceAtLeast(1) }
                .pointerInput(entries, isLeftSide, hideWhenIdle) {
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startPos = down.position

                        fun indexForY(y: Float): Int {
                            if (entries.isEmpty()) return -1
                            val fraction = (y / railHeightPx.toFloat()).coerceIn(0f, 0.9999f)
                            return (fraction * entries.size).toInt().coerceIn(0, entries.lastIndex)
                        }

                        fun dispatchEntry(idx: Int) {
                            when (val entry = entries.getOrNull(idx)) {
                                RailEntry.Favorites -> onSelectFavorites()
                                is RailEntry.Letter -> onSelectLetter(entry.char)
                                RailEntry.Search -> Unit
                                null -> Unit
                            }
                        }

                        var engaged = false
                        var abortedToPager = false
                        var lastIdx = indexForY(startPos.y)

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                // Quick tap on the rail (when not hidden & not a horizontal swipe)
                                if (!engaged && !abortedToPager && !hideWhenIdle && !isLeftSide) {
                                    change.consume()
                                    performCrispLetterTick(context, view)
                                    if (entries.getOrNull(lastIdx) is RailEntry.Search) {
                                        onSelectSearch()
                                    } else {
                                        dispatchEntry(lastIdx)
                                    }
                                } else if (engaged) {
                                    change.consume()
                                    if (entries.getOrNull(lastIdx) is RailEntry.Search) {
                                        onSelectSearch()
                                    }
                                }
                                break
                            }

                            val dx = abs(change.position.x - startPos.x)
                            val dy = abs(change.position.y - startPos.y)

                            if (!engaged) {
                                if (dx > touchSlop && dx > dy * 1.25f) {
                                    // Horizontal swipe -> yield to HorizontalPager (Widgets / Notes)
                                    abortedToPager = true
                                    break
                                }
                                if (dy > touchSlop * 0.55f) {
                                    engaged = true
                                    isDragging = true
                                    extraInwardPullPx = 0f
                                    onScrubbingChanged(true)
                                    lastDragYPx = change.position.y
                                    lastIdx = indexForY(change.position.y)
                                    draggedIndex = lastIdx
                                    performCrispLetterTick(context, view)
                                    dispatchEntry(lastIdx)
                                    change.consume()
                                }
                            } else {
                                change.consume()
                                lastDragYPx = change.position.y
                                // Pull wave further inward as finger moves away from starting edge
                                val inward = if (isLeftSide) {
                                    change.position.x - startPos.x
                                } else {
                                    startPos.x - change.position.x
                                }
                                extraInwardPullPx = inward.coerceAtLeast(0f)

                                val newIdx = indexForY(change.position.y)
                                if (newIdx != lastIdx) {
                                    lastIdx = newIdx
                                    draggedIndex = newIdx
                                    performCrispLetterTick(context, view)
                                    dispatchEntry(newIdx)
                                }
                            }
                        }

                        if (engaged) {
                            isDragging = false
                            extraInwardPullPx = 0f
                            onScrubbingChanged(false)
                        }
                    }
                }
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            entries.forEachIndexed { index, entry ->
                val isSelectedIdle = when (entry) {
                    RailEntry.Favorites -> isFavoritesMode && !isDragging
                    is RailEntry.Letter -> !isFavoritesMode && activeLetter == entry.char
                    RailEntry.Search -> false
                }
                val isExactDragged = isDragging && index == draggedIndex
                val wave = AlphabetWaveMath.compute(
                    itemIndex = index,
                    fingerIndex = fingerIndex,
                    waveProgress = waveProgress,
                    isExactActive = isExactDragged
                )

                val shiftX = waveDirection * dynamicShiftPx * wave.shiftFraction

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .zIndex(if (isExactDragged) 10f else wave.shiftFraction)
                        .graphicsLayer {
                            clip = false
                            translationX = shiftX
                            scaleX = wave.scale
                            scaleY = wave.scale
                        }
                ) {
                    if (isExactDragged && waveProgress > 0.25f) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .background(
                                    color = Color(0xDD18171D).copy(alpha = 0.90f * waveProgress),
                                    shape = CircleShape
                                )
                        )
                    }

                    Text(
                        text = entry.symbol,
                        style = TextStyle(
                            fontFamily = appFont,
                            color = if (isSelectedIdle || isExactDragged || wave.shiftFraction > 0.55f) {
                                MnmlColors.PureWhite.copy(alpha = wave.alpha)
                            } else {
                                MnmlColors.SoftWhite.copy(alpha = wave.alpha)
                            },
                            fontSize = when (entry) {
                                RailEntry.Favorites -> 13.sp
                                RailEntry.Search -> 11.sp
                                is RailEntry.Letter -> 11.5.sp
                            },
                            fontWeight = if (isSelectedIdle || isExactDragged || wave.shiftFraction > 0.65f) {
                                FontWeight.Bold
                            } else {
                                FontWeight.Medium
                            },
                            shadow = WallpaperTextShadow
                        )
                    )
                }
            }
        }
    }
}
