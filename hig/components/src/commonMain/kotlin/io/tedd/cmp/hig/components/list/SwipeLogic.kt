package io.tedd.cmp.hig.components.list

/** 손을 뗀 뒤 행이 정착할 곳. [Full] 은 첫(바깥쪽) 액션 실행. */
enum class SwipeSettle { Closed, Open, Full }

/** 액션이 놓인 쪽. RTL 에서는 화면 방향이 반전된다. */
enum class SwipeEdge { Leading, Trailing }

/** 행 폭의 1/3 넘게 끌면 전체 스와이프(E §B 실측: 133-150dp / 408dp 구간 중 1/3 = 136). */
internal const val SWIPE_FULL_FRACTION = 1f / 3f

/** 열림 방향 속도(dp/s) 가 이 이상이면 거리와 무관하게 열고, 닫힘 방향이면 닫는다. 미측정 초기값. */
internal const val SWIPE_FLING_VELOCITY = 600f

/** 열림 폭을 넘은 상태에서 이 속도(dp/s) 이상이면 전체 스와이프로 확정한다. 미측정 초기값. */
internal const val SWIPE_FULL_FLING_VELOCITY = 2000f

/**
 * iOS 26.5 UIKit 목록 trailing 액션 실측(goldens/reports/swipe.md): 알약 63x44(행 52 안 위아래 4), 행 가장자리와 알약 12.67, 알약과 카드 바깥쪽 10.33,
 * 열림 시 행 이동 86. 알약 사이 간격은 미측정 초기값 8.
 */
internal const val SWIPE_ACTION_WIDTH = 63f
internal const val SWIPE_ACTION_GAP = 8f
internal const val SWIPE_ACTION_HEIGHT = 44f
internal const val SWIPE_INNER_GAP = 12.67f
internal const val SWIPE_OUTER_MARGIN = 10.33f

/** 액션 [count] 개가 열렸을 때 행이 움직이는 폭(dp). */
internal fun swipeActionsWidth(count: Int): Float =
    if (count <= 0) 0f else count * SWIPE_ACTION_WIDTH + (count - 1) * SWIPE_ACTION_GAP + SWIPE_INNER_GAP + SWIPE_OUTER_MARGIN

/**
 * 놓은 지점의 [offset](열린 방향 양수, dp)과 열림 방향 속도 [velocity](dp/s) 로 정착을 정한다.
 * 속도가 먼저 판정에 들어가고, 느리면 열림 폭의 절반으로 가른다.
 */
internal fun swipeSettle(offset: Float, velocity: Float, actionsWidth: Float, rowWidth: Float, allowsFullSwipe: Boolean): SwipeSettle {
    if (allowsFullSwipe) {
        if (offset >= rowWidth * SWIPE_FULL_FRACTION) return SwipeSettle.Full
        if (velocity >= SWIPE_FULL_FLING_VELOCITY && offset > actionsWidth) return SwipeSettle.Full
    }
    return when {
        velocity >= SWIPE_FLING_VELOCITY -> SwipeSettle.Open
        velocity <= -SWIPE_FLING_VELOCITY -> SwipeSettle.Closed
        offset >= actionsWidth / 2f -> SwipeSettle.Open
        else -> SwipeSettle.Closed
    }
}

/** iOS 식 고무줄: 한계 [dimension] 에 점근하는 저항 이동량. */
internal fun rubberBand(overdrag: Float, dimension: Float): Float {
    if (overdrag <= 0f) return 0f
    return (1f - 1f / (overdrag * 0.55f / dimension + 1f)) * dimension
}

/**
 * 손가락 이동량 [raw](열린 방향 양수)에서 행이 실제로 움직이는 양. 액션이 없으면 움직이지 않고,
 * 전체 스와이프가 허용되면 행 폭까지 1:1 로 따라오며, 아니면 열림 폭을 넘는 만큼 고무줄 저항이 걸린다.
 */
internal fun swipeOffset(raw: Float, actionsWidth: Float, rowWidth: Float, allowsFullSwipe: Boolean): Float = when {
    actionsWidth <= 0f || raw <= 0f -> 0f
    allowsFullSwipe -> minOf(raw, rowWidth)
    raw <= actionsWidth -> raw
    else -> actionsWidth + rubberBand(raw - actionsWidth, rowWidth)
}

/** 전체 스와이프 임계를 넘나드는 순간(양방향) 한 번 햅틱. */
internal fun crossedFullThreshold(prev: Float, cur: Float, rowWidth: Float): Boolean {
    val th = rowWidth * SWIPE_FULL_FRACTION
    return (prev < th) != (cur < th)
}

/** 화면 좌표 끌림 부호([dragSign] -1 = 왼쪽)로 드러나는 쪽. LTR 에서 왼쪽으로 끌면 트레일링, RTL 이면 반대. */
internal fun swipeEdgeFor(dragSign: Int, rtl: Boolean): SwipeEdge {
    val trailingWhenLeft = !rtl
    return if ((dragSign < 0) == trailingWhenLeft) SwipeEdge.Trailing else SwipeEdge.Leading
}
