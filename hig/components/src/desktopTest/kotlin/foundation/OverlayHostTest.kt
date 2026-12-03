package foundation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.foundation.focusable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigOverlay
import io.tedd.cmp.hig.components.foundation.HigTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class OverlayHostTest {
    private fun androidx.compose.ui.test.ComposeUiTest.inTree(tag: String) =
        onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun modalHidesContentBehindWhileVisible() = runComposeUiTest {
        var visible by mutableStateOf(false)
        setContent {
            HigTheme(darkTheme = false) {
                BasicText("behind", Modifier.testTag("behind"))
                HigOverlay(visible, onDismissRequest = { visible = false }) {
                    Box(Modifier.testTag("alert").size(80.dp))
                }
            }
        }
        assertTrue(inTree("behind"))
        visible = true
        waitForIdle()
        assertFalse(inTree("behind"), "모달 중 아래 콘텐츠는 의미 트리에서 소거(clearAndSetSemantics)")
        assertTrue(inTree("alert"))
        visible = false
        waitForIdle()
        assertTrue(inTree("behind"), "닫으면 복원")
    }

    @Test
    fun scrimTapDismissesTopmostOnly() = runComposeUiTest {
        var a by mutableStateOf(true)
        var b by mutableStateOf(true)
        val dismissed = mutableListOf<String>()
        setContent {
            HigTheme(darkTheme = false) {
                HigOverlay(a, { dismissed += "a"; a = false }) { Box(Modifier.testTag("a").size(10.dp)) }
                HigOverlay(b, { dismissed += "b"; b = false }) { Box(Modifier.testTag("b").size(10.dp)) }
            }
        }
        assertFalse(inTree("a"), "아래 오버레이는 최상단이 아니면 의미 트리에서 소거")
        assertTrue(inTree("b"))
        onRoot().performTouchInput { click(topLeft + androidx.compose.ui.geometry.Offset(300f, 300f)) }
        waitForIdle()
        assertEquals(listOf("b"), dismissed)
    }

    @Test
    fun scrimTapIgnoredWhenDisabled() = runComposeUiTest {
        var dismissed = 0
        setContent {
            HigTheme(darkTheme = false) {
                HigOverlay(true, { dismissed++ }, dismissOnScrimTap = false) { Box(Modifier.fillMaxSize().testTag("x")) }
            }
        }
        onRoot().performTouchInput { click(center) }
        assertEquals(0, dismissed)
    }

    @Test
    fun escDismissesTopmostOnly() = runComposeUiTest {
        var a by mutableStateOf(true)
        var b by mutableStateOf(true)
        val dismissed = mutableListOf<String>()
        setContent {
            HigTheme(darkTheme = false) {
                HigOverlay(a, { dismissed += "a"; a = false }) { Box(Modifier.testTag("a").size(10.dp)) }
                HigOverlay(b, { dismissed += "b"; b = false }) { Box(Modifier.testTag("b").size(10.dp)) }
            }
        }
        waitForIdle()
        onNodeWithTag("b").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertEquals(listOf("b"), dismissed)
        onNodeWithTag("a").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertEquals(listOf("b", "a"), dismissed)
    }

    @Test
    fun tabCannotEnterContentBehindModal() = runComposeUiTest {
        var visible by mutableStateOf(true)
        var behindFocused = false
        val topFocus = FocusRequester()
        setContent {
            HigTheme(darkTheme = false) {
                Box(Modifier.size(40.dp).onFocusChanged { if (it.isFocused) behindFocused = true }.focusable().testTag("behind"))
                HigOverlay(visible, { visible = false }) {
                    Box(Modifier.size(40.dp).focusRequester(topFocus).focusable().testTag("top"))
                }
            }
        }
        waitForIdle()
        runOnIdle { topFocus.requestFocus() }
        waitForIdle()
        onNodeWithTag("top").assertIsFocused()
        repeat(4) {
            onRoot().performKeyInput { pressKey(Key.Tab) }
            waitForIdle()
        }
        assertFalse(behindFocused, "모달 중 Tab 으로 아래 콘텐츠에 포커스가 들어가면 안 된다")
    }

    @Test
    fun tabCannotEnterLowerOverlay() = runComposeUiTest {
        var lowerFocused = false
        val topFocus = FocusRequester()
        setContent {
            HigTheme(darkTheme = false) {
                HigOverlay(true, {}) { Box(Modifier.size(40.dp).onFocusChanged { if (it.isFocused) lowerFocused = true }.focusable().testTag("lower")) }
                HigOverlay(true, {}) { Box(Modifier.size(40.dp).focusRequester(topFocus).focusable().testTag("top")) }
            }
        }
        waitForIdle()
        runOnIdle { topFocus.requestFocus() }
        waitForIdle()
        onNodeWithTag("top").assertIsFocused()
        repeat(4) {
            onRoot().performKeyInput { pressKey(Key.Tab) }
            waitForIdle()
        }
        assertFalse(lowerFocused, "최상단 오버레이 뒤의 오버레이로 Tab 이 들어가면 안 된다")
    }
}
