package io.tedd.cmp.hig.components.selection

import kotlin.math.roundToInt

/** iOS 26.5 UISegmentedControl 실측(goldens/reports/segmented.md, K §5). 단위 dp(= pt). */
internal object SegmentedMetrics {
    const val TrackHeightDp = 32f
    const val PillInsetDp = 2f
    const val LabelSizeSp = 13f
    const val IconSizeDp = 17f
    const val DisabledAlpha = 0.33f

    /**
     * 눌림·드래그 렌즈 정점의 필 대비 증가량(dp). 시뮬레이터 영상 실측: 필 116.7x28 -> 140.7x43 이며 트랙 위아래로 각 6pt 돌출,
     * 필 98 폭 컨트롤에서는 좌우 각 약 13pt 돌출이라 배율이 아닌 필 폭과 무관한 가산량으로 둔다.
     */
    const val LensGrowWidthDp = 28f
    const val LensGrowHeightDp = 15f

    /** 눌린 렌즈에서 필 자리 바깥 돌출 띠의 밝힘 알파: iOS 26.5 영상 실측, 트랙 236 위 돌출 띠 243 (흰색 α 약 0.37), 필 자리는 변화 없음. */
    const val LensMarginTintAlpha = 0.37f
}

/** 논리 순서(LTR 기준) 세그먼트 영역: 왼쪽 가장자리 [left], 폭 [width] (px). */
internal data class SegmentRect(val left: Float, val width: Float)

/**
 * 세그먼트별 폭(px). [contentWidths] 가 있으면 내용 폭 비례, 없거나 합이 0 이면 균등.
 * 합은 항상 [total]. 균등 분배의 나머지는 뒤쪽 세그먼트가 1px 씩 받는다(네이티브 362 -> 120/121/121).
 */
internal fun segmentWidths(total: Int, count: Int, contentWidths: IntArray? = null): IntArray {
    val sum = contentWidths?.sum() ?: 0
    if (contentWidths == null || sum <= 0) {
        val base = total / count
        val extra = total % count
        return IntArray(count) { base + if (it >= count - extra) 1 else 0 }
    }
    var cum = 0
    var prev = 0
    return IntArray(count) { i ->
        cum += contentWidths[i]
        val edge = (total.toLong() * cum / sum.toDouble()).roundToInt()
        (edge - prev).also { prev = edge }
    }
}

/** 그리는 썸 위치. 드래그 중에는 [dragPos], 놓은 직후 정착 애니메이션이 [animated] 를 맞추기 전까지는 [handoff], 그 뒤에는 [animated]. */
internal fun shownThumbPosition(dragging: Boolean, dragPos: Float, handoff: Float?, animated: Float): Float =
    if (dragging) dragPos else handoff ?: animated

/** 강조(선택 모양) 인덱스: 끄는 동안은 필 위치를 반올림한 칸, 아니면 선택 인덱스. 구성 단계에서는 이 값을 파생 상태로 읽어 위치가 칸을 넘을 때만 재구성한다. */
internal fun highlightedIndex(dragging: Boolean, dragPos: Float, selected: Int): Int =
    if (dragging) dragPos.roundToInt() else selected

private fun mirror(x: Float, widths: IntArray, rtl: Boolean): Float = if (rtl) widths.sum() - x else x

/** 시각 좌표 [x] 아래 세그먼트 인덱스(논리 순서). 트랙 밖은 양끝으로 클램프, RTL 은 좌우 반전. */
internal fun segmentIndexAt(x: Float, widths: IntArray, rtl: Boolean): Int {
    val lx = mirror(x, widths, rtl)
    var edge = 0
    for (i in 0 until widths.size - 1) {
        edge += widths[i]
        if (lx < edge) return i
    }
    return widths.size - 1
}

/**
 * 드래그 중 필 위치를 분수 인덱스로: 세그먼트 중심 사이를 선형 보간, 첫/마지막 중심 밖은 클램프.
 * 필 중심이 손가락 x 를 따라가고 정수 값이 곧 그 세그먼트 중심에 필이 정확히 놓인 상태다.
 */
internal fun segmentPosition(x: Float, widths: IntArray, rtl: Boolean): Float {
    val lx = mirror(x, widths, rtl)
    var left = 0f
    var prevCenter = widths[0] / 2f
    if (lx <= prevCenter) return 0f
    for (i in 1 until widths.size) {
        left += widths[i - 1]
        val center = left + widths[i] / 2f
        if (lx <= center) return (i - 1) + (lx - prevCenter) / (center - prevCenter)
        prevCenter = center
    }
    return (widths.size - 1).toFloat()
}

/** 분수 인덱스 [position] 의 필 영역(세그먼트 영역 사이 선형 보간, 범위 클램프). */
internal fun segmentRect(position: Float, widths: IntArray): SegmentRect {
    val p = position.coerceIn(0f, (widths.size - 1).toFloat())
    val i = p.toInt().coerceAtMost(widths.size - 2).coerceAtLeast(0)
    val f = p - i
    val left = widths.take(i).sum().toFloat()
    val a = SegmentRect(left, widths[i].toFloat())
    if (widths.size == 1) return a
    val b = SegmentRect(left + widths[i], widths[i + 1].toFloat())
    return SegmentRect(a.left + (b.left - a.left) * f, a.width + (b.width - a.width) * f)
}

/** 눌림 진행도 [l] 에서 필 한 변 [sizePx] 가 [growDp] 만큼 커지는 렌즈 배율. 크기를 모르면 1. */
internal fun segmentLensScale(l: Float, sizePx: Float, growDp: Float, density: Float): Float =
    if (sizePx <= 0f) 1f else 1f + growDp * density * l / sizePx
