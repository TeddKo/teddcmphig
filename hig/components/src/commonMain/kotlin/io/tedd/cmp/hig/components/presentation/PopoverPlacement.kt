package io.tedd.cmp.hig.components.presentation

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size

/** 말풍선이 앵커에 붙는 변. [Top] = 팝오버가 앵커 아래에 놓이고 그 윗변이 앵커를 향한다(SwiftUI `arrowEdge: .top`). */
enum class PopoverEdge { Top, Bottom, Leading, Trailing }

enum class PopoverCompactAdaptation { Sheet, Popover }

internal object PopoverMetrics {
    /** 앵커와 팝오버 사이(실측: point 앵커 중심에서 14pt 아래). */
    const val Gap = 14f
    const val Margin = 8f
    const val Radius = 38f
    /** 실측: SwiftUI `.padding()`(16) 로 준 콘텐츠 둘레에 iOS 가 더하는 안쪽 여백(81pt 높이 = 22 + 2*(16+13.5)). */
    const val ContentInset = 13.5f
    const val CompactWidthDp = 600f
    /** iOS 26.5 네이티브 프로브 실측 화살표 높이·폭. */
    const val ArrowHeight = 12f
    const val ArrowWidth = 28f
    /** 화살표 끝이 상자 모서리 곡선 위로 올라가지 않도록 변 양끝에서 띄우는 거리(반경 + 화살표 반폭). */
    const val ArrowInset = Radius + ArrowWidth / 2f
}

internal class PopoverPlacement(val rect: Rect, val edge: PopoverEdge)

internal fun usesPopover(containerWidthDp: Float, adaptation: PopoverCompactAdaptation): Boolean =
    adaptation == PopoverCompactAdaptation.Popover || containerWidthDp >= PopoverMetrics.CompactWidthDp

private fun PopoverEdge.opposite() = when (this) {
    PopoverEdge.Top -> PopoverEdge.Bottom
    PopoverEdge.Bottom -> PopoverEdge.Top
    PopoverEdge.Leading -> PopoverEdge.Trailing
    PopoverEdge.Trailing -> PopoverEdge.Leading
}

/**
 * 앵커 상자 [anchor] 에 대한 팝오버 [size] 위치. 선호 변에 자리가 없고 반대편에 있으면 뒤집고, 둘 다 없으면 더 넓은 쪽에 붙인 뒤
 * 컨테이너 안으로 밀어 넣는다. 교차 축은 앵커 중심에 맞추되 가장자리 여백 [margin] 안으로 클램프. 좌표는 모두 px.
 */
internal fun placePopover(
    anchor: Rect, size: Size, container: Size, preferred: PopoverEdge,
    rtl: Boolean = false, margin: Float = PopoverMetrics.Margin, gap: Float = PopoverMetrics.Gap,
): PopoverPlacement {
    fun physical(e: PopoverEdge) = when (e) { // 팝오버가 앵커의 어느 쪽에 놓이는지 -> 'below'/'above'/'left'/'right' 를 Edge 로 환산
        PopoverEdge.Leading -> if (rtl) PopoverEdge.Trailing else PopoverEdge.Leading
        PopoverEdge.Trailing -> if (rtl) PopoverEdge.Leading else PopoverEdge.Trailing
        else -> e
    }
    fun room(e: PopoverEdge): Float = when (physical(e)) {
        PopoverEdge.Top -> container.height - anchor.bottom - gap - margin
        PopoverEdge.Bottom -> anchor.top - gap - margin
        PopoverEdge.Leading -> container.width - anchor.right - gap - margin
        else -> anchor.left - gap - margin
    }
    fun need(e: PopoverEdge) = if (e == PopoverEdge.Top || e == PopoverEdge.Bottom) size.height else size.width
    val edge = when {
        room(preferred) >= need(preferred) -> preferred
        room(preferred.opposite()) >= need(preferred.opposite()) -> preferred.opposite()
        room(preferred.opposite()) > room(preferred) -> preferred.opposite()
        else -> preferred
    }
    val c = anchor.center
    val raw = when (physical(edge)) {
        PopoverEdge.Top -> Offset(c.x - size.width / 2, anchor.bottom + gap)
        PopoverEdge.Bottom -> Offset(c.x - size.width / 2, anchor.top - gap - size.height)
        PopoverEdge.Leading -> Offset(anchor.right + gap, c.y - size.height / 2)
        else -> Offset(anchor.left - gap - size.width, c.y - size.height / 2)
    }
    val x = raw.x.coerceIn(margin, maxOf(margin, container.width - margin - size.width))
    val y = raw.y.coerceIn(margin, maxOf(margin, container.height - margin - size.height))
    return PopoverPlacement(Rect(Offset(x, y), size), edge)
}

/** 화살표가 붙는 상자의 변. */
internal enum class PopoverArrowSide { Top, Bottom, Left, Right }

/** 상자 안 좌표의 화살표: 붙는 [side] 와 그 변을 따라간 끝 위치 [along](px). */
internal data class PopoverArrow(val side: PopoverArrowSide, val along: Float)

/**
 * 앵커 [anchor] 곁에 [placed] 로 놓인 상자의 화살표. 끝은 앵커 중심을 향하되 변 양끝에서 [inset] 안쪽으로 클램프한다.
 * [edge] 는 [placePopover] 가 돌려준 실제 변(뒤집힘 반영), 좌표는 모두 px.
 */
internal fun popoverArrow(anchor: Rect, placed: Rect, edge: PopoverEdge, rtl: Boolean, inset: Float): PopoverArrow {
    val side = when (edge) {
        PopoverEdge.Top -> PopoverArrowSide.Top
        PopoverEdge.Bottom -> PopoverArrowSide.Bottom
        PopoverEdge.Leading -> if (rtl) PopoverArrowSide.Right else PopoverArrowSide.Left
        PopoverEdge.Trailing -> if (rtl) PopoverArrowSide.Left else PopoverArrowSide.Right
    }
    val horizontal = side == PopoverArrowSide.Top || side == PopoverArrowSide.Bottom
    val length = if (horizontal) placed.width else placed.height
    val target = if (horizontal) anchor.center.x - placed.left else anchor.center.y - placed.top
    val along = if (length >= 2f * inset) target.coerceIn(inset, length - inset) else length / 2f
    return PopoverArrow(side, along)
}
