package io.tedd.cmp.hig.components.navigation

import kotlin.test.Test
import kotlin.test.assertEquals

class ToolbarLogicTest {
    private val g = ToolbarEntry.Group(48f)
    private val title = ToolbarEntry.Title(99f)
    private val sp = ToolbarEntry.Spacer

    @Test fun everythingFitsKeepsAllGroups() {
        val r = fitToolbar(listOf(g, sp, title, sp, g), available = 346f, gap = 8f, moreWidth = 48f)
        assertEquals(-1, r.overflowFrom)
        assertEquals(5, r.visible.size)
    }

    @Test fun overflowMovesTrailingGroupsIntoMore() {
        val groups = List(6) { ToolbarEntry.Group(48f) }
        val r = fitToolbar(groups, available = 200f, gap = 8f, moreWidth = 48f)
        assertEquals(2, r.visible.size)
        assertEquals(2, r.overflowFrom)
    }

    @Test fun spacerDoesNotCountTowardRequiredWidth() {
        val r = fitToolbar(listOf(g, sp, g), available = 104f, gap = 8f, moreWidth = 48f)
        assertEquals(-1, r.overflowFrom)
    }

    @Test fun titleDropsFirstWhenTight() {
        val r = fitToolbar(listOf(g, title, g), available = 110f, gap = 8f, moreWidth = 48f)
        assertEquals(listOf(ToolbarEntry.Group(48f), ToolbarEntry.Group(48f)), r.visible)
        assertEquals(-1, r.overflowFrom)
    }

    @Test fun adjacentSpacersCollapse() {
        assertEquals(listOf(sp, g, sp, g, sp), normalizeToolbar(listOf(sp, g, sp, sp, g, sp)))
    }

    @Test fun groupWidthIconsAre48AndTextAddsPadding() {
        assertEquals(48f, toolbarGroupWidth(listOf(ToolbarItemKind.Icon)))
        assertEquals(96f, toolbarGroupWidth(listOf(ToolbarItemKind.Icon, ToolbarItemKind.Icon)))
        assertEquals(99f, toolbarGroupWidth(listOf(ToolbarItemKind.Text(65f))))
    }
}
