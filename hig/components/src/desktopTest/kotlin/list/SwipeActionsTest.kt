package list

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigHaptics
import io.tedd.cmp.hig.components.list.HigList
import io.tedd.cmp.hig.components.list.HigListRow
import io.tedd.cmp.hig.components.list.HigSwipeActions
import io.tedd.cmp.hig.components.list.SwipeAction
import io.tedd.cmp.hig.tokens.haptics.HigHaptics
import io.tedd.cmp.hig.tokens.haptics.HigImpact
import io.tedd.cmp.hig.tokens.haptics.HigNotification
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class SwipeActionsTest {
    private class CountingHaptics : HigHaptics {
        var impacts = 0
        override fun selection() {}
        override fun impact(style: HigImpact, intensity: Float) { impacts++ }
        override fun notification(type: HigNotification) {}
    }

    private fun act(label: String, log: MutableList<String>) = SwipeAction(label, null, Color.Red) { log += label }

    private fun ComposeUiTest.themed(
        dir: LayoutDirection? = null, haptics: HigHaptics? = null, content: @Composable () -> Unit,
    ) = setContent {
        HigTheme(darkTheme = false, fontFamily = snapshot.SnapshotInter, layoutDirection = dir) {
            val inner = @Composable { Box(Modifier.size(402.dp, 800.dp)) { content() } }
            if (haptics != null) CompositionLocalProvider(LocalHigHaptics provides haptics) { inner() } else inner()
        }
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.drag(dx: Float, ms: Long = 800) =
        performTouchInput { swipe(Offset(width - 10f, height / 2f), Offset(width - 10f + dx, height / 2f), ms) }

    private fun list(a: HigSwipeActions?, b: HigSwipeActions? = null) = @Composable {
        HigList {
            section {
                row("a", swipeActions = a) { HigListRow("Row A", Modifier.testTag("a")) }
                row("b", swipeActions = b) { HigListRow("Row B", Modifier.testTag("b")) }
            }
        }
    }

    @Test fun slowPartialSwipeOpensTrailingActionsAndTheyClick() = runComposeUiTest {
        val log = mutableListOf<String>()
        themed(content = list(HigSwipeActions(trailing = listOf(act("Delete", log), act("Flag", log)))))
        onNodeWithText("Delete").assertDoesNotExist()
        onNodeWithTag("a").drag(-120f)
        waitForIdle()
        onNodeWithText("Delete").assertExists()
        onNodeWithText("Flag").assertExists()
        onNodeWithText("Flag").performClick()
        assertEquals(listOf("Flag"), log)
    }

    @Test fun shortSwipeSnapsBackClosed() = runComposeUiTest {
        val log = mutableListOf<String>()
        themed(content = list(HigSwipeActions(trailing = listOf(act("Delete", log), act("Flag", log)))))
        onNodeWithTag("a").drag(-30f)
        waitForIdle()
        onNodeWithText("Delete").assertDoesNotExist()
    }

    @Test fun fullSwipeRunsFirstTrailingAction() = runComposeUiTest {
        val log = mutableListOf<String>()
        themed(content = list(HigSwipeActions(trailing = listOf(act("Delete", log), act("Flag", log)))))
        onNodeWithTag("a").drag(-250f)
        waitForIdle()
        assertEquals(listOf("Delete"), log)
    }

    @Test fun fullSwipeDisabledOnlyOpens() = runComposeUiTest {
        val log = mutableListOf<String>()
        themed(content = list(HigSwipeActions(trailing = listOf(act("Delete", log)), allowsFullSwipe = false)))
        onNodeWithTag("a").drag(-300f)
        waitForIdle()
        assertTrue(log.isEmpty())
        onNodeWithText("Delete").assertExists()
    }

    @Test fun onlyOneRowStaysOpen() = runComposeUiTest {
        val log = mutableListOf<String>()
        themed(content = list(HigSwipeActions(trailing = listOf(act("DelA", log))), HigSwipeActions(trailing = listOf(act("DelB", log)))))
        onNodeWithTag("a").drag(-120f)
        waitForIdle()
        onNodeWithText("DelA").assertExists()
        onNodeWithTag("b").drag(-120f)
        waitForIdle()
        onNodeWithText("DelB").assertExists()
        onNodeWithText("DelA").assertDoesNotExist()
    }

    @Test fun hapticFiresWhenCrossingFullThreshold() = runComposeUiTest {
        val h = CountingHaptics()
        val log = mutableListOf<String>()
        themed(haptics = h, content = list(HigSwipeActions(trailing = listOf(act("Delete", log)))))
        onNodeWithTag("a").drag(-250f)
        waitForIdle()
        assertEquals(1, h.impacts)
    }

    @Test fun noHapticWhenStayingBelowThreshold() = runComposeUiTest {
        val h = CountingHaptics()
        val log = mutableListOf<String>()
        themed(haptics = h, content = list(HigSwipeActions(trailing = listOf(act("Delete", log)))))
        onNodeWithTag("a").drag(-100f)
        waitForIdle()
        assertEquals(0, h.impacts)
    }

    @Test fun everyActionIsExposedAsCustomAction() = runComposeUiTest {
        val log = mutableListOf<String>()
        themed(content = list(HigSwipeActions(leading = listOf(act("Pin", log)), trailing = listOf(act("Delete", log), act("Flag", log)))))
        val labels = customActionLabels()
        assertEquals(setOf("Pin", "Delete", "Flag"), labels.toSet())
    }

    private fun ComposeUiTest.customActionLabels(): List<String> {
        val root = onNodeWithTag("a", useUnmergedTree = true).fetchSemanticsNode()
        var n: androidx.compose.ui.semantics.SemanticsNode? = root
        while (n != null) {
            val ca = n.config.getOrNull(androidx.compose.ui.semantics.SemanticsActions.CustomActions)
            if (ca != null) return ca.map { it.label }
            n = n.parent
        }
        return emptyList()
    }

    @Test fun rtlSwipeLeftRevealsLeadingActions() = runComposeUiTest {
        val log = mutableListOf<String>()
        themed(dir = LayoutDirection.Rtl, content = list(HigSwipeActions(leading = listOf(act("Pin", log)), trailing = listOf(act("Delete", log)))))
        onNodeWithTag("a").drag(-120f)
        waitForIdle()
        onNodeWithText("Pin").assertExists()
        onNodeWithText("Delete").assertDoesNotExist()
    }

    @Test fun ltrSwipeLeftRevealsTrailingNotLeading() = runComposeUiTest {
        val log = mutableListOf<String>()
        themed(content = list(HigSwipeActions(leading = listOf(act("Pin", log)), trailing = listOf(act("Delete", log)))))
        onNodeWithTag("a").drag(-120f)
        waitForIdle()
        onNodeWithText("Delete").assertExists()
        onNodeWithText("Pin").assertDoesNotExist()
    }

    @Test fun swipingTowardEdgeWithoutActionsDoesNothing() = runComposeUiTest {
        val log = mutableListOf<String>()
        themed(content = list(HigSwipeActions(leading = listOf(act("Pin", log)))))
        onNodeWithTag("a").drag(-120f)
        waitForIdle()
        onNodeWithText("Pin").assertDoesNotExist()
    }
}
