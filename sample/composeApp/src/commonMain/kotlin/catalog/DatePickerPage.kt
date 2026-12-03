package io.tedd.cmp.hig.sample.catalog

import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.picker.DatePickerComponents
import io.tedd.cmp.hig.components.picker.DatePickerStyle
import io.tedd.cmp.hig.components.picker.HigDatePicker
import io.tedd.cmp.hig.components.picker.HigDateTime
import io.tedd.cmp.hig.tokens.date.CivilDate
import io.tedd.cmp.hig.tokens.date.CivilTime

private val Locales = listOf("en-US", "ko-KR", "ar-EG-u-nu-arab", "en-GB")

/** S14 HigDatePicker · S15 HigCalendar 카탈로그 페이지. 등록: `"S14" to { DatePickerPage() }, "S15" to { DatePickerPage() }`. */
@Composable
fun DatePickerPage() {
    var value by remember { mutableStateOf(HigDateTime(CivilDate(2026, 11, 20), CivilTime(9, 41))) }
    var style by rememberSaveable { mutableStateOf(DatePickerStyle.Graphical) }
    var components by rememberSaveable { mutableStateOf(DatePickerComponents.Date) }
    var ranged by rememberSaveable { mutableStateOf(false) }
    var locale by rememberSaveable { mutableStateOf(0) }
    CatalogPageLayout(
        demo = {
            HigDatePicker(
                value, { value = it }, components = components, style = style, localeTag = Locales[locale],
                range = if (ranged) CivilDate(2026, 11, 10)..CivilDate(2027, 1, 20) else null,
                today = CivilDate(2026, 11, 16), minuteInterval = if (ranged) 5 else 1,
            )
        },
        properties = {
            PropertyRow("Style") { HigText(style.name, Modifier.clickable { style = DatePickerStyle.entries[(style.ordinal + 1) % 3] }, color = HigTheme.colors.accent) }
            PropertyRow("Components") { HigText(components.name, Modifier.clickable { components = DatePickerComponents.entries[(components.ordinal + 1) % 3] }, color = HigTheme.colors.accent) }
            PropertyRow("Range 11/10 - 1/20") { HigText(if (ranged) "On" else "Off", Modifier.clickable { ranged = !ranged }, color = HigTheme.colors.accent) }
            PropertyRow("Locale") { HigText(Locales[locale], Modifier.clickable { locale = (locale + 1) % Locales.size }, color = HigTheme.colors.accent) }
            PropertyRow("Value") { HigText("${value.date} ${value.time.hour}:${value.time.minute}", color = HigTheme.colors.secondaryLabel) }
        },
    )
}
