package io.tedd.cmp.hig.sample.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigText
import androidx.compose.foundation.layout.Box
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.selection.HigSegmentedControl
import io.tedd.cmp.hig.icons.HigIcons

/** S7 HigSegmentedControl 카탈로그 페이지: 텍스트(균등)·텍스트(내용 비례)·아이콘·비활성. 필을 누른 채 끌어 이동할 수 있다. */
@Composable
fun SegmentedCatalogPage(modifier: Modifier = Modifier) {
    var equal by remember { mutableIntStateOf(0) }
    var proportional by remember { mutableIntStateOf(1) }
    var icons by remember { mutableIntStateOf(0) }
    Box(modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Labeled("균등 폭") {
                HigSegmentedControl(equal, { equal = it }) { segment("One"); segment("Two"); segment("Three") }
            }
            Labeled("내용 비례 폭") {
                HigSegmentedControl(proportional, { proportional = it }, proportionalWidths = true) {
                    segment("일"); segment("주간"); segment("Month"); segment("Year")
                }
            }
            Labeled("아이콘") {
                HigSegmentedControl(icons, { icons = it }) {
                    segment(HigIcons.Search, "검색"); segment(HigIcons.Checkmark, "확인"); segment(HigIcons.Plus, "추가")
                }
            }
            Labeled("비활성") {
                HigSegmentedControl(1, {}, enabled = false) { segment("One"); segment("Two"); segment("Three") }
            }
        }
    }
}

@Composable
private fun Labeled(label: String, control: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        HigText(label)
        control()
    }
}
