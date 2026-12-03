package io.tedd.cmp.hig.components.list

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ListLogicTest {
    @Test fun positionOfRowsInSection() {
        assertEquals(RowPosition.Single, rowPosition(0, 1))
        assertEquals(RowPosition.First, rowPosition(0, 3))
        assertEquals(RowPosition.Middle, rowPosition(1, 3))
        assertEquals(RowPosition.Last, rowPosition(2, 3))
        assertEquals(RowPosition.First, rowPosition(0, 2))
        assertEquals(RowPosition.Last, rowPosition(1, 2))
    }

    @Test fun cardStylesHideSeparatorOnLastRow() {
        for (s in listOf(HigListStyle.InsetGrouped, HigListStyle.Grouped)) {
            assertTrue(showsSeparator(s, RowPosition.First))
            assertTrue(showsSeparator(s, RowPosition.Middle))
            assertFalse(showsSeparator(s, RowPosition.Last))
            assertFalse(showsSeparator(s, RowPosition.Single))
        }
    }

    @Test fun plainShowsSeparatorOnEveryRowAndSidebarNone() {
        for (p in RowPosition.entries) {
            assertTrue(showsSeparator(HigListStyle.Plain, p))
            assertFalse(showsSeparator(HigListStyle.Sidebar, p))
        }
    }

    @Test fun separatorStartsAtTextStart() {
        assertEquals(16.dp, separatorStartInset(hasIcon = false))
        assertEquals(56.dp, separatorStartInset(hasIcon = true))
    }

    @Test fun separatorEndsInsideCardOnlyForInsetGrouped() {
        assertEquals(16.dp, separatorEndInset(HigListStyle.InsetGrouped))
        assertEquals(0.dp, separatorEndInset(HigListStyle.Plain))
        assertEquals(0.dp, separatorEndInset(HigListStyle.Grouped))
    }

    @Test fun cornersFollowPositionOnlyForInsetGrouped() {
        assertEquals(RowCorners(true, true), rowCorners(HigListStyle.InsetGrouped, RowPosition.Single))
        assertEquals(RowCorners(true, false), rowCorners(HigListStyle.InsetGrouped, RowPosition.First))
        assertEquals(RowCorners(false, false), rowCorners(HigListStyle.InsetGrouped, RowPosition.Middle))
        assertEquals(RowCorners(false, true), rowCorners(HigListStyle.InsetGrouped, RowPosition.Last))
        assertEquals(RowCorners(false, false), rowCorners(HigListStyle.Grouped, RowPosition.Single))
        assertEquals(RowCorners(false, false), rowCorners(HigListStyle.Plain, RowPosition.First))
    }

    @Test fun sideMarginOnlyForInsetGrouped() {
        assertEquals(16.dp, rowSideMargin(HigListStyle.InsetGrouped))
        assertEquals(0.dp, rowSideMargin(HigListStyle.Grouped))
        assertEquals(0.dp, rowSideMargin(HigListStyle.Plain))
    }

    @Test fun sectionRunsFlattenToRowIndices() {
        val runs = listOf(SectionRun(2), SectionRun(3))
        assertEquals(5, runs.sumOf { it.count })
        assertEquals(0 to 0, locateRow(runs, 0))
        assertEquals(0 to 1, locateRow(runs, 1))
        assertEquals(1 to 0, locateRow(runs, 2))
        assertEquals(1 to 2, locateRow(runs, 4))
    }
}
