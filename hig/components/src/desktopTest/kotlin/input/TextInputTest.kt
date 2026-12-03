package input

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasNoClickAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.input.ClearButtonMode
import io.tedd.cmp.hig.components.input.HigSecureField
import io.tedd.cmp.hig.components.input.HigTextEditor
import io.tedd.cmp.hig.components.input.HigTextField
import io.tedd.cmp.hig.components.input.HigTextFieldStyle
import io.tedd.cmp.hig.components.input.clearButtonVisible
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class TextInputTest {
    @Test
    fun clearButtonVisibilityTable() {
        val m = ClearButtonMode.entries
        for (hasText in listOf(false, true)) for (focused in listOf(false, true)) {
            assertFalse(clearButtonVisible(ClearButtonMode.Never, hasText, focused))
            assertEquals(hasText && focused, clearButtonVisible(ClearButtonMode.WhileEditing, hasText, focused))
            assertEquals(hasText, clearButtonVisible(ClearButtonMode.Always, hasText, focused))
        }
        assertEquals(3, m.size)
    }

    @Test
    fun clearButtonClearsAndMeetsMinTouch() = runComposeUiTest {
        val state = TextFieldState("hello")
        setContent {
            HigTheme { HigTextField(state, Modifier.testTag("f").width(300.dp), clearButton = ClearButtonMode.Always) }
        }
        val b = onNodeWithContentDescription("Clear text").getUnclippedBoundsInRoot()
        assertTrue(b.width.value >= 28f && b.height.value >= 28f, "clear touch $b")
        onNodeWithContentDescription("Clear text").performClick()
        assertEquals("", state.text.toString())
        onNodeWithContentDescription("Clear text").assertDoesNotExist()
    }

    @Test
    fun whileEditingShowsClearOnlyWhenFocused() = runComposeUiTest {
        val state = TextFieldState("abc")
        setContent { HigTheme { HigTextField(state, Modifier.testTag("f").width(300.dp)) } }
        onNodeWithContentDescription("Clear text").assertDoesNotExist()
        onNodeWithTag("f").performClick()
        onNodeWithTag("f").assertIsFocused()
        onNodeWithContentDescription("Clear text").assertExists()
    }

    @Test
    fun disabledHidesClear() = runComposeUiTest {
        val state = TextFieldState("abc")
        setContent { HigTheme { HigTextField(state, enabled = false, clearButton = ClearButtonMode.Always) } }
        onNodeWithContentDescription("Clear text").assertDoesNotExist()
    }

    @Test
    fun errorMessageIsExposedToSemantics() = runComposeUiTest {
        setContent {
            HigTheme { HigTextField(TextFieldState(), Modifier.testTag("f"), isError = true, errorMessage = "Required") }
        }
        val cfg = onNodeWithTag("f").fetchSemanticsNode().config
        assertEquals("Required", cfg[SemanticsProperties.Error])
    }

    @Test
    fun roundedFieldIs34High() = runComposeUiTest {
        setContent { HigTheme { HigTextField(TextFieldState(), Modifier.testTag("f").width(300.dp), placeholder = "p") } }
        assertEquals(34f, onNodeWithTag("f").getUnclippedBoundsInRoot().height.value, 0.5f)
    }

    @Test
    fun groupedFieldIs52High() = runComposeUiTest {
        setContent {
            HigTheme { HigTextField(TextFieldState(), Modifier.testTag("f").width(300.dp), style = HigTextFieldStyle.Grouped) }
        }
        assertEquals(52f, onNodeWithTag("f").getUnclippedBoundsInRoot().height.value, 0.5f)
    }

    @Test
    fun secureFieldIsPasswordAndToggleFlipsLabel() = runComposeUiTest {
        val state = TextFieldState()
        setContent { HigTheme { HigSecureField(state, Modifier.testTag("s").width(300.dp), revealToggle = true) } }
        assertTrue(SemanticsProperties.Password in onNodeWithTag("s").fetchSemanticsNode().config)
        onNodeWithContentDescription("Show password").performClick()
        onNodeWithContentDescription("Hide password").assertExists()
        onNodeWithContentDescription("Hide password").performClick()
        onNodeWithContentDescription("Show password").assertExists()
    }

    @Test
    fun secureFieldHasNoToggleByDefault() = runComposeUiTest {
        setContent { HigTheme { HigSecureField(TextFieldState("x")) } }
        onNodeWithContentDescription("Show password").assertDoesNotExist()
    }

    @Test
    fun editorHeightClampsBetweenMinAndMaxLines() = runComposeUiTest {
        val state = TextFieldState()
        setContent {
            HigTheme {
                Column { HigTextEditor(state, Modifier.testTag("e").width(300.dp), minLines = 3, maxLines = 5) }
            }
        }
        val empty = onNodeWithTag("e").getUnclippedBoundsInRoot().height.value
        state.setTextAndPlaceCursorAtEnd("1\n2\n3\n4\n5\n6\n7\n8\n9")
        waitForIdle()
        val full = onNodeWithTag("e").getUnclippedBoundsInRoot().height.value
        state.setTextAndPlaceCursorAtEnd("1\n2\n3\n4\n5")
        waitForIdle()
        val five = onNodeWithTag("e").getUnclippedBoundsInRoot().height.value
        assertTrue(empty < five, "min < 5 lines: $empty $five")
        assertEquals(five, full, 0.5f)
    }

    @Test
    fun editorRejectsBadLineRange() {
        var failed = false
        try {
            runComposeUiTest { setContent { HigTheme { HigTextEditor(TextFieldState(), minLines = 4, maxLines = 2) } } }
        } catch (e: Throwable) {
            failed = true
        }
        assertTrue(failed)
    }
}
