package io.tedd.cmp.hig.tokens.a11y

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HigAccessibilityTest {
    @Test fun fontScaleQuantizesToNearestLevel() {
        assertEquals(HigContentSize.Large, HigContentSize.fromFontScale(1f))
        assertEquals(HigContentSize.XLarge, HigContentSize.fromFontScale(1.15f))
        assertEquals(HigContentSize.XSmall, HigContentSize.fromFontScale(0.5f))
        assertEquals(HigContentSize.AX5, HigContentSize.fromFontScale(5f))
        assertEquals(HigContentSize.AX1, HigContentSize.fromFontScale(1.65f))
    }

    @Test fun iosCategoryMapping() {
        assertEquals(HigContentSize.XSmall, HigContentSize.fromIosCategory("UICTContentSizeCategoryXS"))
        assertEquals(HigContentSize.Large, HigContentSize.fromIosCategory("UICTContentSizeCategoryL"))
        assertEquals(HigContentSize.XXXLarge, HigContentSize.fromIosCategory("UICTContentSizeCategoryXXXL"))
        assertEquals(HigContentSize.AX1, HigContentSize.fromIosCategory("UICTContentSizeCategoryAccessibilityM"))
        assertEquals(HigContentSize.AX5, HigContentSize.fromIosCategory("UICTContentSizeCategoryAccessibilityXXXL"))
        assertEquals(HigContentSize.Large, HigContentSize.fromIosCategory(null))
        assertEquals(HigContentSize.Large, HigContentSize.fromIosCategory("garbage"))
    }

    @Test fun overridesWinOnlyWhereSet() {
        val sys = HigAccessibility(reduceMotion = true, boldText = true)
        val r = sys.withOverrides(HigAccessibilityOverrides(reduceMotion = false, increaseContrast = true, contentSize = HigContentSize.AX3))
        assertFalse(r.reduceMotion)
        assertTrue(r.boldText)
        assertTrue(r.increaseContrast)
        assertEquals(HigContentSize.AX3, r.contentSize)
        assertEquals(sys, sys.withOverrides(HigAccessibilityOverrides.None))
    }

    @Test fun mediaQueryParsing() {
        val on = setOf(HigMediaQueries.ReduceMotion, HigMediaQueries.Dark)
        val r = HigMediaQueries.parse({ it in on }, 1.3f)
        assertTrue(r.reduceMotion)
        assertFalse(r.reduceTransparency)
        assertFalse(r.increaseContrast)
        assertEquals(true, r.prefersDark)
        assertEquals(HigContentSize.XXXLarge, r.contentSize)
        assertEquals(4, HigMediaQueries.All.size)
    }
}
