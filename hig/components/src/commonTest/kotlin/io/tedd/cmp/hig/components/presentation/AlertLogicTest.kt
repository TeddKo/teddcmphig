package io.tedd.cmp.hig.components.presentation

import io.tedd.cmp.hig.components.action.HigButtonRole
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AlertLogicTest {
    private fun a(t: String, r: HigButtonRole = HigButtonRole.Normal) = AlertAction(t, r, true) {}

    @Test fun oneActionIsVertical() = assertEquals(AlertButtonLayout.Vertical, alertButtonLayout(1, 10f, 140f))
    @Test fun twoActionsAreHorizontal() = assertEquals(AlertButtonLayout.Horizontal, alertButtonLayout(2, 54f, 140f))
    @Test fun threeOrMoreAreVertical() {
        assertEquals(AlertButtonLayout.Vertical, alertButtonLayout(3, 10f, 140f))
        assertEquals(AlertButtonLayout.Vertical, alertButtonLayout(4, 10f, 140f))
    }
    @Test fun twoActionsWithOverflowingLabelStack() = assertEquals(AlertButtonLayout.Vertical, alertButtonLayout(2, 130f, 140f))

    @Test fun cancelLeadsWhenHorizontal() {
        val r = orderAlertActions(listOf(a("Save"), a("Cancel", HigButtonRole.Cancel)), AlertButtonLayout.Horizontal)
        assertEquals(listOf("Cancel", "Save"), r.map { it.title })
    }
    @Test fun cancelTrailsWhenVertical() {
        val r = orderAlertActions(listOf(a("Cancel", HigButtonRole.Cancel), a("Delete", HigButtonRole.Destructive), a("Save")), AlertButtonLayout.Vertical)
        assertEquals(listOf("Delete", "Save", "Cancel"), r.map { it.title })
    }
    @Test fun otherOrderIsStable() {
        val r = orderAlertActions(listOf(a("B"), a("A"), a("C")), AlertButtonLayout.Vertical)
        assertEquals(listOf("B", "A", "C"), r.map { it.title })
    }
    @Test fun moreThanThreeAlertActionsFail() {
        assertFailsWith<IllegalArgumentException> { requireAlertActionCount(4) }
        requireAlertActionCount(3)
    }
    @Test fun confirmationSeparatesCancel() {
        val (main, cancel) = splitConfirmationActions(listOf(a("Copy"), a("Delete", HigButtonRole.Destructive), a("Cancel", HigButtonRole.Cancel)))
        assertEquals(listOf("Copy", "Delete"), main.map { it.title })
        assertEquals("Cancel", cancel?.title)
    }
    @Test fun scrollNeededOnlyWhenOverflowing() {
        assertEquals(false, confirmationNeedsScroll(contentHeight = 300f, available = 800f))
        assertEquals(true, confirmationNeedsScroll(contentHeight = 900f, available = 800f))
    }
}
