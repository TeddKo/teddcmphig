package io.tedd.cmp.hig.components.selection

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ToggleLogicTest {
    @Test fun dragMovesProportionallyToTravel() {
        assertEquals(0.5f, toggleDragPosition(start = 0f, dragPx = 11f, travelPx = 22f, rtl = false), 1e-6f)
    }

    @Test fun dragIsClampedToTrack() {
        assertEquals(1f, toggleDragPosition(0.8f, 100f, 22f, false))
        assertEquals(0f, toggleDragPosition(0.2f, -100f, 22f, false))
    }

    @Test fun rtlInvertsDragDirection() {
        assertEquals(0f, toggleDragPosition(start = 0.5f, dragPx = 11f, travelPx = 22f, rtl = true), 1e-6f)
        assertEquals(1f, toggleDragPosition(start = 0.5f, dragPx = -11f, travelPx = 22f, rtl = true), 1e-6f)
    }

    @Test fun tapFlipsState() {
        assertTrue(toggleSettle(checked = false, dragged = false, position = 0f))
        assertFalse(toggleSettle(checked = true, dragged = false, position = 1f))
    }

    @Test fun dragPastHalfTurnsOnAndBeforeHalfTurnsOff() {
        assertTrue(toggleSettle(checked = false, dragged = true, position = 0.51f))
        assertFalse(toggleSettle(checked = true, dragged = true, position = 0.49f))
    }

    @Test fun dragWithoutCrossingKeepsState() {
        assertFalse(toggleSettle(checked = false, dragged = true, position = 0.3f))
        assertTrue(toggleSettle(checked = true, dragged = true, position = 0.7f))
    }

    @Test fun thumbRestGeometryMatchesNative() {
        assertEquals(22f, ToggleMetrics.TravelDp, 1e-6f)
        assertEquals(2f + 37f + 22f + 2f, ToggleMetrics.TrackWidthDp, 1e-6f)
    }

    @Test fun releaseFrameKeepsDragPositionUntilSettleStarts() {
        assertEquals(0.2f, shownThumbPosition(dragging = true, dragPos = 0.2f, handoff = null, animated = 1f), 1e-6f)
        assertEquals(0.2f, shownThumbPosition(dragging = false, dragPos = 0.2f, handoff = 0.2f, animated = 1f), 1e-6f)
        assertEquals(0.4f, shownThumbPosition(dragging = false, dragPos = 0.2f, handoff = null, animated = 0.4f), 1e-6f)
    }
}
