package selection

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigBackground
import io.tedd.cmp.hig.components.foundation.rememberControlGlass
import io.tedd.cmp.hig.components.selection.SliderBody
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import io.tedd.cmp.hig.tokens.a11y.HigContentSize
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/** HigSlider/HigRangeSlider 그리기부 스냅샷: 0 / 중간 / 1 / 렌즈(눌림) / 비활성 / 틴트 / 범위(끝 썸 렌즈). 투명도 줄이기는 흰 썸이 보이도록 회색 페이지 위에서 렌더. */
class HigSliderSnapshotTest {
    private val size = DpSize(340.dp, 330.dp)
    private val frames = LongArray(40) { 16_666_667L * (it + 1) }

    @Composable
    private fun One(pos: Float, lens: Float = 0f, enabled: Boolean = true, tint: Color = HigTheme.colors.accent) {
        val glass = rememberControlGlass()
        SliderBody(glass, 1, { pos }, { lens }, tint, enabled)
    }

    @Composable
    private fun Range(a: Float, b: Float, lensIndex: Int) {
        val glass = rememberControlGlass()
        SliderBody(glass, 2, { if (it == 0) a else b }, { if (it == lensIndex) 1f else 0f }, HigTheme.colors.accent, true)
    }

    private fun scene(
        id: String,
        dark: Boolean = false,
        acc: HigAccessibility = HigAccessibility(),
        dir: LayoutDirection? = null,
        grayPage: Boolean = false,
    ) {
        snapshot("slider-$id", size, frameNanos = frames) {
            HigTheme(darkTheme = dark, accessibility = acc, fontFamily = SnapshotInter, layoutDirection = dir) {
                val colors = HigTheme.colors
                val page = if (grayPage) colors.systemGroupedBackground else colors.secondarySystemGroupedBackground
                CompositionLocalProvider(LocalHigBackground provides page) {
                    Column(
                        Modifier.fillMaxSize().background(page).padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                    ) {
                        One(0f)
                        One(0.3f)
                        One(1f)
                        One(0.3f, lens = 1f)
                        One(0.6f, enabled = false)
                        One(0.5f, tint = colors.systemGreen)
                        Range(0.2f, 0.8f, lensIndex = 1)
                    }
                }
            }
        }
    }

    @Test fun light() = scene("light")
    @Test fun dark() = scene("dark", dark = true)
    @Test fun lightIncreaseContrast() = scene("light-ic", acc = HigAccessibility(increaseContrast = true))
    @Test fun ax5() = scene("ax5", acc = HigAccessibility(contentSize = HigContentSize.AX5))
    @Test fun rtl() = scene("rtl", dir = LayoutDirection.Rtl)
    @Test fun reduceTransparency() = scene("reduce-transparency", acc = HigAccessibility(reduceTransparency = true), grayPage = true)
}
