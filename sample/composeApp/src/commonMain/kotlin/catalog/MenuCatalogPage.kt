package io.tedd.cmp.hig.sample.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.action.HigButtonRole
import io.tedd.cmp.hig.components.action.HigPopUpButton
import io.tedd.cmp.hig.components.action.HigPullDownButton
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.presentation.MenuRowLayout
import io.tedd.cmp.hig.components.presentation.higContextMenu
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.tokens.type.HigTextStyle

/** P1 HigMenu · P2 higContextMenu · A4 HigPullDownButton · A5 HigPopUpButton 카탈로그 페이지. */
@Composable
fun MenuCatalogPage() {
    val c = HigTheme.colors
    var sort by remember { mutableStateOf("Name") }
    var last by remember { mutableStateOf("-") }
    Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            HigPullDownButton({ HigText("Actions") }) {
                section("Manage photo") {
                    item("Share", icon = HigIcons.Share) { last = "Share" }
                    item("Unavailable", enabled = false) {}
                }
                section {
                    submenu("More", icon = HigIcons.More) {
                        item("Copy link", icon = HigIcons.Link) { last = "Copy link" }
                        item("Edit", icon = HigIcons.Edit) { last = "Edit" }
                    }
                    item("Delete", icon = HigIcons.Delete, role = HigButtonRole.Destructive) { last = "Delete" }
                }
            }
            HigPopUpButton(sort, listOf("Name", "Date", "Size"), { sort = it }, { it })
        }
        HigPullDownButton({ HigText("Edit tools") }) {
            controlRow(MenuRowLayout.Medium) {
                item("Copy", icon = HigIcons.Copy) { last = "Copy" }
                item("Edit", icon = HigIcons.Edit) { last = "Edit" }
                item("Delete", icon = HigIcons.Delete, role = HigButtonRole.Destructive) { last = "Delete" }
            }
            item("Share", icon = HigIcons.Share) { last = "Share" }
        }
        Box(
            Modifier.size(220.dp, 90.dp)
                .higContextMenu {
                    item("Copy", icon = HigIcons.Copy) { last = "Copy" }
                    item("Share", icon = HigIcons.Share) { last = "Share" }
                    item("Delete", icon = HigIcons.Delete, role = HigButtonRole.Destructive) { last = "Delete" }
                }
                .background(c.secondarySystemGroupedBackground, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) { HigText("Long press / right click", style = HigTextStyle.Footnote, color = c.secondaryLabel) }
        HigText("Last action: $last", style = HigTextStyle.Footnote, color = c.secondaryLabel)
    }
}
