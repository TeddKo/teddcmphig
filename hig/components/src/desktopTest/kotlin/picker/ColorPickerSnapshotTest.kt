package picker

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigSurface
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.picker.ColorPickerTab
import io.tedd.cmp.hig.components.picker.ColorPickerContent
import io.tedd.cmp.hig.components.picker.ColorWellBody
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import io.tedd.cmp.hig.tokens.a11y.HigContentSize
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/** HigColorWell 그리기부 + HigColorPicker 세 탭 스냅샷. */
class ColorPickerSnapshotTest {
    private val green = Color(0.2f, 0.78f, 0.35f)

    @Composable
    private fun Scene(tab: ColorPickerTab, withWells: Boolean) {
        val colors = HigTheme.colors
        HigSurface(colors.systemGroupedBackground, Modifier.fillMaxSize()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (withWells) {
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        ColorWellBody(green)
                        ColorWellBody(green.copy(alpha = 0.5f))
                        ColorWellBody(Color.Black)
                        ColorWellBody(green, enabled = false)
                    }
                }
                ColorPickerContent(green.copy(alpha = 0.8f), {}, Modifier, true, tab)
            }
        }
    }

    private fun scene(id: String, tab: ColorPickerTab = ColorPickerTab.Grid, dark: Boolean = false, acc: HigAccessibility = HigAccessibility(), dir: LayoutDirection? = null) {
        snapshot("colorpicker-$id", DpSize(402.dp, 760.dp), warmupFrames = 2) {
            HigTheme(darkTheme = dark, accessibility = acc, fontFamily = SnapshotInter, layoutDirection = dir) {
                Scene(tab, withWells = tab == ColorPickerTab.Grid)
            }
        }
    }

    @Test fun light() = scene("light")
    @Test fun dark() = scene("dark", dark = true)
    @Test fun lightIncreaseContrast() = scene("light-ic", acc = HigAccessibility(increaseContrast = true))
    @Test fun ax5() = scene("ax5", acc = HigAccessibility(contentSize = HigContentSize.AX5))
    @Test fun rtl() = scene("rtl", dir = LayoutDirection.Rtl)
    @Test fun spectrum() = scene("spectrum", ColorPickerTab.Spectrum)
    @Test fun sliders() = scene("sliders", ColorPickerTab.Sliders)
}
