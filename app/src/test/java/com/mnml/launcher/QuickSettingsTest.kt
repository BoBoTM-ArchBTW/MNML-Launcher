package com.mnml.launcher

import com.mnml.launcher.data.quicksettings.QuickSettingTile
import org.junit.Assert.assertEquals
import org.junit.Test

class QuickSettingsTest {

    @Test
    fun decodeListReturnsDefaultsWhenBlankAndEnforcesMaxLimit() {
        assertEquals(QuickSettingTile.DEFAULT_TILES, QuickSettingTile.decodeList(null))
        assertEquals(QuickSettingTile.DEFAULT_TILES, QuickSettingTile.decodeList(""))

        val encoded = QuickSettingTile.encodeList(QuickSettingTile.entries)
        val decoded = QuickSettingTile.decodeList(encoded)
        assertEquals(QuickSettingTile.MAX_TILES, decoded.size)
        assertEquals(QuickSettingTile.entries.take(QuickSettingTile.MAX_TILES), decoded)
    }

    @Test
    fun encodeAndDecodePreservesCustomOrderAndDeduplicates() {
        val custom = listOf(
            QuickSettingTile.WALLET,
            QuickSettingTile.DND,
            QuickSettingTile.FLASHLIGHT,
            QuickSettingTile.DND
        )
        val encoded = QuickSettingTile.encodeList(custom)
        assertEquals(
            listOf(QuickSettingTile.WALLET, QuickSettingTile.DND, QuickSettingTile.FLASHLIGHT),
            QuickSettingTile.decodeList(encoded)
        )
    }

    @Test
    fun decodeListMigratesRemovedLegacyTilesCleanly() {
        assertEquals(
            listOf(QuickSettingTile.FLASHLIGHT, QuickSettingTile.WALLET),
            QuickSettingTile.decodeList("wifi,hotspot,flashlight,nfc,wallet,bluetooth")
        )
        assertEquals(
            QuickSettingTile.DEFAULT_TILES,
            QuickSettingTile.decodeList("wifi,hotspot,bluetooth")
        )
    }
}
