package selection

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.center
import androidx.compose.ui.test.down
import androidx.compose.ui.test.moveBy
import androidx.compose.ui.test.up
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigHaptics
import io.tedd.cmp.hig.components.selection.HigToggle
import io.tedd.cmp.hig.tokens.haptics.HigHaptics
import io.tedd.cmp.hig.tokens.haptics.HigImpact
import io.tedd.cmp.hig.tokens.haptics.HigNotification
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class HigToggleTest {
    private class RecordingHaptics : HigHaptics {
        val events = mutableListOf<String>()
        override fun selection() { events += "selection" }
        override fun impact(style: HigImpact, intensity: Float) {}
        override fun notification(type: HigNotification) {}
        override fun toggle(on: Boolean) { events += "toggle:$on" }
    }

    @Test
    fun exposesSwitchRoleAndState() = runComposeUiTest {
        var checked by mutableStateOf(false)
        setContent { HigTheme { HigToggle(checked, { checked = it }, Modifier.testTag("t")) } }
        onNodeWithTag("t")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Off))
        checked = true
        waitForIdle()
        onNodeWithTag("t").assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.On))
    }

    @Test
    fun tapTogglesAndFiresHaptics() = runComposeUiTest {
        val haptics = RecordingHaptics()
        var checked by mutableStateOf(false)
        setContent {
            HigTheme { CompositionLocalProvider(LocalHigHaptics provides haptics) { HigToggle(checked, { checked = it }, Modifier.testTag("t")) } }
        }
        onNodeWithTag("t").performClick()
        waitForIdle()
        assertTrue(checked)
        assertEquals(listOf("toggle:true"), haptics.events)
    }

    @Test
    fun accessibilityClickActionToggles() = runComposeUiTest {
        var checked by mutableStateOf(true)
        setContent { HigTheme { HigToggle(checked, { checked = it }, Modifier.testTag("t")) } }
        onNodeWithTag("t").performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
        assertEquals(false, checked)
    }

    @Test
    fun dragPastHalfTurnsOn() = runComposeUiTest {
        var checked by mutableStateOf(false)
        setContent { HigTheme { HigToggle(checked, { checked = it }, Modifier.testTag("t")) } }
        onNodeWithTag("t").performTouchInput {
            down(center)
            moveBy(Offset(10f, 0f))
            moveBy(Offset(60f, 0f))
            up()
        }
        waitForIdle()
        assertTrue(checked)
    }

    @Test
    fun dragBackBeforeHalfKeepsOff() = runComposeUiTest {
        var checked by mutableStateOf(false)
        var changes = 0
        setContent { HigTheme { HigToggle(checked, { checked = it; changes++ }, Modifier.testTag("t")) } }
        onNodeWithTag("t").performTouchInput {
            down(center)
            moveBy(Offset(20f, 0f))
            moveBy(Offset(-20f, 0f))
            up()
        }
        waitForIdle()
        assertEquals(false, checked)
        assertEquals(0, changes)
    }

    @Test
    fun dragLeftTurnsOffInLtr() = runComposeUiTest {
        var checked by mutableStateOf(true)
        setContent { HigTheme { HigToggle(checked, { checked = it }, Modifier.testTag("t")) } }
        onNodeWithTag("t").performTouchInput { swipeLeft() }
        waitForIdle()
        assertEquals(false, checked)
    }

    @Test
    fun rtlDragRightTurnsOffBecauseOnIsLeft() = runComposeUiTest {
        var checked by mutableStateOf(true)
        setContent { HigTheme(layoutDirection = LayoutDirection.Rtl) { HigToggle(checked, { checked = it }, Modifier.testTag("t")) } }
        onNodeWithTag("t").performTouchInput { swipeRight() }
        waitForIdle()
        assertEquals(false, checked)
    }

    @Test
    fun disabledIgnoresInput() = runComposeUiTest {
        var changes = 0
        setContent { HigTheme { HigToggle(false, { changes++ }, Modifier.testTag("t"), enabled = false) } }
        onNodeWithTag("t").assertIsNotEnabled().performTouchInput { swipeRight() }
        waitForIdle()
        assertEquals(0, changes)
    }

    @Test
    fun readOnlyHasNoClickAction() = runComposeUiTest {
        setContent { HigTheme { HigToggle(true, null, Modifier.testTag("t")) } }
        onNodeWithTag("t")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
    }

    @Test
    fun controlledStateSnapsBackWhenParentRejects() = runComposeUiTest {
        setContent { HigTheme { HigToggle(false, { }, Modifier.testTag("t")) } }
        onNodeWithTag("t").performTouchInput { swipeRight() }
        waitForIdle()
        onNodeWithTag("t").assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Off))
    }

    @Test
    fun touchTargetIsAtLeast44AndTrackIs63() = runComposeUiTest {
        setContent { HigTheme { Box { HigToggle(false, {}, Modifier.testTag("t")) } } }
        val b = onNodeWithTag("t").getUnclippedBoundsInRoot()
        assertEquals(63f, b.width.value, 0.5f)
        assertTrue(b.height >= 44.dp - 0.5.dp, "height=${b.height}")
    }
}
