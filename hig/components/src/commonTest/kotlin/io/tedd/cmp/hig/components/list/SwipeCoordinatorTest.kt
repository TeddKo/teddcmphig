package io.tedd.cmp.hig.components.list

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SwipeCoordinatorTest {
    private val bounds = Rect(0f, 100f, 300f, 152f)

    @Test fun nothingOpenDoesNotDismiss() {
        assertFalse(SwipeCoordinator().dismissOutside(Offset(10f, 10f)))
    }

    @Test fun downOutsideOpenRowClosesAndConsumes() {
        val c = SwipeCoordinator()
        var closed = 0
        c.opened({ closed++ }, { bounds })
        assertTrue(c.dismissOutside(Offset(10f, 10f)))
        assertEquals(1, closed)
        assertFalse(c.dismissOutside(Offset(10f, 10f)))
    }

    @Test fun downInsideOpenRowIsLeftToTheRow() {
        val c = SwipeCoordinator()
        var closed = 0
        c.opened({ closed++ }, { bounds })
        assertFalse(c.dismissOutside(Offset(10f, 120f)))
        assertEquals(0, closed)
    }
}
