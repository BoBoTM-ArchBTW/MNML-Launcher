package com.mnml.launcher

import com.mnml.launcher.ui.home.HomeLayoutMath
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeLayoutMathTest {

    @Test
    fun keepsPreferredTopOffsetWhenContentFitsComfortably() {
        val result = HomeLayoutMath.computeAdaptiveTopOffsetDp(
            preferredTopOffsetDp = 92f,
            viewportHeightDp = 820f,
            contentHeightDp = 620f
        )
        assertEquals(92f, result, 0.01f)
    }

    @Test
    fun shrinksTopOffsetSmoothlyToFitFavoritesAndMediaPlayerBeforeScrolling() {
        // Content is 790dp in an 820dp viewport -> only 30dp spare above clock instead of 92dp
        val result = HomeLayoutMath.computeAdaptiveTopOffsetDp(
            preferredTopOffsetDp = 92f,
            viewportHeightDp = 820f,
            contentHeightDp = 790f
        )
        assertEquals(30f, result, 0.01f)
    }

    @Test
    fun clampsAtMinTopOffsetWhenContentNeedsToScroll() {
        val result = HomeLayoutMath.computeAdaptiveTopOffsetDp(
            preferredTopOffsetDp = 92f,
            viewportHeightDp = 820f,
            contentHeightDp = 940f,
            minTopOffsetDp = 8f
        )
        assertEquals(8f, result, 0.01f)
    }
}
