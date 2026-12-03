package io.tedd.cmp.hig.glass.overscroll

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StretchMathTest {
    private val eps = 1e-4f

    @Test
    fun damp_zeroAndOddSymmetry() {
        assertEquals(0f, StretchMath.dampStretchVector(0f) + 0f)
        assertEquals(-StretchMath.dampStretchVector(0.4f), StretchMath.dampStretchVector(-0.4f), eps)
    }

    @Test
    fun damp_knownValues() {
        assertEquals(0.02374f, StretchMath.dampStretchVector(0.5f), eps)
        assertEquals(0.032f, StretchMath.dampStretchVector(1f), 1e-3f)
    }

    @Test
    fun damp_monotonic() {
        var prev = 0f
        for (i in 1..10) {
            val v = StretchMath.dampStretchVector(i / 10f)
            assertTrue(v > prev)
            prev = v
        }
    }

    @Test
    fun source_noOverscrollIsIdentity() {
        for (p in listOf(0f, 100f, 500f, 1000f)) assertEquals(p, StretchMath.sourceAt(p, 1000f, 0f), eps)
    }

    @Test
    fun source_anchorFixedAndEndMagnified() {
        val o = 0.03f
        assertEquals(0f, StretchMath.sourceAt(0f, 1000f, o), eps)
        assertEquals(1000f / (1f + o), StretchMath.sourceAt(1000f, 1000f, o), eps)
    }

    @Test
    fun slices_contiguousMonotonicAndCover() {
        val list = StretchMath.slices(1000f, 0.03f, 1)
        assertEquals(StretchMath.SliceCount, list.size)
        assertEquals(0f, list.first().out0, eps)
        assertEquals(1000f, list.last().out1, eps)
        list.zipWithNext().forEach { (a, b) ->
            assertEquals(a.out1, b.out0, eps)
            assertEquals(a.src1, b.src0, eps)
        }
        assertTrue(list.all { it.src1 > it.src0 })
    }

    @Test
    fun slices_endSideMirrorsStartSide() {
        val start = StretchMath.slices(1000f, 0.03f, 1)
        val end = StretchMath.slices(1000f, 0.03f, -1)
        assertEquals(1000f - start.first().out1, end.last().out0, eps)
        assertEquals(1000f - start.first().src1, end.last().src0, eps)
        assertEquals(1000f, end.last().out1, eps)
        end.zipWithNext().forEach { (a, b) -> assertEquals(a.out1, b.out0, eps) }
    }

    @Test
    fun flingDistance_growsWithVelocity() {
        val f = 0.015f
        assertTrue(StretchMath.flingDistance(4000f, 2f, f) > StretchMath.flingDistance(1000f, 2f, f))
        assertEquals(StretchMath.flingDistance(1500f, 2f, f), StretchMath.flingDistance(-1500f, 2f, f), eps)
    }
}
