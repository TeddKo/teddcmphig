package io.tedd.cmp.hig.components.foundation

import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LensLatchTest {
    /** 감쇠비 [zeta]·고유 진동수 [omega] 스프링의 [from] -> [to] 60fps 표본(넘침·되튐 포함). */
    private fun spring(from: Float, to: Float, zeta: Float, omega: Float): List<Float> {
        val wd = omega * sqrt(1 - zeta * zeta)
        return (0..60).map { i ->
            val t = i / 60.0
            val e = exp(-zeta * omega * t) * (cos(wd * t) + zeta * omega / wd * sin(wd * t))
            (to + (from - to) * e).toFloat()
        }
    }

    private fun shown(samples: List<Float>, rising: Boolean, start: Float): List<Float> {
        var s = start
        return samples.map { s = lensLatch(s, it, rising); s }
    }

    @Test fun pressStaysAtOneAfterOvershoot() {
        val raw = spring(0f, 1f, 0.55f, 28f)
        assertTrue(raw.any { it > 1f } && raw.zipWithNext().any { (a, b) -> a >= 1f && b < 1f })
        val out = shown(raw, true, 0f)
        assertTrue(out.zipWithNext().all { (a, b) -> b >= a })
        assertTrue(out.all { it in 0f..1f })
        assertEquals(1f, out.last())
    }

    @Test fun releaseStaysAtZeroAfterUndershoot() {
        val raw = spring(1f, 0f, 0.7f, 16.5f)
        assertTrue(raw.any { it < 0f })
        val out = shown(raw, false, 1f)
        assertTrue(out.zipWithNext().all { (a, b) -> b <= a })
        assertTrue(out.all { it in 0f..1f })
        assertEquals(0f, out.last())
    }

    @Test fun reversalContinuesFromCurrentValue() {
        assertEquals(0.4f, lensLatch(0.4f, 0.4f, true))
        assertEquals(0.5f, lensLatch(0.4f, 0.5f, true))
        assertEquals(0.3f, lensLatch(0.4f, 0.3f, false))
    }

}
