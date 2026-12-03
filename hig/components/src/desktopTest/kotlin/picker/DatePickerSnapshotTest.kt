package picker

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.picker.DatePickerComponents
import io.tedd.cmp.hig.components.picker.DatePickerStyle
import io.tedd.cmp.hig.components.picker.HigDatePicker
import io.tedd.cmp.hig.components.picker.HigDateTime
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import io.tedd.cmp.hig.tokens.a11y.HigContentSize
import io.tedd.cmp.hig.tokens.date.CivilDate
import io.tedd.cmp.hig.tokens.date.CivilTime
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/** DatePicker·Calendar 스냅샷: light/dark/IC/AX5/RTL(ar) + iOS 비교 장면(402x874, 선택 2026-11-20, 오늘 11-16). */
class DatePickerSnapshotTest {
    private val value = HigDateTime(CivilDate(2026, 11, 20), CivilTime(9, 41))
    private val today = CivilDate(2026, 11, 16)

    @Composable
    private fun Gallery(tag: String) {
        Column(Modifier.padding(16.dp)) {
            HigDatePicker(value, {}, components = DatePickerComponents.DateAndTime, style = DatePickerStyle.Compact, localeTag = tag, today = today)
            HigDatePicker(value, {}, Modifier.padding(top = 12.dp), DatePickerComponents.DateAndTime, DatePickerStyle.Graphical, localeTag = tag, today = today)
            HigDatePicker(value, {}, Modifier.padding(top = 12.dp), DatePickerComponents.DateAndTime, DatePickerStyle.Wheels, localeTag = tag)
        }
    }

    private fun render(
        id: String, dark: Boolean = false, acc: HigAccessibility = HigAccessibility(), dir: LayoutDirection? = null, tag: String = "en-US",
    ) = snapshot("datepicker-$id", DpSize(402.dp, 940.dp), warmupFrames = 10) {
        HigTheme(darkTheme = dark, accessibility = acc, fontFamily = SnapshotInter, layoutDirection = dir) {
            Box(Modifier.fillMaxSize().background(HigTheme.colors.systemBackground)) { Gallery(tag) }
        }
    }

    private fun scene(id: String, dark: Boolean) = snapshot("datepicker-scene-$id", DpSize(402.dp, 874.dp), warmupFrames = 10) {
        HigTheme(darkTheme = dark, fontFamily = SnapshotInter) {
            Box(Modifier.fillMaxSize().background(HigTheme.colors.systemBackground)) {
                HigDatePicker(value, {}, Modifier.offset(16.dp, 80.dp).width(370.dp), DatePickerComponents.Date, DatePickerStyle.Graphical, today = today, localeTag = "en-US")
                HigDatePicker(value, {}, Modifier.offset(51.dp, 520.dp), DatePickerComponents.DateAndTime, DatePickerStyle.Compact, today = today, localeTag = "en-US")
                HigDatePicker(value, {}, Modifier.offset(41.dp, 590.dp).width(320.dp), DatePickerComponents.Date, DatePickerStyle.Wheels, localeTag = "en-US")
            }
        }
    }

    @Test fun sceneLight() = scene("light", false)
    @Test fun sceneDark() = scene("dark", true)
    @Test fun light() = render("light")
    @Test fun dark() = render("dark", dark = true)
    @Test fun lightHighContrast() = render("light-ic", acc = HigAccessibility(increaseContrast = true))
    @Test fun ax5() = render("ax5", acc = HigAccessibility(contentSize = HigContentSize.AX5))
    @Test fun rtlArabic() = render("rtl-ar", dir = LayoutDirection.Rtl, tag = "ar-EG-u-nu-arab")
    @Test fun korean() = render("ko", tag = "ko-KR")
}
