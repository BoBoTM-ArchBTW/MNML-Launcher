package com.mnml.launcher

import com.mnml.launcher.data.wallpaper.WallpaperCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class WallpaperCatalogTest {

    @Test
    fun catalogExposesAll20BundledWallpapers() {
        assertEquals(20, WallpaperCatalog.ALL.size)
        assertEquals("wp_01", WallpaperCatalog.ALL.first().id)
        assertEquals("wallpapers/wp_01.webp", WallpaperCatalog.ALL.first().assetPath)
        assertEquals("wp_20", WallpaperCatalog.ALL.last().id)
        assertEquals("wallpapers/wp_20.webp", WallpaperCatalog.ALL.last().assetPath)
        assertNotNull(WallpaperCatalog.findById("wp_07"))
        assertNull(WallpaperCatalog.findById(null))
        assertNull(WallpaperCatalog.findById("unknown"))
    }

    @Test
    fun computeInSampleSizeDownsamplesLargeWallpapersForThumbnails() {
        assertEquals(2, WallpaperCatalog.computeInSampleSize(1200, 2400, 320, 560))
        assertEquals(1, WallpaperCatalog.computeInSampleSize(1200, 2400, 1440, 2800))
    }
}
