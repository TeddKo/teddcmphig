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
import io.tedd.cmp.hig.components.action.HigButton
import io.tedd.cmp.hig.components.action.HigButtonRole
import io.tedd.cmp.hig.components.action.HigButtonStyle
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.presentation.HigAlert
import io.tedd.cmp.hig.components.presentation.HigConfirmationDialog
import io.tedd.cmp.hig.components.presentation.HigPopover
import io.tedd.cmp.hig.components.presentation.PopoverCompactAdaptation
import io.tedd.cmp.hig.components.presentation.PopoverEdge
import io.tedd.cmp.hig.components.foundation.higAnchor
import io.tedd.cmp.hig.components.foundation.rememberHigAnchor

/** P3 HigPopover · P4 HigAlert · P5 HigConfirmationDialog 카탈로그 페이지. */
@Composable
fun PresentationCatalogPage(modifier: Modifier = Modifier) {
    var alert2 by remember { mutableStateOf(false) }
    var alert3 by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf(false) }
    var anchoredSheet by remember { mutableStateOf(false) }
    var popover by remember { mutableStateOf(false) }
    var popoverSheet by remember { mutableStateOf(false) }
    var last by remember { mutableStateOf("-") }
    val popAnchor = rememberHigAnchor()
    val sheetAnchor = rememberHigAnchor()
    val sheetPopAnchor = rememberHigAnchor()

    Column(modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HigText("마지막 선택: $last")
        HigButton("Alert (2 버튼)", { alert2 = true }, style = HigButtonStyle.Gray)
        HigButton("Alert (3 버튼, 세로)", { alert3 = true }, style = HigButtonStyle.Gray)
        HigButton("ConfirmationDialog (하단 카드)", { sheet = true }, style = HigButtonStyle.Gray)
        HigButton("ConfirmationDialog (앵커)", { anchoredSheet = true }, Modifier.higAnchor(sheetAnchor), style = HigButtonStyle.Gray)
        HigButton("Popover (항상 팝오버)", { popover = true }, Modifier.higAnchor(popAnchor), style = HigButtonStyle.Gray)
        HigButton("Popover (콤팩트 = 하단 패널)", { popoverSheet = true }, Modifier.higAnchor(sheetPopAnchor), style = HigButtonStyle.Gray)
    }

    HigAlert(alert2, { alert2 = false }, "Save changes?", "Your edits will be lost if you do not save them.") {
        action("Cancel", HigButtonRole.Cancel) { last = "Cancel" }
        action("Save") { last = "Save" }
    }
    HigAlert(alert3, { alert3 = false }, "Save changes?", "Your edits will be lost if you do not save them.") {
        action("Cancel", HigButtonRole.Cancel) { last = "Cancel" }
        action("Delete", HigButtonRole.Destructive) { last = "Delete" }
        action("Save") { last = "Save" }
    }
    HigConfirmationDialog(sheet, { sheet = false }, "Manage photo", "Choose an action.") {
        action("Copy") { last = "Copy" }
        action("Delete", HigButtonRole.Destructive) { last = "Delete" }
        action("Cancel", HigButtonRole.Cancel) { last = "Cancel" }
    }
    HigConfirmationDialog(anchoredSheet, { anchoredSheet = false }, "Manage photo", "Choose an action.", anchor = sheetAnchor) {
        action("Copy") { last = "Copy" }
        action("Delete", HigButtonRole.Destructive) { last = "Delete" }
    }
    HigPopover(popover, { popover = false }, popAnchor, arrowEdge = PopoverEdge.Top, compactAdaptation = PopoverCompactAdaptation.Popover) {
        HigText("The popover points to its anchor.", Modifier.padding(16.dp))
    }
    HigPopover(popoverSheet, { popoverSheet = false }, sheetPopAnchor) {
        HigText("Compact width adapts to a bottom panel.", Modifier.padding(16.dp))
    }
}
