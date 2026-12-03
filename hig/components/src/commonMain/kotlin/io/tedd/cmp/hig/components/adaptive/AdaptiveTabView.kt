package io.tedd.cmp.hig.components.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import io.tedd.cmp.hig.components.foundation.HigScaffold
import io.tedd.cmp.hig.components.navigation.HigSidebar
import io.tedd.cmp.hig.components.navigation.HigSplitView
import io.tedd.cmp.hig.components.navigation.HigSearchTab
import io.tedd.cmp.hig.components.navigation.HigTabBar
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.icons.HigGlyph

/** 탭 선언 범위. 같은 선언이 Compact 탭 바와 Regular 사이드바 양쪽을 만든다. */
interface HigAdaptiveTabsScope {
    /** [key] 가 선택 식별자. [selectedIcon] 이 없으면 [icon] 을 그대로 쓴다. [badge] 가 빈 문자열이면 탭 바에서는 점. */
    fun tab(key: Any, title: String, icon: HigGlyph, selectedIcon: HigGlyph = icon, badge: String? = null)

    /** 검색 탭(SwiftUI `Tab(role: .search)`). Compact 에서는 탭 바 트레일링의 분리된 원형 검색 버튼, Regular 에서는 사이드바 항목. 한 번만 선언. */
    fun searchTab(key: Any, title: String = "Search", icon: HigGlyph = HigIcons.Search)
}

internal class AdaptiveTab(
    val key: Any, val title: String, val icon: HigGlyph, val selectedIcon: HigGlyph, val badge: String?, val search: Boolean = false,
) {
    fun sidebarIcon(selected: Boolean): HigGlyph = if (selected) selectedIcon else icon
}

internal fun collectAdaptiveTabs(block: HigAdaptiveTabsScope.() -> Unit): List<AdaptiveTab> {
    val out = mutableListOf<AdaptiveTab>()
    object : HigAdaptiveTabsScope {
        override fun tab(key: Any, title: String, icon: HigGlyph, selectedIcon: HigGlyph, badge: String?) {
            out += AdaptiveTab(key, title, icon, selectedIcon, badge)
        }
        override fun searchTab(key: Any, title: String, icon: HigGlyph) {
            require(out.none { it.search }) { "검색 탭은 하나만 선언할 수 있다" }
            out += AdaptiveTab(key, title, icon, icon, null, search = true)
        }
    }.block()
    return out
}

internal fun List<AdaptiveTab>.tabBarIndex(selected: Any): Int = indexOfFirst { it.key == selected }.coerceAtLeast(0)

/**
 * 적응형 탭 뷰(SwiftUI `TabView` + `.sidebarAdaptable`): 컨테이너 폭이 Compact 면 하단 [HigTabBar], Regular 면 [HigSidebar] + 상세([HigSplitView]).
 * 크기 클래스는 이 컨테이너 폭으로 계산해 [LocalHigSizeClass] 로 공급한다. [content] 는 선택된 탭 키로 불리며 Compact 에서는 탭 바 뒤까지 이어진다
 * (스크롤 콘텐츠는 하단 여백이 필요하면 직접 준다). [windowInsets] 는 Compact 탭 바의 하단 안전 영역이며 Regular 에서는 분할 뷰의 사이드바 상단 간격으로 전달된다.
 * [minimizeOnScroll] 은 Compact 탭 바의 스크롤 최소화(SwiftUI `tabBarMinimizeBehavior(.onScrollDown)`)로 그대로 전달된다.
 */
@Composable
fun HigAdaptiveTabView(
    selected: Any,
    onSelect: (Any) -> Unit,
    modifier: Modifier = Modifier,
    windowInsets: WindowInsets = WindowInsets.safeDrawing,
    minimizeOnScroll: Boolean = false,
    tabs: HigAdaptiveTabsScope.() -> Unit,
    content: @Composable (key: Any) -> Unit,
) {
    val list = remember(tabs) { collectAdaptiveTabs(tabs) }
    ProvideHigSizeClass(modifier) {
        if (LocalHigSizeClass.current == HigSizeClass.Compact) {
            HigScaffold(
                contentWindowInsets = windowInsets,
                bottomBar = {
                    val regular = list.filterNot { it.search }
                    val search = list.firstOrNull { it.search }
                    HigTabBar(
                        if (search != null && search.key == selected) regular.size else regular.tabBarIndex(selected),
                        { (regular.getOrNull(it) ?: search)?.let { t -> onSelect(t.key) } },
                        minimizeOnScroll = minimizeOnScroll,
                        searchTab = search?.let { HigSearchTab(it.title, it.icon) },
                        windowInsets = windowInsets,
                    ) {
                        regular.forEach { item(it.icon, it.selectedIcon, it.title, it.badge) }
                    }
                },
            ) { Box(Modifier.fillMaxSize()) { content(selected) } }
        } else {
            HigSplitView(
                windowInsets = windowInsets,
                sidebar = {
                    HigSidebar(selected, onSelect) {
                        list.forEach { item(it.key, it.title, it.sidebarIcon(it.key == selected), it.badge) }
                    }
                },
                detail = { content(selected) },
            )
        }
    }
}
