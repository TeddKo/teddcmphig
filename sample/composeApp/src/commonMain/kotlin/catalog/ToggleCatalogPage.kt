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
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigText
import androidx.compose.foundation.layout.Box
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.selection.HigToggle

/** S1 HigToggle 카탈로그 페이지: 기본·틴트·켬/끔 레이블·비활성·읽기 전용. */
@Composable
fun ToggleCatalogPage(modifier: Modifier = Modifier) {
    val colors = HigTheme.colors
    var basic by remember { mutableStateOf(true) }
    var tinted by remember { mutableStateOf(true) }
    var labeled by remember { mutableStateOf(false) }
    Box(modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Labeled("기본") { HigToggle(basic, { basic = it }) }
            Labeled("틴트(systemBlue)") { HigToggle(tinted, { tinted = it }, tint = colors.systemBlue) }
            Labeled("켬/끔 레이블") { HigToggle(labeled, { labeled = it }, onOffLabels = true) }
            Labeled("비활성(켜짐)") { HigToggle(true, {}, enabled = false) }
            Labeled("비활성(꺼짐)") { HigToggle(false, {}, enabled = false) }
            Labeled("읽기 전용") { HigToggle(true, null) }
        }
    }
}

@Composable
private fun Labeled(label: String, toggle: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        HigText(label)
        toggle()
    }
}
