package navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.down
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.up
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.navigation.HigNavigationStack
import io.tedd.cmp.hig.components.navigation.HigNavigationState
import io.tedd.cmp.hig.components.navigation.rememberHigNavigationState
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val Reduced = HigAccessibility(reduceMotion = true)

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class NavigationStackTest {
    @Composable
    private fun Scene(state: HigNavigationState<String>) {
        Box(Modifier.size(402.dp, 874.dp)) {
            HigNavigationStack(state) { k -> Box(Modifier.fillMaxSize().testTag(k)) }
        }
    }

    @Test fun pushedPageFollowsFingerWithParallaxUnderneath() = runComposeUiTest {
        lateinit var st: HigNavigationState<String>
        setContent { HigTheme(accessibility = Reduced) { st = rememberHigNavigationState("home", "page"); Scene(st) } }
        onNodeWithTag("page").assertExistsAtRest()
        onNodeWithTag("page").performTouchInput { down(Offset(5f, 400f)); moveTo(Offset(205f, 400f)) }
        waitForIdle()
        val top = onNodeWithTag("page").getUnclippedBoundsInRoot().left
        val under = onNodeWithTag("home").getUnclippedBoundsInRoot().left
        assertTrue(top > 190.dp && top < 205.dp, "위 페이지 손가락 추종 $top")
        assertTrue(under < (-0.3f * 402f * 0.4f).dp && under > (-0.3f * 402f * 0.6f).dp, "아래 시차 $under")
        onNodeWithTag("page").performTouchInput { moveTo(Offset(300f, 400f)); up() }
        waitForIdle()
        assertEquals("home", st.top)
        onNodeWithTag("page").assertDoesNotExist()
        assertEquals(0.dp, onNodeWithTag("home").getUnclippedBoundsInRoot().left)
    }

    @Test fun dragBelowHalfCancels() = runComposeUiTest {
        lateinit var st: HigNavigationState<String>
        setContent { HigTheme(accessibility = Reduced) { st = rememberHigNavigationState("home", "page"); Scene(st) } }
        onNodeWithTag("page").performTouchInput { down(Offset(5f, 400f)); moveTo(Offset(60f, 400f)); advanceEventTime(800); up() }
        waitForIdle()
        assertEquals("page", st.top)
        assertEquals(0.dp, onNodeWithTag("page").getUnclippedBoundsInRoot().left)
    }

    @Test fun rtlEdgeSwipeFromRight() = runComposeUiTest {
        lateinit var st: HigNavigationState<String>
        setContent { HigTheme(accessibility = Reduced, layoutDirection = LayoutDirection.Rtl) { st = rememberHigNavigationState("home", "page"); Scene(st) } }
        onNodeWithTag("page").performTouchInput { down(Offset(397f, 400f)); moveTo(Offset(100f, 400f)); up() }
        waitForIdle()
        assertEquals("home", st.top)
    }

    @Test fun pushAndProgrammaticPop() = runComposeUiTest {
        lateinit var st: HigNavigationState<String>
        setContent { HigTheme(accessibility = Reduced) { st = rememberHigNavigationState("home"); Scene(st) } }
        runOnIdle { st.push("page") }
        waitForIdle()
        onNodeWithTag("page").assertExistsAtRest()
        runOnIdle { st.pop() }
        waitForIdle()
        assertEquals("home", st.top)
        onNodeWithTag("page").assertDoesNotExist()
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.assertExistsAtRest() {
        assertExists()
        assertEquals(0.dp, getUnclippedBoundsInRoot().left)
    }
}
