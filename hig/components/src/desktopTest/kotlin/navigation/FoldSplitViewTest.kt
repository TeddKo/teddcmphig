package navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.adaptive.HigFoldState
import io.tedd.cmp.hig.components.adaptive.HigPosture
import io.tedd.cmp.hig.components.adaptive.ProvideHigFoldOverride
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.navigation.HigSidebar
import io.tedd.cmp.hig.components.navigation.HigSplitView
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 세로 division(윈도우 x 390..430, 밀도 1 이라 px = dp)이 있으면 열 경계가 힌지에 맞고 영역 안에는 콘텐츠가 없다. 시뮬레이션 상태는 [ProvideHigFoldOverride] 로 주입. */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class FoldSplitViewTest {
    private fun hinge(originX: Float) = HigFoldState(HigPosture.HalfOpened, null, divisions = listOf(Rect(originX + 390f, 0f, originX + 430f, 1180f)))

    /** [originX]: RTL 에서는 820dp 박스가 1024dp 테스트 윈도우 오른쪽에 붙어(204) 힌지의 윈도우 좌표도 그만큼 이동한다. */
    @Composable
    private fun Scene(dir: LayoutDirection, hasContent: Boolean, originX: Float = 0f) {
        ProvideHigFoldOverride(hinge(originX)) {
            HigTheme(accessibility = HigAccessibility(reduceMotion = true), layoutDirection = dir) {
                Box(Modifier.size(820.dp, 1180.dp)) {
                    HigSplitView(
                        windowInsets = WindowInsets(0),
                        sidebar = { HigSidebar("fav", {}) { item("fav", "Favorites", HigIcons.Star) } },
                        content = if (hasContent) { { Box(Modifier.fillMaxSize().testTag("content")) } } else null,
                        detail = { Box(Modifier.fillMaxSize().testTag("detail")) },
                    )
                }
            }
        }
    }

    @Test fun detailStartsAfterDivisionInLtr() = runComposeUiTest {
        setContent { Scene(LayoutDirection.Ltr, hasContent = false) }
        val d = onNodeWithTag("detail").getUnclippedBoundsInRoot()
        assertEquals(430.dp, d.left)
        assertEquals(820.dp, d.right)
    }

    @Test fun detailEndsBeforeDivisionInRtl() = runComposeUiTest {
        setContent { Scene(LayoutDirection.Rtl, hasContent = false, originX = 204f) }
        val d = onNodeWithTag("detail").getUnclippedBoundsInRoot()
        assertEquals(204.dp, d.left)
        assertEquals(594.dp, d.right)
    }

    @Test fun contentColumnStaysInStartPaneBeforeDivision() = runComposeUiTest {
        setContent { Scene(LayoutDirection.Ltr, hasContent = true) }
        val c = onNodeWithTag("content").getUnclippedBoundsInRoot()
        assertTrue(c.right <= 390.dp, "content right ${c.right}")
        assertEquals(430.dp, onNodeWithTag("detail").getUnclippedBoundsInRoot().left)
    }
}
