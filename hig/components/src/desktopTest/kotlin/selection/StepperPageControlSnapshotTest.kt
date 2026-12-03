package selection

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.selection.HigPageControl
import io.tedd.cmp.hig.components.selection.HigStepper
import io.tedd.cmp.hig.components.selection.PageControlBackground
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import io.tedd.cmp.hig.tokens.a11y.HigContentSize
import io.tedd.cmp.hig.tokens.type.HigTextStyle
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/** Stepper(중간/최소/최대/비활성/step 5)와 PageControl(5점/overflow/pill/minimal) 테마 변형 스냅샷. */
class StepperPageControlSnapshotTest {
    private val size = DpSize(220.dp, 440.dp)

    @Composable
    private fun Scene() {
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

    private fun render(
        id: String, dark: Boolean = false, acc: HigAccessibility = HigAccessibility(), dir: LayoutDirection? = null,
    ) = snapshot("stepper-pagecontrol-$id", size, warmupFrames = 20) {
        HigTheme(darkTheme = dark, accessibility = acc, fontFamily = SnapshotInter, layoutDirection = dir) { Scene() }
    }

    @Test fun light() = render("light")
    @Test fun dark() = render("dark", dark = true)
    @Test fun lightHighContrast() = render("light-ic", acc = HigAccessibility(increaseContrast = true))
    @Test fun darkHighContrast() = render("dark-ic", dark = true, acc = HigAccessibility(increaseContrast = true))
    @Test fun ax5() = render("ax5", acc = HigAccessibility(contentSize = HigContentSize.AX5))
    @Test fun rtl() = render("rtl", dir = LayoutDirection.Rtl)
}
