package io.tedd.cmp.hig.components.presentation

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.tedd.cmp.hig.components.action.HigButtonRole
import io.tedd.cmp.hig.icons.HigGlyph

/** 메뉴 행 레이아웃: Small = 아이콘 4개, Medium = 아이콘 3개 + 라벨(B§2.3). */
enum class MenuRowLayout { Small, Medium }

/** 메뉴 정의 DSL. 서브메뉴는 1단계만 허용한다(B§2.3). */
interface HigMenuScope {
    fun item(
        title: String,
        icon: HigGlyph? = null,
        role: HigButtonRole = HigButtonRole.Normal,
        enabled: Boolean = true,
        checked: Boolean? = null,
        onClick: () -> Unit,
    )

    fun section(title: String? = null, content: HigMenuScope.() -> Unit)
    fun submenu(title: String, icon: HigGlyph? = null, content: HigMenuScope.() -> Unit)
    fun controlRow(layout: MenuRowLayout, content: HigMenuScope.() -> Unit)
}

@Immutable
internal sealed interface MenuNode {
    class Item(
        val title: String, val icon: HigGlyph?, val role: HigButtonRole, val enabled: Boolean,
        val checked: Boolean?, val onClick: () -> Unit,
    ) : MenuNode

    class Section(val title: String?, val nodes: List<MenuNode>) : MenuNode
    class Submenu(val id: Int, val title: String, val icon: HigGlyph?, val nodes: List<MenuNode>) : MenuNode
    class ControlRow(val layout: MenuRowLayout, val items: List<Item>) : MenuNode
}

internal class HigMenuScopeImpl(private val nested: Boolean = false, private val ids: IntArray = intArrayOf(0)) : HigMenuScope {
    val nodes = mutableListOf<MenuNode>()

    override fun item(title: String, icon: HigGlyph?, role: HigButtonRole, enabled: Boolean, checked: Boolean?, onClick: () -> Unit) {
        nodes += MenuNode.Item(title, icon, role, enabled, checked, onClick)
    }

    override fun section(title: String?, content: HigMenuScope.() -> Unit) {
        nodes += MenuNode.Section(title, HigMenuScopeImpl(nested, ids).apply(content).nodes)
    }

    override fun submenu(title: String, icon: HigGlyph?, content: HigMenuScope.() -> Unit) {
        check(!nested) { "submenu 는 1단계만 지원한다" }
        val id = ids[0]++
        nodes += MenuNode.Submenu(id, title, icon, HigMenuScopeImpl(nested = true, ids).apply(content).nodes)
    }

    override fun controlRow(layout: MenuRowLayout, content: HigMenuScope.() -> Unit) {
        nodes += MenuNode.ControlRow(layout, HigMenuScopeImpl(nested, ids).apply(content).nodes.filterIsInstance<MenuNode.Item>())
    }
}

internal enum class MenuRowKind { Item, SectionTitle, Submenu, ControlRow }

/** 화면에 그려지는 한 줄. 서브메뉴 펼침 상태는 [flattenMenu] 가 이미 반영했다. */
internal class MenuRow(
    val kind: MenuRowKind,
    val title: String,
    val item: MenuNode.Item? = null,
    val submenu: MenuNode.Submenu? = null,
    val cells: List<MenuNode.Item> = emptyList(),
    val layout: MenuRowLayout = MenuRowLayout.Small,
    val indented: Boolean = false,
    val separatorAbove: Boolean = false,
)

private fun MenuRow.withSeparator() = MenuRow(kind, title, item, submenu, cells, layout, indented, separatorAbove = true)

/** 노드 트리를 표시 순서의 행 목록으로 편다. 섹션의 첫 행(첫 섹션 제외)에는 구분선 표식을 붙인다. */
internal fun flattenMenu(nodes: List<MenuNode>, expanded: Set<Int>): List<MenuRow> {
    val out = mutableListOf<MenuRow>()
    fun add(n: MenuNode, indented: Boolean) {
        when (n) {
            is MenuNode.Item -> out += MenuRow(MenuRowKind.Item, n.title, item = n, indented = indented)
            is MenuNode.ControlRow -> out += MenuRow(MenuRowKind.ControlRow, "", cells = n.items, layout = n.layout)
            is MenuNode.Section -> {
                val start = out.size
                if (n.title != null) out += MenuRow(MenuRowKind.SectionTitle, n.title)
                n.nodes.forEach { add(it, indented) }
                if (start > 0 && out.size > start) out[start] = out[start].withSeparator()
            }
            is MenuNode.Submenu -> {
                out += MenuRow(MenuRowKind.Submenu, n.title, submenu = n)
                if (n.id in expanded) n.nodes.forEach { add(it, indented = true) }
            }
        }
    }
    nodes.forEach { add(it, indented = false) }
    return out
}

