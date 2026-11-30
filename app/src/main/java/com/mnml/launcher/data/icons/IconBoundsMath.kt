package com.mnml.launcher.data.icons

import android.graphics.Rect
import kotlin.math.roundToInt

data class NormalizedBounds(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

/**
 * Pure optical icon-sizing math that normalizes any visible glyph bounding box
 * (even tiny double-inset adaptive monochrome vectors like Google Drive) to a
 * consistent centered proportion of the icon canvas.
 */
object IconBoundsMath {

    fun computeNormalizedBounds(
        srcWidth: Int,
        srcHeight: Int,
        targetCanvasSize: Int,
        targetRatio: Float
    ): NormalizedBounds {
        val safeW = srcWidth.coerceAtLeast(1)
        val safeH = srcHeight.coerceAtLeast(1)
        val safeCanvas = targetCanvasSize.coerceAtLeast(1)
        val maxSide = maxOf(safeW, safeH).toFloat()
        val desiredMax = (safeCanvas * targetRatio.coerceIn(0.25f, 0.90f))
        val scale = desiredMax / maxSide

        val destW = (safeW * scale).roundToInt().coerceIn(1, safeCanvas)
        val destH = (safeH * scale).roundToInt().coerceIn(1, safeCanvas)
        val left = (safeCanvas - destW) / 2
        val top = (safeCanvas - destH) / 2
        return NormalizedBounds(
            left = left,
            top = top,
            right = left + destW,
            bottom = top + destH
        )
    }

    fun computeNormalizedDestRect(
        srcWidth: Int,
        srcHeight: Int,
        targetCanvasSize: Int,
        targetRatio: Float
    ): Rect {
        val b = computeNormalizedBounds(srcWidth, srcHeight, targetCanvasSize, targetRatio)
        return Rect(b.left, b.top, b.right, b.bottom)
    }
}
