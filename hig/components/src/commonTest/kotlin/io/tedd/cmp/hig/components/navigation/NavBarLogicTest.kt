package io.tedd.cmp.hig.components.navigation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NavBarLogicTest {
    @Test fun collapseProgressLinearAndClamped() {
        assertEquals(0f, collapseProgress(-10f, 52f))
        assertEquals(0f, collapseProgress(0f, 52f))
        assertEquals(0.5f, collapseProgress(26f, 52f))
        assertEquals(1f, collapseProgress(52f, 52f))
        assertEquals(1f, collapseProgress(400f, 52f))
        assertEquals(0f, collapseProgress(10f, 0f))
    }

    @Test fun collapsedFlipsAtLargeAreaHeight() {
        assertTrue(!isTitleCollapsed(48f, 52f))
        assertTrue(!isTitleCollapsed(51.9f, 52f))
        assertTrue(isTitleCollapsed(52f, 52f))
        assertTrue(isTitleCollapsed(90f, 52f))
    }

    @Test fun crossfadeCurveIsEaseInOutMonotone() {
        assertEquals(0f, titleCrossfade(0f), 1e-4f)
        assertEquals(1f, titleCrossfade(1f), 1e-4f)
        assertEquals(0.5f, titleCrossfade(0.5f), 0.02f)
        assertTrue(titleCrossfade(0.1f) < 0.1f, "ease-in 구간은 선형보다 느림")
        assertTrue(titleCrossfade(0.9f) > 0.9f, "ease-out 구간은 선형보다 빠름")
        var prev = -1f
        for (i in 0..20) { val a = titleCrossfade(i / 20f); assertTrue(a >= prev); prev = a }
    }

    @Test fun inlineAndLargeAlphaAreComplementary() {
        for (i in 0..10) {
            val p = i / 10f
            assertEquals(1f, inlineTitleAlpha(p) + largeTitleAlpha(p), 1e-5f)
        }
        assertEquals(0f, inlineTitleAlpha(0f), 1e-4f)
        assertEquals(1f, inlineTitleAlpha(1f), 1e-4f)
    }

    @Test fun bounceScaleStartsAtOneAndCapsAtMax() {
        assertEquals(1f, bounceScale(0f))
        assertEquals(1f, bounceScale(-30f))
        assertTrue(bounceScale(40f) > 1f)
        assertTrue(bounceScale(40f) < bounceScale(120f))
        assertEquals(NavBarMetrics.BounceMaxScale, bounceScale(100000f), 1e-3f)
        assertTrue(bounceScale(100000f) <= NavBarMetrics.BounceMaxScale)
    }

    @Test fun rubberBandIsSublinearAndBounded() {
        assertEquals(0f, rubberBand(0f))
        assertTrue(rubberBand(50f) < 50f)
        assertTrue(rubberBand(1000f) < NavBarMetrics.PullDimension)
        assertTrue(rubberBand(200f) > rubberBand(100f))
    }

    @Test fun contentPaddingTopIsInsetPlusBarPlusLargeArea() {
        assertEquals(168f, navBarHeight(62f, large = true))
        assertEquals(116f, navBarHeight(62f, large = false))
    }
}
