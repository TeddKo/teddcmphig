package selection

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigBackground
import io.tedd.cmp.hig.components.foundation.rememberControlGlass
import io.tedd.cmp.hig.components.selection.ToggleBody
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import io.tedd.cmp.hig.tokens.a11y.HigContentSize
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/** HigToggle 그리기부 스냅샷: 꺼짐 / 켜짐 / 드래그 렌즈(중간) / 켜짐 렌즈 / 비활성 켜짐·꺼짐 / 켬끔 레이블. */
class HigToggleSnapshotTest {
    private val size = DpSize(500.dp, 80.dp)

    @Composable
    private fun One(pos: Float, lens: Float, enabled: Boolean = true, labels: Boolean = false) {
        val glass = rememberControlGlass()
        ToggleBody(glass, { pos }, { lens }, HigTheme.colors.systemGreen, enabled, labels)
    }

    private fun scene(
        id: String,
        dark: Boolean = false,
        acc: HigAccessibility = HigAccessibility(),
        dir: LayoutDirection? = null,
        cells: @Composable () -> Unit,
    ) {
        snapshot("toggle-$id", size, warmupFrames = 2) {
            HigTheme(darkTheme = dark, accessibility = acc, fontFamily = SnapshotInter, layoutDirection = dir) {
                val colors = HigTheme.colors
                CompositionLocalProvider(LocalHigBackground provides colors.secondarySystemGroupedBackground) {
                    Row(
                        Modifier.fillMaxSize().background(colors.secondarySystemGroupedBackground).padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) { cells() }
                }
            }
        }
    }

    @Composable
    private fun States() {
        One(0f, 0f)
        One(1f, 0f)
        One(0.5f, 1f)
        One(1f, 1f)
        One(1f, 0f, enabled = false)
        One(0f, 0f, enabled = false)
    }

    @Test fun light() = scene("light") { States() }
    @Test fun dark() = scene("dark", dark = true) { States() }
    @Test fun lightIncreaseContrast() = scene("light-ic", acc = HigAccessibility(increaseContrast = true)) { States() }
    @Test fun ax5() = scene("ax5", acc = HigAccessibility(contentSize = HigContentSize.AX5)) { States() }
    @Test fun rtl() = scene("rtl", dir = LayoutDirection.Rtl) { States() }
    @Test fun reduceTransparency() = scene("reduce-transparency", acc = HigAccessibility(reduceTransparency = true)) { States() }
    @Test fun onOffLabels() = scene("on-off-labels") {
        One(0f, 0f, labels = true)
        One(1f, 0f, labels = true)
    }
}
