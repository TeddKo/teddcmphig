package io.tedd.cmp.hig.components.navigation

import io.tedd.cmp.hig.components.adaptive.HigSizeClass
import io.tedd.cmp.hig.components.adaptive.higSizeClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SplitLogicTest {
    @Test fun sizeClassSwitchesAt600() {
        assertEquals(HigSizeClass.Compact, higSizeClass(402f))
        assertEquals(HigSizeClass.Compact, higSizeClass(599.9f))
        assertEquals(HigSizeClass.Regular, higSizeClass(600f))
        assertEquals(HigSizeClass.Regular, higSizeClass(820f))
    }

    @Test fun compactCollapsesToStack() {
        val c = splitColumns(402f, hasContent = true, SplitVisibility.All)
        assertTrue(c.collapsed)
        assertFalse(c.sidebar || c.content || c.detail)
    }

    @Test fun regularTwoColumnShowsSidebarAndDetail() {
        val c = splitColumns(820f, hasContent = false, SplitVisibility.Automatic)
        assertEquals(SplitColumns(sidebar = true, content = false, detail = true, collapsed = false), c)
    }

    @Test fun regularThreeColumnAutomaticDropsSidebarBelow900() {
        val c = splitColumns(820f, hasContent = true, SplitVisibility.Automatic)
        assertEquals(SplitColumns(sidebar = false, content = true, detail = true, collapsed = false), c)
        val wide = splitColumns(1180f, hasContent = true, SplitVisibility.Automatic)
        assertEquals(SplitColumns(sidebar = true, content = true, detail = true, collapsed = false), wide)
    }

    @Test fun allForcesThreeColumnsWhenRegular() {
        assertTrue(splitColumns(820f, hasContent = true, SplitVisibility.All).sidebar)
    }

    @Test fun doubleColumnHidesSidebarOfThreeColumn() {
        val c = splitColumns(1180f, hasContent = true, SplitVisibility.DoubleColumn)
        assertEquals(SplitColumns(sidebar = false, content = true, detail = true, collapsed = false), c)
        assertTrue(splitColumns(1180f, hasContent = false, SplitVisibility.DoubleColumn).sidebar)
    }

    @Test fun detailOnlyShowsOnlyDetail() {
        assertEquals(SplitColumns(sidebar = false, content = false, detail = true, collapsed = false), splitColumns(1180f, true, SplitVisibility.DetailOnly))
    }

    @Test fun stackPushPopTwoLevels() {
        assertEquals(SplitColumn.Detail, stackPush(SplitColumn.Sidebar, hasContent = false, SplitColumn.Content))
        assertEquals(SplitColumn.Sidebar, stackPop(SplitColumn.Detail, hasContent = false))
        assertEquals(SplitColumn.Sidebar, stackPop(SplitColumn.Sidebar, hasContent = false))
    }

    @Test fun stackPushPopThreeLevels() {
        assertEquals(SplitColumn.Content, stackPush(SplitColumn.Sidebar, true, SplitColumn.Content))
        assertEquals(SplitColumn.Detail, stackPush(SplitColumn.Content, true, SplitColumn.Detail))
        assertEquals(SplitColumn.Content, stackPop(SplitColumn.Detail, true))
        assertEquals(SplitColumn.Sidebar, stackPop(SplitColumn.Content, true))
    }

    @Test fun pushNeverGoesBackward() {
        assertEquals(SplitColumn.Detail, stackPush(SplitColumn.Detail, true, SplitColumn.Sidebar))
    }

    @Test fun columnWidths() {
        assertEquals(320f, SplitMetrics.sidebarWidth(hasContent = false))
        assertEquals(280f, SplitMetrics.sidebarWidth(hasContent = true))
    }
}
