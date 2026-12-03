package presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.action.HigButton
import io.tedd.cmp.hig.components.action.HigButtonSize
import io.tedd.cmp.hig.components.action.HigButtonStyle
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.presentation.HigSheet
import io.tedd.cmp.hig.components.presentation.HigSheetState
import io.tedd.cmp.hig.components.presentation.SheetDetent
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import io.tedd.cmp.hig.tokens.a11y.HigContentSize
import io.tedd.cmp.hig.tokens.type.HigTextStyle
import androidx.compose.runtime.withFrameNanos
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/** 시트 정지 상태 스냅샷: light/dark/IC/AX5/RTL(중간) + Large. 등장 애니메이션은 [HigSheetState.jumpTo] 로 건너뛴다. */
class SheetSnapshotTest {
    private val size = DpSize(402.dp, 874.dp)

    @Composable
    private fun Settled(state: HigSheetState, detent: SheetDetent) {
        LaunchedEffect(Unit) {
            while (state.metrics == null) withFrameNanos { }
            withFrameNanos { }
            state.jumpTo(detent)
        }
    }

    @Composable
    private fun Backdrop() {
        val c = HigTheme.colors
        Column(Modifier.fillMaxSize().background(c.systemGroupedBackground).padding(top = 90.dp, start = 16.dp, end = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(8) { HigText("Background row ${it + 1}", Modifier.fillMaxWidth().background(c.secondarySystemGroupedBackground).padding(16.dp)) }
        }
    }

    @Composable
    private fun FormScene(detent: SheetDetent) {
        val st = remember { HigSheetState(detent) }
        Backdrop()
        HigSheet(
            st, {}, topInset = 62.dp,
            header = {
                HigButton("Cancel", {}, Modifier.leading(), style = HigButtonStyle.Plain, size = HigButtonSize.Medium)
                HigText("New Item", Modifier.title(), style = HigTextStyle.Headline, emphasized = true)
                HigButton("Done", {}, Modifier.trailing(), style = HigButtonStyle.ProminentGlass, size = HigButtonSize.Medium)
            },
        ) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(12) { HigText("Sheet row ${it + 1}", Modifier.fillMaxWidth().padding(vertical = 10.dp)) }
            }
        }
        Settled(st, detent)
    }

    private fun zeroLagSnapshot(id: String, content: @Composable () -> Unit) {
        snapshot(id, size, warmupFrames = 25, content = content)
    }

    private fun render(
        id: String, detent: SheetDetent = SheetDetent.Medium, dark: Boolean = false,
        acc: HigAccessibility = HigAccessibility(), dir: LayoutDirection? = null,
    ) = zeroLagSnapshot("sheet-$id") {
        HigTheme(darkTheme = dark, accessibility = acc, fontFamily = SnapshotInter, layoutDirection = dir) { FormScene(detent) }
    }

    @Test fun light() = render("light")
    @Test fun dark() = render("dark", dark = true)
    @Test fun lightHighContrast() = render("light-ic", acc = HigAccessibility(increaseContrast = true))
    @Test fun ax5() = render("ax5", acc = HigAccessibility(contentSize = HigContentSize.AX5))
    @Test fun rtl() = render("rtl", dir = LayoutDirection.Rtl)
    @Test fun reduceTransparency() = render("rt", acc = HigAccessibility(reduceTransparency = true))
    @Test fun largeLight() = render("large-light", SheetDetent.Large)
    @Test fun largeDark() = render("large-dark", SheetDetent.Large, dark = true)

    /** tools/ios-probe/scenes/sheet.{medium,large}[.dark].json 과 같은 402x874 장면(iOS 골든 비교 입력). */
    @Composable
    private fun NativeScene(detent: SheetDetent) {
        val st = remember { HigSheetState(detent) }
        Box(Modifier.fillMaxSize().background(HigTheme.colors.systemGroupedBackground))
        HigSheet(st, {}, topInset = 62.dp) {
            HigText("Sheet", Modifier.fillMaxWidth().padding(top = 26.dp), style = HigTextStyle.Headline, emphasized = true, textAlign = TextAlign.Center)
        }
        Settled(st, detent)
    }

    private fun scene(id: String, detent: SheetDetent, dark: Boolean) = zeroLagSnapshot("scene-sheet-$id") {
        HigTheme(darkTheme = dark, fontFamily = SnapshotInter) { NativeScene(detent) }
    }

    @Test fun sceneMedium() = scene("medium", SheetDetent.Medium, false)
    @Test fun sceneLarge() = scene("large", SheetDetent.Large, false)
    @Test fun sceneMediumDark() = scene("medium-dark", SheetDetent.Medium, true)
    @Test fun sceneLargeDark() = scene("large-dark", SheetDetent.Large, true)
}
