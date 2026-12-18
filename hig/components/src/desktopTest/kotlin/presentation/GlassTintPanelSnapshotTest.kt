package presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.action.HigButtonRole
import io.tedd.cmp.hig.components.foundation.HigGlassTint
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigGlassTint
import io.tedd.cmp.hig.components.foundation.higAnchor
import io.tedd.cmp.hig.components.foundation.rememberHigAnchor
import io.tedd.cmp.hig.components.presentation.HigAlert
import io.tedd.cmp.hig.components.presentation.HigConfirmationDialog
import io.tedd.cmp.hig.components.presentation.HigMenu
import io.tedd.cmp.hig.components.presentation.HigPopover
import io.tedd.cmp.hig.components.presentation.HigSheet
import io.tedd.cmp.hig.components.presentation.HigSheetState
import io.tedd.cmp.hig.components.presentation.PopoverCompactAdaptation
import io.tedd.cmp.hig.components.presentation.SheetDetent
import io.tedd.cmp.hig.icons.HigIcons
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/**
 * 패널 계열(시트·팝오버·알림·확인 대화상자·메뉴)의 틴트 강도 0(t0)·1(t1) 렌더: 체커 무늬 배경 위.
 * default 는 강도 생략(단계 10) 렌더로, origin/main 렌더와 바이트 동일한 골든과 같아야 한다.
 */
class GlassTintPanelSnapshotTest {
    private val size = DpSize(402.dp, 560.dp)
    private val frames = LongArray(40) { 75_000_000L * (it + 1) }
    private val menuOpenFrames = 12
    private val checkerA = Color(red = 0.95f, green = 0.3f, blue = 0.25f)
    private val checkerB = Color(red = 0.15f, green = 0.35f, blue = 0.9f)

    @Composable
    private fun Checker() {
        Box(
            Modifier.fillMaxSize().drawBehind {
                val cell = 8.dp.toPx()
                drawRect(checkerA)
                var y = 0
                while (y * cell < this.size.height) {
                    var x = 0
                    while (x * cell < this.size.width) {
                        if ((x + y) % 2 == 0) drawRect(checkerB, Offset(x * cell, y * cell), Size(cell, cell))
                        x++
                    }
                    y++
                }
            },
        )
    }

    private fun scene(id: String, dark: Boolean, overlay: @Composable () -> Unit) =
        snapshot(id, size, frameNanos = frames) {
            HigTheme(darkTheme = dark, fontFamily = SnapshotInter, hapticsEnabled = false) {
                Checker()
                overlay()
            }
        }

    @Composable
    private fun SheetScene(tint: HigGlassTint) {
        val st = remember { HigSheetState(SheetDetent.Medium) }
        HigSheet(st, {}, topInset = 62.dp, glassTint = tint) {
            HigText("Sheet", Modifier.padding(top = 26.dp))
        }
        LaunchedEffect(Unit) {
            while (st.metrics == null) withFrameNanos { }
            withFrameNanos { }
            st.jumpTo(SheetDetent.Medium)
        }
    }

