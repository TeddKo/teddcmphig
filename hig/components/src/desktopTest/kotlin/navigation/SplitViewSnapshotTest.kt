package navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.navigation.HigSidebar
import io.tedd.cmp.hig.components.navigation.HigSplitView
import io.tedd.cmp.hig.components.navigation.SplitColumn
import io.tedd.cmp.hig.components.navigation.rememberHigSplitState
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import io.tedd.cmp.hig.tokens.a11y.HigContentSize
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/** 사이드바·분할 뷰 스냅샷. 장면 규약은 tools/ios-probe/scenes/split.*.json(iPad Air 11 820x1180, iPhone 402x874). */
class SplitViewSnapshotTest {
    private val frames = LongArray(30) { 16_666_667L * (it + 1) }

    @Composable
    private fun Scene(w: Int, column: SplitColumn = SplitColumn.Sidebar, three: Boolean = false) {
        val st = rememberHigSplitState(column)
        HigSplitView(
            state = st, windowInsets = WindowInsets(top = 24.dp),
            sidebar = {
                HigSidebar("fav", {}, header = { Box(Modifier.padding(top = 56.dp, bottom = 8.dp, start = 12.dp)) { HigText("Library", emphasized = true) } }) {
                    item("inbox", "Inbox", HigIcons.Mail)
                    item("fav", "Favorites", HigIcons.Star, badge = "3")
                    item("recent", "Recents", HigIcons.Clock)
                    section("Folders", collapsible = true) {
                        item("shared", "Shared", HigIcons.Person)
                        item("archive", "Archive", HigIcons.Folder)
                    }
                }
            },
            content = if (three) { { Box(Modifier.fillMaxSize(), Alignment.Center) { HigText("Content") } } } else null,
            detail = { Box(Modifier.fillMaxSize(), Alignment.Center) { HigText("Detail") } },
        )
    }

    private fun render(
        id: String, w: Int, h: Int, dark: Boolean = false, acc: HigAccessibility = HigAccessibility(), dir: LayoutDirection? = null,
        column: SplitColumn = SplitColumn.Sidebar, three: Boolean = false,
    ) = snapshot("splitview-$id", DpSize(w.dp, h.dp), density = 2f, frameNanos = frames) {
        HigTheme(darkTheme = dark, accessibility = acc, fontFamily = SnapshotInter, layoutDirection = dir) { Scene(w, column, three) }
    }

    @Test fun regularLight() = render("regular-light", 820, 1180)
    @Test fun regularDark() = render("regular-dark", 820, 1180, dark = true)
    @Test fun regularIC() = render("regular-light-ic", 820, 1180, acc = HigAccessibility(increaseContrast = true))
    @Test fun regularAx5() = render("regular-ax5", 820, 1180, acc = HigAccessibility(contentSize = HigContentSize.AX5))
    @Test fun regularRtl() = render("regular-rtl", 820, 1180, dir = LayoutDirection.Rtl)
    @Test fun regularReduceTransparency() = render("regular-rt", 820, 1180, acc = HigAccessibility(reduceTransparency = true))
    @Test fun threeColumnWideLight() = render("three-wide-light", 1180, 820, three = true)
    @Test fun compactSidebarLight() = render("compact-light", 402, 874)
    @Test fun compactSidebarDark() = render("compact-dark", 402, 874, dark = true)
    @Test fun compactSidebarIC() = render("compact-light-ic", 402, 874, acc = HigAccessibility(increaseContrast = true))
    @Test fun compactSidebarAx5() = render("compact-ax5", 402, 874, acc = HigAccessibility(contentSize = HigContentSize.AX5))
    @Test fun compactSidebarRtl() = render("compact-rtl", 402, 874, dir = LayoutDirection.Rtl)
    @Test fun compactDetailLight() = render("compact-detail-light", 402, 874, column = SplitColumn.Detail)
}
