package navigation

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.action.HigBackButton
import io.tedd.cmp.hig.components.foundation.HigDivider
import io.tedd.cmp.hig.components.foundation.HigScaffold
import io.tedd.cmp.hig.components.foundation.HigScrollColumn
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.navigation.HigNavBarButton
import io.tedd.cmp.hig.components.navigation.HigNavBarGroup
import io.tedd.cmp.hig.components.navigation.HigNavigationBar
import io.tedd.cmp.hig.components.navigation.TitleDisplayMode
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import io.tedd.cmp.hig.tokens.a11y.HigContentSize
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/** 큰 제목/inline/접힘 스냅샷. 장면 규약은 tools/ios-probe/scenes/navbar.*.json(402x874, 상태 바 62, 행 52 + 구분선). */
class NavBarSnapshotTest {
    private val size = DpSize(402.dp, 874.dp)
    private val frames = LongArray(40) { 16_666_667L * (it + 1) }

    @Composable
    internal fun NavScene(offsetDp: Int, mode: TitleDisplayMode = TitleDisplayMode.Large, state: ScrollState? = null) {
        val px = with(LocalDensity.current) { offsetDp.dp.roundToPx() }
        val s = state ?: rememberScrollState(px)
        HigScaffold(
            topBar = {
                HigNavigationBar(
                    "Photos", displayMode = mode, windowInsets = WindowInsets(top = 62.dp),
                    leading = { HigBackButton({}) },
                    trailing = { HigNavBarGroup { HigNavBarButton(HigIcons.Plus, "Add", {}) } },
                )
            },
        ) { pad ->
            HigScrollColumn(Modifier.fillMaxWidth(), s, pad) {
                repeat(40) { i ->
                    Box(Modifier.fillMaxWidth().height(52.dp), contentAlignment = Alignment.CenterStart) {
                        HigText("Row $i", Modifier.padding(start = 20.dp))
                    }
                    HigDivider(Modifier.padding(start = 20.dp))
                }
            }
        }
    }

    private fun render(
        id: String, offset: Int = 0, mode: TitleDisplayMode = TitleDisplayMode.Large, dark: Boolean = false,
        acc: HigAccessibility = HigAccessibility(), dir: LayoutDirection? = null,
    ) = snapshot("navbar-$id", size, frameNanos = frames) {
        HigTheme(darkTheme = dark, accessibility = acc, fontFamily = SnapshotInter, layoutDirection = dir) { NavScene(offset, mode) }
    }

    @Test fun largeLight() = render("large-light")
    @Test fun largeDark() = render("large-dark", dark = true)
    @Test fun largeIC() = render("large-light-ic", acc = HigAccessibility(increaseContrast = true))
    @Test fun largeAx5() = render("large-ax5", acc = HigAccessibility(contentSize = HigContentSize.AX5))
    @Test fun largeRtl() = render("large-rtl", dir = LayoutDirection.Rtl)
    @Test fun midCollapseLight() = render("mid-light", offset = 26)
    @Test fun collapsedLight() = render("collapsed-light", offset = 80)
    @Test fun collapsedDark() = render("collapsed-dark", offset = 80, dark = true)
    @Test fun collapsedRtl() = render("collapsed-rtl", offset = 80, dir = LayoutDirection.Rtl)
    @Test fun inlineLight() = render("inline-light", mode = TitleDisplayMode.Inline)
    @Test fun inlineDark() = render("inline-dark", mode = TitleDisplayMode.Inline, dark = true)
    @Test fun reduceTransparencyCollapsed() = render("collapsed-rt", offset = 80, acc = HigAccessibility(reduceTransparency = true))
}
