package navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigDivider
import io.tedd.cmp.hig.components.foundation.HigGlassShape
import io.tedd.cmp.hig.components.foundation.HigScaffold
import io.tedd.cmp.hig.components.foundation.HigScrollColumn
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.higGlass
import io.tedd.cmp.hig.components.foundation.rememberControlGlass
import io.tedd.cmp.hig.components.navigation.HigSearchTab
import io.tedd.cmp.hig.components.navigation.HigTabBar
import io.tedd.cmp.hig.components.navigation.HigToolbar
import io.tedd.cmp.hig.components.navigation.HigTab
import io.tedd.cmp.hig.components.navigation.TabBarBody
import io.tedd.cmp.hig.components.navigation.TabLayoutInfo
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import io.tedd.cmp.hig.tokens.a11y.HigContentSize
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/** 탭 바·툴바 스냅샷. 장면 규약은 tools/ios-probe/scenes/tabbar.json, toolbar.json(402x874, 하단 인셋 34, 행 53 피치). */
class TabBarSnapshotTest {
    private val size = DpSize(402.dp, 874.dp)
    private val frames = LongArray(40) { 16_666_667L * (it + 1) }
    private val insets = WindowInsets(bottom = 34.dp)

    @Composable
    private fun Rows(pad: androidx.compose.foundation.layout.PaddingValues, offsetDp: Int = 0) {
        val px = with(LocalDensity.current) { offsetDp.dp.roundToPx() }
        HigScrollColumn(Modifier.fillMaxWidth(), rememberScrollState(px), pad) {
            repeat(60) { i ->
                Box(Modifier.fillMaxWidth().height(52.dp), contentAlignment = Alignment.CenterStart) { HigText("Row $i", Modifier.padding(start = 20.dp)) }
                HigDivider(Modifier.padding(start = 20.dp))
            }
        }
    }

    @Composable
    private fun TabScene(selected: Int = 0, minimize: Boolean = false, scroll: Int = 0, search: Boolean = true, plain: Boolean = false) {
        HigScaffold(
            bottomBar = {
                HigTabBar(selected, {}, minimizeOnScroll = minimize, searchTab = if (search) HigSearchTab() else null, windowInsets = insets) {
                    item(HigIcons.Home, HigIcons.HomeFilled, "Home")
                    item(HigIcons.Search, "Explore", badge = "3")
                    item(HigIcons.Bell, HigIcons.BellFilled, "Alerts")
                }
            },
            contentWindowInsets = insets,
        ) { pad -> if (!plain) Rows(pad, scroll) }
    }

    @Composable
    private fun BodyScene(position: Float, lens: Float, minimize: Float = 0f, selected: Int = 0) {
        val tabs = listOf(
            HigTab(HigIcons.Home, HigIcons.HomeFilled, "Home", null),
            HigTab(HigIcons.Search, HigIcons.Search, "Explore", "3"),
            HigTab(HigIcons.Bell, HigIcons.BellFilled, "Alerts", null),
        )
        HigScaffold(
            bottomBar = {
                Box(Modifier.fillMaxWidth().padding(start = 21.dp, bottom = 0.dp)) {
                    Box(Modifier.size(290.dp, 62.dp).higGlass(HigGlassShape.Capsule)) {
                        TabBarBody(
                            tabs, rememberControlGlass(), null, 290f, { minimize }, { position }, { lens }, selected, selectedForMinimize = selected, onSelect = {}, total = 4, modifier =
                            Modifier.fillMaxSize(),
                        )
                    }
                }
            },
            contentWindowInsets = insets,
        ) { pad -> Rows(pad) }
    }

