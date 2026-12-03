package picker

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.picker.HigWheelPicker
import io.tedd.cmp.hig.components.picker.HigWheelPickerRow
import io.tedd.cmp.hig.components.picker.HigWheelText
import io.tedd.cmp.hig.components.picker.rememberHigWheelState
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import io.tedd.cmp.hig.tokens.a11y.HigContentSize
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/** 휠 스냅샷: light/dark/IC/AX5/RTL + 다열·순환. iOS 비교 장면과 같은 320x216, 선택 5. */
class WheelPickerSnapshotTest {
    private val size = DpSize(360.dp, 256.dp)

    @Composable
    private fun Single() {
        val st = rememberHigWheelState(5)
        Box(Modifier.padding(20.dp)) { HigWheelPicker(st, 24) { HigWheelText("Item $it") } }
    }

    @Composable
    private fun Multi() {
        val m = rememberHigWheelState(10)
        val d = rememberHigWheelState(3)
        val y = rememberHigWheelState(7)
        Box(Modifier.padding(20.dp)) {
            HigWheelPickerRow {
                HigWheelPicker(m, 12, Modifier.weight(1f), cyclic = true) { HigWheelText("M${it + 1}") }
                HigWheelPicker(d, 31, Modifier.weight(1f), cyclic = true) { HigWheelText("${it + 1}") }
                HigWheelPicker(y, 20, Modifier.weight(1f)) { HigWheelText("${2010 + it}") }
            }
        }
    }

    private fun render(
        id: String, dark: Boolean = false, acc: HigAccessibility = HigAccessibility(),
        dir: LayoutDirection? = null, multi: Boolean = false,
    ) = snapshot("wheel-$id", size) {
        HigTheme(darkTheme = dark, accessibility = acc, fontFamily = SnapshotInter, layoutDirection = dir) {
            if (multi) Multi() else Single()
        }
    }

    /** iOS 골든 비교용: tools/ios-probe/scenes/wheel*.json 과 같은 402x874 캔버스, 휠 (41,329) 320x216. */
    private fun scene(id: String, dark: Boolean) = snapshot("wheel-scene-$id", DpSize(402.dp, 874.dp)) {
        HigTheme(darkTheme = dark, fontFamily = SnapshotInter) {
            Box(Modifier.fillMaxSize().background(HigTheme.colors.systemBackground)) {
                val st = rememberHigWheelState(5)
                HigWheelPicker(st, 24, Modifier.offset(41.dp, 329.dp).width(320.dp)) { HigWheelText("Item $it") }
            }
        }
    }

    @Test fun sceneLight() = scene("light", false)
    @Test fun sceneDark() = scene("dark", true)
    @Test fun light() = render("light")
    @Test fun dark() = render("dark", dark = true)
    @Test fun lightHighContrast() = render("light-ic", acc = HigAccessibility(increaseContrast = true))
    @Test fun ax5() = render("ax5", acc = HigAccessibility(contentSize = HigContentSize.AX5))
    @Test fun rtl() = render("rtl", dir = LayoutDirection.Rtl)
    @Test fun multiColumnCyclic() = render("multi", multi = true)
    @Test fun multiColumnDark() = render("multi-dark", dark = true, multi = true)
}
