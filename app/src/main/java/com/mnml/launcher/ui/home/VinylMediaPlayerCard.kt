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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.mnml.launcher.data.media.ActiveMediaState
import com.mnml.launcher.ui.theme.MnmlColors
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Minimalist B&W Media Player card shown above Favorites whenever media is active on the device.
 * Features a spinning vinyl-record album disc (pausing cleanly in place when paused or when the
 * launcher leaves RESUMED state on screen-off), centered Track Title, Artist, Prev / Play-Pause / Next
 * controls, and notification-style sideways swipe-to-dismiss.
 */
@Composable
fun VinylMediaPlayerCard(
    media: ActiveMediaState,
    onOpenMediaApp: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onDismiss: () -> Unit,
    onSwipingChanged: (Boolean) -> Unit = {},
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

    LaunchedEffect(media.packageName, media.title) {
        swipeOffsetX.snapTo(0f)
    }

    LaunchedEffect(media.isPlaying, lifecycleOwner) {
        if (media.isPlaying) {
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
        }
    }

    val swipeAlpha = (1f - (abs(swipeOffsetX.value) / fadeDistancePx) * 0.80f).coerceIn(0.15f, 1f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationX = swipeOffsetX.value
                alpha = swipeAlpha
            }
            .pointerInput(media.packageName, media.title, dismissThresholdPx) {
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

                            val dx = change.position.x - startX
                            val dy = change.position.y - startY

                            if (!swiping) {
                                if (abs(dy) > touchSlop && abs(dy) > abs(dx) * 1.1f) {
                                    // Vertical scroll/swipe -> let Home LazyColumn / swipe gestures handle it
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
            .clip(RoundedCornerShape(22.dp))
            .background(MnmlColors.FrostedCardStrong)
            .border(0.75.dp, MnmlColors.SubtleBorder, RoundedCornerShape(22.dp))
            .clickable(onClick = onOpenMediaApp)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Spinning Vinyl Record Disc with Album Art + Center Spindle Hole
        Box(
            modifier = Modifier
                .size(72.dp)
                .graphicsLayer { rotationZ = rotation.value }
                .clip(CircleShape)
                .background(Color(0xFF0A0A0C))
                .border(1.dp, Color(0x30FFFFFF), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            // Subtle vinyl grooves
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                drawCircle(
                    color = Color(0x1EFFFFFF),
                    radius = r * 0.90f,
                    style = Stroke(width = 1.2f)
                )
                drawCircle(
                    color = Color(0x16FFFFFF),
                    radius = r * 0.80f,
                    style = Stroke(width = 1f)
                )
            }

            // Album Art Label
            val art = media.albumArt
            if (art != null) {
                Image(
                    bitmap = art,
                    contentDescription = media.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(MnmlColors.ElevatedSurface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = MnmlColors.MutedWhite,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Center Vinyl Spindle Hole
            Box(
                modifier = Modifier
                    .size(11.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0B0B0D))
                    .border(1.dp, Color(0x55FFFFFF), CircleShape)
            )
        }

        Spacer(modifier = Modifier.width(15.dp))

        // Right column: Track Title, Artist, and Transport Controls centered in remaining space
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 4.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = media.title,
                color = MnmlColors.PureWhite,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
            if (media.artist.isNotBlank()) {
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = media.artist,
                    color = MnmlColors.MutedWhite,
                    fontSize = 13.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                MediaControlButton(onClick = onPrevious) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous",
                        tint = MnmlColors.SoftWhite,
                        modifier = Modifier.size(22.dp)
                    )
                }

                MediaControlButton(
                    bg = Color(0x22FFFFFF),
                    onClick = onPlayPause
                ) {
                    Icon(
                        imageVector = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (media.isPlaying) "Pause" else "Play",
                        tint = MnmlColors.PureWhite,
                        modifier = Modifier.size(23.dp)
                    )
                }

                MediaControlButton(onClick = onNext) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = MnmlColors.SoftWhite,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaControlButton(
    onClick: () -> Unit,
    bg: Color = Color.Transparent,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
