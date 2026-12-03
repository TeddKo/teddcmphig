package io.tedd.cmp.hig.components.presentation

import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import io.tedd.cmp.hig.tokens.motion.HigDurations
import io.tedd.cmp.hig.tokens.motion.MotionToken
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * iOS 26.5 프로브 `-mode motion-presentation`(goldens/ios-native/motion-presentation.jsonl) 의 CASpringAnimation 값과 토큰을 대조한다:
 * 알림 표시/해제 k522.35 c45.71(스케일 1.2->1 + 불투명도), 팝오버 열림 k331.90 c29.15, 닫힘 k283.97 c28.65.
 */
class PresentationMotionTest {
    private val conv: TwoWayConverter<Float, AnimationVector1D> = Float.VectorConverter

    private fun check(token: MotionToken, k: Float, c: Float) {
        assertEquals(k, token.spring.stiffness, k * 0.005f, "$token stiffness")
        assertEquals(c / (2 * sqrt(k)), token.spring.dampingRatio, 0.005f, "$token damping ratio")
    }

    @Test fun alertSpringMatchesProbe() = check(MotionToken.AlertAppear, 522.3503f, 45.70997f)
    @Test fun popoverOpenMatchesProbe() = check(MotionToken.PopoverOpen, 331.9007f, 29.14903f)
    @Test fun popoverCloseMatchesProbe() = check(MotionToken.PopoverClose, 283.9735f, 28.64757f)
    @Test fun alertScaleStartsAt1_2() = assertEquals(1.2f, HigDurations.AlertScaleFrom)

    private fun settleMs(t: MotionToken): Int {
        val s = spring<Float>(t.spring.dampingRatio, t.spring.stiffness, Spring.DefaultDisplacementThreshold).vectorize(conv)
        val a = conv.convertToVector(0f); val b = conv.convertToVector(1f); val v0 = conv.convertToVector(0f)
        val v = (0..2000).map { conv.convertFromVector(s.getValueFromNanos(it * 1_000_000L, a, b, v0)) }
        return v.indexOfLast { abs(it - 1f) > 0.001f } + 1
    }

    @Test fun settleTimesWithinProbeSettlingDuration() {
        assertTrue(settleMs(MotionToken.AlertAppear) in 400..550, "alert ${settleMs(MotionToken.AlertAppear)} (CA 0.5 s)")
        assertTrue(settleMs(MotionToken.PopoverOpen) in 450..560, "popover open ${settleMs(MotionToken.PopoverOpen)} (CA 0.532 s)")
        assertTrue(settleMs(MotionToken.PopoverClose) in 450..580, "popover close ${settleMs(MotionToken.PopoverClose)} (CA 0.549 s)")
    }
}
