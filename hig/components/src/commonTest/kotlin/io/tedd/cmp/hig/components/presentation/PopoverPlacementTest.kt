package io.tedd.cmp.hig.components.presentation

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PopoverPlacementTest {
    private val container = Size(400f, 800f)
    private val size = Size(200f, 100f)
    private val anchor = Rect(150f, 300f, 250f, 340f)

    @Test fun topEdgePlacesBelowAnchorCentered() {
        val p = placePopover(anchor, size, container, PopoverEdge.Top)
        assertEquals(PopoverEdge.Top, p.edge)
        assertEquals(100f, p.rect.left)
        assertEquals(340f + PopoverMetrics.Gap, p.rect.top)
    }
    @Test fun bottomEdgePlacesAboveAnchor() {
        val p = placePopover(anchor, size, container, PopoverEdge.Bottom)
        assertEquals(PopoverEdge.Bottom, p.edge)
        assertEquals(300f - PopoverMetrics.Gap, p.rect.bottom)
    }
    @Test fun flipsWhenPreferredSideLacksRoom() {
        val low = Rect(150f, 700f, 250f, 740f)
        val p = placePopover(low, size, container, PopoverEdge.Top)
        assertEquals(PopoverEdge.Bottom, p.edge)
        assertTrue(p.rect.bottom <= low.top)
    }
    @Test fun clampsCrossAxisInsideContainer() {
        val edge = Rect(0f, 300f, 20f, 340f)
        val p = placePopover(edge, size, container, PopoverEdge.Top)
        assertEquals(PopoverMetrics.Margin, p.rect.left)
        val right = placePopover(Rect(380f, 300f, 400f, 340f), size, container, PopoverEdge.Top)
        assertEquals(400f - PopoverMetrics.Margin, right.rect.right)
    }
    private val wide = Size(800f, 800f)
    private val mid = Rect(400f, 300f, 500f, 340f)

    @Test fun leadingEdgePlacesRightOfAnchorInLtr() {
        val p = placePopover(mid, size, wide, PopoverEdge.Leading)
        assertEquals(PopoverEdge.Leading, p.edge)
        assertEquals(500f + PopoverMetrics.Gap, p.rect.left)
        assertEquals(320f - 50f, p.rect.top)
    }
    @Test fun leadingEdgeMirrorsInRtl() {
        val p = placePopover(mid, size, wide, PopoverEdge.Leading, rtl = true)
        assertEquals(400f - PopoverMetrics.Gap, p.rect.right)
    }
    @Test fun neitherSideFitsPicksRoomierAndClamps() {
        val tall = Size(200f, 700f)
        val p = placePopover(Rect(150f, 380f, 250f, 420f), tall, container, PopoverEdge.Top)
        assertTrue(p.rect.top >= PopoverMetrics.Margin && p.rect.bottom <= 800f - PopoverMetrics.Margin)
    }
    @Test fun compactWidthAdaptsToSheet() {
        assertEquals(false, usesPopover(390f, PopoverCompactAdaptation.Sheet))
        assertEquals(true, usesPopover(390f, PopoverCompactAdaptation.Popover))
        assertEquals(true, usesPopover(820f, PopoverCompactAdaptation.Sheet))
    }

    @Test fun arrowPointsAtAnchorCenterAndClampsToCardEdges() {
        val placed = placePopover(anchor, size, container, PopoverEdge.Top)
        val centered = popoverArrow(anchor, placed.rect, placed.edge, false, 20f)
        assertEquals(PopoverArrowSide.Top, centered.side)
        assertEquals(100f, centered.along)
        val clamped = popoverArrow(Rect(0f, 300f, 20f, 340f), placed.rect, placed.edge, false, 20f)
        assertEquals(20f, clamped.along)
    }

    @Test fun arrowSideFollowsRtlAndFlip() {
        val rect = Rect(0f, 0f, 200f, 100f)
        assertEquals(PopoverArrowSide.Left, popoverArrow(anchor, rect, PopoverEdge.Leading, false, 20f).side)
        assertEquals(PopoverArrowSide.Right, popoverArrow(anchor, rect, PopoverEdge.Leading, true, 20f).side)
        assertEquals(PopoverArrowSide.Bottom, popoverArrow(anchor, rect, PopoverEdge.Bottom, false, 20f).side)
    }
}
