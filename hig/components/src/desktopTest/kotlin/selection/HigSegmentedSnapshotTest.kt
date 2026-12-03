package selection

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import io.tedd.cmp.hig.components.selection.HigSegment
import io.tedd.cmp.hig.components.selection.SegmentedBody
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.icons.SymbolScale
import io.tedd.cmp.hig.icons.SymbolWeight
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import io.tedd.cmp.hig.tokens.a11y.HigContentSize
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/** HigSegmentedControl 그리기부 스냅샷: 선택 0/1/2 · 드래그 렌즈(중간) · 비활성 · 비례 폭 · 아이콘. */
class HigSegmentedSnapshotTest {
    private val size = DpSize(380.dp, 520.dp)
    private val text = listOf("One", "Two", "Three").map { HigSegment(it, null, null) }
    private val wide = listOf("Day", "Week", "Month", "Year").map { HigSegment(it, null, null) }
    private val icons = listOf(HigIcons.Search, HigIcons.Checkmark, HigIcons.Plus).mapIndexed { i, g ->
        HigSegment(null, g.imageVector(SymbolWeight.Regular, SymbolScale.Medium), "icon$i")
    }

    @Composable
    private fun One(
        items: List<HigSegment>, pos: Float, lens: Float = 0f, enabled: Boolean = true, proportional: Boolean = false,
        highlighted: Int = Math.round(pos),
    ) {
        val glass = rememberControlGlass()
        SegmentedBody(items, glass, { pos }, highlighted, { lens }, enabled, proportional, Modifier.width(348.dp))
    }

    private fun scene(
        id: String,
        dark: Boolean = false,
        acc: HigAccessibility = HigAccessibility(),
        dir: LayoutDirection? = null,
        cells: @Composable () -> Unit,
    ) {
        snapshot("segmented-$id", size, warmupFrames = 2) {
            HigTheme(darkTheme = dark, accessibility = acc, fontFamily = SnapshotInter, layoutDirection = dir) {
                val colors = HigTheme.colors
                CompositionLocalProvider(LocalHigBackground provides colors.systemGroupedBackground) {
                    Column(
                        Modifier.fillMaxSize().background(colors.systemGroupedBackground).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
                    ) { cells() }
                }
            }
        }
    }

    @Composable
    private fun States() {
        One(text, 0f)
        One(text, 1f)
        One(text, 2f)
        One(text, 0.5f, lens = 1f)
        One(text, 2f, lens = 1f)
        One(text, 1f, enabled = false)
        One(wide, 1f, proportional = true)
        One(icons, 1f)
    }

    @Test fun light() = scene("light") { States() }
    @Test fun dark() = scene("dark", dark = true) { States() }
    @Test fun ax5() = scene("ax5", acc = HigAccessibility(contentSize = HigContentSize.AX5)) { States() }
    @Test fun rtl() = scene("rtl", dir = LayoutDirection.Rtl) { States() }
    @Test fun reduceTransparency() = scene("reduce-transparency", acc = HigAccessibility(reduceTransparency = true)) { States() }
}
