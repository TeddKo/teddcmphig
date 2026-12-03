package io.tedd.cmp.hig.components.adaptive

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EdgeSwipeLogicTest {
    private val w = 402f

    @Test fun progressIsDragOverWidthClamped() {
        assertEquals(0f, edgeSwipeProgress(-10f, w))
        assertEquals(0.5f, edgeSwipeProgress(201f, w), 1e-6f)
        assertEquals(1f, edgeSwipeProgress(900f, w))
        assertEquals(0f, edgeSwipeProgress(10f, 0f))
    }

    @Test fun parallaxMatchesMeasured30PercentAtRest() {
        assertEquals(-120.6f, underlyingOffset(0f, w), 0.01f)
        assertEquals(0f, underlyingOffset(1f, w), 1e-6f)
        assertEquals(-64.535f, underlyingOffset(187.596f / w, w), 0.5f)
    }

    @Test fun dimIsTenPercentBlackFadingLinearly() {
        assertEquals(0.1f, dimAlpha(0f), 1e-6f)
        assertEquals(0.05f, dimAlpha(0.5f), 1e-6f)
        assertEquals(0f, dimAlpha(1f), 1e-6f)
    }

    @Test fun commitsPastHalfWithoutVelocity() {
        assertTrue(shouldCommitBack(0.55f, 0f, w))
        assertFalse(shouldCommitBack(0.45f, 0f, w))
    }

    @Test fun fastFlingCommitsEarlyAndBackFlingCancels() {
        assertTrue(shouldCommitBack(0.2f, 1500f, w))
        assertFalse(shouldCommitBack(0.6f, -1500f, w))
    }

    @Test fun edgeZoneLeftForLtrRightForRtl() {
        assertTrue(inEdgeZone(10f, w, 20f, rtl = false))
        assertFalse(inEdgeZone(21f, w, 20f, rtl = false))
        assertFalse(inEdgeZone(w - 10f, w, 20f, rtl = false))
        assertTrue(inEdgeZone(w - 10f, w, 20f, rtl = true))
        assertFalse(inEdgeZone(10f, w, 20f, rtl = true))
    }

    @Test fun backDragDirectionFlipsInRtl() {
        assertEquals(30f, backDragDelta(30f, rtl = false))
        assertEquals(30f, backDragDelta(-30f, rtl = true))
    }
}
