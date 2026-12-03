package selection

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.selection.HigPageControl
import io.tedd.cmp.hig.components.selection.PageControlBackground
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalFoundationApi::class)
class PageControlTest {
    private fun androidx.compose.ui.test.ComposeUiTest.control(
        count: Int, start: Int, bg: PageControlBackground = PageControlBackground.Automatic, interactive: Boolean = true,
    ): () -> Int {
        var v by mutableStateOf(start)
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(3f)) { HigTheme(fontFamily = snapshot.SnapshotInter) {
                HigPageControl(count, v, if (interactive) ({ v = it }) else null, Modifier.testTag("p"), bg)
            } }
        }
        return { v }
    }

    /** 5점: 폭 108.333(17.667*5+20), 좌측 안쪽 5.083 에서 슬롯 시작. */
    private fun slotX(i: Int) = 10f * 3 + (i + 0.5f) * 17.667f * 3

    @Test fun displayOnlyIs108x25() = runComposeUiTest {
        control(5, 0, interactive = false)
        val b = onNodeWithTag("p").getUnclippedBoundsInRoot()
        assertEquals(108.33f, b.width.value, 1f)
        assertEquals(25.67f, b.height.value, 0.5f)
    }

    @Test fun interactiveHasTouchHeight44() = runComposeUiTest {
        control(5, 0)
        assertTrue(onNodeWithTag("p").getUnclippedBoundsInRoot().height.value >= 44f)
    }

    @Test fun tapMovesOneStepTowardTappedSide() = runComposeUiTest {
        val v = control(5, 2)
        onNodeWithTag("p").performTouchInput { val y = height / 2f; down(Offset(slotX(4), y)); up() }
        waitForIdle()
        assertEquals(3, v())
        onNodeWithTag("p").performTouchInput { val y = height / 2f; down(Offset(slotX(0), y)); up() }
        waitForIdle()
        assertEquals(2, v())
    }

    @Test fun dragScrubsContinuously() = runComposeUiTest {
        val v = control(5, 0)
        onNodeWithTag("p").performTouchInput {
            val y = height / 2f
            down(Offset(slotX(0), y))
            moveTo(Offset(slotX(2), y))
            moveTo(Offset(slotX(4), y))
            up()
        }
        waitForIdle()
        assertEquals(4, v())
    }

    @Test fun minimalHasNoScrubButTapSteps() = runComposeUiTest {
        val v = control(5, 0, PageControlBackground.Minimal)
        onNodeWithTag("p").performTouchInput {
            val y = height / 2f
            down(Offset(slotX(0), y)); moveTo(Offset(slotX(4), y)); up()
        }
        waitForIdle()
        assertTrue(v() <= 1, "minimal must not scrub, got ${v()}")
    }

    @Test fun adjustableSemantics() = runComposeUiTest {
        val v = control(5, 1)
        val cfg = onNodeWithTag("p").fetchSemanticsNode().config
        val info = assertNotNull(cfg.getOrNull(SemanticsProperties.ProgressBarRangeInfo))
        assertEquals(1f, info.current)
        assertEquals(0f..4f, info.range)
        assertEquals("Page 2 of 5", cfg.getOrNull(SemanticsProperties.StateDescription))
        onNodeWithTag("p").performSemanticsAction(SemanticsActions.SetProgress) { it(3f) }
        waitForIdle()
        assertEquals(3, v())
    }

    @Test fun displayOnlyHasNoSetProgress() = runComposeUiTest {
        control(5, 1, interactive = false)
        assertEquals(null, onNodeWithTag("p").fetchSemanticsNode().config.getOrNull(SemanticsActions.SetProgress))
    }

    @Test fun manyPagesKeepsSevenDotWidth() = runComposeUiTest {
        control(30, 15)
        assertEquals(7 * 17.667f + 20f, onNodeWithTag("p").getUnclippedBoundsInRoot().width.value, 1f)
    }

    @Test fun pagerOverloadFollowsState() = runComposeUiTest {
        val pager = PagerState(2) { 4 }
        setContent {
            HigTheme {
                Column {
                    HorizontalPager(pager, Modifier.size(100.dp)) { Box(Modifier.size(100.dp)) }
                    HigPageControl(pager, Modifier.testTag("p"))
                }
            }
        }
        waitForIdle()
        assertEquals("Page 3 of 4", onNodeWithTag("p").fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))
        onNodeWithTag("p").performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }
        mainClock.advanceTimeBy(3000)
        waitForIdle()
        assertEquals(0, pager.currentPage)
    }
}
