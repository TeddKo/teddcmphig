package navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.adaptive.HigAdaptiveTabView
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.icons.HigIcons
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/** 적응형 탭 뷰: Compact(402x874) 탭 바, Regular(820x1180) 사이드바 + 상세. */
class AdaptiveTabViewSnapshotTest {
    private val frames = LongArray(40) { 16_666_667L * (it + 1) }

    @Composable
    private fun Scene(insets: WindowInsets) {
        HigAdaptiveTabView("explore", {}, windowInsets = insets, tabs = {
            tab("home", "Home", HigIcons.Home, HigIcons.HomeFilled)
            tab("explore", "Explore", HigIcons.Search, badge = "3")
            tab("alerts", "Alerts", HigIcons.Bell, HigIcons.BellFilled)
        }) { Box(Modifier.fillMaxSize(), Alignment.Center) { HigText("Explore") } }
    }

    private fun render(id: String, w: Int, h: Int, dark: Boolean = false, dir: LayoutDirection? = null, insets: WindowInsets) =
        snapshot("adaptivetab-$id", DpSize(w.dp, h.dp), density = 2f, frameNanos = frames) {
            HigTheme(darkTheme = dark, fontFamily = SnapshotInter, layoutDirection = dir) { Scene(insets) }
        }

    private val compactInsets = WindowInsets(bottom = 34.dp)
    private val regularInsets = WindowInsets(top = 24.dp)

    @Test fun compactLight() = render("compact-light", 402, 874, insets = compactInsets)
    @Test fun compactDark() = render("compact-dark", 402, 874, dark = true, insets = compactInsets)
    @Test fun compactRtl() = render("compact-rtl", 402, 874, dir = LayoutDirection.Rtl, insets = compactInsets)
    @Test fun regularLight() = render("regular-light", 820, 1180, insets = regularInsets)
    @Test fun regularDark() = render("regular-dark", 820, 1180, dark = true, insets = regularInsets)
    @Test fun regularRtl() = render("regular-rtl", 820, 1180, dir = LayoutDirection.Rtl, insets = regularInsets)
}
