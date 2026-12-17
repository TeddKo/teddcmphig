package navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigGlassContainer
import io.tedd.cmp.hig.components.foundation.HigGlassShape
import io.tedd.cmp.hig.components.foundation.LocalHigGlassTint
import io.tedd.cmp.hig.components.foundation.higGlass
import io.tedd.cmp.hig.components.foundation.rememberControlGlass
import io.tedd.cmp.hig.components.foundation.HigGlassTint
import io.tedd.cmp.hig.components.foundation.HigScaffold
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.input.HigSearchField
import io.tedd.cmp.hig.components.navigation.HigSearchTab
import io.tedd.cmp.hig.components.navigation.HigTab
import io.tedd.cmp.hig.components.navigation.TabBarBody
import io.tedd.cmp.hig.components.navigation.HigTabBar
import io.tedd.cmp.hig.components.navigation.HigToolbar
import io.tedd.cmp.hig.icons.HigIcons
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/** 탭 바·검색 필드·툴바의 틴트 강도 0(t0)·1(t1) 렌더: 체커 무늬 배경 위. 기본값(강도 생략) 동일성은 기존 tabbar-*·search-*·toolbar-* 골든이 보증한다. */
class GlassTintNavSnapshotTest {
    private val frames = LongArray(40) { 16_666_667L * (it + 1) }
    private val insets = WindowInsets(bottom = 34.dp)
    private val checkerA = Color(red = 0.95f, green = 0.3f, blue = 0.25f)
    private val checkerB = Color(red = 0.15f, green = 0.35f, blue = 0.9f)

    @Composable
    private fun Checker() {
        Box(
            Modifier.fillMaxSize().drawBehind {
                val cell = 8.dp.toPx()
                drawRect(checkerA)
                var y = 0
                while (y * cell < this.size.height) {
                    var x = 0
                    while (x * cell < this.size.width) {
                        if ((x + y) % 2 == 0) drawRect(checkerB, Offset(x * cell, y * cell), Size(cell, cell))
                        x++
                    }
                    y++
                }
            },
        )
    }

    private fun bar(id: String, dark: Boolean, content: @Composable () -> Unit) =
        snapshot(id, DpSize(402.dp, 200.dp), frameNanos = frames) {
            HigTheme(darkTheme = dark, fontFamily = SnapshotInter) {
                HigScaffold(bottomBar = content, contentWindowInsets = insets) { Checker() }
            }
        }

    @Composable
    private fun TabBar(glassTint: HigGlassTint) {
        HigTabBar(0, {}, searchTab = HigSearchTab(), windowInsets = insets, glassTint = glassTint) {
            item(HigIcons.Home, HigIcons.HomeFilled, "Home")
            item(HigIcons.Search, "Explore", badge = "3")
            item(HigIcons.Bell, HigIcons.BellFilled, "Alerts")
        }
    }

    private fun lens(id: String, tint: @Composable () -> HigGlassTint) =
        snapshot(id, DpSize(402.dp, 200.dp), frameNanos = frames) {
            HigTheme(darkTheme = false, fontFamily = SnapshotInter) {
                val tabs = listOf(
                    HigTab(HigIcons.Home, HigIcons.HomeFilled, "Home", null),
                    HigTab(HigIcons.Search, HigIcons.Search, "Explore", "3"),
                    HigTab(HigIcons.Bell, HigIcons.BellFilled, "Alerts", null),
                )
                CompositionLocalProvider(LocalHigGlassTint provides tint()) {
                    HigScaffold(
                        bottomBar = {
                            Box(Modifier.fillMaxWidth().padding(start = 21.dp)) {
                                Box(Modifier.size(290.dp, 62.dp).higGlass(HigGlassShape.Capsule)) {
                                    TabBarBody(
                                        tabs, rememberControlGlass(), null, 290f, { 0f }, { 0.62f }, { 1f }, 0, selectedForMinimize = 0, onSelect = {}, total = 4,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        },
                        contentWindowInsets = insets,
                    ) { Checker() }
                }
            }
        }

    @Composable
    private fun Toolbar(glassTint: HigGlassTint) {
        HigToolbar(windowInsets = insets, glassTint = glassTint) {
            group { button(HigIcons.Share, "Share") {} }
            spacer()
            title("12 items")
            spacer()
            group(true) { button(HigIcons.Delete, "Delete") {} }
        }
    }

    private fun search(id: String, glassTint: HigGlassTint) =
        snapshot(id, DpSize(340.dp, 120.dp), frameNanos = frames) {
            HigTheme(darkTheme = false, fontFamily = SnapshotInter) {
                HigGlassContainer({ Checker() }, Modifier.fillMaxSize()) {
                    HigSearchField(TextFieldState(), Modifier.align(Alignment.Center).width(300.dp), glassTint = glassTint)
                }
            }
        }

    @Test fun tabbarT0Light() = bar("glassTint_tabbar_t0_light", false) { TabBar(HigGlassTint.Clear) }
    @Test fun tabbarT1Light() = bar("glassTint_tabbar_t1_light", false) { TabBar(HigGlassTint.Tinted) }
    @Test fun tabbarT0Dark() = bar("glassTint_tabbar_t0_dark", true) { TabBar(HigGlassTint.Clear) }
    @Test fun tabbarT1Dark() = bar("glassTint_tabbar_t1_dark", true) { TabBar(HigGlassTint.Tinted) }
    @Test fun tabbarStepChangeSwapsPlatter() = bar("glassTint_tabbar_t1_light", false) {
        var tint by remember { mutableStateOf<HigGlassTint>(HigGlassTint.Clear) }
        SideEffect { tint = HigGlassTint.Tinted }
        TabBar(tint)
    }

    @Test fun tabbarLensT1Light() = lens("glassTint_tabbar_lens_t1_light") { HigGlassTint.Tinted }

    @Test fun tabbarLensStepChangeSwapsChip() = lens("glassTint_tabbar_lens_t1_light") {
        var tint by remember { mutableStateOf<HigGlassTint>(HigGlassTint.Clear) }
        LaunchedEffect(Unit) {
            repeat(10) { withFrameNanos { } }
            tint = HigGlassTint.Tinted
        }
        tint
    }

    @Test fun searchT0() = search("glassTint_search_t0", HigGlassTint.Clear)
    @Test fun searchT1() = search("glassTint_search_t1", HigGlassTint.Tinted)
    @Test fun toolbarT0Dark() = bar("glassTint_toolbar_t0_dark", true) { Toolbar(HigGlassTint.Clear) }
    @Test fun toolbarT1Dark() = bar("glassTint_toolbar_t1_dark", true) { Toolbar(HigGlassTint.Tinted) }
}
