package io.tedd.cmp.hig.sample.catalog

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.action.HigButtonRole
import io.tedd.cmp.hig.components.list.HigList
import io.tedd.cmp.hig.components.list.HigSwipeActions
import io.tedd.cmp.hig.components.list.SwipeAction
import io.tedd.cmp.hig.components.list.HigListRow
import io.tedd.cmp.hig.components.list.HigListStyle
import io.tedd.cmp.hig.components.list.HigRowIcon
import io.tedd.cmp.hig.components.list.RowAccessory
import io.tedd.cmp.hig.components.list.disclosureGroup
import io.tedd.cmp.hig.components.selection.HigSegmentedControl
import io.tedd.cmp.hig.components.selection.radioGroupRows
import io.tedd.cmp.hig.icons.HigIcons

/** L1-L4(+S3 목록형) 데모: 스타일 전환, 액세서리 5종, 아이콘 타일, 펼침 그룹, 스와이프 액션, 라디오 그룹, Lazy 1000행. */
@Composable
fun ListCatalogPage() {
    val c = HigTheme.colors
    var styleIndex by rememberSaveable { mutableStateOf(0) }
    var last by rememberSaveable { mutableStateOf("-") }
    var wifi by rememberSaveable { mutableStateOf(true) }
    var open by rememberSaveable { mutableStateOf(false) }
    var radio by rememberSaveable { mutableStateOf("Medium") }
    val style = HigListStyle.entries[styleIndex]
    Column(Modifier.fillMaxSize()) {
        HigSegmentedControl(styleIndex, { styleIndex = it }, Modifier.fillMaxWidth().padding(16.dp)) {
            HigListStyle.entries.forEach { segment(it.name) }
        }
        HigList(Modifier.fillMaxWidth().weight(1f), style = style) {
            section("Settings", "Rows with accessories, icon tiles and a switch.") {
                row { HigListRow("Wi-Fi", icon = { HigRowIcon(HigIcons.Globe, c.systemBlue) }, accessory = RowAccessory.Toggle(wifi) { wifi = it }) }
                row { HigListRow("Notifications", icon = { HigRowIcon(HigIcons.Bell, c.systemRed) }, accessory = RowAccessory.Chevron, onClick = {}) }
                row { HigListRow("Storage", subtitle = "12 GB of 64 GB", accessory = RowAccessory.Value("52 GB", chevron = true), onClick = {}) }
                row { HigListRow("About", accessory = RowAccessory.Info, onInfoClick = {}) }
            }
            section("Swipe actions", "Last action: $last") {
                val trailing = listOf(
                    SwipeAction("Delete", null, c.systemRed, HigButtonRole.Destructive) { last = "Delete" },
                    SwipeAction("Flag", null, c.systemOrange) { last = "Flag" },
                )
                val leading = listOf(SwipeAction("Pin", null, c.systemBlue) { last = "Pin" })
                row("s1", HigSwipeActions(trailing = trailing, leading = leading)) { HigListRow("Both sides, full swipe") }
                row("s2", HigSwipeActions(trailing = trailing, allowsFullSwipe = false)) { HigListRow("Trailing, no full swipe") }
                row("s3", HigSwipeActions(leading = leading)) { HigListRow("Leading only") }
            }
            section("Text size") {
                radioGroupRows(listOf("Small", "Medium", "Large"), radio, { radio = it }) { it }
            }
            section("Advanced") {
                disclosureGroup(open, { open = it }, "More options", key = "more") {
                    row("o1") { HigListRow("Option one") }
                    row("o2") { HigListRow("Option two") }
                }
            }
            section("Lazy 1000 rows") {
                rows(1000, key = { "r$it" }) { i ->
                    HigListRow("Row ${i + 1}", icon = if (i % 5 == 0) ({ HigRowIcon(HigIcons.Star, Color(0xFFFF9500)) }) else null, accessory = RowAccessory.Chevron, onClick = {})
                }
            }
        }
    }
}
