package io.tedd.cmp.hig.components.status

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StatusMathTest {
    @Test fun clampProgress() {
        assertEquals(0f, clampProgress(-1f))
        assertEquals(1f, clampProgress(2f))
        assertEquals(0.4f, clampProgress(0.4f))
        assertEquals(0f, clampProgress(Float.NaN))
    }

    @Test fun badgeLabelCapsAtMax() {
        assertEquals("7", badgeLabel(7))
        assertEquals("99", badgeLabel(99))
        assertEquals("99+", badgeLabel(100))
        assertEquals("9+", badgeLabel(10, max = 9))
        assertNull(badgeLabel(0))
        assertNull(badgeLabel(-3))
    }

    @Test fun spokeAlphaHeadAndTail() {
        // 네이티브 실측: 머리 0.87, 꼬리가 0.147 씩 감쇠하다 0.28 에서 멈춤(8 스포크)
        assertEquals(0.87f, spokeAlpha(spoke = 6, head = 6), 1e-3f)
        assertEquals(0.73f, spokeAlpha(5, 6), 1e-2f)
        assertEquals(0.43f, spokeAlpha(3, 6), 1e-2f)
        assertEquals(0.28f, spokeAlpha(2, 6), 1e-3f)
        assertEquals(0.28f, spokeAlpha(7, 6), 1e-3f)
        assertEquals(0.28f, spokeAlpha(0, 6), 1e-3f)
    }

    @Test fun spokeAlphaWrapsAround() {
        assertEquals(0.73f, spokeAlpha(7, 0), 1e-2f)
        assertEquals(0.87f, spokeAlpha(0, 0), 1e-3f)
    }

    @Test fun activityStepWrapsAfterSixteenFrames() {
        assertEquals(0, activityStep(0f))
        assertEquals(0, activityStep(0.062f))
        assertEquals(1, activityStep(0.0626f))
        assertEquals(15, activityStep(0.999f))
        assertEquals(0, activityStep(1f))
    }

    @Test fun activityStepRotationIsHalfSpoke() {
        assertEquals(22.5f, activityStepDegrees(1))
        assertEquals(0f, activityStepDegrees(16))
    }

    @Test fun indeterminateSegmentPingPongs() {
        val (s0, e0) = indeterminateSegment(0f)
        assertEquals(0f, s0, 1e-4f)
        assertEquals(INDETERMINATE_SEGMENT, e0 - s0, 1e-4f)
        val (s5, e5) = indeterminateSegment(0.5f)
        assertEquals(1f - INDETERMINATE_SEGMENT, s5, 1e-4f)
        assertEquals(1f, e5, 1e-4f)
        val (s1, _) = indeterminateSegment(1f)
        assertEquals(0f, s1, 1e-4f)
        assertTrue(indeterminateSegment(0.25f).first in 0f..1f)
    }
}