    @Composable
    private fun ToolbarScene(prominent: Boolean = false, many: Boolean = false, plain: Boolean = false) {
        HigScaffold(
            bottomBar = {
                HigToolbar(windowInsets = insets) {
                    if (many) repeat(5) { group { button(HigIcons.Share, "S$it") {} } }
                    else {
                        group { button(HigIcons.Share, "Share") {} }
                        spacer()
                        title("12 items")
                        spacer()
                        group(prominent) { button(HigIcons.Delete, "Delete") {} }
                    }
                }
            },
            contentWindowInsets = insets,
        ) { pad -> if (!plain) Rows(pad) }
    }

    private fun render(
        id: String, dark: Boolean = false, acc: HigAccessibility = HigAccessibility(), dir: LayoutDirection? = null,
        content: @Composable () -> Unit,
    ) = snapshot(id, size, frameNanos = frames) {
        HigTheme(darkTheme = dark, accessibility = acc, fontFamily = SnapshotInter, layoutDirection = dir) { content() }
    }

    @Test fun tabbarLight() = render("tabbar-light") { TabScene() }
    @Test fun tabbarDark() = render("tabbar-dark", dark = true) { TabScene() }
    @Test fun tabbarIC() = render("tabbar-light-ic", acc = HigAccessibility(increaseContrast = true)) { TabScene() }
    @Test fun tabbarAx5() = render("tabbar-ax5", acc = HigAccessibility(contentSize = HigContentSize.AX5)) { TabScene() }
    @Test fun tabbarRtl() = render("tabbar-rtl", dir = LayoutDirection.Rtl) { TabScene(selected = 1) }
    @Test fun tabbarSearchSelected() = render("tabbar-search-selected") { TabScene(selected = 3) }
    @Test fun tabbarNoSearchDark() = render("tabbar-nosearch-dark", dark = true) { TabScene(selected = 2, search = false) }
    @Test fun tabbarReduceTransparency() = render("tabbar-rt", acc = HigAccessibility(reduceTransparency = true)) { TabScene() }
    @Test fun lensMidDragLight() = render("tabbar-lens-drag-light") { BodyScene(position = 0.62f, lens = 1f) }
    @Test fun lensMidDragDark() = render("tabbar-lens-drag-dark", dark = true) { BodyScene(position = 1.4f, lens = 1f) }
    @Test fun lensMidDragRtl() = render("tabbar-lens-drag-rtl", dir = LayoutDirection.Rtl) { BodyScene(position = 0.62f, lens = 1f) }
    @Test fun minimizedLight() = render("tabbar-minimized-light") { BodyScene(position = 1f, lens = 0f, minimize = 1f, selected = 1) }
    @Test fun minimizedHalfDark() = render("tabbar-minimized-half-dark", dark = true) { BodyScene(position = 1f, lens = 0f, minimize = 0.5f, selected = 1) }

    @Test fun tabbarPlainLight() = render("tabbar-plain-light") { TabScene(plain = true) }
    @Test fun tabbarPlainDark() = render("tabbar-plain-dark", dark = true) { TabScene(plain = true) }
    @Test fun toolbarPlainLight() = render("toolbar-plain-light") { ToolbarScene(plain = true) }
    @Test fun toolbarPlainDark() = render("toolbar-plain-dark", dark = true) { ToolbarScene(plain = true) }

    @Test fun toolbarLight() = render("toolbar-light") { ToolbarScene() }
    @Test fun toolbarDark() = render("toolbar-dark", dark = true) { ToolbarScene() }
    @Test fun toolbarIC() = render("toolbar-light-ic", acc = HigAccessibility(increaseContrast = true)) { ToolbarScene() }
    @Test fun toolbarAx5() = render("toolbar-ax5", acc = HigAccessibility(contentSize = HigContentSize.AX5)) { ToolbarScene() }
    @Test fun toolbarRtl() = render("toolbar-rtl", dir = LayoutDirection.Rtl) { ToolbarScene() }
    @Test fun toolbarProminent() = render("toolbar-prominent") { ToolbarScene(prominent = true) }
    @Test fun toolbarOverflow() = render("toolbar-overflow") { ToolbarScene(many = true) }
}
