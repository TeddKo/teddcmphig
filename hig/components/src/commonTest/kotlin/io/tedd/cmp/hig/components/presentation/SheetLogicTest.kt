package io.tedd.cmp.hig.components.presentation

import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** iPhone 17 Pro @3x: 컨테이너 2622px, 상단 인셋 186px(62pt). 중간 = 52.5%, 큼 = 컨테이너 - 인셋. */
class SheetLogicTest {
    private val container = 2622f
    private val top = 186f
    private val density = 3f
    private val medium = 0.525f * container
    private val large = container - top

    private fun heights(vararg d: SheetDetent) = SheetMath.heights(d.toList(), container, top, density)

    @Test fun resolvesDetentHeights() {
        assertEquals(medium, SheetMath.resolve(SheetDetent.Medium, container, top, density), 0.01f)
        assertEquals(large, SheetMath.resolve(SheetDetent.Large, container, top, density), 0.01f)
        assertEquals(0.3f * container, SheetMath.resolve(SheetDetent.Fraction(0.3f), container, top, density), 0.01f)
        assertEquals(600f, SheetMath.resolve(SheetDetent.Height(200.dp), container, top, density), 0.01f)
    }

    @Test fun capsHeightsAtLarge() {
        assertEquals(large, SheetMath.resolve(SheetDetent.Fraction(1.5f), container, top, density), 0.01f)
        assertEquals(large, SheetMath.resolve(SheetDetent.Height(2000.dp), container, top, density), 0.01f)
    }

    @Test fun heightsAreAscendingAndDistinct() {
        val h = heights(SheetDetent.Large, SheetDetent.Medium, SheetDetent.Fraction(2f))
        assertEquals(listOf(medium, large), h)
    }

    @Test fun settleKeepsNearestDetentWhenAtRest() {
        val h = heights(SheetDetent.Medium, SheetDetent.Large)
        assertEquals(0, SheetMath.settle(medium + 10f, 0f, h, dismissible = true))
        assertEquals(1, SheetMath.settle(large - 10f, 0f, h, dismissible = true))
    }

    @Test fun settleSplitsAtMidpoint() {
        val h = heights(SheetDetent.Medium, SheetDetent.Large)
        val mid = (medium + large) / 2
        assertEquals(0, SheetMath.settle(mid - 1f, 0f, h, true))
        assertEquals(1, SheetMath.settle(mid + 1f, 0f, h, true))
    }

    @Test fun flingUpFromMediumGoesLarge() {
        val h = heights(SheetDetent.Medium, SheetDetent.Large)
        assertEquals(1, SheetMath.settle(medium, 3000f, h, true))
    }

    @Test fun flingDownFromLargeGoesMediumNotHidden() {
        val h = heights(SheetDetent.Medium, SheetDetent.Large)
        assertEquals(0, SheetMath.settle(large, -3000f, h, true))
    }

    @Test fun slowDragBelowHalfOfLowestDismisses() {
        val h = heights(SheetDetent.Medium, SheetDetent.Large)
        assertEquals(SheetMath.HIDE, SheetMath.settle(medium / 2 - 5f, 0f, h, true))
        assertEquals(0, SheetMath.settle(medium / 2 + 5f, 0f, h, true))
    }

    @Test fun fastFlingDownFromMediumDismisses() {
        val h = heights(SheetDetent.Medium, SheetDetent.Large)
        assertEquals(SheetMath.HIDE, SheetMath.settle(medium, -6000f, h, true))
    }

    @Test fun nonDismissibleNeverHides() {
        val h = heights(SheetDetent.Medium, SheetDetent.Large)
        assertEquals(0, SheetMath.settle(10f, -9000f, h, dismissible = false))
    }

    @Test fun singleDetentDismissesOnlyPastHalf() {
        val h = heights(SheetDetent.Medium)
        assertEquals(0, SheetMath.settle(medium, 0f, h, true))
        assertEquals(SheetMath.HIDE, SheetMath.settle(medium * 0.4f, 0f, h, true))
    }

    @Test fun rubberBandIsMonotonicAndBounded() {
        var prev = 0f
        for (x in listOf(10f, 100f, 500f, 5000f)) {
            val r = SheetMath.rubber(x, 1000f)
            assertTrue(r > prev && r < x.coerceAtLeast(1f) + 1f && r < 1000f)
            prev = r
        }
        assertEquals(0f, SheetMath.rubber(0f, 1000f))
    }

    @Test fun dragFollowsFingerWithinRangeAndResistsAbove() {
        val h = heights(SheetDetent.Medium, SheetDetent.Large)
        assertEquals(medium + 40f, SheetMath.dragHeight(medium + 40f, h, true, container), 0.01f)
        val above = SheetMath.dragHeight(large + 400f, h, true, container)
        assertTrue(above > large && above < large + 400f)
    }

    @Test fun dragBelowLowestResistsWhenNotDismissible() {
        val h = heights(SheetDetent.Medium, SheetDetent.Large)
        val below = SheetMath.dragHeight(medium - 400f, h, false, container)
        assertTrue(below < medium && below > medium - 400f)
        assertEquals(medium - 400f, SheetMath.dragHeight(medium - 400f, h, true, container), 0.01f)
    }

