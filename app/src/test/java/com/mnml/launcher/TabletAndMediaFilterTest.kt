package com.mnml.launcher

import com.mnml.launcher.data.media.MediaPackageFilter
import com.mnml.launcher.ui.theme.MnmlWindowLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TabletAndMediaFilterTest {

    @Test
    fun `phone portrait layout stays single column and non-tablet`() {
        val phone = MnmlWindowLayout(
            screenWidthDp = 412,
            screenHeightDp = 915,
            smallestWidthDp = 412
        )
        assertFalse(phone.isTablet)
        assertFalse(phone.isLandscape)
        assertFalse(phone.isExpandedLandscape)
        assertFalse(phone.isUltraWide)
        assertEquals(1, phone.alphabetGridColumns)
        assertEquals(3, phone.wallpaperGridColumns)
    }

    @Test
    fun `tablet portrait detects tablet and uses 2 alphabet columns`() {
        val tabletPortrait = MnmlWindowLayout(
            screenWidthDp = 800,
            screenHeightDp = 1280,
            smallestWidthDp = 800
        )
        assertTrue(tabletPortrait.isTablet)
        assertFalse(tabletPortrait.isLandscape)
        assertFalse(tabletPortrait.isExpandedLandscape)
        assertFalse(tabletPortrait.isUltraWide)
        assertEquals(2, tabletPortrait.alphabetGridColumns)
        assertEquals(4, tabletPortrait.wallpaperGridColumns)
    }

    @Test
    fun `tablet landscape enables expanded 2-column and ultra-wide 3-column layouts`() {
        val tabletLandscape = MnmlWindowLayout(
            screenWidthDp = 1280,
            screenHeightDp = 800,
            smallestWidthDp = 800
        )
        assertTrue(tabletLandscape.isTablet)
        assertTrue(tabletLandscape.isLandscape)
        assertTrue(tabletLandscape.isExpandedLandscape)
        assertTrue(tabletLandscape.isUltraWide)
        assertEquals(3, tabletLandscape.alphabetGridColumns)
        assertEquals(5, tabletLandscape.wallpaperGridColumns)
    }

    @Test
    fun `compact tablet 8-inch landscape uses expanded 2-column layout`() {
        val compactTablet = MnmlWindowLayout(
            screenWidthDp = 960,
            screenHeightDp = 600,
            smallestWidthDp = 600
        )
        assertTrue(compactTablet.isTablet)
        assertTrue(compactTablet.isLandscape)
        assertTrue(compactTablet.isExpandedLandscape)
        assertFalse(compactTablet.isUltraWide)
        assertEquals(2, compactTablet.alphabetGridColumns)
        assertEquals(5, compactTablet.wallpaperGridColumns)
    }

    @Test
    fun `media filter allows every app by default when custom filter is disabled`() {
        assertTrue(
            MediaPackageFilter.isAllowed(
                packageName = "com.opera.browser",
                customFilterEnabled = false,
                allowedPackages = emptySet()
            )
        )
        assertTrue(
            MediaPackageFilter.isAllowed(
                packageName = "com.google.android.apps.youtube.music",
                customFilterEnabled = false,
                allowedPackages = emptySet()
            )
        )
    }

    @Test
    fun `media filter allows only whitelisted apps and blocks browsers like Opera`() {
        val allowed = setOf(
            "com.google.android.apps.youtube.music",
            "com.google.android.youtube"
        )
        assertTrue(
            MediaPackageFilter.isAllowed(
                packageName = "com.google.android.apps.youtube.music",
                customFilterEnabled = true,
                allowedPackages = allowed
            )
        )
        assertTrue(
            MediaPackageFilter.isAllowed(
                packageName = "com.google.android.youtube",
                customFilterEnabled = true,
                allowedPackages = allowed
            )
        )
        assertFalse(
            MediaPackageFilter.isAllowed(
                packageName = "com.opera.browser",
                customFilterEnabled = true,
                allowedPackages = allowed
            )
        )
        assertFalse(
            MediaPackageFilter.isAllowed(
                packageName = "com.android.chrome",
                customFilterEnabled = true,
                allowedPackages = allowed
            )
        )
        assertFalse(
            MediaPackageFilter.isAllowed(
                packageName = "",
                customFilterEnabled = true,
                allowedPackages = allowed
            )
        )
    }

    @Test
    fun `media filter with custom filter enabled and empty set blocks all sessions`() {
        assertFalse(
            MediaPackageFilter.isAllowed(
                packageName = "com.spotify.music",
                customFilterEnabled = true,
                allowedPackages = emptySet()
            )
        )
    }
}
