package selection

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.up
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigHaptics
import io.tedd.cmp.hig.components.selection.HigSegmentedControl
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.tokens.haptics.HigHaptics
import io.tedd.cmp.hig.tokens.haptics.HigImpact
import io.tedd.cmp.hig.tokens.haptics.HigNotification
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class HigSegmentedTest {
    private class RecordingHaptics : HigHaptics {
        val events = mutableListOf<String>()
        override fun selection() { events += "selection" }
        override fun impact(style: HigImpact, intensity: Float) {}
        override fun notification(type: HigNotification) {}
        override fun toggle(on: Boolean) {}
    }

    private val tabs = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    @Test
    fun segmentsExposeTabRoleSelectedStateAndPosition() = runComposeUiTest {
        var sel by mutableIntStateOf(1)
        setContent { HigTheme { HigSegmentedControl(sel, { sel = it }, Modifier.width(300.dp).testTag("s")) { segment("A"); segment("B"); segment("C") } } }
        onAllNodes(tabs).assertCountEquals(3)
        val nodes = onAllNodes(tabs)
        nodes[0].assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, false))
        nodes[1].assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
        nodes[2].assert(SemanticsMatcher("position 3/3") {
            val i = it.config[SemanticsProperties.CollectionItemInfo]
            i.columnIndex == 2 && i.rowIndex == 0
        })
        onNodeWithTag("s").assert(SemanticsMatcher("count 3") { it.config[SemanticsProperties.CollectionInfo].columnCount == 3 })
        sel = 2
        waitForIdle()
        onAllNodes(tabs)[2].assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
    }

    @Test
    fun tapOnSegmentSelectsItAndFiresSelectionHaptic() = runComposeUiTest {
        val haptics = RecordingHaptics()
        var sel by mutableIntStateOf(0)
        setContent {
            HigTheme {
                CompositionLocalProvider(LocalHigHaptics provides haptics) {
                    HigSegmentedControl(sel, { sel = it }, Modifier.width(300.dp).testTag("s")) { segment("A"); segment("B"); segment("C") }
                }
            }
        }
        onNodeWithTag("s").performTouchInput { down(Offset(width * 0.9f, height / 2f)); up() }
        waitForIdle()
        assertEquals(2, sel)
        assertEquals(listOf("selection"), haptics.events)
    }

    @Test
    fun tappingSelectedSegmentDoesNothing() = runComposeUiTest {
        var changes = 0
        setContent { HigTheme { HigSegmentedControl(0, { changes++ }, Modifier.width(300.dp).testTag("s")) { segment("A"); segment("B") } } }
        onNodeWithTag("s").performTouchInput { down(Offset(width * 0.1f, height / 2f)); up() }
        waitForIdle()
        assertEquals(0, changes)
    }

    @Test
    fun accessibilityClickActionSelects() = runComposeUiTest {
        var sel by mutableIntStateOf(0)
        setContent { HigTheme { HigSegmentedControl(sel, { sel = it }, Modifier.width(300.dp)) { segment("A"); segment("B"); segment("C") } } }
        onAllNodes(tabs)[1].performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
        assertEquals(1, sel)
    }

    @Test
    fun dragPillAcrossSegmentsSelectsSegmentUnderIt() = runComposeUiTest {
        var sel by mutableIntStateOf(0)
        setContent { HigTheme { HigSegmentedControl(sel, { sel = it }, Modifier.width(300.dp).testTag("s")) { segment("A"); segment("B"); segment("C") } } }
        onNodeWithTag("s").performTouchInput {
            down(Offset(width * 0.17f, height / 2f))
            moveBy(Offset(20f, 0f))
            moveBy(Offset(width * 0.66f, 0f))
            up()
        }
        waitForIdle()
        assertEquals(2, sel)
    }

    @Test
    fun dragBackToStartKeepsSelection() = runComposeUiTest {
        var changes = 0
        setContent { HigTheme { HigSegmentedControl(0, { changes++ }, Modifier.width(300.dp).testTag("s")) { segment("A"); segment("B"); segment("C") } } }
        onNodeWithTag("s").performTouchInput {
            down(Offset(width * 0.17f, height / 2f))
            moveBy(Offset(30f, 0f))
            moveBy(Offset(-30f, 0f))
            up()
        }
        waitForIdle()
        assertEquals(0, changes)
    }

    @Test
    fun rtlFirstSegmentIsOnTheRight() = runComposeUiTest {
        var sel by mutableIntStateOf(0)
        setContent {
            HigTheme(layoutDirection = LayoutDirection.Rtl) {
                HigSegmentedControl(sel, { sel = it }, Modifier.width(300.dp).testTag("s")) { segment("A"); segment("B"); segment("C") }
            }
        }
        onNodeWithTag("s").performTouchInput { down(Offset(width * 0.1f, height / 2f)); up() }
        waitForIdle()
        assertEquals(2, sel)
    }

    @Test
    fun rtlDragLeftMovesToLaterSegment() = runComposeUiTest {
        var sel by mutableIntStateOf(0)
        setContent {
            HigTheme(layoutDirection = LayoutDirection.Rtl) {
                HigSegmentedControl(sel, { sel = it }, Modifier.width(300.dp).testTag("s")) { segment("A"); segment("B"); segment("C") }
            }
        }
        onNodeWithTag("s").performTouchInput {
            down(Offset(width * 0.83f, height / 2f))
            moveBy(Offset(-20f, 0f))
            moveBy(Offset(-width * 0.66f, 0f))
            up()
        }
        waitForIdle()
        assertEquals(2, sel)
    }

    @Test
    fun disabledIgnoresInputAndIsMarked() = runComposeUiTest {
        var changes = 0
        setContent {
            HigTheme { HigSegmentedControl(0, { changes++ }, Modifier.width(300.dp).testTag("s"), enabled = false) { segment("A"); segment("B") } }
        }
        onAllNodes(tabs)[0].assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Disabled))
        onNodeWithTag("s").performTouchInput { down(Offset(width * 0.9f, height / 2f)); up() }
        waitForIdle()
        assertEquals(0, changes)
    }

    @Test
    fun iconSegmentsUseContentDescription() = runComposeUiTest {
        setContent {
            HigTheme { HigSegmentedControl(0, {}, Modifier.width(300.dp)) { segment(HigIcons.Search, "검색"); segment(HigIcons.Plus, "추가") } }
        }
        onAllNodes(tabs)[1].assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("추가")))
    }

    @Test
    fun mixingTextAndIconsIsRejected() {
        assertFailsWith<IllegalArgumentException> {
            runComposeUiTest { setContent { HigTheme { HigSegmentedControl(0, {}) { segment("A"); segment(HigIcons.Plus, "추가") } } } }
        }
    }

    @Test
    fun trackIs32WithAtLeast44TouchTarget() = runComposeUiTest {
        setContent { HigTheme { Box { HigSegmentedControl(0, {}, Modifier.width(300.dp).testTag("s")) { segment("A"); segment("B") } } } }
        val b = onNodeWithTag("s").getUnclippedBoundsInRoot()
        assertEquals(300f, b.width.value, 0.5f)
        assertTrue(b.height >= 44.dp - 0.5.dp, "height=${b.height}")
    }
}
