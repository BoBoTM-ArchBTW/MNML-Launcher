package com.mnml.launcher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned

/**
 * Smooth, launcher-native overlay container that expands with a spring curve directly
 * from the tapped [anchorCenterInRoot] text/icon position and collapses right back into it on dismiss.
 * Runs inside the main Activity window for zero separate-window flash and full 120Hz fluidity.
 */
@Composable
fun OriginExpandingPopup(
    visible: Boolean,
    anchorCenterInRoot: Offset?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val progress = remember { Animatable(0f) }
    var keepMounted by remember { mutableStateOf(visible) }
    var lastAnchor by remember { mutableStateOf(anchorCenterInRoot) }
    var cardCenter by remember { mutableStateOf<Offset?>(null) }

    if (visible && anchorCenterInRoot != null) {
        lastAnchor = anchorCenterInRoot
    }

    LaunchedEffect(visible) {
        if (visible) {
            keepMounted = true
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.84f,
                    stiffness = 430f
                )
            )
        } else if (keepMounted) {
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = 190,
                    easing = FastOutSlowInEasing
                )
            )
            keepMounted = false
        }
    }

    if (!keepMounted && !visible) return

    BackHandler(enabled = visible, onBack = onDismiss)

    val p = progress.value.coerceIn(0f, 1.08f)
    val clamped = p.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f * clamped))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { if (visible) onDismiss() }
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .onGloballyPositioned { coords ->
                    // Positioned upstream of graphicsLayer, so boundsInRoot().center is always
                    // the exact un-transformed target center of the card.
                    val center = coords.boundsInRoot().center
                    if (cardCenter == null ||
                        kotlin.math.abs(center.x - (cardCenter?.x ?: 0f)) > 1f ||
                        kotlin.math.abs(center.y - (cardCenter?.y ?: 0f)) > 1f
                    ) {
                        cardCenter = center
                    }
                }
                .graphicsLayer {
                    val cur = progress.value.coerceIn(0f, 1.08f)
                    val curClamped = cur.coerceIn(0f, 1f)
                    val anchor = lastAnchor
                    val targetCenter = cardCenter
                    val hasOrigin = anchor != null && targetCenter != null
                    val scale = 0.22f + 0.78f * cur
                    translationX = if (hasOrigin) (anchor!!.x - targetCenter!!.x) * (1f - curClamped) else 0f
                    translationY = if (hasOrigin) (anchor!!.y - targetCenter!!.y) * (1f - curClamped) else 0f
                    scaleX = scale
                    scaleY = scale
                    alpha = if (anchor != null && targetCenter == null) {
                        0f
                    } else {
                        (curClamped * 2.5f).coerceIn(0f, 1f)
                    }
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            content()
        }
    }
}
