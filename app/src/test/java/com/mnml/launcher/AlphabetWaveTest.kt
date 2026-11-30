package com.mnml.launcher

import com.mnml.launcher.ui.home.AlphabetWaveMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlphabetWaveTest {

    @Test
    fun idleWaveReturnsFlatTransform() {
        val idle = AlphabetWaveMath.compute(itemIndex = 5, fingerIndex = 5f, waveProgress = 0f, isExactActive = false)
        assertEquals(0f, idle.shiftFraction, 0.0001f)
        assertEquals(1f, idle.scale, 0.0001f)
    }

    @Test
    fun activeWavePeaksAtFingerAndDecaysSmoothlyAndSymmetrically() {
        val peak = AlphabetWaveMath.compute(itemIndex = 10, fingerIndex = 10f, waveProgress = 1f, isExactActive = true)
        val neighborUp = AlphabetWaveMath.compute(itemIndex = 9, fingerIndex = 10f, waveProgress = 1f, isExactActive = false)
        val neighborDown = AlphabetWaveMath.compute(itemIndex = 11, fingerIndex = 10f, waveProgress = 1f, isExactActive = false)
        val far = AlphabetWaveMath.compute(itemIndex = 16, fingerIndex = 10f, waveProgress = 1f, isExactActive = false)

        assertEquals(1f, peak.shiftFraction, 0.001f)
        assertTrue(peak.scale > 2.3f)
        assertEquals(neighborUp.shiftFraction, neighborDown.shiftFraction, 0.0001f)
        assertTrue(neighborUp.shiftFraction > 0.8f && neighborUp.shiftFraction < peak.shiftFraction)
        assertTrue(far.shiftFraction < 0.05f)
    }
}
