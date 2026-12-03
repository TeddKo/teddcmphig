package io.tedd.cmp.hig.components.navigation

/** iOS 26.5 UIToolbar 실측(goldens/reports/toolbar.md): 항목 글래스 높이 48, 아이콘 원 48x48, 글자 항목 = 글자 + 좌우 17, 양옆 28, 바 아래 28. */
object ToolbarMetrics {
    const val ItemHeight = 48f
    const val SideMargin = 28f
    const val BottomMargin = 28f
    const val TextPadding = 17f
    const val Gap = 8f
}

sealed interface ToolbarEntry {
    data class Group(val width: Float) : ToolbarEntry
    data class Title(val width: Float) : ToolbarEntry
    data object Spacer : ToolbarEntry
}

sealed interface ToolbarItemKind {
    data object Icon : ToolbarItemKind
    data class Text(val textWidth: Float) : ToolbarItemKind
}

/** 그룹 글래스 캡슐 폭: 아이콘 48, 글자 = 글자 폭 + 34. */
fun toolbarGroupWidth(items: List<ToolbarItemKind>): Float = items.sumOf {
    when (it) {
        ToolbarItemKind.Icon -> ToolbarMetrics.ItemHeight.toDouble()
        is ToolbarItemKind.Text -> (it.textWidth + 2 * ToolbarMetrics.TextPadding).toDouble()
    }
}.toFloat()

/** 연속된 유연 간격을 하나로 합친다. */
fun normalizeToolbar(entries: List<ToolbarEntry>): List<ToolbarEntry> {
    val out = ArrayList<ToolbarEntry>(entries.size)
    for (e in entries) if (!(e is ToolbarEntry.Spacer && out.lastOrNull() is ToolbarEntry.Spacer)) out += e
    return out
}

/** [overflowFrom]: "더보기" 로 넘어간 첫 그룹의 순번(그룹만 센다), 넘침이 없으면 -1. */
data class ToolbarFit(val visible: List<ToolbarEntry>, val overflowFrom: Int)

private fun required(entries: List<ToolbarEntry>, gap: Float): Float {
    val widths = entries.mapNotNull { (it as? ToolbarEntry.Group)?.width ?: (it as? ToolbarEntry.Title)?.width }
    return if (widths.isEmpty()) 0f else widths.sum() + gap * (widths.size - 1)
}

/**
 * 폭 [available] 에 맞춘다: 전부 들어가면 그대로, 아니면 제목을 먼저 버리고, 그래도 넘치면 뒤쪽 그룹을 "더보기"([moreWidth]) 로 보낸다.
 * 유연 간격은 최소 폭 0.
 */
fun fitToolbar(entries: List<ToolbarEntry>, available: Float, gap: Float, moreWidth: Float): ToolbarFit {
    val all = normalizeToolbar(entries)
    if (required(all, gap) <= available) return ToolbarFit(all, -1)
    val noTitle = all.filterNot { it is ToolbarEntry.Title }
    if (required(noTitle, gap) <= available) return ToolbarFit(normalizeToolbar(noTitle), -1)
    val groups = noTitle.filterIsInstance<ToolbarEntry.Group>()
    var keep = groups.size
    while (keep > 0 && required(groups.take(keep), gap) + gap + moreWidth > available) keep--
    return ToolbarFit(groups.take(keep), keep)
}
