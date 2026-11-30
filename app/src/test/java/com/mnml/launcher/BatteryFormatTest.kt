package com.mnml.launcher

import com.mnml.launcher.data.battery.BatteryFormatter
import com.mnml.launcher.data.battery.BatteryLevelTier
import org.junit.Assert.assertEquals
import org.junit.Test

class BatteryFormatTest {

    @Test
    fun levelTierMatchesColorThresholds() {
        assertEquals(BatteryLevelTier.GOOD, BatteryFormatter.levelTier(100))
        assertEquals(BatteryLevelTier.GOOD, BatteryFormatter.levelTier(50))
        assertEquals(BatteryLevelTier.MEDIUM, BatteryFormatter.levelTier(49))
        assertEquals(BatteryLevelTier.MEDIUM, BatteryFormatter.levelTier(20))
        assertEquals(BatteryLevelTier.LOW, BatteryFormatter.levelTier(19))
        assertEquals(BatteryLevelTier.LOW, BatteryFormatter.levelTier(0))
    }

    @Test
    fun formatRelativeTimeSupportsEnglishAndCzech() {
        val now = 1_000_000_000L
        assertEquals("just now", BatteryFormatter.formatRelativeTime(now - 20_000L, now, isCzech = false))
        assertEquals("2 min ago", BatteryFormatter.formatRelativeTime(now - 125_000L, now, isCzech = false))
        assertEquals("3 h ago", BatteryFormatter.formatRelativeTime(now - 3 * 3600_000L, now, isCzech = false))
        assertEquals("2 d ago", BatteryFormatter.formatRelativeTime(now - 50 * 3600_000L, now, isCzech = false))

        assertEquals("právě teď", BatteryFormatter.formatRelativeTime(now - 20_000L, now, isCzech = true))
        assertEquals("před 2 min", BatteryFormatter.formatRelativeTime(now - 125_000L, now, isCzech = true))
        assertEquals("před 3 h", BatteryFormatter.formatRelativeTime(now - 3 * 3600_000L, now, isCzech = true))
        assertEquals("před 2 d", BatteryFormatter.formatRelativeTime(now - 50 * 3600_000L, now, isCzech = true))
    }
}
