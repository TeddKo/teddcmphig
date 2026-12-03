package io.tedd.cmp.hig.components.selection

import kotlin.math.floor

internal fun pageVisibleCount(pageCount: Int, maxVisible: Int): Int = minOf(pageCount, maxVisible)

/** 현재 페이지가 창 가운데 오도록 하되 양끝에서 잘라낸 첫 보이는 페이지 인덱스. */
internal fun pageWindowStart(pageCount: Int, current: Int, maxVisible: Int): Int =
    (current - maxVisible / 2).coerceIn(0, maxOf(0, pageCount - maxVisible))

/** 슬롯 [slot] 의 점 배율. 숨은 페이지가 있는 쪽 가장자리 0.5, 그 안쪽 0.75(초기값, 미측정). */
internal fun pageDotScale(slot: Int, visible: Int, first: Int, pageCount: Int): Float {
    val hasBefore = first > 0
    val hasAfter = first + visible < pageCount
    return when {
        hasBefore && slot == 0 || hasAfter && slot == visible - 1 -> 0.5f
        hasBefore && slot == 1 || hasAfter && slot == visible - 2 -> 0.75f
        else -> 1f
    }
}

/** 시작 기준 가로 위치 [x] 가 가리키는 페이지. 범위 밖은 가장자리 슬롯. */
internal fun pageAtOffset(x: Float, pitch: Float, padding: Float, visible: Int, first: Int): Int =
    first + floor((x - padding) / pitch).toInt().coerceIn(0, visible - 1)

/** 탭: 현재 점의 어느 쪽을 눌렀는지에 따라 한 칸. 같은 점이면 그대로. */
internal fun pageAfterTap(tapSlot: Int, currentSlot: Int, current: Int, pageCount: Int): Int = when {
    tapSlot > currentSlot -> (current + 1).coerceAtMost(pageCount - 1)
    tapSlot < currentSlot -> (current - 1).coerceAtLeast(0)
    else -> current
}
