package io.tedd.cmp.hig.components.list

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SwipeLogicTest {
    private val actions = 82f
    private val row = 370f

    private fun settle(offset: Float, v: Float = 0f, full: Boolean = true) = swipeSettle(offset, v, actions, row, full)

    @Test fun slowReleaseBelowHalfClosesAboveHalfOpens() {
        assertEquals(SwipeSettle.Closed, settle(30f))
        assertEquals(SwipeSettle.Closed, settle(40f))
        assertEquals(SwipeSettle.Open, settle(42f))
        assertEquals(SwipeSettle.Open, settle(80f))
    }

    @Test fun releasePastOneThirdOfRowIsFullSwipe() {
        val th = row / 3f
        assertEquals(SwipeSettle.Open, settle(th - 1f))
        assertEquals(SwipeSettle.Full, settle(th + 1f))
        assertEquals(SwipeSettle.Full, settle(row))
    }

    @Test fun fullSwipeDisabledNeverCommits() {
        assertEquals(SwipeSettle.Open, settle(row, full = false))
        assertEquals(SwipeSettle.Open, settle(200f, v = 5000f, full = false))
    }

    @Test fun flickTowardOpenOpensEvenIfShort() {
        assertEquals(SwipeSettle.Open, settle(20f, v = 900f))
    }

    @Test fun flickTowardCloseClosesEvenIfPastHalf() {
        assertEquals(SwipeSettle.Closed, settle(70f, v = -900f))
    }

    @Test fun veryFastFlickPastOpenWidthIsFull() {
        assertEquals(SwipeSettle.Full, settle(100f, v = 2500f))
        assertEquals(SwipeSettle.Open, settle(60f, v = 2500f))
    }

    @Test fun slowFlickBelowVelocityThresholdFallsBackToDistance() {
        assertEquals(SwipeSettle.Closed, settle(30f, v = 100f))
        assertEquals(SwipeSettle.Open, settle(60f, v = -100f))
    }

    @Test fun rubberBandIsMonotonicAndBounded() {
        assertEquals(0f, rubberBand(0f, 370f))
        val a = rubberBand(50f, 370f)
        val b = rubberBand(200f, 370f)
        assertTrue(a in 0f..50f)
        assertTrue(b > a && b < 370f)
        assertTrue(rubberBand(100000f, 370f) < 370f)
    }

    @Test fun offsetFollowsFingerWhenFullSwipeAllowed() {
        assertEquals(200f, swipeOffset(200f, actions, row, allowsFullSwipe = true))
        assertEquals(row, swipeOffset(1000f, actions, row, allowsFullSwipe = true))
    }

    @Test fun offsetRubberBandsPastActionsWhenFullSwipeDisallowed() {
        assertEquals(60f, swipeOffset(60f, actions, row, allowsFullSwipe = false))
        val o = swipeOffset(200f, actions, row, allowsFullSwipe = false)
        assertTrue(o > actions && o < 200f)
    }

    @Test fun noActionsMeansNoMovementAndNegativeClamps() {
        assertEquals(0f, swipeOffset(100f, 0f, row, allowsFullSwipe = true))
        assertEquals(0f, swipeOffset(-30f, actions, row, allowsFullSwipe = true))
    }

    @Test fun hapticFiresOnEachCrossingOfFullThreshold() {
        val th = row / 3f
        assertTrue(crossedFullThreshold(th - 1f, th + 1f, row))
        assertTrue(crossedFullThreshold(th + 1f, th - 1f, row))
        assertEquals(false, crossedFullThreshold(10f, 20f, row))
        assertEquals(false, crossedFullThreshold(th + 5f, th + 50f, row))
    }

    @Test fun actionAreaWidthGrowsWithCountAndLeavesGaps() {
        assertEquals(0f, swipeActionsWidth(0))
        assertEquals(86f, swipeActionsWidth(1), 0.01f)
        assertTrue(swipeActionsWidth(2) > swipeActionsWidth(1))
        assertEquals(swipeActionsWidth(1) + SWIPE_ACTION_WIDTH + SWIPE_ACTION_GAP, swipeActionsWidth(2))
    }

    @Test fun mirrorForRtlFlipsLeadingAndTrailing() {
        assertEquals(SwipeEdge.Trailing, swipeEdgeFor(dragSign = -1, rtl = false))
        assertEquals(SwipeEdge.Leading, swipeEdgeFor(dragSign = +1, rtl = false))
        assertEquals(SwipeEdge.Leading, swipeEdgeFor(dragSign = -1, rtl = true))
        assertEquals(SwipeEdge.Trailing, swipeEdgeFor(dragSign = +1, rtl = true))
    }
}
