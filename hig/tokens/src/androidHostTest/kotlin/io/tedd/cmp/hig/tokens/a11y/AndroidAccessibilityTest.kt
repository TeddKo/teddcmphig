package io.tedd.cmp.hig.tokens.a11y

import android.content.res.Configuration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AndroidAccessibilityTest {
    private val undef = Configuration.FONT_WEIGHT_ADJUSTMENT_UNDEFINED

    @Test fun defaultsAreAllOff() {
        assertEquals(HigAccessibility(), androidAccessibility(1f, false, 0f, undef, 1f))
    }

    @Test fun animatorScaleZeroMeansReduceMotion() {
        assertTrue(androidAccessibility(0f, false, 0f, undef, 1f).reduceMotion)
        assertFalse(androidAccessibility(0.5f, false, 0f, undef, 1f).reduceMotion)
    }

    @Test fun contrastFromEitherSource() {
        assertTrue(androidAccessibility(1f, true, 0f, undef, 1f).increaseContrast)
        assertTrue(androidAccessibility(1f, false, 0.5f, undef, 1f).increaseContrast)
        assertFalse(androidAccessibility(1f, false, 0.4f, undef, 1f).increaseContrast)
    }

    @Test fun boldAndFontScale() {
        assertTrue(androidAccessibility(1f, false, 0f, 300, 1f).boldText)
        assertFalse(androidAccessibility(1f, false, 0f, 0, 1f).boldText)
        assertEquals(HigContentSize.XLarge, androidAccessibility(1f, false, 0f, undef, 1.15f).contentSize)
    }
}
