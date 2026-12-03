package io.tedd.cmp.hig.glass.snapshot

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BudgetScaleTest {
    @Test
    fun smallWindow_keepsScale() {
        assertEquals(1f, budgetScale(1f, 760, 305))
        assertEquals(0.25f, budgetScale(0.25f, 948, 296))
    }

    @Test
    fun wideTrackWindow_halvesUntilUnderBudget() {
        val s = budgetScale(1f, 1106, 315)
        assertEquals(0.5f, s)
        assertTrue(1106L * 315 * s * s <= MaxSnapshotPixels)
    }

    @Test
    fun hugeWindow_stopsAtQuarter() {
        assertEquals(0.25f, budgetScale(1f, 4000, 4000))
    }
}
