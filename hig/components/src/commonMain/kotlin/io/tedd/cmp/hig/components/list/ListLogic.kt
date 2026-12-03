package io.tedd.cmp.hig.components.list

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class HigListStyle { InsetGrouped, Grouped, Plain, Sidebar }

/** 섹션 안 행의 위치. 카드 모서리·구분선 판정에 쓴다. */
enum class RowPosition { Single, First, Middle, Last }

internal data class RowCorners(val top: Boolean, val bottom: Boolean)

/** 한 섹션 안에서 연속한 행 묶음(`row` 1개 또는 `rows(count)`). Lazy 가상화를 위해 행을 미리 펼치지 않는다. */
internal class SectionRun(val count: Int)

/** iOS 26.5 SwiftUI List 실측(goldens/reports/list.md): insetGrouped 셀 좌우 마진 16, 행 52.33(구분선 1pt 포함), 구분선은 텍스트 시작점부터 카드 오른쪽 16 앞까지. */
internal val RowTextInset = 16.dp
internal val RowIconSize = 29.dp
internal val RowIconInset = 13.67.dp
internal val RowIconGap = 13.33.dp
internal val InsetGroupedMargin = 16.dp
internal val RowMinHeight = 52.33.dp
internal val SeparatorThickness = 1.dp

internal fun rowPosition(index: Int, count: Int): RowPosition = when {
    count <= 1 -> RowPosition.Single
    index == 0 -> RowPosition.First
    index == count - 1 -> RowPosition.Last
    else -> RowPosition.Middle
}

/** 카드형(InsetGrouped·Grouped)은 마지막 행 아래 구분선이 없고, Plain 은 모든 행에 있다. Sidebar 는 구분선이 없다. */
internal fun showsSeparator(style: HigListStyle, position: RowPosition): Boolean = when (style) {
    HigListStyle.Plain -> true
    HigListStyle.Sidebar -> false
    HigListStyle.InsetGrouped, HigListStyle.Grouped -> position == RowPosition.First || position == RowPosition.Middle
}

/** 구분선은 행 리딩 텍스트 시작점부터(아이콘이 있으면 아이콘 뒤 텍스트 시작). */
internal fun separatorStartInset(hasIcon: Boolean): Dp = if (hasIcon) RowIconInset + RowIconSize + RowIconGap else RowTextInset

/** 구분선 끝 여백: InsetGrouped 는 카드 안쪽 16, 그 외는 전폭. */
internal fun separatorEndInset(style: HigListStyle): Dp = if (style == HigListStyle.InsetGrouped) RowTextInset else 0.dp

/** 섹션 사이 간격(실측): 머리말 없음 35, 머리말 블록 40.33(첫 섹션이 아니면 위에 17.67 추가). */
internal val SectionGap = 35.dp
internal val HeaderGapAbove = 17.67.dp

/** 둥근 모서리는 InsetGrouped 카드의 첫 행(위)·끝 행(아래)·단독 행(양쪽)에만 있다. */
internal fun rowCorners(style: HigListStyle, position: RowPosition): RowCorners {
    if (style != HigListStyle.InsetGrouped) return RowCorners(false, false)
    return RowCorners(
        top = position == RowPosition.Single || position == RowPosition.First,
        bottom = position == RowPosition.Single || position == RowPosition.Last,
    )
}

internal fun rowSideMargin(style: HigListStyle): Dp = if (style == HigListStyle.InsetGrouped) InsetGroupedMargin else 0.dp

/** 섹션 전체 행 번호 [index] 가 속한 (묶음 번호, 묶음 안 번호). */
internal fun locateRow(runs: List<SectionRun>, index: Int): Pair<Int, Int> {
    var rest = index
    runs.forEachIndexed { i, r -> if (rest < r.count) return i to rest else rest -= r.count }
    error("row index $index out of range")
}

internal val HeaderMinHeight = 40.33.dp
