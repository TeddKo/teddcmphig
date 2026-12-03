package selection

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
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.selection.HigStepper
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class StepperTest {
    private val plus = Offset(80f, 22f)
    private val minus = Offset(14f, 22f)

    private fun androidx.compose.ui.test.ComposeUiTest.stepper(
        start: Int, range: IntRange, step: Int = 1, enabled: Boolean = true,
    ): () -> Int {
        var v by mutableStateOf(start)
        setContent {
            HigTheme(fontFamily = snapshot.SnapshotInter) {
                HigStepper(v, { v = it }, range, Modifier.testTag("s"), step, enabled)
            }
        }
        return { v }
    }

    @Test fun sizeIs94x44HitWith32Capsule() = runComposeUiTest {
        stepper(5, 0..10)
        val b = onNodeWithTag("s").getUnclippedBoundsInRoot()
        assertEquals(94f, b.width.value, 0.5f)
        assertTrue(b.height >= 44.dp)
    }

    @Test fun tapIncrementsAndDecrements() = runComposeUiTest {
        val v = stepper(5, 0..10)
        onNodeWithTag("s").performTouchInput { down(plus); up() }
        waitForIdle()
        assertEquals(6, v())
        onNodeWithTag("s").performTouchInput { down(minus); up() }
        onNodeWithTag("s").performTouchInput { down(minus); up() }
        waitForIdle()
        assertEquals(4, v())
    }

    @Test fun endValueDoesNotStep() = runComposeUiTest {
        val v = stepper(10, 0..10)
        onNodeWithTag("s").performTouchInput { down(plus); up() }
        waitForIdle()
        assertEquals(10, v())
    }

    @Test fun holdAutoRepeatsAfterDelayAndAccelerates() = runComposeUiTest {
        mainClock.autoAdvance = false
        val v = stepper(0, 0..1000)
        onNodeWithTag("s").performTouchInput { down(plus) }
        mainClock.advanceTimeBy(400)
        assertEquals(0, v())
        mainClock.advanceTimeBy(150)
        assertEquals(1, v())
        mainClock.advanceTimeBy(1000)
        val slow = v()
        assertTrue(slow in 5..8, "after 1.15s of hold got $slow")
        mainClock.advanceTimeBy(5000)
        assertTrue(v() > slow + 40, "accelerated ${v()}")
        onNodeWithTag("s").performTouchInput { up() }
        val atRelease = v()
        mainClock.advanceTimeBy(1000)
        assertEquals(atRelease, v())
    }

    @Test fun holdStopsAtEnd() = runComposeUiTest {
        mainClock.autoAdvance = false
        val v = stepper(8, 0..10)
        onNodeWithTag("s").performTouchInput { down(plus) }
        mainClock.advanceTimeBy(3000)
        assertEquals(10, v())
        onNodeWithTag("s").performTouchInput { up() }
    }

    @Test fun stepGreaterThanOneClampsToRange() = runComposeUiTest {
        val v = stepper(8, 0..10, step = 5)
        onNodeWithTag("s").performTouchInput { down(plus); up() }
        waitForIdle()
        assertEquals(10, v())
    }

    @Test fun disabledIgnoresInputAndExposesState() = runComposeUiTest {
        val v = stepper(5, 0..10, enabled = false)
        onNodeWithTag("s").assertIsNotEnabled()
        onNodeWithTag("s").performTouchInput { down(plus); up() }
        waitForIdle()
        assertEquals(5, v())
    }

    @Test fun adjustableSemantics() = runComposeUiTest {
        val v = stepper(5, 0..10, step = 1)
        val cfg = onNodeWithTag("s").fetchSemanticsNode().config
        val info = cfg.getOrNull(SemanticsProperties.ProgressBarRangeInfo)
        assertNotNull(info)
        assertEquals(5f, info.current)
        assertEquals(0f..10f, info.range)
        assertEquals("5", cfg.getOrNull(SemanticsProperties.StateDescription))
        onNodeWithTag("s").performSemanticsAction(SemanticsActions.SetProgress) { it(7f) }
        waitForIdle()
        assertEquals(7, v())
        val actions = cfg.getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label }
        assertEquals(listOf("Increment", "Decrement"), actions)
    }
}
