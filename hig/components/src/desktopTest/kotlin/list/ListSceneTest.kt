package list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.list.HigListStyle
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/** tools/ios-probe/scenes/list.insetGrouped{,.dark}.json 과 같은 402x874 장면(iOS 골든 비교 입력). */
class ListSceneTest {
    private val canvas = DpSize(402.dp, 874.dp)

    private fun scene(id: String, dark: Boolean) = snapshot(id, canvas, warmupFrames = 10) {
        HigTheme(darkTheme = dark, fontFamily = SnapshotInter) {
            Box(Modifier.fillMaxSize().background(HigTheme.colors.systemGroupedBackground)) {
                Box(Modifier.offset(0.dp, 100.dp).size(402.dp, 600.dp)) { NativeListContent(HigListStyle.InsetGrouped) }
            }
        }
    }

    @Test fun insetGroupedScene() = scene("scene-list-insetGrouped", dark = false)
    @Test fun insetGroupedDarkScene() = scene("scene-list-insetGrouped-dark", dark = true)
}
