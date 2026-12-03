package io.tedd.cmp.hig.components.selection

import kotlin.test.Test
import kotlin.test.assertEquals

class PageControlLogicTest {
    @Test fun fewPagesShowAllWithoutShrink() {
        assertEquals(0, pageWindowStart(5, 2, 7))
        assertEquals(5, pageVisibleCount(5, 7))
        for (s in 0 until 5) assertEquals(1f, pageDotScale(s, 5, 0, 5))
    }

    @Test fun windowFollowsCurrentAndClamps() {
        assertEquals(0, pageWindowStart(20, 0, 7))
        assertEquals(0, pageWindowStart(20, 3, 7))
        assertEquals(7, pageWindowStart(20, 10, 7))
        assertEquals(13, pageWindowStart(20, 19, 7))
    }

    @Test fun edgeDotsShrinkOnlyTowardHiddenPages() {
        assertEquals(1f, pageDotScale(0, 7, 0, 20))
        assertEquals(0.5f, pageDotScale(6, 7, 0, 20))
        assertEquals(0.75f, pageDotScale(5, 7, 0, 20))
        assertEquals(0.5f, pageDotScale(0, 7, 7, 20))
        assertEquals(0.5f, pageDotScale(6, 7, 7, 20))
        assertEquals(1f, pageDotScale(3, 7, 7, 20))
        assertEquals(1f, pageDotScale(6, 7, 13, 20))
    }

    @Test fun offsetMapsToPageAndClamps() {
        assertEquals(0, pageAtOffset(-50f, 17.6f, 10f, 5, 0))
        assertEquals(2, pageAtOffset(10f + 17.6f * 2.5f, 17.6f, 10f, 5, 0))
        assertEquals(4, pageAtOffset(9999f, 17.6f, 10f, 5, 0))
        assertEquals(9, pageAtOffset(10f + 17.6f * 2.5f, 17.6f, 10f, 7, 7))
    }

    @Test fun tapMovesOneStepTowardTappedSide() {
        assertEquals(4, pageAfterTap(tapSlot = 4, currentSlot = 2, current = 3, pageCount = 10))
        assertEquals(2, pageAfterTap(tapSlot = 0, currentSlot = 2, current = 3, pageCount = 10))
        assertEquals(9, pageAfterTap(tapSlot = 6, currentSlot = 6, current = 9, pageCount = 10))
        assertEquals(9, pageAfterTap(tapSlot = 8, currentSlot = 6, current = 9, pageCount = 10))
    }
}
