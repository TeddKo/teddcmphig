package list

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigHaptics
import io.tedd.cmp.hig.components.list.HigList
import io.tedd.cmp.hig.components.list.HigListRow
import io.tedd.cmp.hig.components.list.HigRefreshBox
import io.tedd.cmp.hig.components.list.HigRefreshState
import io.tedd.cmp.hig.tokens.haptics.HigHaptics
import io.tedd.cmp.hig.tokens.haptics.HigImpact
import io.tedd.cmp.hig.tokens.haptics.HigNotification
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class RefreshTest {
    private class CountingHaptics : HigHaptics {
        var impacts = 0
        override fun selection() {}
        override fun impact(style: HigImpact, intensity: Float) { impacts++ }
        override fun notification(type: HigNotification) {}
    }

    private class Probe {
        var refreshCalls = 0
        var refreshing by mutableStateOf(false)
        val state = HigRefreshState()
        val haptics = CountingHaptics()
        var autoStart = true
    }

    private fun ComposeUiTest.mount(p: Probe, enabled: Boolean? = true, plain: Boolean = false) {
        mainClock.autoAdvance = false
        setContent {
            HigTheme(darkTheme = false, fontFamily = snapshot.SnapshotInter) {
                CompositionLocalProvider(LocalHigHaptics provides p.haptics) {
                    Box(Modifier.size(402.dp, 800.dp).testTag("host")) {
                        val onRefresh = { p.refreshCalls++; if (p.autoStart) p.refreshing = true }
                        val body = @Composable {
                            if (plain) {
                                Column(Modifier.verticalScroll(rememberScrollState()).testTag("scroll")) {
                                    repeat(30) { Box(Modifier.fillMaxSize().height(50.dp)) }
                                }
                            } else {
                                HigList(Modifier.testTag("list")) {
                                    section { rows(60, key = { "r$it" }) { HigListRow("Row $it") } }
                                }
                            }
                        }
                        if (enabled == null) HigRefreshBox(p.refreshing, onRefresh, Modifier.fillMaxSize(), p.state, content = body)
                        else HigRefreshBox(p.refreshing, onRefresh, Modifier.fillMaxSize(), p.state, enabled, content = body)
                    }
                }
            }
        }
        mainClock.advanceTimeBy(100)
    }

    private fun SemanticsNodeInteraction.pullDown(dy: Float, ms: Long = 700) =
        performTouchInput { swipe(Offset(width / 2f, 60f), Offset(width / 2f, 60f + dy), ms) }

    private fun ComposeUiTest.settle(ms: Long = 2000) = mainClock.advanceTimeBy(ms)

    private fun ComposeUiTest.finish(p: Probe) {
        p.refreshing = false
        settle(3000)
    }

    private fun near(expected: Float, actual: Float, tol: Float) =
        assertTrue(abs(expected - actual) <= tol, "expected $expected±$tol but was $actual")

    @Test fun shortPullSpringsBackWithoutRefreshing() = runComposeUiTest {
        val p = Probe()
        mount(p)
        onNodeWithTag("host").pullDown(120f)
        settle()
        assertEquals(0, p.refreshCalls)
        assertEquals(0, p.haptics.impacts)
        near(0f, p.state.pull, 0.5f)
        finish(p)
    }

    @Test fun pullBeyondThresholdRefreshesOnceWithHapticAndHoldsAtControlHeight() = runComposeUiTest {
        val p = Probe()
        mount(p)
        onNodeWithTag("host").pullDown(420f)
        settle()
        assertEquals(1, p.refreshCalls)
        assertEquals(1, p.haptics.impacts)
        near(60f, p.state.pull, 1f)
        finish(p)
    }

    @Test fun finishingRefreshReturnsContentToRest() = runComposeUiTest {
        val p = Probe()
        mount(p)
        onNodeWithTag("host").pullDown(420f)
        settle()
        p.refreshing = false
        settle()
        near(0f, p.state.pull, 0.5f)
        finish(p)
    }

    @Test fun pullFollowsFingerWhileHeldAndMeasuredTrigger() = runComposeUiTest {
        val p = Probe()
        mount(p)
        onNodeWithTag("host").performTouchInput {
            down(Offset(width / 2f, 60f))
            moveBy(Offset(0f, 100f)); advanceEventTime(50)
        }
        settle(50)
        val mid = p.state.pull
        assertTrue(mid in 60f..100f, "pull $mid should be rubber-banded below the finger travel")
        assertEquals(0, p.refreshCalls)
        onNodeWithTag("host").performTouchInput { moveBy(Offset(0f, 300f)); advanceEventTime(50) }
        settle(50)
        assertEquals(1, p.refreshCalls)
        onNodeWithTag("host").performTouchInput { up() }
        settle()
        near(60f, p.state.pull, 1f)
        finish(p)
    }

    @Test fun callerThatNeverStartsRefreshingGetsContentBack() = runComposeUiTest {
        val p = Probe().apply { autoStart = false }
        mount(p)
        onNodeWithTag("host").pullDown(420f)
        settle()
        assertEquals(1, p.refreshCalls)
        near(0f, p.state.pull, 0.5f)
        finish(p)
    }

    @Test fun plainScrollContentIsPullableToo() = runComposeUiTest {
        val p = Probe()
        mount(p, plain = true)
        onNodeWithTag("host").pullDown(420f)
        settle()
        assertEquals(1, p.refreshCalls)
        near(60f, p.state.pull, 1f)
        finish(p)
    }

    @Test fun scrolledListScrollsBackInsteadOfPulling() = runComposeUiTest {
        val p = Probe()
        mount(p)
        onNodeWithTag("host").performTouchInput { swipe(Offset(width / 2f, 600f), Offset(width / 2f, 100f), 600) }
        settle()
        onNodeWithTag("host").pullDown(120f)
        settle()
        assertEquals(0, p.refreshCalls)
        near(0f, p.state.pull, 0.5f)
        finish(p)
    }

    @Test fun pullGestureIsOffByDefaultOnDesktop() = runComposeUiTest {
        val p = Probe()
        mount(p, enabled = null)
        onNodeWithTag("host").pullDown(420f)
        settle()
        assertEquals(0, p.refreshCalls)
        near(0f, p.state.pull, 0.01f)
        finish(p)
    }

    @Test fun disabledStillShowsRefreshingFromParameter() = runComposeUiTest {
        val p = Probe().apply { refreshing = true }
        mount(p, enabled = false)
        settle()
        near(60f, p.state.pull, 1f)
        finish(p)
    }

    @Test fun refreshIsExposedAsCustomAction() = runComposeUiTest {
        val p = Probe()
        mount(p, enabled = false)
        val node = onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions), useUnmergedTree = true).fetchSemanticsNode()
        val action = node.config.getOrNull(SemanticsActions.CustomActions)?.firstOrNull { it.label == "Refresh" }
        val found = checkNotNull(action) { "Refresh custom action missing" }
        found.action()
        assertEquals(1, p.refreshCalls)
        finish(p)
    }

    @Test fun spinnerReadsAsIndeterminateProgressWhileRefreshing() = runComposeUiTest {
        val p = Probe().apply { refreshing = true }
        mount(p, enabled = false)
        settle()
        onNode(SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo.Indeterminate), useUnmergedTree = true).assertExists()
        finish(p)
    }
}
