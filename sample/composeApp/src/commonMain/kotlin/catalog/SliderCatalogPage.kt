package io.tedd.cmp.hig.sample.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigText
import androidx.compose.foundation.layout.Box
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.selection.HigRangeSlider
import io.tedd.cmp.hig.components.selection.HigSlider

/** S4/S5 HigSlider·HigRangeSlider 카탈로그 페이지: 연속·스텝·끝 아이콘·틴트·비활성·범위. */
@Composable
fun SliderCatalogPage(modifier: Modifier = Modifier) {
    val colors = HigTheme.colors
    var basic by remember { mutableStateOf(0.4f) }
    var stepped by remember { mutableStateOf(0.5f) }
    var icons by remember { mutableStateOf(0.7f) }
    var tinted by remember { mutableStateOf(0.3f) }
    var range by remember { mutableStateOf(0.25f..0.75f) }
    var steppedRange by remember { mutableStateOf(20f..60f) }
    Box(modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Labeled("연속 ${(basic * 100).toInt()}%") { HigSlider(basic, { basic = it }) }
            Labeled("스텝 5단계(steps = 3) ${(stepped * 100).toInt()}%") { HigSlider(stepped, { stepped = it }, steps = 3) }
            Labeled("끝 아이콘") {
                HigSlider(
                    icons, { icons = it },
                    minimumIcon = { HigText("−", color = colors.secondaryLabel) },
                    maximumIcon = { HigText("+", color = colors.secondaryLabel) },
                )
            }
            Labeled("틴트(systemGreen)") { HigSlider(tinted, { tinted = it }, tint = colors.systemGreen) }
            Labeled("비활성") { HigSlider(0.6f, {}, enabled = false) }
            Labeled("범위 ${(range.start * 100).toInt()}%..${(range.endInclusive * 100).toInt()}%") { HigRangeSlider(range, { range = it }) }
            Labeled("범위 0..100, 스텝 9 ${steppedRange.start.toInt()}..${steppedRange.endInclusive.toInt()}") {
                HigRangeSlider(steppedRange, { steppedRange = it }, valueRange = 0f..100f, steps = 9)
            }
        }
    }
}

@Composable
private fun Labeled(label: String, slider: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        HigText(label)
        slider()
    }
}
