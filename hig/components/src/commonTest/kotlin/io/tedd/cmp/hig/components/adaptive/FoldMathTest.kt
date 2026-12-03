package io.tedd.cmp.hig.components.adaptive

import androidx.compose.ui.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FoldMathTest {
    private val hinge = Rect(400f, 0f, 440f, 1000f)
    private val fold = HigFoldState(HigPosture.HalfOpened, null, divisions = listOf(hinge))

    @Test fun verticalGapIsLocalToContainerOrigin() {
        assertEquals(FoldSpan(400f, 440f), fold.verticalGap(0f, 840f))
        assertEquals(FoldSpan(300f, 340f), fold.verticalGap(100f, 740f))
    }

    @Test fun gapIgnoredWhenHorizontalOrOutsideOrOnEdge() {
        val horizontal = HigFoldState(HigPosture.HalfOpened, null, divisions = listOf(Rect(0f, 500f, 840f, 540f)))
        assertNull(horizontal.verticalGap(0f, 840f))
        assertNull(fold.verticalGap(0f, 400f))
        assertNull(fold.verticalGap(420f, 400f))
        assertNull(HigFoldState.None.verticalGap(0f, 840f))
    }

    @Test fun panesAlignWithDivisionLtr() {
        val p = FoldSpan(400f, 440f).panes(840f, rtl = false)
        assertEquals(FoldPanes(400f, 40f, 400f), p)
        assertEquals(840f, p.start + p.gap + p.end)
    }

    @Test fun panesMirrorInRtl() {
        val p = FoldSpan(300f, 340f).panes(840f, rtl = true)
        assertEquals(FoldPanes(500f, 40f, 300f), p)
        assertEquals(840f, p.start + p.gap + p.end)
    }

    @Test fun singlePanePicksWiderThenStartSide() {
        assertEquals(FoldSpan(340f, 840f), FoldSpan(300f, 340f).singlePane(840f, rtl = false))
        assertEquals(FoldSpan(0f, 500f), FoldSpan(500f, 540f).singlePane(840f, rtl = true))
        assertEquals(FoldSpan(0f, 400f), FoldSpan(400f, 440f).singlePane(840f, rtl = false))
        assertEquals(FoldSpan(440f, 840f), FoldSpan(400f, 440f).singlePane(840f, rtl = true))
    }

    @Test fun sheetBoundsClampToPaneWhenFloatingAndRelaxWhenLarge() {
        val gap = FoldSpan(400f, 440f)
        assertEquals(FoldSpan(0f, 400f), sheetHorizontalBounds(840f, 0f, 0f, gap, 1f, rtl = false))
        assertEquals(FoldSpan(0f, 840f), sheetHorizontalBounds(840f, 0f, 0f, gap, 0f, rtl = false))
        assertEquals(FoldSpan(0f, 620f), sheetHorizontalBounds(840f, 0f, 0f, gap, 0.5f, rtl = false))
        assertEquals(FoldSpan(440f, 840f), sheetHorizontalBounds(840f, 0f, 0f, gap, 1f, rtl = true))
        assertEquals(FoldSpan(0f, 840f), sheetHorizontalBounds(840f, 0f, 0f, null, 1f, rtl = false))
    }

    @Test fun sheetBoundsRespectEdgeInsetsInsidePane() {
        assertEquals(FoldSpan(20f, 400f), sheetHorizontalBounds(840f, 20f, 84f, FoldSpan(400f, 440f), 1f, rtl = false))
        assertEquals(FoldSpan(20f, 756f), sheetHorizontalBounds(840f, 20f, 84f, null, 1f, rtl = false))
    }

    @Test fun edgeInsetsMergeByMaxPerEdgeAndIgnoreMiddleAndInnerRects() {
        val f = HigFoldState(
            HigPosture.Closed, null,
            occlusions = listOf(
                Rect(756f, 0f, 840f, 174f), Rect(780f, 0f, 840f, 40f), Rect(399.7f, 29.3f, 436.7f, 66.3f),
                Rect(0f, 0f, 30f, 100f), Rect(410f, 0f, 430f, 1000f),
            ),
        )
        assertEquals(FoldEdgeInsets(30f, 84f), f.edgeInsets(840f))
        assertEquals(FoldEdgeInsets(0f, 0f), HigFoldState.None.edgeInsets(840f))
    }

    @Test fun bridgeValuesMapToPxRectsAndPosture() {
        val s = foldStateFromBridge(1, 0.0, listOf(382.0, 0.0, 466.0, 174.0), emptyList(), 3f)
        assertEquals(HigPosture.Closed, s.posture)
        assertEquals(0f, s.angleRadians)
        assertEquals(listOf(Rect(1146f, 0f, 1398f, 522f)), s.occlusions)
        val open = foldStateFromBridge(3, 3.14, emptyList(), listOf(100.0, 0.0, 110.0, 50.0), 2f)
        assertEquals(HigPosture.Flat, open.posture)
        assertEquals(3.14f, open.angleRadians)
        assertEquals(listOf(Rect(200f, 0f, 220f, 100f)), open.divisions)
        assertEquals(HigPosture.HalfOpened, foldStateFromBridge(2, Double.NaN, emptyList(), emptyList(), 1f).posture)
        assertEquals(HigPosture.Unknown, foldStateFromBridge(0, Double.NaN, emptyList(), emptyList(), 1f).posture)
    }
}
