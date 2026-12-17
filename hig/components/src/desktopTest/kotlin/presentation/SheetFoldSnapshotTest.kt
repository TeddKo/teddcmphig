package presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.adaptive.HigFoldState
import io.tedd.cmp.hig.components.adaptive.HigPosture
import io.tedd.cmp.hig.components.adaptive.ProvideHigFoldOverride
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.presentation.HigSheet
import io.tedd.cmp.hig.components.presentation.HigSheetState
import io.tedd.cmp.hig.components.presentation.SheetDetent
import io.tedd.cmp.hig.tokens.type.HigTextStyle
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/** 820x1180 @2x 윈도우 중앙에 세로 힌지 division + 오른쪽 가장자리 84dp occlusion 을 시뮬레이션한 P6 시트: Medium 은 한 페인, Large 는 전체 폭. */
class SheetFoldSnapshotTest {
    private val fold = HigFoldState(
        HigPosture.HalfOpened, null,
        occlusions = listOf(Rect(1472f, 0f, 1640f, 348f)),
        divisions = listOf(Rect(780f, 0f, 860f, 2360f)),
    )

    @Composable
    private fun Scene(detent: SheetDetent) {
        val st = remember { HigSheetState(detent) }
        Box(Modifier.fillMaxSize().background(HigTheme.colors.systemGroupedBackground))
        HigSheet(st, {}, topInset = 62.dp) {
            HigText("Sheet", Modifier.fillMaxWidth().padding(top = 26.dp), style = HigTextStyle.Headline, emphasized = true, textAlign = TextAlign.Center)
        }
        LaunchedEffect(Unit) {
            while (st.metrics == null) withFrameNanos { }
            withFrameNanos { }
            st.jumpTo(detent)
        }
    }

    private fun render(id: String, detent: SheetDetent, dir: LayoutDirection?) {
        snapshot("fold-sheet-$id", DpSize(820.dp, 1180.dp), density = 2f, warmupFrames = 25) {
            ProvideHigFoldOverride(fold) { HigTheme(darkTheme = false, fontFamily = SnapshotInter, layoutDirection = dir) { Scene(detent) } }
        }
    }

    @Test fun mediumLight() = render("medium-light", SheetDetent.Medium, null)
    @Test fun mediumRtl() = render("medium-rtl", SheetDetent.Medium, LayoutDirection.Rtl)
    @Test fun largeLight() = render("large-light", SheetDetent.Large, null)
}
