package list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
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
import io.tedd.cmp.hig.components.list.rowShape
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/** tools/ios-probe/scenes/swipe.trailing.json: UIKit 목록 첫 행을 왼쪽으로 열어 둔 상태(Delete 1개). */
class SwipeSceneTest {
    @Test fun trailingOpenScene() = snapshot("scene-swipe-trailing", DpSize(402.dp, 874.dp), warmupFrames = 30) {
        HigTheme(darkTheme = false, fontFamily = SnapshotInter) {
            val c = HigTheme.colors
            Box(Modifier.fillMaxSize().background(c.systemGroupedBackground)) {
                Column(Modifier.offset(0.dp, 135.dp)) {
                    val actions = HigSwipeActions(trailing = listOf(SwipeAction("Delete", null, c.systemRed) {}))
                    for (i in 0..2) {
                        val pos = if (i == 0) RowPosition.First else if (i == 2) RowPosition.Last else RowPosition.Middle
                        val scope = HigRowScope(HigListStyle.InsetGrouped, pos)
                        HigSwipeActionsBox(
                            if (i == 0) actions else null, Modifier.fillMaxWidth(), initiallyOpen = if (i == 0) SwipeEdge.Trailing else null,
                            edgeInset = 16.dp, shape = rowShape(HigListStyle.InsetGrouped, pos),
                            revealedShape = { r -> io.tedd.cmp.hig.components.list.swipeRowShape(HigListStyle.InsetGrouped, pos, r, false) }, surface = c.secondarySystemGroupedBackground,
                        ) { scope.HigListRow("Row $i") }
                    }
                }
            }
        }
    }
}
