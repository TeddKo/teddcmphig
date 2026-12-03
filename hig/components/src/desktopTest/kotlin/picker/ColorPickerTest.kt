package picker

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.down
import androidx.compose.ui.test.up
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.picker.HigColorPicker
import io.tedd.cmp.hig.components.picker.HigColorWell
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class ColorPickerTest {
    private fun near(a: Float, b: Float, eps: Float = 0.01f) = assertTrue(abs(a - b) <= eps, "$a != $b")

    @Test fun wellIsAButtonWithTouchTargetAndOpensSheet() = runComposeUiTest {
        var c by mutableStateOf(Color(0.2f, 0.78f, 0.35f))
        setContent { HigTheme(darkTheme = false) { HigColorWell(c, { c = it }, title = "Fill") } }
        val well = onNodeWithContentDescription("Fill")
        well.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        well.assertWidthIsAtLeast(44.dp).assertHeightIsAtLeast(44.dp)
        assertTrue(onAllNodesWithContentDescription("Color grid").fetchSemanticsNodes().isEmpty())
        well.performClick()
        waitForIdle()
        onNodeWithContentDescription("Color grid").assertExists()
        assertTrue(onAllNodesWithContentDescription("Fill").fetchSemanticsNodes().size >= 1)
    }

    @Test fun modalSheetHidesContentBehindAndCloseDismisses() = runComposeUiTest {
        var c by mutableStateOf(Color.Red)
        setContent { HigTheme(darkTheme = false) { HigColorWell(c, { c = it }, title = "Fill") } }
        onNodeWithContentDescription("Fill").performClick()
        mainClock.advanceTimeBy(1500)
        onNodeWithContentDescription("Close").performClick()
        mainClock.advanceTimeBy(2000)
        waitForIdle()
        assertTrue(onAllNodesWithContentDescription("Color grid").fetchSemanticsNodes().isEmpty(), "닫기 후 시트 소거")
    }

    @Test fun disabledWellDoesNotOpen() = runComposeUiTest {
        setContent { HigTheme(darkTheme = false) { HigColorWell(Color.Red, {}, enabled = false, title = "Fill") } }
        onNodeWithContentDescription("Fill").performClick()
        waitForIdle()
        assertTrue(onAllNodesWithContentDescription("Color grid").fetchSemanticsNodes().isEmpty())
    }

    @Test fun gridTapPicksCellAndKeepsOpacity() = runComposeUiTest {
        var c by mutableStateOf(Color(0f, 0f, 0f, 0.5f))
        setContent { HigTheme(darkTheme = false) { Box(Modifier.width(360.dp)) { HigColorPicker(c, { c = it }) } } }
        val grid = onNodeWithContentDescription("Color grid")
        grid.performTouchInput { down(Offset(10f, 20f)); up() }
        waitForIdle()
        near(c.red, 1f); near(c.green, 1f); near(c.alpha, 0.5f)
        grid.performTouchInput { down(Offset(width - 20f, height - 20f)); up() }
        waitForIdle()
        near(c.alpha, 0.5f)
        assertTrue(c.red > 0.8f && c.green > 0.8f, "마지막 행은 연한 파스텔")
    }

    @Test fun gridCustomActionsStepHue() = runComposeUiTest {
        var c by mutableStateOf(Color(1f, 0f, 0f))
        setContent { HigTheme(darkTheme = false) { Box(Modifier.width(360.dp)) { HigColorPicker(c, { c = it }) } } }
        val before = c
        val node = onNodeWithContentDescription("Color grid")
        val actions = node.fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals(listOf("Next hue", "Previous hue", "Lighter", "Darker"), actions.map { it.label })
        runOnUiThread { actions[0].action() }
        waitForIdle()
        assertTrue(c != before)
    }

    @Test fun opacitySliderEmitsAlphaAndIsHiddenWithoutSupport() = runComposeUiTest {
        var c by mutableStateOf(Color(0.2f, 0.4f, 0.6f))
        var support by mutableStateOf(true)
        setContent { HigTheme(darkTheme = false) { Box(Modifier.width(360.dp)) { HigColorPicker(c, { c = it }, supportsOpacity = support) } } }
        val slider = onNodeWithContentDescription("Opacity")
        slider.performSemanticsAction(SemanticsActions.SetProgress) { it(0.4f) }
        waitForIdle()
        near(c.alpha, 0.4f); near(c.red, 0.2f)
        onNodeWithText("40%").assertExists()
        support = false
        waitForIdle()
        assertTrue(onAllNodesWithContentDescription("Opacity").fetchSemanticsNodes().isEmpty())
    }

    @Test fun slidersTabEditsChannel() = runComposeUiTest {
        var c by mutableStateOf(Color(0.2f, 0.4f, 0.6f))
        setContent { HigTheme(darkTheme = false) { Box(Modifier.width(360.dp)) { HigColorPicker(c, { c = it }, supportsOpacity = false) } } }
        onNodeWithText("Sliders").performTouchInput { down(center); up() }
        mainClock.advanceTimeBy(1000)
        waitForIdle()
        onNodeWithContentDescription("G").performSemanticsAction(SemanticsActions.SetProgress) { it(1f) }
        waitForIdle()
        near(c.green, 1f); near(c.red, 0.2f); near(c.blue, 0.6f)
    }

    @Test fun spectrumKeepsHueAtZeroSaturation() = runComposeUiTest {
        var c by mutableStateOf(Color(0f, 1f, 0f))
        setContent { HigTheme(darkTheme = false) { Box(Modifier.width(360.dp)) { HigColorPicker(c, { c = it }, supportsOpacity = false) } } }
        onNodeWithText("Spectrum").performTouchInput { down(center); up() }
        mainClock.advanceTimeBy(1000)
        waitForIdle()
        onNodeWithContentDescription("Hue and saturation").performTouchInput { down(Offset(width * 0.5f, height - 1f)); up() }
        waitForIdle()
        near(c.red, c.green, 0.05f); near(c.green, c.blue, 0.05f)
    }
}
