package navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.adaptive.HigAdaptiveTabView
import io.tedd.cmp.hig.components.adaptive.HigFoldState
import io.tedd.cmp.hig.components.adaptive.HigPosture
import io.tedd.cmp.hig.components.adaptive.ProvideHigFoldOverride
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.navigation.HigSidebar
import io.tedd.cmp.hig.components.navigation.HigSplitView
import io.tedd.cmp.hig.icons.HigIcons
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/** 820x1180 @2x 윈도우 중앙(390..430dp)에 세로 힌지 division 을 시뮬레이션한 N4(사이드바)/N5(분할 뷰)/N6(적응형 탭) 스냅샷. light/RTL. */
class FoldSnapshotTest {
    private val frames = LongArray(40) { 16_666_667L * (it + 1) }
    private val hinge = HigFoldState(HigPosture.HalfOpened, null, divisions = listOf(Rect(780f, 0f, 860f, 2360f)))

    @Composable
    private fun Sidebar(selected: String = "fav") = HigSidebar(selected, {}) {
        item("inbox", "Inbox", HigIcons.Mail)
        item("fav", "Favorites", HigIcons.Star, badge = "3")
        item("recent", "Recents", HigIcons.Clock)
    }

    private fun render(id: String, dir: LayoutDirection?, content: @Composable () -> Unit) =
        snapshot("fold-$id", DpSize(820.dp, 1180.dp), density = 2f, frameNanos = frames) {
            ProvideHigFoldOverride(hinge) { HigTheme(darkTheme = false, fontFamily = SnapshotInter, layoutDirection = dir, content = content) }
        }

    private val detail: @Composable () -> Unit = { Box(Modifier.fillMaxSize(), Alignment.Center) { HigText("Detail") } }

    @Test fun sidebarN4Light() = render("sidebar-light", null) {
        HigSplitView(windowInsets = WindowInsets(top = 24.dp), sidebar = { Sidebar() }, detail = detail)
    }
    @Test fun sidebarN4Rtl() = render("sidebar-rtl", LayoutDirection.Rtl) {
        HigSplitView(windowInsets = WindowInsets(top = 24.dp), sidebar = { Sidebar() }, detail = detail)
    }

    private val threeColumn: @Composable () -> Unit = {
        HigSplitView(
            windowInsets = WindowInsets(top = 24.dp), sidebar = { Sidebar() },
            content = { Box(Modifier.fillMaxSize().padding(8.dp), Alignment.Center) { HigText("Content") } }, detail = detail,
        )
    }
    @Test fun splitN5Light() = render("split-light", null, threeColumn)
    @Test fun splitN5Rtl() = render("split-rtl", LayoutDirection.Rtl, threeColumn)

    private val tabs: @Composable () -> Unit = {
        HigAdaptiveTabView("explore", {}, windowInsets = WindowInsets(top = 24.dp), tabs = {
            tab("home", "Home", HigIcons.Home, HigIcons.HomeFilled)
            tab("explore", "Explore", HigIcons.Search, badge = "3")
            tab("alerts", "Alerts", HigIcons.Bell, HigIcons.BellFilled)
        }) { Box(Modifier.fillMaxSize(), Alignment.Center) { HigText("Explore") } }
    }
    @Test fun adaptiveTabN6Light() = render("adaptivetab-light", null, tabs)
    @Test fun adaptiveTabN6Rtl() = render("adaptivetab-rtl", LayoutDirection.Rtl, tabs)
}
