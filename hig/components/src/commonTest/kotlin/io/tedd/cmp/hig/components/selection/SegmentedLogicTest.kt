package io.tedd.cmp.hig.components.selection

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class SegmentedLogicTest {
    @Test fun equalWidthsGiveRemainderToLastSegmentsLikeNative() {
        assertContentEquals(intArrayOf(120, 121, 121), segmentWidths(362, 3))
        assertContentEquals(intArrayOf(50, 50), segmentWidths(100, 2))
    }

    @Test fun widthsAlwaysSumToTotal() {
        for (total in 90..130) for (n in 1..5) assertEquals(total, segmentWidths(total, n).sum())
        assertEquals(100, segmentWidths(100, 3, intArrayOf(10, 30, 70)).sum())
    }

    @Test fun proportionalWidthsFollowContent() {
        assertContentEquals(intArrayOf(25, 75), segmentWidths(100, 2, intArrayOf(10, 30)))
    }

    @Test fun proportionalWithZeroContentFallsBackToEqual() {
        assertContentEquals(intArrayOf(50, 50), segmentWidths(100, 2, intArrayOf(0, 0)))
    }

    @Test fun hitTestFindsSegmentByX() {
        val w = intArrayOf(120, 121, 121)
        assertEquals(0, segmentIndexAt(0f, w, false))
        assertEquals(0, segmentIndexAt(119.9f, w, false))
        assertEquals(1, segmentIndexAt(120f, w, false))
        assertEquals(2, segmentIndexAt(241f, w, false))
    }

    @Test fun hitTestClampsOutsideTrack() {
        val w = intArrayOf(100, 100)
        assertEquals(0, segmentIndexAt(-30f, w, false))
        assertEquals(1, segmentIndexAt(999f, w, false))
    }

    @Test fun hitTestMirrorsInRtl() {
        val w = intArrayOf(100, 100, 100)
        assertEquals(2, segmentIndexAt(10f, w, true))
        assertEquals(0, segmentIndexAt(290f, w, true))
    }

    @Test fun dragPositionIsPiecewiseLinearBetweenCenters() {
        val w = intArrayOf(100, 100, 100)
        assertEquals(0f, segmentPosition(50f, w, false), 1e-6f)
        assertEquals(0.5f, segmentPosition(100f, w, false), 1e-6f)
        assertEquals(2f, segmentPosition(250f, w, false), 1e-6f)
    }

    @Test fun dragPositionClampsToFirstAndLastCenter() {
        val w = intArrayOf(100, 100, 100)
        assertEquals(0f, segmentPosition(-500f, w, false), 1e-6f)
        assertEquals(2f, segmentPosition(500f, w, false), 1e-6f)
    }

    @Test fun dragPositionRtlMirrors() {
        val w = intArrayOf(100, 100, 100)
        assertEquals(2f, segmentPosition(50f, w, true), 1e-6f)
        assertEquals(1.5f, segmentPosition(100f, w, true), 1e-6f)
    }

    @Test fun dragPositionWithUnequalWidths() {
        val w = intArrayOf(50, 150)
        assertEquals(0.5f, segmentPosition(75f, w, false), 1e-6f)
        assertEquals(1f, segmentPosition(125f, w, false), 1e-6f)
    }

    @Test fun indicatorRectInterpolatesBetweenSegments() {
        val w = intArrayOf(100, 200)
        assertEquals(SegmentRect(0f, 100f), segmentRect(0f, w))
        assertEquals(SegmentRect(100f, 200f), segmentRect(1f, w))
        assertEquals(SegmentRect(50f, 150f), segmentRect(0.5f, w))
    }

    @Test fun indicatorRectClampsPosition() {
        val w = intArrayOf(100, 200)
        assertEquals(SegmentRect(0f, 100f), segmentRect(-3f, w))
        assertEquals(SegmentRect(100f, 200f), segmentRect(9f, w))
    }

    @Test fun releaseSelectsSegmentUnderPill() {
        val w = intArrayOf(100, 100, 100)
        assertEquals(1, segmentIndexAt(150f, w, false))
    }

    @Test fun restGeometryMatchesNative() {
        assertEquals(32f, SegmentedMetrics.TrackHeightDp)
        assertEquals(28f, SegmentedMetrics.TrackHeightDp - 2 * SegmentedMetrics.PillInsetDp)
    }

    @Test fun highlightFollowsSelectionUntilDragStartsThenRoundedPosition() {
        assertEquals(2, highlightedIndex(dragging = false, dragPos = 0.4f, selected = 2))
        assertEquals(0, highlightedIndex(dragging = true, dragPos = 0.49f, selected = 2))
        assertEquals(1, highlightedIndex(dragging = true, dragPos = 0.51f, selected = 2))
    }

    @Test fun highlightIsStableWhileDragPositionStaysInsideOneCell() {
        val seen = (0..40).map { highlightedIndex(dragging = true, dragPos = 1f + it * 0.01f, selected = 0) }.toSet()
        assertEquals(setOf(1), seen)
    }

    @Test fun lensGrowIsAdditiveNotProportionalToPillSize() {
        assertEquals(1f, segmentLensScale(0f, 294f, 26f, 3f), 1e-5f)
        assertEquals(1f + 78f / 294f, segmentLensScale(1f, 294f, 26f, 3f), 1e-5f)
        assertEquals(1f + 78f / 150f, segmentLensScale(1f, 150f, 26f, 3f), 1e-5f)
        assertEquals(1f, segmentLensScale(1f, 0f, 26f, 3f), 1e-5f)
    }
}
