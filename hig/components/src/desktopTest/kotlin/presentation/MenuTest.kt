package presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.tedd.cmp.hig.components.action.HigPopUpButton
import io.tedd.cmp.hig.components.action.HigPullDownButton
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.presentation.higContextMenu
import io.tedd.cmp.hig.components.action.HigButtonRole
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class MenuTest {
    /** 같은 JVM 의 다른 시험이 켠 글래스 제로랙이 ComposeUiTest 유휴 대기를 막지 않도록 불투명 폴백으로 시험한다. */
    private val NoGlass = HigAccessibility()

    private fun androidx.compose.ui.test.ComposeUiTest.shown(text: String) = onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    @Test fun popUpOpensSelectsAndCloses() = runComposeUiTest {
        var sel by mutableStateOf("Name")
        setContent {
            HigTheme(accessibility = NoGlass, hapticsEnabled = false) {
                Box(Modifier.padding(20.dp)) { HigPopUpButton(sel, listOf("Name", "Date", "Size"), { sel = it }, { it }, Modifier.testTag("pop")) }
            }
        }
        assertFalse(shown("Date"))
        onNodeWithTag("pop").performClick()
        waitForIdle()
        assertTrue(shown("Date"))
        onNodeWithText("Date").performClick()
        waitForIdle()
        assertEquals("Date", sel)
        assertFalse(shown("Size"), "선택하면 닫힘")
    }

    @Test fun popUpSemantics() = runComposeUiTest {
        setContent {
            HigTheme(accessibility = NoGlass, hapticsEnabled = false) {
                Box(Modifier.padding(20.dp)) { HigPopUpButton("Name", listOf("Name", "Date"), {}, { it }, Modifier.testTag("pop")) }
            }
        }
        val t = onNodeWithTag("pop")
        assertEquals(Role.DropdownList, t.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Role))
        val b = t.getUnclippedBoundsInRoot()
        assertTrue(b.width.value >= 43.9f && b.height.value >= 43.9f, "touch target $b")
        t.performClick()
        waitForIdle()
        val date = onNodeWithText("Date").fetchSemanticsNode().config
        assertEquals(Role.Button, date.getOrNull(SemanticsProperties.Role))
        assertEquals(false, date.getOrNull(SemanticsProperties.Selected))
        val name = onAllNodesWithText("Name")[0].fetchSemanticsNode().config
        assertEquals(true, name.getOrNull(SemanticsProperties.Selected))
    }

    @Test fun modalHidesContentBehind() = runComposeUiTest {
        setContent {
            HigTheme(accessibility = NoGlass, hapticsEnabled = false) {
                Column(Modifier.padding(20.dp)) {
                    HigText("behind")
                    HigPullDownButton({ HigText("Menu") }, Modifier.testTag("pd")) { item("One") {} }
                }
            }
        }
        assertTrue(shown("behind"))
        onNodeWithTag("pd").performClick()
        waitForIdle()
        assertFalse(shown("behind"))
        assertTrue(shown("One"))
    }

    @Test fun disabledItemDoesNotFireAndDestructiveFires() = runComposeUiTest {
        val log = mutableListOf<String>()
        setContent {
            HigTheme(accessibility = NoGlass, hapticsEnabled = false) {
                Box(Modifier.padding(20.dp)) {
                    HigPullDownButton({ HigText("Menu") }, Modifier.testTag("pd")) {
                        item("Off", enabled = false) { log += "off" }
                        item("Delete", role = HigButtonRole.Destructive) { log += "delete" }
                    }
                }
            }
        }
        onNodeWithTag("pd").performClick()
        waitForIdle()
        onNodeWithText("Off").performClick()
        assertTrue(log.isEmpty())
        onNodeWithText("Delete").performClick()
        waitForIdle()
        assertEquals(listOf("delete"), log)
    }

    @Test fun submenuExpandsInPlace() = runComposeUiTest {
        setContent {
            HigTheme(accessibility = NoGlass, hapticsEnabled = false) {
                Box(Modifier.padding(20.dp)) {
                    HigPullDownButton({ HigText("Menu") }, Modifier.testTag("pd")) { submenu("More") { item("Child") {} } }
                }
            }
        }
        onNodeWithTag("pd").performClick()
        waitForIdle()
        assertFalse(shown("Child"))
        onNodeWithText("More").performClick()
        waitForIdle()
        assertTrue(shown("Child"))
        onNodeWithText("More").performClick()
        waitForIdle()
        assertFalse(shown("Child"))
    }

    @Test fun dragFromTriggerSelectsRowUnderFinger() = runComposeUiTest {
        val log = mutableListOf<String>()
        setContent {
            HigTheme(accessibility = NoGlass, hapticsEnabled = false) {
                Box(Modifier.padding(20.dp)) {
                    HigPullDownButton({ HigText("Menu") }, Modifier.testTag("pd")) {
                        item("First") { log += "first" }
                        item("Second") { log += "second" }
                    }
                }
            }
        }
        val trig = onNodeWithTag("pd")
        trig.performTouchInput { down(center); moveBy(Offset(0f, 30f)) }
        waitForIdle()
        assertTrue(shown("Second"), "슬롭 초과 이동으로 열림")
        val target = onNodeWithText("Second").fetchSemanticsNode().boundsInRoot.center
        onRoot().performTouchInput { moveTo(target); up() }
        waitForIdle()
        assertEquals(listOf("second"), log)
    }

    @Test fun holdAndReleaseInPlaceKeepsMenuOpenWithoutSelecting() = runComposeUiTest {
        val log = mutableListOf<String>()
        mainClock.autoAdvance = false
        setContent {
            HigTheme(accessibility = NoGlass, hapticsEnabled = false) {
                Box(Modifier.padding(20.dp)) { HigPullDownButton({ HigText("Menu") }, Modifier.testTag("pd")) { item("First") { log += "first" } } }
            }
        }
        onNodeWithTag("pd").performTouchInput { down(center) }
        mainClock.advanceTimeBy(800)
        onRoot().performTouchInput { up() }
        mainClock.autoAdvance = true
        waitForIdle()
        assertTrue(shown("First"))
        assertTrue(log.isEmpty())
    }

    @Test fun contextMenuOpensOnRightClick() = runComposeUiTest {
        val log = mutableListOf<String>()
        setContent {
            HigTheme(accessibility = NoGlass, hapticsEnabled = false) {
                Box(Modifier.padding(40.dp)) {
                    Box(Modifier.size(120.dp, 60.dp).testTag("target").higContextMenu { item("Copy") { log += "copy" } }) { HigText("Target") }
                }
            }
        }
        assertFalse(shown("Copy"))
        onNodeWithTag("target").performMouseInput { rightClick() }
        waitForIdle()
        assertTrue(shown("Copy"))
        onNodeWithText("Copy").assertHasClickAction().performClick()
        waitForIdle()
        assertEquals(listOf("copy"), log)
    }

    @Test fun contextMenuOpensOnLongPressAndExposesAccessibilityAction() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent {
            HigTheme(accessibility = NoGlass, hapticsEnabled = false) {
                Box(Modifier.padding(40.dp)) {
                    Box(Modifier.size(120.dp, 60.dp).testTag("target").higContextMenu { item("Copy") {} }) { HigText("Target") }
                }
            }
        }
        val actions = onNodeWithTag("target").fetchSemanticsNode().config.getOrNull(SemanticsProperties.run { androidx.compose.ui.semantics.SemanticsActions.CustomActions })
        assertEquals(listOf("Show Menu"), actions?.map { it.label })
        onNodeWithTag("target").performTouchInput { down(center) }
        mainClock.advanceTimeBy(800)
        onRoot().performTouchInput { up() }
        mainClock.autoAdvance = true
        waitForIdle()
        assertTrue(shown("Copy"))
    }
}
