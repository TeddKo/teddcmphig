package io.tedd.cmp.hig.components.foundation

import kotlin.test.Test
import kotlin.test.assertEquals

class HigGlassTintTest {
    @Test fun presetsMapToSteps() {
        assertEquals(0, HigGlassTint.Clear.step)
        assertEquals(10, HigGlassTint.Default.step)
        assertEquals(20, HigGlassTint.Tinted.step)
    }

    @Test fun quantizeRoundsToNearestTwentieth() {
        assertEquals(7, HigGlassTint.Amount(0.35f).step)
        assertEquals(8, HigGlassTint.Amount(0.376f).step)
        assertEquals(10, HigGlassTint.Amount(0.52f).step)
    }

    @Test fun systemValueMapsToAmountAndMissingToDefault() {
        assertEquals(HigGlassTint.Default, systemGlassTint(null))
        assertEquals(HigGlassTint.Amount(0.2f), systemGlassTint(0.2f))
        assertEquals(4, systemGlassTint(0.2f).step)
    }

    @Test fun quantizeClampsAndNaN() {
        assertEquals(0, HigGlassTint.Amount(-1f).step)
        assertEquals(20, HigGlassTint.Amount(3f).step)
        assertEquals(GlassTintDefaultStep, HigGlassTint.Amount(Float.NaN).step)
    }
}
