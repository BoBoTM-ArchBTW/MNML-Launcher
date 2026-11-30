package com.mnml.launcher

import com.mnml.launcher.data.icons.IconBoundsMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IconBoundsMathTest {

    @Test
    fun tinyGoogleDriveGlyphScalesUpToUniformOpticalSize() {
        // Simulate a microscopic 20x18 glyph inside a 288x288 oversampled monochrome bitmap
        val dest = IconBoundsMath.computeNormalizedBounds(
            srcWidth = 20,
            srcHeight = 18,
            targetCanvasSize = 144,
            targetRatio = 0.54f
        )

        // Expected max dimension = round(144 * 0.54) = 78px, centered in 144px canvas
        assertEquals(78, dest.width)
        assertEquals(70, dest.height)
        assertEquals((144 - 78) / 2, dest.left)
        assertEquals((144 - 70) / 2, dest.top)
    }

    @Test
    fun largeFullBleedGlyphScalesDownCleanlyAndCenters() {
        val dest = IconBoundsMath.computeNormalizedBounds(
            srcWidth = 280,
            srcHeight = 280,
            targetCanvasSize = 144,
            targetRatio = 0.64f
        )

        assertEquals(92, dest.width)
        assertEquals(92, dest.height)
        assertEquals(26, dest.left)
        assertEquals(26, dest.top)
        assertTrue(dest.right <= 144 && dest.bottom <= 144)
    }
}
