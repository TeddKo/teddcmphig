package io.tedd.cmp.hig.components.selection

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.TwoWayConverter
import io.tedd.cmp.hig.tokens.motion.MotionToken
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** K §1/§2 실측 대비(정착 = CA settlingDuration 기준 0.1%): 토큰 스프링을 0->1 로 풀었을 때의 정착 시간과 렌즈 정점 크기. */
class ToggleMotionTest {
    private val conv: TwoWayConverter<Float, AnimationVector1D> = Float.VectorConverter

    private fun samples(token: MotionToken, from: Float = 0f, to: Float = 1f, stepMs: Int = 1, endMs: Int = 2000): List<Float> {
        val s = spring<Float>(token.spring.dampingRatio, token.spring.stiffness, Spring.DefaultDisplacementThreshold).vectorize(conv)
        val a = conv.convertToVector(from)
        val b = conv.convertToVector(to)
        val v0 = conv.convertToVector(0f)
        return (0..endMs step stepMs).map { conv.convertFromVector(s.getValueFromNanos(it * 1_000_000L, a, b, v0)) }
    }

    private fun settleMs(v: List<Float>, tol: Float = 0.001f): Int = v.indexOfLast { kotlin.math.abs(it - 1f) > tol } + 1

    @Test fun toggleOnSettlesAroundOneSecond() {
        val t = settleMs(samples(MotionToken.ToggleOn))
        assertTrue(t in 900..1100, "settle=$t ms (K: 1.0 s)")
    }

    @Test fun toggleOffSettlesAroundSixTenthsOfASecond() {
        val t = settleMs(samples(MotionToken.ToggleOff))
        assertTrue(t in 500..700, "settle=$t ms (K: 0.6 s)")
    }

    @Test fun lensPressPeaksNearNativeTapPeak() {
        val v = samples(MotionToken.SliderThumbPress, endMs = 400)
        val peak = v.max()
        val peakMs = v.indexOf(peak)
        val w = ToggleMetrics.ThumbWidthDp + (ToggleMetrics.LensWidthDp - ToggleMetrics.ThumbWidthDp) * peak
        val h = ToggleMetrics.ThumbHeightDp + (ToggleMetrics.LensHeightDp - ToggleMetrics.ThumbHeightDp) * peak
        assertEquals(60.6f, w, 60.6f * 0.03f, "peak width $w (K: 60.6)")
        assertEquals(40.1f, h, 40.1f * 0.05f, "peak height $h (K: 40.1)")
        assertTrue(peakMs in 110..150, "peak at $peakMs ms (K: 120-130)")
    }
}
