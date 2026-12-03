package selection

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.down
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.up
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width as boundsWidth
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigHaptics
import io.tedd.cmp.hig.components.selection.HigRangeSlider
import io.tedd.cmp.hig.components.selection.HigSlider
import io.tedd.cmp.hig.tokens.haptics.HigHaptics
import io.tedd.cmp.hig.tokens.haptics.HigImpact
import io.tedd.cmp.hig.tokens.haptics.HigNotification
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class HigSliderTest {
    private class RecordingHaptics : HigHaptics {
        var selections = 0
        override fun selection() { selections++ }
        override fun impact(style: HigImpact, intensity: Float) {}
        override fun notification(type: HigNotification) {}
    }

    private val width = 200.dp
    private fun thumbX(f: Float) = 18.5f + (200f - 37f) * f

    private fun rangeInfo(node: androidx.compose.ui.test.SemanticsNodeInteraction) =
        node.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]

    @Test
    fun exposesProgressRangeInfo() = runComposeUiTest {
        setContent { HigTheme { HigSlider(0.3f, {}, Modifier.testTag("s").width(width), steps = 4) } }
        val info = rangeInfo(onNodeWithTag("s"))
        assertEquals(0.3f, info.current, 1e-6f)
        assertEquals(0f..1f, info.range)
        assertEquals(4, info.steps)
    }

    @Test
    fun setProgressActionSnapsToStep() = runComposeUiTest {
        var v by mutableStateOf(0f)
        setContent { HigTheme { HigSlider(v, { v = it }, Modifier.testTag("s").width(width), steps = 4) } }
        onNodeWithTag("s").performSemanticsAction(SemanticsActions.SetProgress) { it(0.47f) }
        waitForIdle()
        assertEquals(0.4f, v, 1e-5f)
    }

    @Test
    fun setProgressMapsIntoCustomRange() = runComposeUiTest {
        var v by mutableStateOf(10f)
        setContent { HigTheme { HigSlider(v, { v = it }, Modifier.testTag("s").width(width), valueRange = 10f..50f) } }
        onNodeWithTag("s").performSemanticsAction(SemanticsActions.SetProgress) { it(30f) }
        waitForIdle()
        assertEquals(30f, v, 1e-4f)
        assertEquals(10f..50f, rangeInfo(onNodeWithTag("s")).range)
    }

    @Test
    fun dragToEndSetsMaxAndFinishesOnce() = runComposeUiTest {
        var v by mutableStateOf(0f)
        var finished = 0
        setContent { HigTheme { HigSlider(v, { v = it }, Modifier.testTag("s").width(width), onValueChangeFinished = { finished++ }) } }
        onNodeWithTag("s").performTouchInput {
            down(Offset(thumbX(0f).dp.toPx(), 22.dp.toPx()))
            moveTo(Offset(thumbX(0.5f).dp.toPx(), 22.dp.toPx()))
            moveTo(Offset(300.dp.toPx(), 22.dp.toPx()))
            up()
        }
        waitForIdle()
        assertEquals(1f, v)
        assertEquals(1, finished)
    }

    @Test
    fun dragFollowsFingerOneToOne() = runComposeUiTest {
        var v by mutableStateOf(0.3f)
        setContent { HigTheme { HigSlider(v, { v = it }, Modifier.testTag("s").width(width)) } }
        onNodeWithTag("s").performTouchInput {
            down(Offset(thumbX(0.3f).dp.toPx(), 22.dp.toPx()))
            moveTo(Offset(thumbX(0.3f).dp.toPx() + 20.dp.toPx(), 22.dp.toPx()))
            moveTo(Offset(thumbX(0.3f).dp.toPx() + 40.dp.toPx(), 22.dp.toPx()))
            up()
        }
        waitForIdle()
        assertEquals(0.3f + 40f / 163f, v, 0.01f)
    }

    @Test
    fun tapOnTrackJumpsThere() = runComposeUiTest {
        var v by mutableStateOf(0f)
        setContent { HigTheme { HigSlider(v, { v = it }, Modifier.testTag("s").width(width)) } }
        onNodeWithTag("s").performTouchInput {
            down(Offset(thumbX(0.75f).dp.toPx(), 22.dp.toPx()))
            up()
        }
        waitForIdle()
        assertEquals(0.75f, v, 0.01f)
    }

    @Test
    fun steppedDragSnapsAndTicksPerStop() = runComposeUiTest {
        val haptics = RecordingHaptics()
        var v by mutableStateOf(0f)
        setContent {
            HigTheme {
                CompositionLocalProvider(LocalHigHaptics provides haptics) {
                    HigSlider(v, { v = it }, Modifier.testTag("s").width(width), steps = 3)
                }
            }
        }
        onNodeWithTag("s").performTouchInput {
            down(Offset(thumbX(0f).dp.toPx(), 22.dp.toPx()))
            moveTo(Offset(thumbX(0.1f).dp.toPx(), 22.dp.toPx()))
            moveTo(Offset(thumbX(0.3f).dp.toPx(), 22.dp.toPx()))
            moveTo(Offset(thumbX(0.55f).dp.toPx(), 22.dp.toPx()))
            moveTo(Offset(thumbX(0.8f).dp.toPx(), 22.dp.toPx()))
            up()
        }
        waitForIdle()
        assertEquals(0.75f, v, 1e-5f)
        assertEquals(3, haptics.selections)
    }

    @Test
    fun continuousDragTicksOnlyAtEnds() = runComposeUiTest {
        val haptics = RecordingHaptics()
        var v by mutableStateOf(0.2f)
        setContent {
            HigTheme {
                CompositionLocalProvider(LocalHigHaptics provides haptics) {
                    HigSlider(v, { v = it }, Modifier.testTag("s").width(width))
                }
            }
        }
        onNodeWithTag("s").performTouchInput {
            down(Offset(thumbX(0.2f).dp.toPx(), 22.dp.toPx()))
            moveTo(Offset(thumbX(0.5f).dp.toPx(), 22.dp.toPx()))
            moveTo(Offset(thumbX(1f).dp.toPx(), 22.dp.toPx()))
            up()
        }
        waitForIdle()
        assertEquals(1, haptics.selections)
    }

    @Test
    fun rtlDragLeftIncreases() = runComposeUiTest {
        var v by mutableStateOf(0.5f)
        setContent {
            HigTheme(layoutDirection = LayoutDirection.Rtl) { HigSlider(v, { v = it }, Modifier.testTag("s").width(width)) }
        }
        onNodeWithTag("s").performTouchInput {
            val c = (200f - thumbX(0.5f)).dp.toPx()
            down(Offset(c, 22.dp.toPx()))
            moveTo(Offset(c - 20.dp.toPx(), 22.dp.toPx()))
            moveTo(Offset(c - 40.dp.toPx(), 22.dp.toPx()))
            up()
        }
        waitForIdle()
        assertTrue(v > 0.5f, "v=$v")
    }

    @Test
    fun disabledIgnoresInputAndHasNoSetProgress() = runComposeUiTest {
        var changes = 0
        setContent { HigTheme { HigSlider(0.2f, { changes++ }, Modifier.testTag("s").width(width), enabled = false) } }
        onNodeWithTag("s").assertIsNotEnabled()
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.SetProgress))
            .performTouchInput {
                down(Offset(thumbX(0.2f).dp.toPx(), 22.dp.toPx()))
                moveTo(Offset(thumbX(0.9f).dp.toPx(), 22.dp.toPx()))
                up()
            }
        waitForIdle()
        assertEquals(0, changes)
    }

    @Test
    fun keyboardArrowsMoveOnePercentAndHomeEnd() = runComposeUiTest {
        var v by mutableStateOf(0.5f)
        setContent { HigTheme { HigSlider(v, { v = it }, Modifier.testTag("s").width(width)) } }
        onNodeWithTag("s").requestFocus().performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        assertEquals(0.51f, v, 1e-4f)
        onNodeWithTag("s").performKeyInput { pressKey(Key.DirectionLeft); pressKey(Key.DirectionLeft) }
        waitForIdle()
        assertEquals(0.49f, v, 1e-4f)
        onNodeWithTag("s").performKeyInput { pressKey(Key.MoveEnd) }
        waitForIdle()
        assertEquals(1f, v)
        onNodeWithTag("s").performKeyInput { pressKey(Key.MoveHome) }
        waitForIdle()
        assertEquals(0f, v)
    }

    @Test
    fun keyboardStepsMoveOneStopWhenStepped() = runComposeUiTest {
        var v by mutableStateOf(0f)
        setContent { HigTheme { HigSlider(v, { v = it }, Modifier.testTag("s").width(width), steps = 3) } }
        onNodeWithTag("s").requestFocus().performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        assertEquals(0.25f, v, 1e-5f)
    }

    @Test
    fun rtlRightArrowDecreases() = runComposeUiTest {
        var v by mutableStateOf(0.5f)
        setContent {
            HigTheme(layoutDirection = LayoutDirection.Rtl) { HigSlider(v, { v = it }, Modifier.testTag("s").width(width)) }
        }
        onNodeWithTag("s").requestFocus().performKeyInput { pressKey(Key.DirectionRight) }
        waitForIdle()
        assertEquals(0.49f, v, 1e-4f)
    }

    @Test
    fun controlledValueSnapsBackWhenParentRejects() = runComposeUiTest {
        setContent { HigTheme { HigSlider(0.2f, { }, Modifier.testTag("s").width(width)) } }
        onNodeWithTag("s").performTouchInput {
            down(Offset(thumbX(0.2f).dp.toPx(), 22.dp.toPx()))
            moveTo(Offset(thumbX(0.9f).dp.toPx(), 22.dp.toPx()))
            up()
        }
        waitForIdle()
        assertEquals(0.2f, rangeInfo(onNodeWithTag("s")).current, 1e-6f)
    }

    @Test
    fun touchTargetIsAtLeast44High() = runComposeUiTest {
        setContent { HigTheme { Box { HigSlider(0.5f, {}, Modifier.testTag("s").width(width)) } } }
        val b = onNodeWithTag("s").getUnclippedBoundsInRoot()
        assertEquals(200f, b.boundsWidth.value, 0.5f)
        assertTrue(b.height >= 44.dp - 0.5.dp, "height=${b.height}")
    }

    @Test
    fun iconSlotsAreRenderedAtBothEnds() = runComposeUiTest {
        setContent {
            HigTheme {
                HigSlider(
                    0.5f, {}, Modifier.width(width),
                    minimumIcon = { Box(Modifier.size(20.dp).testTag("min")) },
                    maximumIcon = { Box(Modifier.size(20.dp).testTag("max")) },
                )
            }
        }
        val min = onNodeWithTag("min").getUnclippedBoundsInRoot()
        val max = onNodeWithTag("max").getUnclippedBoundsInRoot()
        assertTrue(min.left < max.left)
        assertEquals(0f, min.left.value, 0.5f)
        assertEquals(200f, max.right.value, 0.5f)
    }

    // 범위 슬라이더

    private fun thumbs() = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)

    @Test
    fun rangeExposesTwoSeparateProgressNodes() = runComposeUiTest {
        setContent { HigTheme { HigRangeSlider(0.2f..0.8f, {}, Modifier.width(width)) } }
        val nodes = onAllNodes(thumbs())
        nodes.assertCountEquals(2)
        val a = nodes[0].fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]
        val b = nodes[1].fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]
        assertEquals(0.2f, a.current, 1e-6f)
        assertEquals(0.8f, b.current, 1e-6f)
        assertEquals(0f..0.8f, a.range)
        assertEquals(0.2f..1f, b.range)
    }

    @Test
    fun rangeStartThumbCannotCrossEnd() = runComposeUiTest {
        var r by mutableStateOf(0.2f..0.8f)
        setContent { HigTheme { HigRangeSlider(r, { r = it }, Modifier.testTag("s").width(width)) } }
        onNodeWithTag("s", useUnmergedTree = true).performTouchInput {
            down(Offset(thumbX(0.2f).dp.toPx(), 22.dp.toPx()))
            moveTo(Offset(thumbX(0.4f).dp.toPx(), 22.dp.toPx()))
            moveTo(Offset(thumbX(1f).dp.toPx(), 22.dp.toPx()))
            up()
        }
        waitForIdle()
        assertEquals(0.8f, r.start, 1e-4f)
        assertEquals(0.8f, r.endInclusive, 1e-4f)
    }

    @Test
    fun rangeEndThumbCannotCrossStart() = runComposeUiTest {
        var r by mutableStateOf(0.2f..0.8f)
        setContent { HigTheme { HigRangeSlider(r, { r = it }, Modifier.testTag("s").width(width)) } }
        onNodeWithTag("s", useUnmergedTree = true).performTouchInput {
            down(Offset(thumbX(0.8f).dp.toPx(), 22.dp.toPx()))
            moveTo(Offset(thumbX(0.6f).dp.toPx(), 22.dp.toPx()))
            moveTo(Offset(thumbX(0f).dp.toPx(), 22.dp.toPx()))
            up()
        }
        waitForIdle()
        assertEquals(0.2f, r.start, 1e-4f)
        assertEquals(0.2f, r.endInclusive, 1e-4f)
    }

    @Test
    fun rangeTapMovesNearestThumb() = runComposeUiTest {
        var r by mutableStateOf(0.2f..0.8f)
        setContent { HigTheme { HigRangeSlider(r, { r = it }, Modifier.testTag("s").width(width)) } }
        onNodeWithTag("s", useUnmergedTree = true).performTouchInput {
            down(Offset(thumbX(0.65f).dp.toPx(), 22.dp.toPx()))
            up()
        }
        waitForIdle()
        assertEquals(0.2f, r.start, 1e-4f)
        assertEquals(0.65f, r.endInclusive, 0.01f)
    }

    @Test
    fun rangeSetProgressOnEachThumb() = runComposeUiTest {
        var r by mutableStateOf(0.2f..0.8f)
        setContent { HigTheme { HigRangeSlider(r, { r = it }, Modifier.width(width)) } }
        onAllNodes(thumbs())[0].performSemanticsAction(SemanticsActions.SetProgress) { it(0.4f) }
        waitForIdle()
        onAllNodes(thumbs())[1].performSemanticsAction(SemanticsActions.SetProgress) { it(0.6f) }
        waitForIdle()
        assertEquals(0.4f, r.start, 1e-4f)
        assertEquals(0.6f, r.endInclusive, 1e-4f)
        onAllNodes(thumbs())[0].performSemanticsAction(SemanticsActions.SetProgress) { it(0.9f) }
        waitForIdle()
        assertEquals(0.6f, r.start, 1e-4f)
    }

    @Test
    fun rangeKeyboardMovesFocusedThumb() = runComposeUiTest {
        var r by mutableStateOf(0.2f..0.8f)
        setContent { HigTheme { HigRangeSlider(r, { r = it }, Modifier.width(width)) } }
        onAllNodes(thumbs())[1].requestFocus().performKeyInput { pressKey(Key.DirectionLeft) }
        waitForIdle()
        assertEquals(0.2f, r.start, 1e-4f)
        assertEquals(0.79f, r.endInclusive, 1e-4f)
    }

    @Test
    fun rangeFinishedFiresAfterDrag() = runComposeUiTest {
        var r by mutableStateOf(0.2f..0.8f)
        var finished = 0
        setContent { HigTheme { HigRangeSlider(r, { r = it }, Modifier.testTag("s").width(width), onValueChangeFinished = { finished++ }) } }
        onNodeWithTag("s", useUnmergedTree = true).performTouchInput {
            down(Offset(thumbX(0.2f).dp.toPx(), 22.dp.toPx()))
            moveTo(Offset(thumbX(0.3f).dp.toPx(), 22.dp.toPx()))
            moveTo(Offset(thumbX(0.4f).dp.toPx(), 22.dp.toPx()))
            up()
        }
        waitForIdle()
        assertEquals(1, finished)
    }
}
