package io.tedd.cmp.hig.components.input

import androidx.compose.foundation.text.input.TextFieldState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SearchFieldLogicTest {
    @Test fun cancelClearsQueryAndDeactivates() {
        val s = TextFieldState("hello")
        var active: Boolean? = null
        searchCancel(s) { active = it }
        assertEquals("", s.text.toString())
        assertEquals(false, active)
    }

    @Test fun cancelOnEmptyStillDeactivates() {
        val s = TextFieldState()
        var active: Boolean? = null
        searchCancel(s) { active = it }
        assertEquals(false, active)
    }

    @Test fun clearEmptiesQueryOnly() {
        val s = TextFieldState("abc")
        searchClear(s)
        assertEquals("", s.text.toString())
    }

    @Test fun clearButtonShowsWhenTextPresent() {
        assertTrue(searchClearVisible(hasText = true))
        assertFalse(searchClearVisible(hasText = false))
    }

    @Test fun cancelSlotOnlyWhileActive() {
        assertEquals(0f, searchCancelSlotDp(false))
        assertEquals(SearchCancelSizeDp + SearchCancelGapDp, searchCancelSlotDp(true))
    }

    @Test fun submitSendsCurrentTextAsTyped() {
        val s = TextFieldState("  query ")
        var sent: String? = null
        searchSubmit(s) { sent = it }
        assertEquals("  query ", sent)
    }

    @Test fun cancelOffsetSlidesFromRowEdge() {
        assertEquals(-SearchCancelGapDp, searchCancelOffsetDp(0f))
        assertEquals(0f, searchCancelOffsetDp(1f))
        assertEquals(-SearchCancelGapDp / 2, searchCancelOffsetDp(0.5f), 1e-6f)
    }

    @Test fun cancelNodeFadesInOnlyWhileActive() {
        assertEquals(0.4f, searchCancelNodeAlpha(true, 0.4f), 1e-6f)
        assertEquals(1f, searchCancelNodeAlpha(true, 1.2f))
        assertEquals(1f, searchCancelNodeAlpha(false, 0.4f))
    }

    @Test fun cancelGlyphDimsWhenPressedOrDeactivating() {
        assertEquals(1f, searchCancelGlyphAlpha(active = true, pressed = false))
        assertEquals(SearchCancelDimAlpha, searchCancelGlyphAlpha(active = true, pressed = true))
        assertEquals(SearchCancelDimAlpha, searchCancelGlyphAlpha(active = false, pressed = false))
    }
}
