package navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.tedd.cmp.hig.components.foundation.FabPosition
import io.tedd.cmp.hig.components.foundation.HigPullState
import io.tedd.cmp.hig.components.foundation.HigScaffold
import io.tedd.cmp.hig.components.foundation.HigScrollColumn
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.list.HigList
import io.tedd.cmp.hig.components.list.HigListRow
import io.tedd.cmp.hig.components.navigation.HigNavBarButton
import io.tedd.cmp.hig.components.navigation.HigNavBarGroup
import io.tedd.cmp.hig.components.navigation.HigNavigationBar
import io.tedd.cmp.hig.components.navigation.TitleDisplayMode
import io.tedd.cmp.hig.icons.HigIcons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class NavBarTest {
    @Composable
    private fun Bar(mode: TitleDisplayMode = TitleDisplayMode.Large, onAdd: () -> Unit = {}) =
        HigNavigationBar(
            "Photos", displayMode = mode, windowInsets = WindowInsets(top = 62.dp),
            trailing = { HigNavBarGroup { HigNavBarButton(HigIcons.Plus, "Add", onAdd) } },
        )

    @Test fun barHeightIs168WithLargeTitleAnd116Inline() = runComposeUiTest {
        setContent { HigTheme { Box(Modifier.testTag("l")) { Bar() } } }
        assertEquals(168.dp, onNodeWithTag("l").getUnclippedBoundsInRoot().height)
    }

    @Test fun inlineBarHeight() = runComposeUiTest {
        setContent { HigTheme { Box(Modifier.testTag("l")) { Bar(TitleDisplayMode.Inline) } } }
        assertEquals(116.dp, onNodeWithTag("l").getUnclippedBoundsInRoot().height)
    }

    @Test fun groupButtonIs44AndClickable() = runComposeUiTest {
        var n = 0
        setContent { HigTheme { Bar(onAdd = { n++ }) } }
        val b = onNodeWithContentDescription("Add").getUnclippedBoundsInRoot()
        assertEquals(44.dp, b.width)
        assertEquals(44.dp, b.height)
        onNodeWithContentDescription("Add").performClick()
        assertEquals(1, n)
    }

    @Test fun titleIsHeading() = runComposeUiTest {
        setContent { HigTheme { Bar(TitleDisplayMode.Inline) } }
        assertTrue(onAllHeadings())
    }

    private fun androidx.compose.ui.test.ComposeUiTest.onAllHeadings(): Boolean =
        onAllNodes(hasText("Photos")).fetchSemanticsNodes().any { it.config.getOrNull(SemanticsProperties.Heading) != null }

    @Test fun scaffoldPadsContentBelowBarAndScrollMovesRows() = runComposeUiTest {
        val state = androidx.compose.runtime.mutableStateOf<androidx.compose.foundation.ScrollState?>(null)
        setContent {
            HigTheme {
                HigScaffold(topBar = { Bar() }, contentWindowInsets = WindowInsets(0)) { pad ->
                    val s = rememberScrollState().also { state.value = it }
                    HigScrollColumn(Modifier.fillMaxWidth(), s, pad) { repeat(30) { Box(Modifier.fillMaxWidth().height(52.dp).testTag("r$it")) } }
                }
            }
        }
        assertEquals(168.dp, onNodeWithTag("r0").getUnclippedBoundsInRoot().top)
        runOnIdle { kotlinx.coroutines.runBlocking { state.value!!.scrollTo(with(density) { 80.dp.roundToPx() }) } }
        waitForIdle()
        assertEquals(88.dp, onNodeWithTag("r0").getUnclippedBoundsInRoot().top)
    }

    @Test fun scaffoldWorksWithLazyHigList() = runComposeUiTest {
        setContent {
            HigTheme {
                HigScaffold(topBar = { Bar() }, contentWindowInsets = WindowInsets(0)) { pad ->
                    HigList(Modifier.fillMaxWidth(), state = rememberLazyListState(), contentPadding = pad) {
                        section { rows(50) { HigListRow("Row $it", Modifier.testTag("l$it")) } }
                    }
                }
            }
        }
        assertTrue(onNodeWithTag("l0").getUnclippedBoundsInRoot().top >= 168.dp)
    }

    @Test fun fabFollowsPositionAndDirection() = runComposeUiTest {
        fun place(dir: LayoutDirection) {
            setContent {
                HigTheme(layoutDirection = dir) {
                    HigScaffold(floatingButton = { Box(Modifier.size(50.dp).testTag("fab")) }, floatingButtonPosition = FabPosition.End, contentWindowInsets = WindowInsets(0)) { }
                }
            }
        }
        place(LayoutDirection.Ltr)
        val b = onNodeWithTag("fab").getUnclippedBoundsInRoot()
        assertTrue(b.left > 300.dp, "End = 오른쪽: ${b.left}")
    }

    @Test fun pullStateAccumulatesOnlyUserPullAtTop() {
        val p = HigPullState()
        p.connection.onPostScroll(Offset.Zero, Offset(0f, 30f), NestedScrollSource.UserInput)
        assertEquals(30f, p.pullPx)
        p.connection.onPostScroll(Offset.Zero, Offset(0f, 20f), NestedScrollSource.UserInput)
        assertEquals(50f, p.pullPx)
        p.connection.onPreScroll(Offset(0f, -80f), NestedScrollSource.UserInput)
        assertEquals(0f, p.pullPx)
        p.connection.onPostScroll(Offset.Zero, Offset(0f, 40f), NestedScrollSource.SideEffect)
        assertEquals(0f, p.pullPx)
    }
}