internal data class MenuPlacement(val x: Float, val y: Float, val flippedUp: Boolean, val endAligned: Boolean)

private fun clampX(x: Float, w: Float, window: Float, margin: Float) =
    if (w >= window - 2 * margin) margin else x.coerceIn(margin, window - margin - w)

/** 아래로 열 수 있으면 아래, 아니면 위, 둘 다 안 되면 여유가 큰 쪽. 마지막에 [margin] 안으로 클램프. */
private fun vertical(downTop: Float, upBottom: Float, h: Float, windowH: Float, margin: Float): Pair<Float, Boolean> {
    val downFits = downTop + h <= windowH - margin
    val upFits = upBottom - h >= margin
    val up = when {
        downFits -> false
        upFits -> true
        else -> (upBottom - margin) > (windowH - margin - downTop)
    }
    val raw = if (up) upBottom - h else downTop
    val y = if (h >= windowH - 2 * margin) margin else raw.coerceIn(margin, windowH - margin - h)
    return y to up
}

/**
 * 트리거를 덮으며 시작 쪽 모서리에 맞춘다(E§20). 아래로 넘치면 트리거 아래 변에 패널 아래 변을 맞춰 위로 연다.
 * 가로는 시작 모서리 정렬이 넘치면 끝 모서리 정렬로 뒤집고 마지막에 [margin] 안으로 클램프한다.
 */
internal fun menuPlacement(anchor: Rect, panel: Size, window: Size, margin: Float, rtl: Boolean): MenuPlacement {
    val startX = if (rtl) anchor.right - panel.width else anchor.left
    val endX = if (rtl) anchor.left else anchor.right - panel.width
    fun fits(x: Float) = x >= margin && x + panel.width <= window.width - margin
    val useEnd = !fits(startX) && fits(endX)
    val x = clampX(if (useEnd) endX else startX, panel.width, window.width, margin)
    val (y, up) = vertical(anchor.top, anchor.bottom, panel.height, window.height, margin)
    return MenuPlacement(x, y, up, useEnd)
}

/**
 * 앵커 메뉴 패널의 최대 높이: 트리거 위 변에서 아래로, 또는 트리거 아래 변에서 위로 펼칠 공간 중 큰 쪽.
 * 창보다 긴 메뉴가 화면 위 [margin] 에 붙지 않고 트리거에 붙은 채 스크롤되게 하는 상한.
 */
internal fun menuRoomHeight(anchor: Rect, windowH: Float, margin: Float): Float =
    maxOf(windowH - margin - anchor.top, anchor.bottom - margin).coerceAtLeast(0f)

/** 컨텍스트 메뉴: 대상 아래 [gap] 에 두고 못 들어가면 위. 가로는 대상 중심이 놓인 쪽(화면 좌/우 절반) 가장자리에 맞춘다. */
internal fun contextMenuPlacement(target: Rect, panel: Size, window: Size, margin: Float, gap: Float): MenuPlacement {
    val rightHalf = target.center.x >= window.width / 2
    val x = clampX(if (rightHalf) target.right - panel.width else target.left, panel.width, window.width, margin)
    val (y, up) = vertical(target.bottom + gap, target.top - gap, panel.height, window.height, margin)
    return MenuPlacement(x, y, up, endAligned = rightHalf)
}

@Immutable
internal class MenuRowHit(val bounds: Rect, val enabled: Boolean)

/** 드래그 선택: 포인터 아래의 활성 행 인덱스, 없으면 -1. 경계는 아래쪽 행에 속한다(반열림 구간). */
internal fun menuHitRow(rows: List<MenuRowHit>, p: Offset): Int {
    for ((i, r) in rows.withIndex()) {
        val b = r.bounds
        if (p.x >= b.left && p.x < b.right && p.y >= b.top && p.y < b.bottom) return if (r.enabled) i else -1
    }
    return -1
}

/** 드래그 중 selection 햅틱을 낼지: 새 활성 행에 진입한 순간만. */
internal fun menuDragCrossed(prev: Int, now: Int): Boolean = now != -1 && now != prev