    @Composable
    private fun PopoverScene(tint: HigGlassTint) {
        val anchor = rememberHigAnchor()
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Box(Modifier.size(80.dp, 32.dp).higAnchor(anchor)) }
        HigPopover(true, {}, anchor, compactAdaptation = PopoverCompactAdaptation.Popover, glassTint = tint) {
            HigText("The arrow points to the anchor.", Modifier.padding(16.dp))
        }
    }

    @Composable
    private fun AlertScene(tint: HigGlassTint) =
        HigAlert(true, {}, "Save changes?", "Your edits will be lost if you do not save them.", glassTint = tint) {
            action("Cancel", HigButtonRole.Cancel); action("Save")
        }

    @Composable
    private fun ConfirmationScene(tint: HigGlassTint) =
        HigConfirmationDialog(true, {}, "Manage photo", "Choose an action.", glassTint = tint) {
            action("Copy"); action("Delete", HigButtonRole.Destructive); action("Cancel", HigButtonRole.Cancel)
        }

    @Composable
    private fun MenuScene(tint: HigGlassTint) = CompositionLocalProvider(LocalHigGlassTint provides tint) {
        val anchor = rememberHigAnchor()
        Box(Modifier.padding(start = 20.dp, top = 60.dp).size(88.dp, 44.dp).then(anchor.modifier))
        HigMenu(true, {}, anchor) {
            section("Manage photo") {
                item("Share", icon = HigIcons.Share) {}
                item("Unavailable", enabled = false) {}
            }
            section { item("Delete", icon = HigIcons.Delete, role = HigButtonRole.Destructive) {} }
        }
    }

    @Test fun sheetT0Light() = scene("glassTint_sheet_t0_light", false) { SheetScene(HigGlassTint.Clear) }
    @Test fun sheetT1Light() = scene("glassTint_sheet_t1_light", false) { SheetScene(HigGlassTint.Tinted) }
    @Test fun sheetT0Dark() = scene("glassTint_sheet_t0_dark", true) { SheetScene(HigGlassTint.Clear) }
    @Test fun sheetT1Dark() = scene("glassTint_sheet_t1_dark", true) { SheetScene(HigGlassTint.Tinted) }
    @Test fun sheetDefaultLight() = scene("glassTint_sheet_default_light", false) { SheetScene(HigGlassTint.Default) }
    @Test fun sheetDefaultDark() = scene("glassTint_sheet_default_dark", true) { SheetScene(HigGlassTint.Default) }

    @Test fun sheetStepChangeSwapsSpec() = scene("glassTint_sheet_t1_light", false) {
        var tint by remember { mutableStateOf<HigGlassTint>(HigGlassTint.Clear) }
        SideEffect { tint = HigGlassTint.Tinted }
        SheetScene(tint)
    }

    @Test fun menuStepChangeAfterOpenSwapsSpec() = scene("glassTint_menu_t1_light", false) {
        var tint by remember { mutableStateOf<HigGlassTint>(HigGlassTint.Clear) }
        LaunchedEffect(Unit) {
            repeat(menuOpenFrames) { withFrameNanos { } }
            tint = HigGlassTint.Tinted
        }
        MenuScene(tint)
    }

    @Test fun popoverStepChangeSwapsSpec() = scene("glassTint_popover_t1_light", false) {
        var tint by remember { mutableStateOf<HigGlassTint>(HigGlassTint.Clear) }
        SideEffect { tint = HigGlassTint.Tinted }
        PopoverScene(tint)
    }

    @Test fun alertStepChangeSwapsSpec() = scene("glassTint_alert_t1_light", false) {
        var tint by remember { mutableStateOf<HigGlassTint>(HigGlassTint.Clear) }
        SideEffect { tint = HigGlassTint.Tinted }
        AlertScene(tint)
    }

    @Test fun popoverT0Light() = scene("glassTint_popover_t0_light", false) { PopoverScene(HigGlassTint.Clear) }
    @Test fun popoverT1Light() = scene("glassTint_popover_t1_light", false) { PopoverScene(HigGlassTint.Tinted) }
    @Test fun popoverT0Dark() = scene("glassTint_popover_t0_dark", true) { PopoverScene(HigGlassTint.Clear) }
    @Test fun popoverT1Dark() = scene("glassTint_popover_t1_dark", true) { PopoverScene(HigGlassTint.Tinted) }
    @Test fun popoverDefaultLight() = scene("glassTint_popover_default_light", false) { PopoverScene(HigGlassTint.Default) }
    @Test fun popoverDefaultDark() = scene("glassTint_popover_default_dark", true) { PopoverScene(HigGlassTint.Default) }

    @Test fun alertT0Light() = scene("glassTint_alert_t0_light", false) { AlertScene(HigGlassTint.Clear) }
    @Test fun alertT1Light() = scene("glassTint_alert_t1_light", false) { AlertScene(HigGlassTint.Tinted) }
    @Test fun alertT0Dark() = scene("glassTint_alert_t0_dark", true) { AlertScene(HigGlassTint.Clear) }
    @Test fun alertT1Dark() = scene("glassTint_alert_t1_dark", true) { AlertScene(HigGlassTint.Tinted) }
    @Test fun alertDefaultLight() = scene("glassTint_alert_default_light", false) { AlertScene(HigGlassTint.Default) }
    @Test fun alertDefaultDark() = scene("glassTint_alert_default_dark", true) { AlertScene(HigGlassTint.Default) }

    @Test fun confirmationT0Light() = scene("glassTint_confirmation_t0_light", false) { ConfirmationScene(HigGlassTint.Clear) }
    @Test fun confirmationT1Light() = scene("glassTint_confirmation_t1_light", false) { ConfirmationScene(HigGlassTint.Tinted) }
    @Test fun confirmationT0Dark() = scene("glassTint_confirmation_t0_dark", true) { ConfirmationScene(HigGlassTint.Clear) }
    @Test fun confirmationT1Dark() = scene("glassTint_confirmation_t1_dark", true) { ConfirmationScene(HigGlassTint.Tinted) }
    @Test fun confirmationDefaultLight() = scene("glassTint_confirmation_default_light", false) { ConfirmationScene(HigGlassTint.Default) }
    @Test fun confirmationDefaultDark() = scene("glassTint_confirmation_default_dark", true) { ConfirmationScene(HigGlassTint.Default) }

    @Test fun menuT0Light() = scene("glassTint_menu_t0_light", false) { MenuScene(HigGlassTint.Clear) }
    @Test fun menuT1Light() = scene("glassTint_menu_t1_light", false) { MenuScene(HigGlassTint.Tinted) }
    @Test fun menuT0Dark() = scene("glassTint_menu_t0_dark", true) { MenuScene(HigGlassTint.Clear) }
    @Test fun menuT1Dark() = scene("glassTint_menu_t1_dark", true) { MenuScene(HigGlassTint.Tinted) }
    @Test fun menuDefaultLight() = scene("glassTint_menu_default_light", false) { MenuScene(HigGlassTint.Default) }
    @Test fun menuDefaultDark() = scene("glassTint_menu_default_dark", true) { MenuScene(HigGlassTint.Default) }
}
