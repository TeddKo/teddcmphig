package foundation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigGlassTint
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigBackground
import io.tedd.cmp.hig.components.foundation.rememberControlGlass
import io.tedd.cmp.hig.components.selection.HigPageControl
import io.tedd.cmp.hig.components.selection.HigSegment
import io.tedd.cmp.hig.components.selection.HigStepper
import io.tedd.cmp.hig.components.selection.PageControlBackground
import io.tedd.cmp.hig.components.selection.SegmentedBody
import io.tedd.cmp.hig.components.selection.SliderBody
import io.tedd.cmp.hig.components.selection.ToggleBody
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.icons.SymbolScale
import io.tedd.cmp.hig.icons.SymbolWeight
import io.tedd.cmp.hig.tokens.type.HigTextStyle
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/** 무반응 요소(토글·슬라이더·분할 컨트롤·스테퍼)는 테마 틴트 강도를 0·1 로 줘도 기존 골든(강도 기본) id 와 픽셀 동일해야 한다. */
class GlassTintNonReactingTest {
    private fun toggle(tint: HigGlassTint) = snapshot("toggle-light", DpSize(500.dp, 80.dp), warmupFrames = 2) {
        HigTheme(darkTheme = false, fontFamily = SnapshotInter, glassTint = tint) {
            val colors = HigTheme.colors
            CompositionLocalProvider(LocalHigBackground provides colors.secondarySystemGroupedBackground) {
                Row(
                    Modifier.fillMaxSize().background(colors.secondarySystemGroupedBackground).padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    @Composable fun One(pos: Float, lens: Float, enabled: Boolean = true) {
                        ToggleBody(rememberControlGlass(), { pos }, { lens }, HigTheme.colors.systemGreen, enabled, false)
                    }
                    One(0f, 0f)
                    One(1f, 0f)
                    One(0.5f, 1f)
                    One(1f, 1f)
                    One(1f, 0f, enabled = false)
                    One(0f, 0f, enabled = false)
                }
            }
        }
    }

    private fun slider(tint: HigGlassTint) = snapshot("slider-light", DpSize(340.dp, 330.dp), warmupFrames = 2) {
        HigTheme(darkTheme = false, fontFamily = SnapshotInter, glassTint = tint) {
            val colors = HigTheme.colors
            CompositionLocalProvider(LocalHigBackground provides colors.secondarySystemGroupedBackground) {
                Column(
                    Modifier.fillMaxSize().background(colors.secondarySystemGroupedBackground).padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                ) {
                    @Composable fun One(pos: Float, lens: Float = 0f, enabled: Boolean = true, tint: androidx.compose.ui.graphics.Color = HigTheme.colors.accent) {
                        SliderBody(rememberControlGlass(), 1, { pos }, { lens }, tint, enabled)
                    }
                    One(0f)
                    One(0.3f)
                    One(1f)
                    One(0.3f, lens = 1f)
                    One(0.6f, enabled = false)
                    One(0.5f, tint = colors.systemGreen)
                    SliderBody(rememberControlGlass(), 2, { if (it == 0) 0.2f else 0.8f }, { if (it == 1) 1f else 0f }, colors.accent, true)
                }
            }
        }
    }

    private fun segmented(tint: HigGlassTint) = snapshot("segmented-light", DpSize(380.dp, 520.dp), warmupFrames = 2) {
        HigTheme(darkTheme = false, fontFamily = SnapshotInter, glassTint = tint) {
            val colors = HigTheme.colors
            val text = listOf("One", "Two", "Three").map { HigSegment(it, null, null) }
            val wide = listOf("Day", "Week", "Month", "Year").map { HigSegment(it, null, null) }
            val icons = listOf(HigIcons.Search, HigIcons.Checkmark, HigIcons.Plus).mapIndexed { i, g ->
                HigSegment(null, g.imageVector(SymbolWeight.Regular, SymbolScale.Medium), "icon$i")
            }
            CompositionLocalProvider(LocalHigBackground provides colors.systemGroupedBackground) {
                Column(
                    Modifier.fillMaxSize().background(colors.systemGroupedBackground).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
                ) {
                    @Composable fun One(items: List<HigSegment>, pos: Float, lens: Float = 0f, enabled: Boolean = true, proportional: Boolean = false) {
                        SegmentedBody(items, rememberControlGlass(), { pos }, Math.round(pos), { lens }, enabled, proportional, Modifier.width(348.dp))
                    }
                    One(text, 0f)
                    One(text, 1f)
                    One(text, 2f)
                    One(text, 0.5f, lens = 1f)
                    One(text, 2f, lens = 1f)
                    One(text, 1f, enabled = false)
                    One(wide, 1f, proportional = true)
                    One(icons, 1f)
                }
            }
        }
    }

    private fun stepper(tint: HigGlassTint) = snapshot("stepper-pagecontrol-light", DpSize(220.dp, 440.dp), warmupFrames = 20) {
        HigTheme(darkTheme = false, fontFamily = SnapshotInter, glassTint = tint) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HigText("Stepper", style = HigTextStyle.Footnote)
                HigStepper(5, {}, 0..10)
                HigStepper(0, {}, 0..10)
                HigStepper(10, {}, 0..10)
                HigStepper(5, {}, 0..10, enabled = false)
                HigText("PageControl", style = HigTextStyle.Footnote)
                HigPageControl(5, 2, {})
                HigPageControl(20, 10, {})
                HigPageControl(20, 0, {}, background = PageControlBackground.Prominent)
                HigPageControl(5, 4, null, background = PageControlBackground.Minimal)
            }
        }
    }

    @Test fun toggleClear() = toggle(HigGlassTint.Clear)
    @Test fun toggleTinted() = toggle(HigGlassTint.Tinted)
    @Test fun sliderClear() = slider(HigGlassTint.Clear)
    @Test fun sliderTinted() = slider(HigGlassTint.Tinted)
    @Test fun segmentedClear() = segmented(HigGlassTint.Clear)
    @Test fun segmentedTinted() = segmented(HigGlassTint.Tinted)
    @Test fun stepperClear() = stepper(HigGlassTint.Clear)
    @Test fun stepperTinted() = stepper(HigGlassTint.Tinted)
}
