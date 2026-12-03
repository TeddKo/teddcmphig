package picker

import androidx.compose.foundation.layout.size
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.picker.HigWheelPicker
import io.tedd.cmp.hig.components.picker.HigWheelState
import io.tedd.cmp.hig.components.picker.HigWheelText
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class WheelPickerBehaviorTest {
    private fun ComposeUiTest.col() = onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))

    private fun ComposeUiTest.wheel(state: HigWheelState, n: Int = 12, cyclic: Boolean = false) = setContent {
        HigTheme(darkTheme = false) {
            HigWheelPicker(state, n, Modifier.testTag("w").size(300.dp, 216.dp), cyclic = cyclic, itemDescription = { "v$it" }) { HigWheelText("Item $it") }
        }
    }

    @Test fun exposesAdjustableSemantics() = runComposeUiTest {
        val st = HigWheelState(3)
        wheel(st)
        val cfg = col().fetchSemanticsNode().config
        assertEquals("v3", cfg.getOrNull(SemanticsProperties.StateDescription))
        val range = cfg[SemanticsProperties.ProgressBarRangeInfo]
        assertEquals(3f, range.current)
        assertEquals(0f..11f, range.range)
        col().performSemanticsAction(SemanticsActions.SetProgress) { it(7f) }
        waitForIdle()
        assertEquals(7, st.selectedIndex)
    }

    @Test fun dragSettlesOnWholeRow() = runComposeUiTest {
        val st = HigWheelState(5)
        wheel(st)
        col().performTouchInput { swipeUp(startY = centerY + 60f, endY = centerY - 20f, durationMillis = 100) }
        waitForIdle()
        assertTrue(st.selectedIndex > 5, "moved forward: ${st.selectedIndex}")
        assertEquals(st.selectedIndex.toFloat(), st.position)
    }

    @Test fun nonCyclicNeverOverscrolls() = runComposeUiTest {
        val st = HigWheelState(0)
        wheel(st)
        col().performTouchInput { swipeDown(durationMillis = 100) }
        waitForIdle()
        assertEquals(0f, st.position)
    }

    @Test fun cyclicWrapsIndex() = runComposeUiTest {
        val st = HigWheelState(0)
        wheel(st, cyclic = true)
        runOnIdle { runBlocking { st.scrollToIndex(11) } }
        waitForIdle()
        assertEquals(11, st.selectedIndex)
        assertEquals(-1f, st.position)
    }
}
