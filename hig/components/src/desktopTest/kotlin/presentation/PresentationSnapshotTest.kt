package presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.action.HigButtonRole
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigBackground
import io.tedd.cmp.hig.components.presentation.HigAlert
import io.tedd.cmp.hig.components.presentation.HigConfirmationDialog
import io.tedd.cmp.hig.components.presentation.HigPopover
import io.tedd.cmp.hig.components.presentation.PopoverCompactAdaptation
import io.tedd.cmp.hig.components.foundation.higAnchor
import io.tedd.cmp.hig.components.foundation.rememberHigAnchor
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import io.tedd.cmp.hig.tokens.a11y.HigContentSize
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/** Alert/ConfirmationDialog/Popover 스냅샷: light/dark/IC/AX5/RTL 각 5종 + 변형. 등장 스프링은 명시 프레임 시각으로 정착시킨다. */
class PresentationSnapshotTest {
    private val size = DpSize(402.dp, 874.dp)
    private val settle = longArrayOf(0L, 300_000_000L, 1_000_000_000L, 2_000_000_000L, 3_000_000_000L)

    private fun scene(
        id: String, dark: Boolean = false, acc: HigAccessibility = HigAccessibility(), dir: LayoutDirection? = null,
        s: DpSize = size, overlay: @Composable () -> Unit,
    ) {
        snapshot("presentation-$id", s, warmupFrames = 0, frameNanos = settle) {
            HigTheme(darkTheme = dark, accessibility = acc, fontFamily = SnapshotInter, layoutDirection = dir) {
                val c = HigTheme.colors
                CompositionLocalProvider(LocalHigBackground provides c.systemGroupedBackground) {
                    Column(Modifier.fillMaxSize().background(c.systemGroupedBackground).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        repeat(12) { HigText("Background row $it", Modifier.background(c.secondarySystemGroupedBackground).padding(12.dp)) }
                    }
                    overlay()
                }
            }
        }
    }

    @Composable private fun TwoButtons() = HigAlert(true, {}, "Save changes?", "Your edits will be lost if you do not save them.") {
        action("Cancel", HigButtonRole.Cancel); action("Save")
    }

    @Composable private fun Sheet() = HigConfirmationDialog(true, {}, "Manage photo", "Choose an action.") {
        action("Copy"); action("Delete", HigButtonRole.Destructive); action("Cancel", HigButtonRole.Cancel)
    }

    @Composable private fun Pop(adapt: PopoverCompactAdaptation = PopoverCompactAdaptation.Popover) {
        val anchor = rememberHigAnchor()
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Box(Modifier.size(80.dp, 32.dp).higAnchor(anchor)) }
        HigPopover(true, {}, anchor, compactAdaptation = adapt) { HigText("The arrow points to the anchor.", Modifier.padding(16.dp)) }
    }

    private val ic = HigAccessibility(increaseContrast = true)
    private val ax5 = HigAccessibility(contentSize = HigContentSize.AX5)

    @Test fun alertLight() = scene("alert-light") { TwoButtons() }
    @Test fun alertDark() = scene("alert-dark", dark = true) { TwoButtons() }
    @Test fun alertIc() = scene("alert-ic", acc = ic) { TwoButtons() }
    @Test fun alertAx5() = scene("alert-ax5", acc = ax5) { TwoButtons() }
    @Test fun alertRtl() = scene("alert-rtl", dir = LayoutDirection.Rtl) { TwoButtons() }
    @Test fun alertThreeButtons() = scene("alert-three") {
        HigAlert(true, {}, "Save changes?", "Your edits will be lost if you do not save them.") {
            action("Cancel", HigButtonRole.Cancel); action("Delete", HigButtonRole.Destructive); action("Save")
        }
    }

    @Test fun confirmationLight() = scene("confirmation-light") { Sheet() }
    @Test fun confirmationDark() = scene("confirmation-dark", dark = true) { Sheet() }
    @Test fun confirmationIc() = scene("confirmation-ic", acc = ic) { Sheet() }
    @Test fun confirmationAx5() = scene("confirmation-ax5", acc = ax5) { Sheet() }
    @Test fun confirmationRtl() = scene("confirmation-rtl", dir = LayoutDirection.Rtl) { Sheet() }

    @Test fun popoverLight() = scene("popover-light") { Pop() }
    @Test fun popoverDark() = scene("popover-dark", dark = true) { Pop() }
    @Test fun popoverIc() = scene("popover-ic", acc = ic) { Pop() }
    @Test fun popoverAx5() = scene("popover-ax5", acc = ax5) { Pop() }
    @Test fun popoverRtl() = scene("popover-rtl", dir = LayoutDirection.Rtl) { Pop() }
    @Test fun popoverCompactSheet() = scene("popover-compact-sheet") { Pop(PopoverCompactAdaptation.Sheet) }
    @Test fun popoverRegularWidth() = scene("popover-regular", s = DpSize(820.dp, 600.dp)) { Pop(PopoverCompactAdaptation.Sheet) }
}
