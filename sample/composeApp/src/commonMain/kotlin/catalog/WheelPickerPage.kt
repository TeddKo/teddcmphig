package io.tedd.cmp.hig.sample.catalog

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.picker.HigWheelPicker
import io.tedd.cmp.hig.components.picker.HigWheelPickerRow
import io.tedd.cmp.hig.components.picker.HigWheelState
import io.tedd.cmp.hig.components.picker.HigWheelText
import io.tedd.cmp.hig.components.picker.rememberHigWheelState

/** S13 HigWheelPicker 카탈로그 페이지. 등록: `"S13" to { WheelPickerPage() }`. */
@Composable
fun WheelPickerPage() {
    var cyclic by rememberSaveable { mutableStateOf(true) }
    var columns by rememberSaveable { mutableStateOf(3) }
    val month = rememberHigWheelState(10)
    val day = rememberHigWheelState(15)
    val year = rememberHigWheelState(16)
    val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    CatalogPageLayout(
        demo = {
            HigWheelPickerRow(Modifier.fillMaxWidth()) {
                HigWheelPicker(month, 12, Modifier.weight(1.4f), cyclic = cyclic, itemDescription = { months[it] }) { HigWheelText(months[it]) }
                if (columns >= 2) HigWheelPicker(day, 31, Modifier.weight(1f), cyclic = cyclic) { HigWheelText("${it + 1}") }
                if (columns >= 3) HigWheelPicker(year, 40, Modifier.weight(1.2f)) { HigWheelText("${2010 + it}") }
            }
        },
        properties = {
            PropertyRow("Cyclic") {
                HigText(if (cyclic) "On" else "Off", Modifier.clickable { cyclic = !cyclic }, color = HigTheme.colors.accent)
            }
            PropertyRow("Columns") {
                HigText("$columns", Modifier.clickable { columns = columns % 3 + 1 }, color = HigTheme.colors.accent)
            }
            PropertyRow("Selected") {
                SelectedText(month, day, year, months)
            }
        },
    )
}


/** 선택값 읽기를 이 스코프로 가둬 행이 바뀔 때 속성 패널 전체가 재구성되지 않게 한다. */
@Composable
private fun SelectedText(month: HigWheelState, day: HigWheelState, year: HigWheelState, months: List<String>) {
    HigText("${months[month.selectedIndex]} ${day.selectedIndex + 1}, ${2010 + year.selectedIndex}", color = HigTheme.colors.secondaryLabel)
}
