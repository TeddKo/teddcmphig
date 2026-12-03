package io.tedd.cmp.hig.components.selection

import kotlin.test.Test
import kotlin.test.assertEquals

/** 썸·칩 위치는 옛 끌기 경로(손가락 누적 이동 -> 위치)를 매 프레임 그대로 따라간다. 프레임마다 모델 값과 비교한다. */
class DragPathModelTest {
    private val frames = listOf(3f, 5f, -2f, 8f, 0f, 0f, -11f, 14f, 6f, -1f)

    @Test
    fun toggleThumbFollowsFingerEveryFrame() {
        val travel = 100f
        for (rtl in listOf(false, true)) {
            var sum = 0f
            for (dx in frames) {
                sum += dx
                val expected = ((0.4f + (if (rtl) -sum else sum) / travel)).coerceIn(0f, 1f)
                assertEquals(expected, toggleDragPosition(0.4f, sum, travel, rtl), 1e-6f)
            }
        }
    }

    @Test
    fun sliderThumbFollowsPointerEveryFrame() {
        val widthPx = 400f
        val thumb = 111f
        var x = 150f
        for (dx in frames) {
            x += dx
            val expected = ((x - thumb / 2) / (widthPx - thumb)).coerceIn(0f, 1f)
            assertEquals(expected, sliderPointerFraction(x, 0f, widthPx, thumb, false), 1e-6f)
        }
    }

    @Test
    fun segmentChipFollowsFingerEveryFrame() {
        val widths = intArrayOf(100, 100, 100)
        var x = 50f
        var last = -1f
        for (dx in frames) {
            x += dx
            val pos = segmentPosition(x, widths, false)
            assertEquals(((x - 50f) / 100f).coerceIn(0f, 2f), pos, 1e-5f)
            last = pos
        }
        assertEquals(true, last >= 0f)
    }
}
