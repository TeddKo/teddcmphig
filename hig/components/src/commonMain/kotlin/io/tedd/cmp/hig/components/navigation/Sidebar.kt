package io.tedd.cmp.hig.components.navigation

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigIcon
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.icons.HigGlyph
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.icons.SymbolWeight
import io.tedd.cmp.hig.tokens.motion.HigDurations
import io.tedd.cmp.hig.tokens.type.HigTextStyle
import io.tedd.cmp.hig.components.foundation.higDimClickable

@DslMarker
annotation class HigSidebarDsl

@HigSidebarDsl
interface HigSidebarItems {
    /** 행 1개. [key] 가 선택 식별자. [badge] 는 트레일링 회색 글자. */
    fun item(key: Any, title: String, icon: HigGlyph? = null, badge: String? = null)
}

/** 섹션은 1단계까지만(안에서 다시 section 호출 불가, B§2.4 "≤2 단계"). */
@HigSidebarDsl
interface HigSidebarScope : HigSidebarItems {
    fun section(title: String, collapsible: Boolean = false, content: HigSidebarItems.() -> Unit)
}

private class SidebarItem(val key: Any, val title: String, val icon: HigGlyph?, val badge: String?)
private class SidebarSection(val title: String, val collapsible: Boolean, val items: List<SidebarItem>)

private class ItemsBuilder : HigSidebarItems {
    val items = mutableListOf<SidebarItem>()
    override fun item(key: Any, title: String, icon: HigGlyph?, badge: String?) { items += SidebarItem(key, title, icon, badge) }
}

private class SidebarBuilder : HigSidebarScope {
    val entries = mutableListOf<Any>()
    override fun item(key: Any, title: String, icon: HigGlyph?, badge: String?) { entries += SidebarItem(key, title, icon, badge) }
    override fun section(title: String, collapsible: Boolean, content: HigSidebarItems.() -> Unit) {
        entries += SidebarSection(title, collapsible, ItemsBuilder().apply(content).items)
    }
}

private const val RowIconSize = 24
private const val RowStart = 12
private const val RowIconGap = 14
private const val SidebarSideMargin = 16
private const val PressedFillAlpha = 0.5f

/**
 * iOS 26 사이드바 목록(N4) 내용. 패널(글래스)은 [HigSplitView] 가 그린다. 실측(iPad Air 11, iOS 26.5): 패널 320 폭, 행 288x44(좌우 16),
 * 선택 = 둥근 캡슐 채움(라이트 #DCDCDC ≈ `fill`) + 아이콘·제목이 accent, 비선택은 label. 아이콘 24 / 시작 12 / 제목은 시작+50.
 * 섹션 머리는 [HigSidebarScope.section] 의 `collapsible` 이면 눌러서 접는다.
 */
@Composable
fun HigSidebar(
    selected: Any?,
    onSelect: (Any) -> Unit,
    modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null,
    content: HigSidebarScope.() -> Unit,
) {
    val entries = SidebarBuilder().apply(content).entries
    val collapsed = remember { mutableStateMapOf<String, Boolean>() }
    Column(modifier.verticalScroll(rememberScrollState()).padding(horizontal = SidebarSideMargin.dp)) {
        header?.invoke()
        for (e in entries) when (e) {
            is SidebarItem -> SidebarRow(e, e.key == selected) { onSelect(e.key) }
            is SidebarSection -> {
                val open = e.title !in collapsed
                SectionHeader(e.title, e.collapsible, open) { if (open) collapsed[e.title] = true else collapsed.remove(e.title) }
                if (open) e.items.forEach { SidebarRow(it, it.key == selected) { onSelect(it.key) } }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, collapsible: Boolean, open: Boolean, onToggle: () -> Unit) {
    val colors = HigTheme.colors
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val turn by animateFloatAsState(
        if (open) 1f else 0f,
        if (HigTheme.motion.reduceMotion) snap() else tween(HigDurations.Default, easing = HigDurations.DefaultEasing),
        label = "sidebarSectionChevron",
    )
    Row(
        Modifier.fillMaxWidth().height(36.dp)
            .then(if (collapsible) Modifier.higDimClickable(onClick = onToggle).semantics { stateDescription = if (open) "Expanded" else "Collapsed" } else Modifier)
            .padding(start = RowStart.dp, end = RowStart.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HigText(title, Modifier.weight(1f), style = HigTextStyle.Subheadline, emphasized = true, color = colors.secondaryLabel, maxLines = 1)
        if (collapsible) HigIcon(
            HigIcons.ChevronForward, null,
            Modifier.graphicsLayer { rotationZ = 90f * turn * (if (rtl) -1f else 1f) },
            size = 16.dp, tint = colors.secondaryLabel, weight = SymbolWeight.Semibold,
        )
    }
}

@Composable
private fun SidebarRow(item: SidebarItem, selected: Boolean, onClick: () -> Unit) {
    val colors = HigTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val tint = if (selected) colors.accent else colors.label
    val fill = if (selected) colors.fill else if (pressed) colors.fill.copy(alpha = colors.fill.alpha * PressedFillAlpha) else Color.Transparent
    Row(
        Modifier.fillMaxWidth().height(SplitMetrics.RowHeight.dp).background(fill, RoundedCornerShape(percent = 50))
            .selectable(selected = selected, interactionSource = interaction, indication = null, role = Role.Tab, onClick = onClick)
            .padding(start = RowStart.dp, end = RowStart.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        if (item.icon != null) {
            Box(Modifier.size(RowIconSize.dp), contentAlignment = Alignment.Center) { HigIcon(item.icon, null, size = RowIconSize.dp, tint = tint) }
            Spacer(Modifier.width(RowIconGap.dp))
        }
        HigText(item.title, Modifier.weight(1f), color = tint, maxLines = 1)
        if (item.badge != null) HigText(item.badge, Modifier.padding(start = 8.dp), color = colors.secondaryLabel, maxLines = 1)
    }
}
