package io.tedd.cmp.hig.components.presentation

import kotlin.test.Test
import kotlin.test.assertEquals

/** 시트 상태가 연속 델타를 하나도 빠뜨리지 않고 1:1 로 반영함을 고정한다(드래그 반쪽 속도 원인 후보에서 상태 로직을 배제). */
class SheetDragTest {
    private val medium = 1197f
    private val large = 2196f

    private fun state() = HigSheetState(SheetDetent.Medium).also {
        it.metrics = SheetMetrics(2280f, 84f, listOf(SheetDetent.Medium, SheetDetent.Large), listOf(medium, large))
    }

    @Test fun everyDeltaMovesHeightOneToOne() {
        val s = state()
        s.heightPx = medium
        repeat(24) { i ->
            s.dragBy(7f)
            assertEquals(medium + 7f * (i + 1), s.heightPx, 0.001f)
        }
    }
}
