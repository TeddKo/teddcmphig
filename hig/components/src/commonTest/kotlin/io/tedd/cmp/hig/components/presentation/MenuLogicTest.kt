package io.tedd.cmp.hig.components.presentation

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MenuLogicTest {
    private val window = Size(402f, 874f)
    private val panel = Size(236f, 168f)

    @Test fun opensDownFromTriggerTopStart() {
        val p = menuPlacement(Rect(20f, 100f, 80f, 140f), panel, window, margin = 8f, rtl = false)
        assertEquals(20f, p.x); assertEquals(100f, p.y)
        assertFalse(p.flippedUp); assertFalse(p.endAligned)
    }

    @Test fun flipsUpWhenBottomOverflows() {
        val p = menuPlacement(Rect(20f, 800f, 80f, 840f), panel, window, 8f, false)
        assertTrue(p.flippedUp)
        assertEquals(840f - 168f, p.y)
    }

    @Test fun staysDownAtExactFit() {
        val top = 874f - 8f - 168f
        val p = menuPlacement(Rect(20f, top, 80f, top + 40f), panel, window, 8f, false)
        assertFalse(p.flippedUp); assertEquals(top, p.y)
    }

    @Test fun endAlignsWhenRightOverflows() {
        val p = menuPlacement(Rect(330f, 100f, 390f, 140f), panel, window, 8f, false)
        assertTrue(p.endAligned)
        assertEquals(390f - 236f, p.x)
    }

    @Test fun rtlStartIsRightEdge() {
        val p = menuPlacement(Rect(300f, 100f, 380f, 140f), panel, window, 8f, rtl = true)
        assertEquals(380f - 236f, p.x); assertFalse(p.endAligned)
    }

    @Test fun rtlFlipsToLeftEdgeWhenLeftOverflows() {
        val p = menuPlacement(Rect(10f, 100f, 60f, 140f), panel, window, 8f, rtl = true)
        assertTrue(p.endAligned)
        assertEquals(10f, p.x)
    }

    @Test fun picksRoomierSideAndClampsWhenNeitherFits() {
        val tall = Size(236f, 900f)
        val p = menuPlacement(Rect(20f, 400f, 80f, 440f), tall, window, 8f, false)
        assertEquals(8f, p.y)
    }

    @Test fun clampsHorizontallyWhenPanelWiderThanRoom() {
        val p = menuPlacement(Rect(0f, 100f, 40f, 140f), Size(500f, 100f), window, 8f, false)
        assertEquals(8f, p.x)
    }

    @Test fun contextMenuGoesBelowTargetThenAbove() {
        val below = contextMenuPlacement(Rect(20f, 200f, 120f, 300f), panel, window, 8f, 8f)
        assertEquals(308f, below.y); assertFalse(below.flippedUp)
        val above = contextMenuPlacement(Rect(20f, 700f, 120f, 800f), panel, window, 8f, 8f)
        assertEquals(700f - 8f - 168f, above.y); assertTrue(above.flippedUp)
    }

    @Test fun contextMenuAlignsToNearerSideOfTarget() {
        val left = contextMenuPlacement(Rect(20f, 200f, 120f, 300f), panel, window, 8f, 8f)
        assertEquals(20f, left.x)
        val right = contextMenuPlacement(Rect(280f, 200f, 380f, 300f), panel, window, 8f, 8f)
        assertEquals(380f - 236f, right.x); assertTrue(right.endAligned)
    }

    private val rows = listOf(
        MenuRowHit(Rect(0f, 0f, 236f, 40f), true),
        MenuRowHit(Rect(0f, 40f, 236f, 80f), false),
        MenuRowHit(Rect(0f, 80f, 236f, 120f), true),
    )

    @Test fun dragHitPicksEnabledRowUnderPointer() {
        assertEquals(0, menuHitRow(rows, Offset(100f, 10f)))
        assertEquals(2, menuHitRow(rows, Offset(100f, 100f)))
    }

    @Test fun dragHitSkipsDisabledAndOutside() {
        assertEquals(-1, menuHitRow(rows, Offset(100f, 60f)))
        assertEquals(-1, menuHitRow(rows, Offset(300f, 10f)))
        assertEquals(-1, menuHitRow(rows, Offset(100f, 500f)))
    }

    @Test fun dragHitBoundaryBelongsToLowerRow() {
        assertEquals(2, menuHitRow(rows, Offset(100f, 80f)))
        assertEquals(-1, menuHitRow(rows, Offset(100f, 120f)))
    }

    @Test fun hapticFiresOnlyWhenEnteringNewEnabledRow() {
        assertTrue(menuDragCrossed(-1, 0))
        assertTrue(menuDragCrossed(0, 2))
        assertFalse(menuDragCrossed(2, 2))
        assertFalse(menuDragCrossed(2, -1))
        assertFalse(menuDragCrossed(-1, -1))
    }

    @Test fun flattenSkipsCollapsedSubmenuChildren() {
        val scope = HigMenuScopeImpl().apply {
            item("A") {}
            section("S") { item("B") {} }
            submenu("More") { item("C") {}; item("D") {} }
        }
        val closed = flattenMenu(scope.nodes, emptySet())
        assertEquals(listOf("A", "S", "B", "More"), closed.map { it.title })
        val open = flattenMenu(scope.nodes, setOf(0))
        assertEquals(listOf("A", "S", "B", "More", "C", "D"), open.map { it.title })
        assertTrue(open[4].indented)
    }

    @Test fun separatorsMarkSectionStartsExceptFirst() {
        val scope = HigMenuScopeImpl().apply {
            section { item("A") {} }
            section("T") { item("B") {} }
        }
        val rows = flattenMenu(scope.nodes, emptySet())
        assertFalse(rows[0].separatorAbove)
        assertTrue(rows.first { it.title == "T" }.separatorAbove)
    }

    @Test fun submenuInsideSubmenuRejected() {
        assertFailsWith<IllegalStateException> {
            HigMenuScopeImpl().apply { submenu("A") { submenu("B") {} } }
        }
    }

    @Test fun controlRowOnlyCollectsItems() {
        val scope = HigMenuScopeImpl().apply { controlRow(MenuRowLayout.Small) { item("x") {}; item("y") {} } }
        val r = flattenMenu(scope.nodes, emptySet()).single()
        assertEquals(2, r.cells.size)
    }

    @Test fun tallMenuStaysAttachedBelowTriggerTop() {
        val room = menuRoomHeight(Rect(880f, 220f, 924f, 264f), windowH = 635f, margin = 8f)
        assertEquals(407f, room)
        val p = menuPlacement(Rect(880f, 220f, 924f, 264f), Size(236f, room), Size(867f, 635f), margin = 8f, rtl = false)
        assertEquals(220f, p.y); assertFalse(p.flippedUp)
    }

    @Test fun tallMenuNearBottomOpensUpFromTriggerBottom() {
        assertEquals(492f, menuRoomHeight(Rect(880f, 460f, 924f, 500f), windowH = 635f, margin = 8f))
    }
}
