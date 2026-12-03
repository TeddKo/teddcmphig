package presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.action.HigButtonRole
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.presentation.HigAlert
import io.tedd.cmp.hig.components.presentation.HigConfirmationDialog
import io.tedd.cmp.hig.components.presentation.HigPopover
import io.tedd.cmp.hig.components.foundation.higAnchor
import io.tedd.cmp.hig.components.foundation.rememberHigAnchor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class PresentationSemanticsTest {
    private fun androidx.compose.ui.test.ComposeUiTest.has(text: String) = onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    @Test fun alertIsModalAndTitled() = runComposeUiTest {
        setContent {
            HigTheme(darkTheme = false) {
                BasicText("behind")
                HigAlert(true, {}, "Save changes?", "Body") { action("Cancel", HigButtonRole.Cancel); action("Save") }
            }
        }
        waitForIdle()
        assertTrue(!has("behind"), "알림이 열리면 아래 콘텐츠는 소거")
        assertTrue(onAllNodesWithTag("x").fetchSemanticsNodes().isEmpty())
        val nodes = onRoot().fetchSemanticsNode().children
        fun find(n: androidx.compose.ui.semantics.SemanticsNode): Boolean =
            n.config.getOrNull(SemanticsProperties.PaneTitle) == "Save changes?" || n.children.any { find(it) }
        assertTrue(nodes.any { find(it) }, "paneTitle 로 알림 제목 노출")
    }

    @Test fun actionButtonsMeetTouchTarget() = runComposeUiTest {
        var d = 1f
        setContent { d = androidx.compose.ui.platform.LocalDensity.current.density; HigTheme(darkTheme = false) { HigAlert(true, {}, "T") { action("Cancel", HigButtonRole.Cancel); action("OK") } } }
        waitForIdle()
        listOf("Cancel", "OK").forEach {
            val b = onNodeWithText(it).fetchSemanticsNode().boundsInRoot
            assertTrue(b.height >= 44f * d - 1, "$it height ${b.height}")
        }
    }

    @Test fun actionRunsThenDismisses() = runComposeUiTest {
        val log = mutableListOf<String>()
        setContent { HigTheme(darkTheme = false) { HigAlert(true, { log += "dismiss" }, "T") { action("Cancel", HigButtonRole.Cancel) { log += "cancel" }; action("Save") { log += "save" } } } }
        waitForIdle()
        onNodeWithText("Save").performClick()
        assertEquals(listOf("save", "dismiss"), log)
    }

    @Test fun scrimTapDoesNotDismissAlert() = runComposeUiTest {
        var dismissed = 0
        setContent { HigTheme(darkTheme = false) { HigAlert(true, { dismissed++ }, "T") { action("OK") } } }
        waitForIdle()
        onRoot().performTouchInput { click(Offset(2f, 2f)) }
        assertEquals(0, dismissed)
    }

    @Test fun escRunsCancelAction() = runComposeUiTest {
        val log = mutableListOf<String>()
        setContent { HigTheme(darkTheme = false) { HigAlert(true, { log += "dismiss" }, "T") { action("Cancel", HigButtonRole.Cancel) { log += "cancel" }; action("Save") { log += "save" } } } }
        waitForIdle()
        onNodeWithText("Save").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertEquals(listOf("cancel", "dismiss"), log)
    }

    @Test fun moreThanThreeActionsThrow() {
        assertFailsWith<IllegalArgumentException> {
            runComposeUiTest {
                setContent { HigTheme(darkTheme = false) { HigAlert(true, {}, "T") { repeat(4) { action("A$it") } } } }
            }
        }
    }

    @Test fun alertClosesAfterExitAnimation() = runComposeUiTest {
        var visible by mutableStateOf(true)
        setContent { HigTheme(darkTheme = false) { BasicText("behind"); HigAlert(visible, { visible = false }, "T") { action("OK") } } }
        waitForIdle()
        assertTrue(has("OK"))
        visible = false
        waitForIdle()
        assertTrue(!has("OK") && has("behind"), "닫힘 스프링 정착 뒤 오버레이 해제, 아래 콘텐츠 복원")
    }

    @Test fun confirmationScrimTapDismisses() = runComposeUiTest {
        var dismissed = 0
        setContent { HigTheme(darkTheme = false) { HigConfirmationDialog(true, { dismissed++ }, "Manage") { action("Copy"); action("Cancel", HigButtonRole.Cancel) } } }
        waitForIdle()
        assertTrue(has("Copy") && has("Cancel"))
        onRoot().performTouchInput { click(Offset(2f, 2f)) }
        assertEquals(1, dismissed)
    }

    @Test fun confirmationCancelRunsCancelAndDismisses() = runComposeUiTest {
        val log = mutableListOf<String>()
        setContent { HigTheme(darkTheme = false) { HigConfirmationDialog(true, { log += "dismiss" }, "Manage") { action("Copy") { log += "copy" }; action("Cancel", HigButtonRole.Cancel) { log += "cancel" } } } }
        waitForIdle()
        onNodeWithText("Cancel").performClick()
        assertEquals(listOf("cancel", "dismiss"), log)
    }

    @Test fun popoverEscDismisses() = runComposeUiTest {
        var dismissed = 0
        setContent {
            HigTheme(darkTheme = false) {
                val anchor = rememberHigAnchor()
                Box(Modifier.size(40.dp).higAnchor(anchor).testTag("trigger"))
                HigPopover(true, { dismissed++ }, anchor, compactAdaptation = io.tedd.cmp.hig.components.presentation.PopoverCompactAdaptation.Popover) { BasicText("hello", Modifier.testTag("pop")) }
            }
        }
        waitForIdle()
        onNodeWithTag("pop").performKeyInput { pressKey(Key.Escape) }
        assertEquals(1, dismissed)
    }
}
