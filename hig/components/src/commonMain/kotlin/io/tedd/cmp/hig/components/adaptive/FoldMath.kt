package io.tedd.cmp.hig.components.adaptive

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalWindowInfo
import kotlin.math.max

/** 가로 방향 구간(로컬 px, [start] <= [end]). */
internal data class FoldSpan(val start: Float, val end: Float) {
    val size: Float get() = end - start
}

/** 구간 [FoldSpan] 으로 나뉜 두 페인의 폭. [start] 가 레이아웃 방향의 시작 쪽(LTR 왼쪽, RTL 오른쪽). */
internal data class FoldPanes(val start: Float, val gap: Float, val end: Float)

private const val EdgeTolerance = 0.5f

/**
 * 폭 [width] 인 컨테이너(윈도우 좌표 x 시작 [originX])를 안쪽에서 가로지르는 세로 division 의 로컬 구간.
 * 세로 = 높이가 폭 이상인 영역. 컨테이너 가장자리에 닿거나 벗어나면(나누지 못하면) 무시한다.
 */
internal fun HigFoldState.verticalGap(originX: Float, width: Float): FoldSpan? {
    for (r in divisions) {
        if (r.height < r.width) continue
        val s = r.left - originX
        val e = r.right - originX
        if (s > EdgeTolerance && e < width - EdgeTolerance && e > s) return FoldSpan(s, e)
    }
    return null
}

internal fun FoldSpan.panes(width: Float, rtl: Boolean): FoldPanes {
    val before = start
    val after = width - end
    return if (rtl) FoldPanes(after, size, before) else FoldPanes(before, size, after)
}

/** 한 페인만 쓸 때의 물리 구간: 더 넓은 페인, 같으면 레이아웃 방향 시작 쪽. */
internal fun FoldSpan.singlePane(width: Float, rtl: Boolean): FoldSpan {
    val left = FoldSpan(0f, start)
    val right = FoldSpan(end, width)
    return when {
        left.size > right.size -> left
        right.size > left.size -> right
        rtl -> right
        else -> left
    }
}

/** 윈도우 좌우 가장자리에 붙은 occlusion 이 차지하는 폭(물리 좌/우). 여러 개면 가장자리별 최댓값. */
internal data class FoldEdgeInsets(val left: Float, val right: Float)

internal fun HigFoldState.edgeInsets(windowWidth: Float): FoldEdgeInsets {
    var left = 0f
    var right = 0f
    val half = windowWidth / 2f
    for (r: Rect in occlusions) {
        if (r.isEmpty) continue
        if (r.left <= EdgeTolerance && r.right <= half) left = max(left, r.right)
        else if (r.right >= windowWidth - EdgeTolerance && r.left >= half) right = max(right, windowWidth - r.left)
    }
    return FoldEdgeInsets(left, right)
}

/** 시트 가로 범위. 기본은 좌우 인셋 안쪽 전체, division 이 있으면 떠 있는 정도([floating] 0..1)만큼 한 페인으로 모은다. */
internal fun sheetHorizontalBounds(width: Float, insetLeft: Float, insetRight: Float, gap: FoldSpan?, floating: Float, rtl: Boolean): FoldSpan {
    val full = FoldSpan(insetLeft, (width - insetRight).coerceAtLeast(insetLeft))
    if (gap == null || floating <= 0f) return full
    val pane = gap.singlePane(width, rtl)
    val ps = pane.start.coerceIn(full.start, full.end)
    val pe = pane.end.coerceIn(ps, full.end)
    return FoldSpan(full.start + (ps - full.start) * floating, full.end + (pe - full.end) * floating)
}

/** [HigFoldState.occlusions] 중 윈도우 좌우 가장자리 것을 [WindowInsets] 로(물리 좌/우). */
@Composable
internal fun higOcclusionInsets(): WindowInsets {
    val fold = LocalHigFold.current
    val width = LocalWindowInfo.current.containerSize.width.toFloat()
    return remember(fold, width) {
        val e = fold.edgeInsets(width)
        WindowInsets(left = e.left.toInt(), right = e.right.toInt())
    }
}

/** iOS 브리지의 원시 값 -> [HigFoldState]. [rects] 는 left, top, right, bottom 포인트 4개씩, [scale] 은 포인트->px 배율. */
internal fun foldStateFromBridge(posture: Int, angle: Double, occlusions: List<Double>, divisions: List<Double>, scale: Float): HigFoldState {
    fun rects(v: List<Double>) = (0 until v.size / 4).map {
        Rect((v[it * 4] * scale).toFloat(), (v[it * 4 + 1] * scale).toFloat(), (v[it * 4 + 2] * scale).toFloat(), (v[it * 4 + 3] * scale).toFloat())
    }
    val p = when (posture) {
        1 -> HigPosture.Closed
        2 -> HigPosture.HalfOpened
        3 -> HigPosture.Flat
        else -> HigPosture.Unknown
    }
    return HigFoldState(p, if (angle.isNaN()) null else angle.toFloat(), rects(occlusions), rects(divisions))
}
