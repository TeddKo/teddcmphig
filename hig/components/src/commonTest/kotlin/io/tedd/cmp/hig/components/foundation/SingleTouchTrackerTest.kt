package io.tedd.cmp.hig.components.foundation

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SingleTouchTrackerTest {
    private val t = SingleTouchTracker()

    @Test
    fun firstPointerPassesAndSecondIsBlocked() {
        assertTrue(t.accept(1, true))
        assertFalse(t.accept(2, true))
        assertTrue(t.accept(1, true))
        assertFalse(t.accept(2, true))
    }

    @Test
    fun secondStaysBlockedAfterFirstLifts() {
        t.accept(1, true)
        t.accept(2, true)
        assertTrue(t.accept(1, false))
        assertFalse(t.accept(2, true))
        assertFalse(t.accept(2, false))
        assertTrue(t.accept(3, true))
    }

    @Test
    fun idReusableAfterRelease() {
        t.accept(1, true)
        assertFalse(t.accept(2, true))
        t.accept(2, false)
        assertFalse(t.accept(2, true))
        t.accept(1, false)
        t.accept(2, false)
        assertTrue(t.accept(2, true))
    }

    @Test
    fun resetClearsState() {
        t.accept(1, true)
        t.accept(2, true)
        t.reset()
        assertTrue(t.accept(2, true))
        assertFalse(t.accept(1, true))
    }
}
