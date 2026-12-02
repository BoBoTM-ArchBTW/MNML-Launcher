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
            QuickSettingTile.HOTSPOT,
            QuickSettingTile.DND,
            QuickSettingTile.FLASHLIGHT,
            QuickSettingTile.DND
        )
        val encoded = QuickSettingTile.encodeList(custom)
        assertEquals(
            listOf(QuickSettingTile.HOTSPOT, QuickSettingTile.DND, QuickSettingTile.FLASHLIGHT),
            QuickSettingTile.decodeList(encoded)
        )
    }

    @Test
    fun walletAndNfcTilesEncodeAndDecodeCleanly() {
        val tiles = listOf(QuickSettingTile.WALLET, QuickSettingTile.NFC, QuickSettingTile.BATTERY_SAVER)
        val encoded = QuickSettingTile.encodeList(tiles)
        assertEquals("wallet,nfc,battery_saver", encoded)
        assertEquals(tiles, QuickSettingTile.decodeList(encoded))
    }
}
