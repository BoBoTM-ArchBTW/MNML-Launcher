package com.mnml.launcher.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.mnml.launcher.data.media.ActiveMediaState
import com.mnml.launcher.ui.theme.MnmlColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Minimalist B&W Media Player card shown on Home whenever an allowed media session is active.
 * Fully customizable from Settings:
 * - Toggle spinning vinyl disc (or keep it static / hide it completely)
 * - Toggle artist subtitle
 * - Toggle live interactive progress bar with timestamps
 * - Toggle playback control buttons (Prev / Play-Pause / Next)
 * - Cleanly omits source app name; tap anywhere outside controls opens the playing app
 */
@Composable
fun VinylMediaPlayerCard(
    media: ActiveMediaState,
    onOpenMediaApp: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onDismiss: () -> Unit,
    onSwipingChanged: (Boolean) -> Unit = {},
    showVinyl: Boolean = true,
    spinVinyl: Boolean = true,
    showProgress: Boolean = true,
    showControls: Boolean = true,
    showArtist: Boolean = true,
    interactive: Boolean = true,
    modifier: Modifier = Modifier
) {
    val rotation = remember { Animatable(0f) }
    val swipeOffsetX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val dismissThresholdPx = with(density) { 104.dp.toPx() }
    val flingOffPx = with(density) { 380.dp.toPx() }
    val fadeDistancePx = with(density) { 210.dp.toPx() }

    // Live track position ticker (strictly scoped to RESUMED so zero wakeups when screen is off)
    var livePositionMs by remember(media.packageName, media.title, media.positionMs, media.positionUpdateElapsedMs) {
        mutableLongStateOf(media.currentPositionMs())
    }
    var isScrubbingProgress by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(media.packageName, media.title) {
        swipeOffsetX.snapTo(0f)
        isScrubbingProgress = false
    }

    LaunchedEffect(
        interactive,
        showProgress,
        media.isPlaying,
        media.durationMs,
        media.positionMs,
        media.positionUpdateElapsedMs,
        media.playbackSpeed,
        lifecycleOwner
    ) {
        livePositionMs = media.currentPositionMs()
        if (interactive && showProgress && media.isPlaying && media.durationMs > 0L) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    livePositionMs = media.currentPositionMs()
                    delay(500L)
                }
            }
        }
    }

    LaunchedEffect(showVinyl, spinVinyl, media.isPlaying, lifecycleOwner) {
        if (showVinyl && spinVinyl && media.isPlaying) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    val start = rotation.value % 360f
                    rotation.snapTo(start)
                    val remainingDegrees = 360f - start
                    val durationMs = ((remainingDegrees / 360f) * 11_000f).toInt().coerceAtLeast(100)
                    rotation.animateTo(
                        targetValue = 360f,
                        animationSpec = tween(durationMillis = durationMs, easing = LinearEasing)
                    )
                    rotation.snapTo(0f)
                }
            }
        } else {
            rotation.stop()
            if (!spinVinyl) {
                rotation.snapTo(0f)
            }
        }
    }

    val swipeAlpha = (1f - (abs(swipeOffsetX.value) / fadeDistancePx) * 0.80f).coerceIn(0.15f, 1f)
    val latestIsScrubbing by rememberUpdatedState(isScrubbingProgress)
    val hasVisibleProgress = showProgress && media.durationMs > 0L
    val centerTextMode = !showVinyl

    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationX = swipeOffsetX.value
                alpha = swipeAlpha
            }
            .then(
                if (interactive) {
                    Modifier.pointerInput(media.packageName, media.title, dismissThresholdPx) {
                        val touchSlop = viewConfiguration.touchSlop
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val startX = down.position.x
                            val startY = down.position.y
                            var swiping = false
                            var totalDx = 0f

                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (latestIsScrubbing) {
                                        break
                                    }
                                    if (!change.pressed) {
                                        if (swiping) {
                                            change.consume()
                                            if (abs(totalDx) >= dismissThresholdPx) {
                                                val dir = if (totalDx >= 0f) 1f else -1f
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                scope.launch {
                                                    swipeOffsetX.animateTo(
                                                        targetValue = dir * flingOffPx,
                                                        animationSpec = tween(150)
                                                    )
                                                    onDismiss()
                                                }
                                            } else {
                                                scope.launch {
                                                    swipeOffsetX.animateTo(
                                                        targetValue = 0f,
                                                        animationSpec = spring(
                                                            dampingRatio = 0.72f,
                                                            stiffness = Spring.StiffnessMedium
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                        break
                                    }

                                    if (!swiping && change.isConsumed) {
                                        break
                                    }

                                    val dx = change.position.x - startX
                                    val dy = change.position.y - startY

                                    if (!swiping) {
                                        if (abs(dy) > touchSlop && abs(dy) > abs(dx) * 1.1f) {
                                            break
                                        }
                                        if (abs(dx) > touchSlop && abs(dx) > abs(dy) * 1.15f) {
                                            swiping = true
                                            onSwipingChanged(true)
                                            totalDx = dx
                                            change.consume()
                                            scope.launch { swipeOffsetX.snapTo(totalDx) }
                                        }
                                    } else {
                                        change.consume()
                                        totalDx = dx
                                        scope.launch { swipeOffsetX.snapTo(totalDx) }
                                    }
                                }
                            } finally {
                                if (swiping) {
                                    onSwipingChanged(false)
                                }
                            }
                        }
                    }
                } else {
                    Modifier
                }
            )
            .clip(RoundedCornerShape(24.dp))
            .background(MnmlColors.FrostedCardStrong)
            .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(24.dp))
            .then(if (interactive) Modifier.clickable(onClick = onOpenMediaApp) else Modifier)
            .padding(
                horizontal = if (showVinyl) 14.dp else 18.dp,
                vertical = if (!showVinyl && !showControls && !hasVisibleProgress) 14.dp else 12.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showVinyl) {
            val discSize = if (showControls || hasVisibleProgress) 82.dp else 56.dp
            val artSize = if (showControls || hasVisibleProgress) 58.dp else 40.dp
            val holeSize = if (showControls || hasVisibleProgress) 12.dp else 9.dp

            Box(
                modifier = Modifier
                    .size(discSize)
                    .graphicsLayer { rotationZ = rotation.value }
                    .clip(CircleShape)
                    .background(Color(0xFF0A0A0C))
                    .border(1.dp, Color(0x32FFFFFF), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2f
                    drawCircle(
                        color = Color(0x20FFFFFF),
                        radius = r * 0.91f,
                        style = Stroke(width = 1.2f)
                    )
                    drawCircle(
                        color = Color(0x16FFFFFF),
                        radius = r * 0.82f,
                        style = Stroke(width = 1f)
                    )
                }

                val art = media.albumArt
                if (art != null) {
                    Image(
                        bitmap = art,
                        contentDescription = media.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(artSize)
                            .clip(CircleShape)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(artSize)
                            .clip(CircleShape)
                            .background(MnmlColors.ElevatedSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = MnmlColors.MutedWhite,
                            modifier = Modifier.size(if (showControls || hasVisibleProgress) 24.dp else 18.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(holeSize)
                        .clip(CircleShape)
                        .background(Color(0xFF0B0B0D))
                        .border(1.dp, Color(0x5AFFFFFF), CircleShape)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))
        }

        // Track Title, optional Artist, optional Live Progress Bar, optional Transport Controls
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = if (centerTextMode) Alignment.CenterHorizontally else Alignment.Start
        ) {
            Text(
                text = media.title,
                color = MnmlColors.PureWhite,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = if (centerTextMode) TextAlign.Center else TextAlign.Start,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )

            if (showArtist && media.artist.isNotBlank()) {
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = media.artist,
                    color = MnmlColors.MutedWhite,
                    fontSize = 12.5.sp,
                    textAlign = if (centerTextMode) TextAlign.Center else TextAlign.Start,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (hasVisibleProgress) {
                Spacer(modifier = Modifier.height(7.dp))
                val displayedMs = if (isScrubbingProgress) {
                    (scrubFraction * media.durationMs).toLong().coerceIn(0L, media.durationMs)
                } else {
                    livePositionMs.coerceIn(0L, media.durationMs)
                }
                val progress = if (media.durationMs > 0L) {
                    (displayedMs.toFloat() / media.durationMs.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }

                MediaProgressRow(
                    progress = progress,
                    elapsedText = formatMediaTime(displayedMs),
                    durationText = formatMediaTime(media.durationMs),
                    canSeek = interactive && media.canSeek,
                    isScrubbing = isScrubbingProgress,
                    onScrubStart = { fraction ->
                        isScrubbingProgress = true
                        scrubFraction = fraction
                        onSwipingChanged(true)
                    },
                    onScrubChange = { fraction ->
                        scrubFraction = fraction
                    },
                    onScrubEnd = { fraction ->
                        val targetMs = (fraction * media.durationMs).toLong().coerceIn(0L, media.durationMs)
                        livePositionMs = targetMs
                        isScrubbingProgress = false
                        onSwipingChanged(false)
                        onSeekTo(targetMs)
                    },
                    onScrubCancel = {
                        isScrubbingProgress = false
                        onSwipingChanged(false)
                    }
                )
            }

            if (showControls) {
                Spacer(modifier = Modifier.height(if (hasVisibleProgress) 5.dp else 10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MediaControlButton(
                        sizeDp = 36,
                        enabled = interactive,
                        onClick = onPrevious
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous",
                            tint = MnmlColors.SoftWhite,
                            modifier = Modifier.size(23.dp)
                        )
                    }

                    MediaControlButton(
                        sizeDp = 40,
                        bg = MnmlColors.PureWhite,
                        enabled = interactive,
                        onClick = onPlayPause
                    ) {
                        Icon(
                            imageVector = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (media.isPlaying) "Pause" else "Play",
                            tint = MnmlColors.OnLight,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    MediaControlButton(
                        sizeDp = 36,
                        enabled = interactive,
                        onClick = onNext
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next",
                            tint = MnmlColors.SoftWhite,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaProgressRow(
    progress: Float,
    elapsedText: String,
    durationText: String,
    canSeek: Boolean,
    isScrubbing: Boolean,
    onScrubStart: (Float) -> Unit,
    onScrubChange: (Float) -> Unit,
    onScrubEnd: (Float) -> Unit,
    onScrubCancel: () -> Unit
) {
    var barWidthPx by remember { mutableFloatStateOf(1f) }
    var currentFraction by remember { mutableFloatStateOf(progress) }
    val latestOnStart by rememberUpdatedState(onScrubStart)
    val latestOnChange by rememberUpdatedState(onScrubChange)
    val latestOnEnd by rememberUpdatedState(onScrubEnd)
    val latestOnCancel by rememberUpdatedState(onScrubCancel)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Text(
            text = elapsedText,
            color = MnmlColors.MutedWhite,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .height(18.dp)
                .onSizeChanged { if (it.width > 0) barWidthPx = it.width.toFloat() }
                .then(
                    if (canSeek) {
                        Modifier
                            .pointerInput(Unit) {
                                detectTapGestures { offset ->
                                    val frac = (offset.x / barWidthPx).coerceIn(0f, 1f)
                                    latestOnEnd(frac)
                                }
                            }
                            .pointerInput(Unit) {
                                detectHorizontalDragGestures(
                                    onDragStart = { offset ->
                                        currentFraction = (offset.x / barWidthPx).coerceIn(0f, 1f)
                                        latestOnStart(currentFraction)
                                    },
                                    onHorizontalDrag = { change, _ ->
                                        change.consume()
                                        currentFraction = (change.position.x / barWidthPx).coerceIn(0f, 1f)
                                        latestOnChange(currentFraction)
                                    },
                                    onDragEnd = {
                                        latestOnEnd(currentFraction)
                                    },
                                    onDragCancel = {
                                        latestOnCancel()
                                    }
                                )
                            }
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxWidth().height(10.dp)) {
                val trackHeight = if (isScrubbing) 3.5.dp.toPx() else 2.5.dp.toPx()
                val cy = size.height / 2f
                val corner = CornerRadius(trackHeight / 2f, trackHeight / 2f)

                drawRoundRect(
                    color = Color(0x2EFFFFFF),
                    topLeft = Offset(0f, cy - trackHeight / 2f),
                    size = Size(size.width, trackHeight),
                    cornerRadius = corner
                )

                val fillW = (size.width * progress).coerceIn(0f, size.width)
                if (fillW > 0f) {
                    drawRoundRect(
                        color = MnmlColors.PureWhite,
                        topLeft = Offset(0f, cy - trackHeight / 2f),
                        size = Size(fillW, trackHeight),
                        cornerRadius = corner
                    )
                }

                if (canSeek) {
                    val thumbRadius = if (isScrubbing) 5.dp.toPx() else 3.2.dp.toPx()
                    drawCircle(
                        color = MnmlColors.PureWhite,
                        radius = thumbRadius,
                        center = Offset(
                            fillW.coerceIn(thumbRadius, (size.width - thumbRadius).coerceAtLeast(thumbRadius)),
                            cy
                        )
                    )
                }
            }
        }

        Text(
            text = durationText,
            color = MnmlColors.MutedWhite,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

private fun formatMediaTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0L) {
        "%d:%02d:%02d".format(hrs, mins, secs)
    } else {
        "%d:%02d".format(mins, secs)
    }
}

@Composable
private fun MediaControlButton(
    sizeDp: Int,
    onClick: () -> Unit,
    bg: Color = Color.Transparent,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(bg)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
