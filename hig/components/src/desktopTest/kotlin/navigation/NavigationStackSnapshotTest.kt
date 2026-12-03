package navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.navigation.HigNavigationStack
import io.tedd.cmp.hig.components.navigation.rememberHigNavigationState
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/** 스와이프 진행 0.4 에서 멈춘 상태(위 페이지 손가락 추종 + 아래 시차·딤)의 스냅샷. */
class NavigationStackSnapshotTest {
    private val frames = LongArray(10) { 16_666_667L * (it + 1) }

    @Composable
    private fun Scene() {
        val st = rememberHigNavigationState("Home", "Detail")
        LaunchedEffect(Unit) { st.motion.dragTo(0.4f) }
        HigNavigationStack(st) { k -> Box(Modifier.fillMaxSize(), Alignment.Center) { HigText(k) } }
    }

    private fun render(id: String, dark: Boolean = false, dir: LayoutDirection? = null) =
        snapshot("navstack-$id", DpSize(402.dp, 874.dp), density = 2f, frameNanos = frames) {
            HigTheme(darkTheme = dark, accessibility = HigAccessibility(reduceMotion = true), fontFamily = SnapshotInter, layoutDirection = dir) { Scene() }
        }

    @Test fun midSwipeLight() = render("mid-light")
    @Test fun midSwipeDark() = render("mid-dark", dark = true)
    @Test fun midSwipeRtl() = render("mid-rtl", dir = LayoutDirection.Rtl)
}
