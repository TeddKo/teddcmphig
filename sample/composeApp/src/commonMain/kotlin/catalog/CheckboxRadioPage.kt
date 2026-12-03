package io.tedd.cmp.hig.sample.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.selection.HigCheckbox
import io.tedd.cmp.hig.components.selection.HigRadioButton

/** S2 HigCheckbox / S3 HigRadioButton 데모: 라벨 유무, 비활성, 라디오 그룹. */
@Composable
fun CheckboxRadioPage() {
    var a by rememberSaveable { mutableStateOf(true) }
    var b by rememberSaveable { mutableStateOf(false) }
    var r by rememberSaveable { mutableStateOf(0) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HigCheckbox(a, { a = it }, label = { HigText("Checked") })
        HigCheckbox(b, { b = it }, label = { HigText("Unchecked") })
        HigCheckbox(true, {}, enabled = false, label = { HigText("Disabled") })
        Column(Modifier.selectableGroup()) {
            listOf("One", "Two", "Three").forEachIndexed { i, t ->
                HigRadioButton(r == i, { r = i }, label = { HigText(t) })
            }
        }
    }
}
