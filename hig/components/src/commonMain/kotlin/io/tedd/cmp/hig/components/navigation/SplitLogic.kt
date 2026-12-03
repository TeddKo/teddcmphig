package io.tedd.cmp.hig.components.navigation

import io.tedd.cmp.hig.components.adaptive.HigSizeClass
import io.tedd.cmp.hig.components.adaptive.higSizeClass

enum class SplitVisibility { Automatic, All, DoubleColumn, DetailOnly }

enum class SplitColumn { Sidebar, Content, Detail }

/**
 * iOS 26.5 iPad Air 11 (820x1180) UISplitViewController 실측: 2열 사이드바 320 폭 글래스 패널이 콘텐츠 위에 떠 있음
 * (x 10, 상태 바 아래 8, 아래 여백 15, 행 288x44 x 26), 3열은 사이드바 280 + 가운데 열 320, 820 에서는 사이드바가 오버레이로 숨음.
 */
object SplitMetrics {
    const val SidebarWidthDouble = 320f
    const val SidebarWidthTriple = 280f
    const val ContentWidth = 320f
    const val FloatInsetStart = 10f
    const val FloatInsetTop = 8f
    const val FloatInsetBottom = 15f
    const val FloatGap = 10f
    const val PanelRadius = 26f
    const val RowHeight = 44f
    const val TripleMinWidth = 900f

    fun sidebarWidth(hasContent: Boolean): Float = if (hasContent) SidebarWidthTriple else SidebarWidthDouble
}

data class SplitColumns(val sidebar: Boolean, val content: Boolean, val detail: Boolean, val collapsed: Boolean)

/** 폭 [widthDp] 와 가시성에 따른 동시 표시 열. Compact 는 스택으로 접힘(열 없음, [SplitColumns.collapsed]). */
fun splitColumns(widthDp: Float, hasContent: Boolean, visibility: SplitVisibility): SplitColumns {
    if (higSizeClass(widthDp) == HigSizeClass.Compact) return SplitColumns(false, false, false, collapsed = true)
    fun cols(sidebar: Boolean, content: Boolean) = SplitColumns(sidebar, content, detail = true, collapsed = false)
    return when {
        visibility == SplitVisibility.DetailOnly -> cols(false, false)
        !hasContent -> cols(true, false)
        visibility == SplitVisibility.DoubleColumn -> cols(false, true)
        visibility == SplitVisibility.All -> cols(true, true)
        widthDp >= SplitMetrics.TripleMinWidth -> cols(true, true)
        else -> cols(false, true)
    }
}

private fun stackOf(hasContent: Boolean) =
    if (hasContent) listOf(SplitColumn.Sidebar, SplitColumn.Content, SplitColumn.Detail) else listOf(SplitColumn.Sidebar, SplitColumn.Detail)

/** 가운데 열이 없으면 Content 는 Detail 로 본다. */
fun effectiveColumn(column: SplitColumn, hasContent: Boolean): SplitColumn =
    if (!hasContent && column == SplitColumn.Content) SplitColumn.Detail else column

/** [target] 까지 push(이미 더 깊으면 유지). */
fun stackPush(current: SplitColumn, hasContent: Boolean, target: SplitColumn): SplitColumn {
    val s = stackOf(hasContent)
    return s[maxOf(s.indexOf(effectiveColumn(current, hasContent)), s.indexOf(effectiveColumn(target, hasContent)))]
}

fun stackPop(current: SplitColumn, hasContent: Boolean): SplitColumn {
    val s = stackOf(hasContent)
    return s[(s.indexOf(effectiveColumn(current, hasContent)) - 1).coerceAtLeast(0)]
}
