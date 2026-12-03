package navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.down
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.up
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.navigation.HigSidebar
import io.tedd.cmp.hig.components.navigation.HigSplitState
import io.tedd.cmp.hig.components.navigation.HigSplitView
import io.tedd.cmp.hig.components.navigation.SplitColumn
import io.tedd.cmp.hig.components.navigation.SplitVisibility
import io.tedd.cmp.hig.components.navigation.rememberHigSplitState
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 모션 감소로 애니메이션을 끄고 즉시 상태를 검증한다. */
private val ReducedMotion = HigAccessibility(reduceMotion = true)

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class SplitViewTest {
    @Composable
    internal fun Scene(
        w: Int, h: Int, selected: Any? = "fav", onSelect: (Any) -> Unit = {}, hasContent: Boolean = false,
        visibility: SplitVisibility = SplitVisibility.Automatic, state: HigSplitState = rememberHigSplitState(),
    ) {
        Box(Modifier.size(w.dp, h.dp)) {
            HigSplitView(
                state = state, columnVisibility = visibility, windowInsets = WindowInsets(0),
                sidebar = {
                    HigSidebar(selected, onSelect) {
                        item("inbox", "Inbox", HigIcons.Mail)
                        item("fav", "Favorites", HigIcons.Star, badge = "3")
                        section("Folders", collapsible = true) { item("a", "Archive", HigIcons.Folder) }
                    }
                },
                content = if (hasContent) { { Box(Modifier.fillMaxSize().testTag("content")) } } else null,
                detail = { Box(Modifier.fillMaxSize().testTag("detail")) },
            )
        }
    }

    @Test fun regularTwoColumnPanelAndDetailGeometry() = runComposeUiTest {
        setContent { HigTheme(accessibility = ReducedMotion) { Scene(820, 1180) } }
        val row = onNodeWithText("Inbox").getUnclippedBoundsInRoot()
        assertTrue(row.left >= 26.dp, "행 시작 ${row.left}")
        val detail = onNodeWithTag("detail").getUnclippedBoundsInRoot()
        assertEquals(340.dp, detail.left)
        assertEquals(480.dp, detail.width)
    }

    @Test fun regularThreeColumnAt820ShowsContentNotSidebar() = runComposeUiTest {
        setContent { HigTheme(accessibility = ReducedMotion) { Scene(820, 1180, hasContent = true) } }
        onNodeWithTag("content").assertExists()
        assertEquals(0, onAllSidebarRows())
        assertEquals(320.dp, onNodeWithTag("content").getUnclippedBoundsInRoot().width)
    }

    @Test fun regularThreeColumnAt1180ShowsAllColumns() = runComposeUiTest {
        setContent { HigTheme(accessibility = ReducedMotion) { Scene(1180, 800, hasContent = true) } }
        assertEquals(1, onAllSidebarRows())
        assertEquals(10.dp + 280.dp + 10.dp, onNodeWithTag("content").getUnclippedBoundsInRoot().left)
    }

    private fun androidx.compose.ui.test.ComposeUiTest.onAllSidebarRows() = onAllNodes(hasText("Inbox")).fetchSemanticsNodes().size

    @Test fun sidebarSelectionCallbackAndSemantics() = runComposeUiTest {
        var picked: Any? = null
        setContent { HigTheme(accessibility = ReducedMotion) { Scene(820, 1180, selected = "fav", onSelect = { picked = it }) } }
        val fav = onAllNodes(hasText("Favorites")).fetchSemanticsNodes().first()
        assertEquals(true, fav.config.getOrNull(SemanticsProperties.Selected))
        onNodeWithText("Inbox").performClick()
        assertEquals("inbox", picked)
    }

    @Test fun collapsibleSectionToggles() = runComposeUiTest {
        setContent { HigTheme(accessibility = ReducedMotion) { Scene(820, 1180) } }
        onNodeWithText("Archive").assertExists()
        onNodeWithText("Folders").performClick()
        waitForIdle()
        onNodeWithText("Archive").assertDoesNotExist()
        onNodeWithText("Folders").performClick()
        waitForIdle()
        onNodeWithText("Archive").assertExists()
    }

    @Test fun compactShowsSidebarThenPushesDetailAndPops() = runComposeUiTest {
        lateinit var st: HigSplitState
        setContent { HigTheme(accessibility = ReducedMotion) { st = rememberHigSplitState(); Scene(402, 874, state = st) } }
        onNodeWithText("Inbox").assertExists()
        onNodeWithTag("detail").assertDoesNotExist()
        runOnIdle { st.showDetail() }
        waitForIdle()
        onNodeWithTag("detail").assertExists()
        assertEquals(SplitColumn.Detail, st.column)
        runOnIdle { st.pop() }
        waitForIdle()
        onNodeWithTag("detail").assertDoesNotExist()
        assertEquals(SplitColumn.Sidebar, st.column)
    }

    @Test fun compactEdgeSwipeFollowsFingerAndPopsPastHalf() = runComposeUiTest {
        lateinit var st: HigSplitState
        setContent { HigTheme(accessibility = ReducedMotion) { st = rememberHigSplitState(SplitColumn.Detail); Scene(402, 874, state = st) } }
        onNodeWithTag("detail").assertExists()
        onNodeWithTag("detail").performTouchInput {
            down(Offset(5f, 400f)); moveTo(Offset(150f, 400f))
        }
        waitForIdle()
        assertTrue(onNodeWithTag("detail").getUnclippedBoundsInRoot().left > 100.dp, "손가락을 따라 이동")
        onNodeWithTag("detail").performTouchInput { moveTo(Offset(300f, 400f)); up() }
        waitForIdle()
        assertEquals(SplitColumn.Sidebar, st.column)
        onNodeWithTag("detail").assertDoesNotExist()
    }

    @Test fun compactEdgeSwipeCancelsBelowHalf() = runComposeUiTest {
        lateinit var st: HigSplitState
        setContent { HigTheme(accessibility = ReducedMotion) { st = rememberHigSplitState(SplitColumn.Detail); Scene(402, 874, state = st) } }
        onNodeWithTag("detail").performTouchInput { down(Offset(5f, 400f)); moveTo(Offset(60f, 400f)); advanceEventTime(800); up() }
        waitForIdle()
        assertEquals(SplitColumn.Detail, st.column)
        assertEquals(0.dp, onNodeWithTag("detail").getUnclippedBoundsInRoot().left)
    }

    @Test fun swipeStartingOutsideEdgeIsIgnored() = runComposeUiTest {
        lateinit var st: HigSplitState
        setContent { HigTheme(accessibility = ReducedMotion) { st = rememberHigSplitState(SplitColumn.Detail); Scene(402, 874, state = st) } }
        onNodeWithTag("detail").performTouchInput { down(Offset(100f, 400f)); moveTo(Offset(390f, 400f)); up() }
        waitForIdle()
        assertEquals(SplitColumn.Detail, st.column)
    }

    @Test fun rtlEdgeSwipeStartsFromRightEdge() = runComposeUiTest {
        lateinit var st: HigSplitState
        setContent { HigTheme(accessibility = ReducedMotion, layoutDirection = LayoutDirection.Rtl) { st = rememberHigSplitState(SplitColumn.Detail); Scene(402, 874, state = st) } }
        onNodeWithTag("detail").performTouchInput { down(Offset(5f, 400f)); moveTo(Offset(300f, 400f)); up() }
        waitForIdle()
        assertEquals(SplitColumn.Detail, st.column)
        onNodeWithTag("detail").performTouchInput { down(Offset(397f, 400f)); moveTo(Offset(100f, 400f)); up() }
        waitForIdle()
        assertEquals(SplitColumn.Sidebar, st.column)
    }
}
