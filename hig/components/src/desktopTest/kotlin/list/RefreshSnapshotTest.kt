package list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.list.HigList
import io.tedd.cmp.hig.components.list.HigListRow
import io.tedd.cmp.hig.components.list.HigRefreshBox
import io.tedd.cmp.hig.components.list.HigRefreshState
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import io.tedd.cmp.hig.tokens.a11y.HigContentSize
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/** 새로고침 상태 스냅샷. 장면 `scene-refresh-*` 는 tools/ios-probe/scenes/refresh.*.json(UITableView insetGrouped, 안전영역 62) 과 같은 배치. */
class RefreshSnapshotTest {
    private val sceneSize = DpSize(402.dp, 874.dp)
    private val panelSize = DpSize(402.dp, 896.dp)

    private fun state(pull: Float, spinning: Boolean = false, elapsedMs: Int? = null) =
        HigRefreshState().apply { this.pull = pull; this.spinning = spinning; spinElapsedOverrideMs = elapsedMs }

    @Composable
    private fun Refresh(state: HigRefreshState, refreshing: Boolean, height: Dp?, topInset: Dp, top: Dp) {
        val box = @Composable {
            HigRefreshBox(refreshing, {}, Modifier.fillMaxSize(), state, enabled = true, topInset = topInset) {
                HigList(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = top)) {
                    section { rows(20, key = { "r$it" }) { HigListRow("Row $it") } }
                }
            }
        }
        if (height == null) box() else Box(Modifier.fillMaxWidth().height(height)) { box() }
    }

    private val states = listOf(
        state(0f), state(PANEL_HALF), state(PANEL_FULL), state(60f, spinning = true, elapsedMs = SPIN_MS),
    )

    @Composable
    private fun Panels() {
        Column(Modifier.fillMaxSize().background(HigTheme.colors.systemGroupedBackground)) {
            states.forEachIndexed { i, s -> Refresh(s, refreshing = i == 3, height = 224.dp, topInset = 0.dp, top = 0.dp) }
        }
    }

    private fun panels(
        id: String, dark: Boolean = false, acc: HigAccessibility = HigAccessibility(), dir: LayoutDirection? = null,
    ) = snapshot("refresh-$id", panelSize, warmupFrames = 4) {
        HigTheme(darkTheme = dark, accessibility = acc, fontFamily = SnapshotInter, layoutDirection = dir) { Panels() }
    }

    private fun scene(id: String, s: HigRefreshState, refreshing: Boolean) =
        snapshot("scene-refresh-$id", sceneSize, warmupFrames = 4) {
            HigTheme(darkTheme = false, fontFamily = SnapshotInter) { Refresh(s, refreshing, null, 62.dp, 62.dp) }
        }

    @Test fun light() = panels("light")
    @Test fun dark() = panels("dark", dark = true)
    @Test fun lightHighContrast() = panels("light-ic", acc = HigAccessibility(increaseContrast = true))
    @Test fun ax5() = panels("ax5", acc = HigAccessibility(contentSize = HigContentSize.AX5))
    @Test fun rtl() = panels("rtl", dir = LayoutDirection.Rtl)

    @Test fun scenePull0() = scene("pull0", state(0f), false)
    @Test fun scenePull50() = scene("pull50", state(PULL_HALF), false)
    @Test fun scenePull100() = scene("pull100", state(PULL_FULL), false)
    @Test fun sceneRefreshing() = scene("refreshing", state(60f, spinning = true, elapsedMs = SPIN_MS), true)

    private companion object {
        const val PULL_HALF = 93.33f
        const val PULL_FULL = 170.67f
        const val SPIN_MS = 3650
        // 224dp 패널은 화면 높이 기준 임계가 43dp 라 사다리 비율(50%/100%)로 환산한 당김값
        const val PANEL_HALF = 27.6f
        const val PANEL_FULL = 48f
    }
}
