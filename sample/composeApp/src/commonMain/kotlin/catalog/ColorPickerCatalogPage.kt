package io.tedd.cmp.hig.sample.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.picker.HigColorPicker
import io.tedd.cmp.hig.components.picker.HigColorWell

/** S16 HigColorWell·HigColorPicker 카탈로그 페이지: 우물(시트 열림) 3종, 인라인 선택기. */
@Composable
fun ColorPickerCatalogPage(modifier: Modifier = Modifier) {
    var fill by remember { mutableStateOf(Color(0.2f, 0.78f, 0.35f)) }
    var stroke by remember { mutableStateOf(Color(0f, 0.53f, 1f)) }
    var inline by remember { mutableStateOf(Color(1f, 0.58f, 0f, 0.8f)) }
    Box(modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                HigColorWell(fill, { fill = it }, title = "Fill")
                HigText("Fill (불투명도 지원)")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                HigColorWell(stroke, { stroke = it }, supportsOpacity = false, title = "Stroke")
                HigText("Stroke (불투명도 없음)")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                HigColorWell(fill, {}, enabled = false, title = "Disabled")
                HigText("비활성")
            }
            HigText("인라인 HigColorPicker")
            HigColorPicker(inline, { inline = it })
        }
    }
}
