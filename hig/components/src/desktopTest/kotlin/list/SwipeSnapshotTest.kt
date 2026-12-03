package list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigSurface
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.list.HigListRow
import io.tedd.cmp.hig.components.list.HigListStyle
import io.tedd.cmp.hig.components.list.HigRowScope
import io.tedd.cmp.hig.components.list.HigSwipeActions
import io.tedd.cmp.hig.components.list.HigSwipeActionsBox
import io.tedd.cmp.hig.components.list.RowPosition
import io.tedd.cmp.hig.components.list.SwipeAction
import io.tedd.cmp.hig.components.list.SwipeEdge
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import io.tedd.cmp.hig.tokens.a11y.HigContentSize
import io.tedd.cmp.hig.tokens.shape.ContinuousRoundedShape
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/** 스와이프 액션 열림 상태 스냅샷(+ iOS 골든 장면: tools/ios-probe/scenes/swipe.trailing.json 과 같은 배치). */
class SwipeSnapshotTest {
    private val size = DpSize(402.dp, 874.dp)

    @Composable
    private fun Row(title: String, edge: SwipeEdge?, actions: HigSwipeActions, pos: RowPosition) {
        val c = HigTheme.colors
        val scope = HigRowScope(HigListStyle.InsetGrouped, pos)
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        HigSwipeActionsBox(
            actions, Modifier.fillMaxWidth(), initiallyOpen = edge, edgeInset = 16.dp,
            shape = ContinuousRoundedShape(26.dp),
            revealedShape = { r -> io.tedd.cmp.hig.components.list.swipeRowShape(HigListStyle.InsetGrouped, RowPosition.Single, r, rtl) }, surface = c.secondarySystemGroupedBackground,
        ) { scope.HigListRow(title) }
    }

    @Composable
    private fun Scene() {
        val trailing = HigSwipeActions(trailing = listOf(
            SwipeAction("Delete", HigIcons.Delete.imageVector(), Color(0xFFFF3B30)) {},
            SwipeAction("Flag", HigIcons.Star.imageVector(), Color(0xFFFF9500)) {},
        ))
        val leading = HigSwipeActions(leading = listOf(SwipeAction("Pin", HigIcons.Bookmark.imageVector(), Color(0xFF0088FF)) {}))
        val c = HigTheme.colors
        Box(Modifier.fillMaxSize().background(c.systemGroupedBackground)) {
            Column(Modifier.offset(0.dp, 140.dp)) {
                Row("Trailing open", SwipeEdge.Trailing, trailing, RowPosition.Single)
                Box(Modifier.padding(top = 12.dp)) { Row("Leading open", SwipeEdge.Leading, leading, RowPosition.Single) }
                Box(Modifier.padding(top = 12.dp)) { Row("Closed", null, trailing, RowPosition.Single) }
            }
        }
    }

    private fun render(
        id: String, dark: Boolean = false, acc: HigAccessibility = HigAccessibility(), dir: LayoutDirection? = null,
    ) = snapshot("swipe-$id", size, warmupFrames = 30) {
        HigTheme(darkTheme = dark, accessibility = acc, fontFamily = SnapshotInter, layoutDirection = dir) { Scene() }
    }

    @Test fun light() = render("light")
    @Test fun dark() = render("dark", dark = true)
    @Test fun lightHighContrast() = render("light-ic", acc = HigAccessibility(increaseContrast = true))
    @Test fun ax5() = render("ax5", acc = HigAccessibility(contentSize = HigContentSize.AX5))
    @Test fun rtl() = render("rtl", dir = LayoutDirection.Rtl)
}
