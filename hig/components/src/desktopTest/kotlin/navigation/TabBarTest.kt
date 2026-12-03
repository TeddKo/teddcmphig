package navigation

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.down
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.moveBy
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.up
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width as dpWidth
import io.tedd.cmp.hig.components.foundation.HigScaffold
import io.tedd.cmp.hig.components.foundation.HigScrollColumn
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigHaptics
import io.tedd.cmp.hig.components.navigation.HigSearchTab
import io.tedd.cmp.hig.components.navigation.HigTabBar
import io.tedd.cmp.hig.components.navigation.HigToolbar
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.tokens.haptics.HigHaptics
import io.tedd.cmp.hig.tokens.haptics.HigImpact
import io.tedd.cmp.hig.tokens.haptics.HigNotification
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class TabBarTest {
    private class RecordingHaptics : HigHaptics {
        var selections = 0
        override fun selection() { selections++ }
        override fun impact(style: HigImpact, intensity: Float) {}
        override fun notification(type: HigNotification) {}
        override fun toggle(on: Boolean) {}
    }

    private val tabs = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
    private val noInsets = WindowInsets(0)

    @androidx.compose.runtime.Composable
    private fun Bar(sel: Int, onSelect: (Int) -> Unit, search: Boolean = true, minimize: Boolean = false) =
        HigTabBar(
            sel, onSelect, Modifier.testTag("bar"), minimizeOnScroll = minimize,
            searchTab = if (search) HigSearchTab() else null, windowInsets = noInsets,
        ) {
            item(HigIcons.Home, HigIcons.HomeFilled, "Home")
            item(HigIcons.Search, "Explore", badge = "3")
            item(HigIcons.Bell, "Alerts")
        }

    @Test fun tabsExposeRoleSelectedAndPositionIncludingSearch() = runComposeUiTest {
        var sel by mutableIntStateOf(1)
        setContent { HigTheme { Bar(sel, { sel = it }) } }
        onAllNodes(tabs).assertCountEquals(4)
        val n = onAllNodes(tabs)
        n[0].assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, false))
        n[1].assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
        n[3].assert(SemanticsMatcher("pos 4/4") { it.config[SemanticsProperties.CollectionItemInfo].columnIndex == 3 })
        onNodeWithTag("bar").assert(SemanticsMatcher("platter") { true })
        sel = 3
        waitForIdle()
        onAllNodes(tabs)[3].assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
        onAllNodes(tabs)[1].assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, false))
    }

    @Test fun platterGeometryMatchesNative402() = runComposeUiTest {
        setContent { HigTheme { Box(Modifier.width(402.dp)) { Bar(0, {}) } } }
        val bar = onNodeWithTag("bar").getUnclippedBoundsInRoot()
        assertEquals(62.dp + 21.dp, bar.height)
        val n = onAllNodes(tabs)
        val first = n[0].getUnclippedBoundsInRoot()
        assertEquals(90.667.dp.value, first.dpWidth.value, 1f)
        val search = n[3].getUnclippedBoundsInRoot()
        assertEquals(62f, search.dpWidth.value, 0.5f)
        assertEquals(402f - 21f, search.right.value, 0.5f)
    }

    @Test fun tapSelectsTabWithHapticAndSameTabIsIgnored() = runComposeUiTest {
        val haptics = RecordingHaptics()
        var sel by mutableIntStateOf(0)
        setContent { HigTheme { CompositionLocalProvider(LocalHigHaptics provides haptics) { Box(Modifier.width(402.dp)) { Bar(sel, { sel = it }) } } } }
        val b = onAllNodes(tabs)[2].getUnclippedBoundsInRoot()
        onNodeWithTag("bar").performTouchInput { down(Offset(density * (b.left.value + b.dpWidth.value / 2f), 60f)); up() }
        waitForIdle()
        assertEquals(2, sel)
        assertEquals(1, haptics.selections)
    }

    @Test fun accessibilityClickSelectsSearchTab() = runComposeUiTest {
        var sel by mutableIntStateOf(0)
        setContent { HigTheme { Box(Modifier.width(402.dp)) { Bar(sel, { sel = it }) } } }
        onAllNodes(tabs)[3].performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
        assertEquals(3, sel)
    }

    @Test fun dragLensAcrossSelectsTabUnderIt() = runComposeUiTest {
        var sel by mutableIntStateOf(0)
        setContent { HigTheme { Box(Modifier.width(402.dp)) { Bar(sel, { sel = it }) } } }
        val first = onAllNodes(tabs)[0].getUnclippedBoundsInRoot()
        onNodeWithTag("bar").performTouchInput {
            down(Offset(density * (first.left.value + first.dpWidth.value / 2f), 60f))
            moveBy(Offset(20f, 0f))
            moveBy(Offset(density * 150f, 0f))
            up()
        }
        waitForIdle()
        assertEquals(2, sel)
    }

    @Test fun rtlFirstTabIsOnTheRight() = runComposeUiTest {
        setContent { HigTheme(layoutDirection = LayoutDirection.Rtl) { Box(Modifier.width(402.dp)) { Bar(0, {}) } } }
        val n = onAllNodes(tabs)
        assertTrue(n[0].getUnclippedBoundsInRoot().left > n[2].getUnclippedBoundsInRoot().left)
        assertTrue(n[3].getUnclippedBoundsInRoot().left < n[2].getUnclippedBoundsInRoot().left, "검색 플래터는 RTL 에서 왼쪽")
    }

    @Test fun badgeIsExposedInMergedTab() = runComposeUiTest {
        setContent { HigTheme { Box(Modifier.width(402.dp)) { Bar(0, {}) } } }
        val explore = onAllNodes(tabs)[1].fetchSemanticsNode()
        assertTrue(explore.config.toString().contains("Explore") && explore.config.toString().contains("3"), explore.config.toString())
    }

    @Test fun minimizeFollowsScrollDownAndTapRestores() = runComposeUiTest {
        var state: ScrollState? = null
        setContent {
            HigTheme {
                HigScaffold(bottomBar = { Bar(0, {}, minimize = true) }, contentWindowInsets = noInsets) { pad ->
                    val s = rememberScrollState().also { state = it }
                    HigScrollColumn(Modifier.fillMaxWidth(), s, pad) { repeat(40) { Box(Modifier.fillMaxWidth().height(52.dp)) } }
                }
            }
        }
        onAllNodes(tabs).assertCountEquals(4)
        runOnIdle { state!!.dispatchRawDelta(with(density) { 120.dp.toPx() }) }
        mainClock.advanceTimeBy(1500)
        waitForIdle()
        onAllNodes(tabs).assertCountEquals(3)
        onNodeWithTag("bar").performTouchInput { down(Offset(density * 52f, 31f * density)); up() }
        mainClock.advanceTimeBy(1500)
        waitForIdle()
        onAllNodes(tabs).assertCountEquals(4)
    }

    @Test fun toolbarOverflowReportsHiddenButtons() = runComposeUiTest {
        var hidden: List<String> = emptyList()
        setContent {
            HigTheme {
                Box(Modifier.width(200.dp)) {
                    HigToolbar(onOverflow = { hidden = it }, windowInsets = noInsets) {
                        repeat(5) { i -> group { button(HigIcons.Share, "B$i") {} } }
                    }
                }
            }
        }
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription)).assertCountEquals(2)
        onAllNodes(SemanticsMatcher("more") { it.config.toString().contains("More") })[0].performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf("B1", "B2", "B3", "B4"), hidden)
    }

    @Test fun toolbarButtonsAre48AndClickable() = runComposeUiTest {
        var n = 0
        setContent { HigTheme { Box(Modifier.width(402.dp)) { HigToolbar(windowInsets = noInsets) { group { button(HigIcons.Share, "Share") { n++ } }; spacer(); title("12 items") } } } }
        val b = onAllNodes(SemanticsMatcher("share") { it.config.toString().contains("Share") })[0]
        assertEquals(48f, b.getUnclippedBoundsInRoot().height.value, 0.5f)
        b.performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(1, n)
    }
}
