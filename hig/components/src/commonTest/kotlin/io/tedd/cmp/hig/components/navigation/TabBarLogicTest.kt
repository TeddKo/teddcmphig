package io.tedd.cmp.hig.components.navigation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TabBarLogicTest {
    @Test fun platterWidthMatchesNative290WithSearch() {
        assertEquals(290f, tabPlatterWidth(402f, hasSearch = true))
        assertEquals(360f, tabPlatterWidth(402f, hasSearch = false))
    }

    @Test fun itemPitchAndLensWidthMatchNative() {
        assertEquals(272f / 3, tabPitch(290f, 3), 1e-3f)
        assertEquals(100.667f, tabLensWidth(290f, 3), 1e-2f)
        assertEquals(78f, tabLensWidth(290f, 4), 1e-3f)
    }

    @Test fun widthsFillTrackWithRemainderOnTail() {
        val w = tabWidths(290, 3, 9)
        assertEquals(272, w.sum())
        assertEquals(listOf(90, 91, 91), w.toList())
    }

    @Test fun hitTestLtrAndRtl() {
        val w = tabWidths(290, 3, 9)
        assertEquals(0, tabIndexAt(10f, w, rtl = false))
        assertEquals(1, tabIndexAt(100f, w, rtl = false))
        assertEquals(2, tabIndexAt(500f, w, rtl = false))
        assertEquals(2, tabIndexAt(10f, w, rtl = true))
        assertEquals(0, tabIndexAt(500f, w, rtl = true))
    }

    @Test fun dragPositionInterpolatesBetweenCentersAndClamps() {
        val w = tabWidths(290, 3, 9)
        assertEquals(0f, tabDragPosition(-50f, w, rtl = false))
        assertEquals(0f, tabDragPosition(w[0] / 2f, w, rtl = false), 1e-4f)
        assertEquals(1f, tabDragPosition(w[0] + w[1] / 2f, w, rtl = false), 1e-3f)
        assertEquals(2f, tabDragPosition(9999f, w, rtl = false))
        assertEquals(2f, tabDragPosition(-50f, w, rtl = true))
    }

    @Test fun lensRectCenteredOnItemAndInsidePlatter() {
        val (l, w) = tabLensRect(0f, 290f, 3)
        assertEquals(4f, l, 1e-2f)
        assertEquals(100.667f, w, 1e-2f)
        val (l2, w2) = tabLensRect(2f, 290f, 3)
        assertEquals(286f, l2 + w2, 1e-2f)
    }

    @Test fun widthsUseTrackInsetInPixelsAtFractionalDensity() {
        val d = 3.5f
        val platter = (299f * d).toInt()
        val inset = (9f * d).toInt()
        val w = tabWidths(platter, 3, inset)
        assertEquals(platter - 2 * inset, w.sum())
    }

    @Test fun lensBoundsKeepInsetInsidePlatterAtAnyIndexAndDensity() {
        for (d in listOf(1f, 2f, 2.625f, 3f, 3.5f)) {
            val platter = (299f * d).toInt()
            val inset = (9f * d).toInt()
            val widths = tabWidths(platter, 3, inset)
            val lensInset = 4f * d
            for (pos in listOf(0f, 0.5f, 1f, 1.5f, 2f)) {
                val r = io.tedd.cmp.hig.components.selection.segmentRect(pos, widths)
                val lw = r.width + 10f * d
                val left = tabLensLeft(inset + r.left + r.width / 2f, lw, platter.toFloat(), lensInset)
                assertTrue(left >= lensInset - 1e-3f, "d=$d pos=$pos left=$left")
                assertTrue(left + lw <= platter - lensInset + 1e-3f, "d=$d pos=$pos right=${left + lw}")
            }
        }
    }

    @Test fun lensLeftShiftsInwardWhenPressGrowsPastEdge() {
        assertEquals(0f, tabLensLeft(50f, 140f, 290f, 0f), 1e-3f)
        assertEquals(150f, tabLensLeft(280f, 140f, 290f, 0f), 1e-3f)
        assertEquals(100f, tabLensLeft(170f, 140f, 290f, 0f), 1e-3f)
    }

    @Test fun minimizeAfterTravelDownAndRestoreAfterTravelUp() {
        var s = TabMinimizeState()
        s = s.onScroll(delta = 10f, atTop = false)
        assertFalse(s.minimized)
        s = s.onScroll(delta = TabBarMetrics.MinimizeTravel, atTop = false)
        assertTrue(s.minimized)
        s = s.onScroll(delta = -10f, atTop = false)
        assertTrue(s.minimized)
        s = s.onScroll(delta = -TabBarMetrics.MinimizeTravel, atTop = false)
        assertFalse(s.minimized)
    }

    @Test fun directionReversalResetsTravel() {
        var s = TabMinimizeState()
        s = s.onScroll(20f, false).onScroll(-5f, false).onScroll(20f, false)
        assertFalse(s.minimized)
        s = s.onScroll(10f, false)
        assertTrue(s.minimized)
    }

    @Test fun atTopAlwaysExpands() {
        val s = TabMinimizeState(minimized = true).onScroll(delta = -1f, atTop = true)
        assertFalse(s.minimized)
        assertFalse(TabMinimizeState().onScroll(delta = 100f, atTop = true).minimized)
    }

    @Test fun tapExpandsAndClearsTravel() {
        val s = TabMinimizeState(minimized = true, travel = 5f).expand()
        assertFalse(s.minimized)
        assertEquals(0f, s.travel)
    }

    @Test fun minimizedGeometryIs48At28Margin() {
        assertEquals(48f, TabBarMetrics.MinimizedSize)
        assertEquals(28f, TabBarMetrics.MinimizedMargin)
        assertEquals(48f, tabBarLerp(62f, 48f, 1f))
        assertEquals(62f, tabBarLerp(62f, 48f, 0f))
    }

    @Test fun bottomBarExtraKeepsPlatter21AboveScreenBottom() {
        assertEquals(21f, tabBarBottomExtra(0f))
        assertEquals(0f, tabBarBottomExtra(34f))
        assertEquals(13f, tabBarDropBelowInset(34f))
        assertEquals(0f, tabBarDropBelowInset(10f))
    }

    @Test fun platterScaleIsOneAtRestAndGrowsByPressGrowWhenPressed() {
        assertEquals(1f, tabPlatterScale(0f, 580f, 2f))
        assertEquals((580f + 32f) / 580f, tabPlatterScale(1f, 580f, 2f), 1e-6f)
        assertEquals(1f + 16f / 290f * 0.5f, tabPlatterScale(0.5f, 290f, 1f), 1e-6f)
        assertEquals(tabPlatterScale(1f, 290f, 1f), tabPlatterScale(2f, 290f, 1f))
    }

    @Test fun panelOffsetIsEaseOutScaledToTwoDpAndSymmetric() {
        assertEquals(2f, TabBarMetrics.PanelOffsetMax)
        assertEquals(0f, tabPanelOffset(0f, 1000f, 2f))
        assertEquals(4f, tabPanelOffset(1000f, 1000f, 2f), 1e-4f)
        assertEquals(4f, tabPanelOffset(5000f, 1000f, 2f), 1e-4f)
        assertEquals(-4f, tabPanelOffset(-5000f, 1000f, 2f), 1e-4f)
        val mid = tabPanelOffset(500f, 1000f, 2f)
        assertTrue(mid > 2f && mid < 4f)
        assertTrue(tabPanelOffset(100f, 1000f, 1f) <= 1f)
        assertEquals(-mid, tabPanelOffset(-500f, 1000f, 2f), 1e-5f)
        assertEquals(0f, tabPanelOffset(10f, 0f, 2f))
    }

    @Test fun chipLayerIsIdentityAtRestAndGuardsEmptyChip() {
        val rest = tabChipLayer(1f, 100f, 50f, 0f, 60f, 150f)
        assertEquals(1f, rest.scaleX)
        assertEquals(1f, rest.scaleY)
        assertEquals(0f, rest.translationX, 1e-6f)
        assertEquals(1f, tabChipLayer(1.05f, 0f, 50f, 16f, 60f, 150f).scaleX)
    }

    @Test fun chipLayerKeepsPlatterSpaceThenAddsGrowth() {
        val s = tabPlatterScale(1f, 290f, 1f)
        val l = tabChipLayer(s, 100.67f, 54f, 16f, 54.3f, 145f)
        assertEquals(s * 100.67f + 16f, l.scaleX * 100.67f, 1e-3f)
        assertEquals(s * 54f + 16f, l.scaleY * 54f, 1e-3f)
        assertEquals((s - 1f) * (54.3f - 145f), l.translationX, 1e-4f)
    }

    @Test fun chipAtTab0ProtrudesFourDpTopBottomAndLeftOfPressedPlatter() {
        val platterW = 289.7f
        val s = tabPlatterScale(1f, platterW, 1f)
        val chipW = 100.6f
        val chipH = 54f
        val cx = 4f + chipW / 2f
        val px = platterW / 2f
        val t = tabChipLayer(s, chipW, chipH, 16f, cx, px)
        val chipLeft = cx + t.translationX - t.scaleX * chipW / 2f
        val platterLeft = px - s * px
        assertEquals(4.7f, platterLeft - chipLeft, 1.2f)
        val platterH = 62f * s
        val chipHeight = t.scaleY * chipH
        assertEquals(4f, (chipHeight - platterH) / 2f, 0.6f)
    }

    @Test fun chipLeftMatchesLensLeftAndMirrorsInRtl() {
        val widths = tabWidths(290, 3, 9)
        val ltr = tabChipLeft(0f, widths, 9, false, 290f, 100f, 4f)
        assertEquals(4f, ltr, 1e-3f)
        val rtl = tabChipLeft(0f, widths, 9, true, 290f, 100f, 4f)
        assertEquals(290f - 4f - 100f, rtl, 1.5f)
    }

    @Test fun lensExcessIsZeroInsideItemCentersAndSignedOutside() {
        val w = tabWidths(290, 3, 9)
        assertEquals(0f, tabLensExcess(w[0] / 2f + 1f, w, rtl = false))
        assertEquals(0f, tabLensExcess(w.sum() - w[2] / 2f - 1f, w, rtl = false))
        assertEquals(-30f, tabLensExcess(w[0] / 2f - 30f, w, rtl = false), 1e-3f)
        assertEquals(40f, tabLensExcess(w.sum() - w[2] / 2f + 40f, w, rtl = false), 1e-3f)
        assertEquals(-30f, tabLensExcess(w[2] / 2f - 30f, w, rtl = true), 1e-3f)
        assertEquals(0f, tabLensExcess(10f, IntArray(0), rtl = false))
    }

    @Test fun lensOvershootSaturatesAtEightDpAndIsSymmetricAndMonotonic() {
        assertEquals(0f, tabLensOvershoot(0f, 3f))
        assertEquals(8f * 3f, tabLensOvershoot(48f * 3f, 3f), 1e-4f)
        assertEquals(8f * 3f, tabLensOvershoot(900f, 3f), 1e-4f)
        assertEquals(-8f * 3f, tabLensOvershoot(-900f, 3f), 1e-4f)
        var prev = 0f
        for (e in 1..48) {
            val v = tabLensOvershoot(e * 3f, 3f)
            assertTrue(v >= prev, "e=$e")
            prev = v
        }
        assertTrue(tabLensOvershoot(48f, 1f) in 6f..9f)
    }

    @Test fun lensLeftAddsOvershootBeyondPlatterEdges() {
        assertEquals(4f - 8f, tabLensLeft(54f, 100f, 290f, 4f, -8f), 1e-3f)
        assertEquals(186f + 8f, tabLensLeft(236f, 100f, 290f, 4f, 8f), 1e-3f)
        val widths = tabWidths(290, 3, 9)
        val left = tabChipLeft(0f, widths, 9, false, 290f, 100f, 4f, -8f)
        assertEquals(-4f, left, 1e-3f)
    }

    @Test fun scrollDeltaIgnoresOffsetJumpFromScrollerSwitch() {
        assertEquals(0f, tabScrollDelta(offsetPx = 900, prevPx = 0, sameSource = false, density = 3f))
        assertEquals(10f, tabScrollDelta(offsetPx = 130, prevPx = 100, sameSource = true, density = 3f))
        val s = TabMinimizeState().onScroll(tabScrollDelta(900, 0, sameSource = false, density = 3f), atTop = false)
        assertFalse(s.minimized)
    }

    @Test fun tabCountWarning() {
        assertTrue(tabCountExceedsGuideline(6))
        assertFalse(tabCountExceedsGuideline(5))
    }
}
