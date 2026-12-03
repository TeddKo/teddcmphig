package io.tedd.cmp.hig.glass.overscroll

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AxisStretchTest {
    private fun axis() = AxisStretch().also { it.extent = 1000f }

    private fun settle(a: AxisStretch, maxSeconds: Float = 10f): Float {
        var t = 0f
        var peak = 0f
        while (a.isActive && t < maxSeconds) {
            a.step(0.016f)
            if (a.distance > peak) peak = a.distance
            t += 0.016f
        }
        return peak
    }

    @Test
    fun pull_accumulatesAndClampsToOne() {
        val a = axis()
        a.pull(1, 100f)
        assertEquals(0.1f, a.distance, 1e-5f)
        a.pull(1, 5000f)
        assertEquals(1f, a.distance)
    }

    @Test
    fun pull_otherSideIgnoredWhileStretched() {
        val a = axis()
        a.pull(1, 100f)
        a.pull(-1, 100f)
        assertEquals(1, a.side)
        assertEquals(0.1f, a.distance, 1e-5f)
    }

    @Test
    fun relax_consumesOnlyOpposingAndStopsAtZero() {
        val a = axis()
        a.pull(1, 100f)
        assertEquals(0f, a.relax(50f))
        assertEquals(-40f, a.relax(-40f), 1e-3f)
        assertEquals(-60f, a.relax(-500f), 1e-3f)
        assertFalse(a.isStretched)
    }

    @Test
    fun relax_endSideUsesPositiveDelta() {
        val a = axis()
        a.pull(-1, 200f)
        assertEquals(80f, a.relax(80f), 1e-3f)
        assertEquals(0.12f, a.distance, 1e-5f)
    }

    @Test
    fun release_springsBackToIdle() {
        val a = axis()
        a.pull(1, 300f)
        a.release()
        assertTrue(a.isActive)
        settle(a)
        assertFalse(a.isActive)
        assertEquals(0f, a.distance)
    }

    @Test
    fun release_withoutPullIsNoop() {
        val a = axis()
        a.release()
        assertFalse(a.isActive)
    }

    @Test
    fun absorb_grewThenReturns() {
        val a = axis()
        a.absorb(1, 3000f)
        assertEquals(3000f * StretchMath.OnAbsorbVelocityAdjustment, a.velocity)
        val peak = settle(a)
        assertTrue(peak > 0f)
        assertTrue(peak <= 1f)
        assertFalse(a.isActive)
    }

    @Test
    fun absorb_strongerVelocityStretchesMore() {
        val slow = axis().also { it.absorb(1, 1000f) }
        val fast = axis().also { it.absorb(1, 4000f) }
        assertTrue(settle(fast) > settle(slow))
    }

    @Test
    fun step_tooSmallDtIgnored() {
        val a = axis()
        a.pull(1, 300f)
        a.release()
        a.step(0.0005f)
        assertEquals(0.3f, a.distance, 1e-5f)
    }
}