    @Test fun scrimIsConstantOncePresentedAndScalesWithPresentation() {
        assertEquals(0.20f, SheetMath.scrim(medium, medium, dark = false), 1e-4f)
        assertEquals(0.20f, SheetMath.scrim(large, medium, dark = false), 1e-4f)
        assertEquals(0.48f, SheetMath.scrim(large, medium, dark = true), 1e-4f)
        assertEquals(0.10f, SheetMath.scrim(medium / 2, medium, dark = false), 1e-4f)
        assertEquals(0f, SheetMath.scrim(0f, medium, dark = false))
    }

    @Test fun expansionProgressSpansLowestToHighest() {
        val h = heights(SheetDetent.Medium, SheetDetent.Large)
        assertEquals(0f, SheetMath.expansion(medium, h))
        assertEquals(1f, SheetMath.expansion(large, h))
        assertEquals(0.5f, SheetMath.expansion((medium + large) / 2, h), 1e-4f)
        assertEquals(1f, SheetMath.expansion(300f, heights(SheetDetent.Medium)))
    }

    @Test fun insetsShrinkToZeroTowardLarge() {
        val h = heights(SheetDetent.Medium, SheetDetent.Large)
        assertEquals(1f, SheetMath.floatingness(medium, h, large))
        assertEquals(0f, SheetMath.floatingness(large, h, large))
        assertEquals(1f, SheetMath.floatingness(medium, heights(SheetDetent.Medium), large))
        assertEquals(0f, SheetMath.floatingness(large, heights(SheetDetent.Large), large))
    }

    // 중첩 스크롤 인계 규칙. dy = 손가락 이동(px, 아래 +). 반환 = 시트가 소비하는 dy.

    @Test fun nestedUpDragExpandsSheetBeforeContentScrolls() {
        assertEquals(-100f, SheetMath.nestedPre(-100f, medium, large))
        assertEquals(-(large - medium), SheetMath.nestedPre(-5000f, medium, large), 0.01f)
    }

    @Test fun nestedUpDragAtLargeLeavesEverythingToContent() {
        assertEquals(0f, SheetMath.nestedPre(-100f, large, large))
    }

    @Test fun nestedDownDragIsNotTakenBeforeContent() {
        assertEquals(0f, SheetMath.nestedPre(100f, large, large))
        assertEquals(0f, SheetMath.nestedPre(100f, medium, large))
    }

    @Test fun nestedLeftoverDownDragLowersSheetDownToFloor() {
        assertEquals(100f, SheetMath.nestedPost(100f, large, floor = medium))
        assertEquals(large - medium, SheetMath.nestedPost(5000f, large, floor = medium), 0.01f)
        assertEquals(0f, SheetMath.nestedPost(50f, medium, floor = medium))
    }

    @Test fun nestedLeftoverUpDragIsIgnored() {
        assertEquals(0f, SheetMath.nestedPost(-50f, large, floor = 0f))
    }

    @Test fun imeExpandsToLargestOnceAndRestoresAfter() {
        assertEquals(1, SheetMath.imeTarget(imeVisible = true, current = 0, last = 1))
        assertEquals(1, SheetMath.imeTarget(imeVisible = true, current = 1, last = 1))
        assertEquals(null, SheetMath.imeRestore(imeWasExpanded = false, previous = 0))
        assertEquals(0, SheetMath.imeRestore(imeWasExpanded = true, previous = 0))
    }

    @Test fun contentBottomInsetShrinksByFloatingGapButNeverBelowZero() {
        assertEquals(144f, sheetContentBottomInset(144f, 24f, 0f))
        assertEquals(120f, sheetContentBottomInset(144f, 24f, 1f))
        assertEquals(0f, sheetContentBottomInset(10f, 24f, 1f))
        assertEquals(0f, sheetContentBottomInset(0f, 24f, 0.5f))
    }
}

class SheetPrewarmTest {
    private fun bucket(v: Float, step: Float) = (v / step).roundToInt()

    @Test
    fun floatingSamplesVisitEveryQuantizedRadiusPairOfTheDrag() {
        val step = 2f / 3f
        val samples = sheetPrewarmFloatings(38f, 48f, 62f, 48f, step)
        fun pair(fl: Float) = bucket(38f + 10f * fl, step) to bucket(62f - 14f * fl, step)
        val warmed = samples.map(::pair).toSet()
        val swept = (0 until 10000).map { pair((it + 0.5f) / 10000f) }.toSet()
        assertTrue(warmed.containsAll(swept), "missing ${swept - warmed}")
    }

    @Test
    fun flushBottomHasNoBottomBreakpoints() {
        val step = 2f / 3f
        val samples = sheetPrewarmFloatings(38f, 48f, 0f, 0f, step)
        val swept = (0 until 10000).map { bucket(38f + 10f * (it + 0.5f) / 10000f, step) }.toSet()
        assertTrue(samples.map { bucket(38f + 10f * it, step) }.toSet().containsAll(swept))
    }
}
