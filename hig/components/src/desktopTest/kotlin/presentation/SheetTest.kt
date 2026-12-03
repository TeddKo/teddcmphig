package presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.presentation.HigSheet
import io.tedd.cmp.hig.components.presentation.HigSheetState
import io.tedd.cmp.hig.components.presentation.SheetDetent
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** runComposeUiTest 기본 창 1024x768 px, density 1: Medium = 0.525*768 = 403.2, Large = 768. */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class SheetTest {
    /** GlassFallbackSnapshotTest 가 프로세스 전역으로 켜는 zero-lag 캡처가 글래스 장면의 waitForIdle 을 막으므로 동작 시험은 불투명 폴백으로 돌린다. */
    private val NoGlass = HigAccessibility()

    private val medium = 0.525f * 768f

    private fun state() = HigSheetState(SheetDetent.Medium)

    @Test fun presentsToInitialDetent() = runComposeUiTest {
        val st = state()
        setContent { HigTheme(darkTheme = false, accessibility = NoGlass) { HigSheet(st, {}) { Box(Modifier.size(10.dp)) } } }
        waitForIdle()
        assertEquals(SheetDetent.Medium, st.current)
        assertEquals(medium, st.heightPx, 1f)
    }

    @Test fun grabberTapCyclesToLargeAndBack() = runComposeUiTest {
        val st = state()
        setContent { HigTheme(darkTheme = false, accessibility = NoGlass) { HigSheet(st, {}) { Box(Modifier.size(10.dp)) } } }
        waitForIdle()
        onNodeWithContentDescription("Resize sheet").performClick()
        waitForIdle()
        assertEquals(SheetDetent.Large, st.current)
        assertEquals(768f, st.heightPx, 1f)
        onNodeWithContentDescription("Resize sheet").performClick()
        waitForIdle()
        assertEquals(SheetDetent.Medium, st.current)
        assertEquals(medium, st.heightPx, 1f)
    }

    @Test fun contentStaysAboveNavigationBarInsetWhileSurfaceReachesScreenEdge() = runComposeUiTest {
        val st = HigSheetState(SheetDetent.Large)
        setContent {
            HigTheme(darkTheme = false, accessibility = NoGlass) {
                HigSheet(st, {}, windowInsets = WindowInsets(bottom = 48.dp)) { Box(Modifier.fillMaxSize().testTag("c")) }
            }
        }
        waitForIdle()
        val c = onNodeWithTag("c").getUnclippedBoundsInRoot()
        assertEquals(768f - 48f, c.bottom.value, 1f)
    }

    @Test fun swipeDownDismissesWhenDismissible() = runComposeUiTest {
        val st = state()
        var dismissed = 0
        setContent { HigTheme(darkTheme = false, accessibility = NoGlass) { HigSheet(st, { dismissed++ }) { Box(Modifier.testTag("c").size(300.dp)) } } }
        waitForIdle()
        onNodeWithTag("c").performTouchInput { swipeDown(startY = top, endY = top + 400f, durationMillis = 80) }
        waitForIdle()
        assertEquals(1, dismissed)
        assertEquals(null, st.current)
    }

    @Test fun swipeDownDoesNotDismissWhenNotDismissible() = runComposeUiTest {
        val st = state()
        var dismissed = 0
        setContent { HigTheme(darkTheme = false, accessibility = NoGlass) { HigSheet(st, { dismissed++ }, dismissible = false) { Box(Modifier.testTag("c").size(300.dp)) } } }
        waitForIdle()
        onNodeWithTag("c").performTouchInput { swipeDown(startY = top, endY = top + 400f, durationMillis = 80) }
        waitForIdle()
        assertEquals(0, dismissed)
        assertEquals(SheetDetent.Medium, st.current)
        assertEquals(medium, st.heightPx, 1f)
    }

    @Test fun scrimTapDismissesOrReportsAttempt() = runComposeUiTest {
        val st = state()
        var dismissed = 0
        var attempts = 0
        var dismissible by mutableStateOf(false)
        setContent {
            HigTheme(darkTheme = false, accessibility = NoGlass) {
                HigSheet(st, { dismissed++ }, dismissible = dismissible, onDismissAttempt = { attempts++ }) { Box(Modifier.size(10.dp)) }
            }
        }
        waitForIdle()
        onRoot().performTouchInput { click(Offset(20f, 20f)) }
        waitForIdle()
        assertEquals(1, attempts)
        assertEquals(0, dismissed)
        dismissible = true
        waitForIdle()
        onRoot().performTouchInput { click(Offset(20f, 20f)) }
        waitForIdle()
        assertEquals(1, dismissed)
    }

    @Test fun programmaticHideReportsDismiss() = runComposeUiTest {
        val st = state()
        var dismissed = 0
        var go by mutableStateOf(false)
        setContent {
            HigTheme(darkTheme = false, accessibility = NoGlass) {
                HigSheet(st, { dismissed++ }) { Box(Modifier.size(10.dp)) }
                LaunchedEffect(go) { if (go) st.hide() }
            }
        }
        waitForIdle()
        go = true
        waitForIdle()
        assertEquals(1, dismissed)
    }

    @Test fun upDragExpandsSheetBeforeContentScrolls() = runComposeUiTest {
        val st = state()
        val scroll = androidx.compose.foundation.ScrollState(0)
        setContent {
            HigTheme(darkTheme = false, accessibility = NoGlass) {
                HigSheet(st, {}) { Column(Modifier.testTag("s").fillMaxSize().verticalScroll(scroll)) { Box(Modifier.height(3000.dp)) } }
            }
        }
        waitForIdle()
        onNodeWithTag("s").performTouchInput {
            down(center)
            moveBy(Offset(0f, -60f))
            moveBy(Offset(0f, -120f))
        }
        assertTrue(st.heightPx > medium + 100f, "시트가 먼저 커진다: ${st.heightPx}")
        assertEquals(0, scroll.value, "시트가 Large 가 되기 전에는 콘텐츠가 스크롤되지 않는다")
        onNodeWithTag("s").performTouchInput { up() }
        waitForIdle()
    }

    @Test fun downDragAtTopOfContentLowersSheetNotContent() = runComposeUiTest {
        val st = HigSheetState(SheetDetent.Large)
        val scroll = androidx.compose.foundation.ScrollState(0)
        setContent {
            HigTheme(darkTheme = false, accessibility = NoGlass) {
                HigSheet(st, {}) { Column(Modifier.testTag("s").fillMaxSize().verticalScroll(scroll)) { Box(Modifier.height(3000.dp)) } }
            }
        }
        waitForIdle()
        onNodeWithTag("s").performTouchInput {
            down(center)
            moveBy(Offset(0f, 60f))
            moveBy(Offset(0f, 120f))
        }
        assertTrue(st.heightPx < 768f - 100f, "맨 위에서 아래로 끌면 시트가 내려간다: ${st.heightPx}")
        assertEquals(0, scroll.value)
        onNodeWithTag("s").performTouchInput { up() }
        waitForIdle()
    }

    @Test fun contentScrollsFirstWhenSheetAtLargeAndScrolledDown() = runComposeUiTest {
        val st = HigSheetState(SheetDetent.Large)
        val scroll = androidx.compose.foundation.ScrollState(0)
        setContent {
            HigTheme(darkTheme = false, accessibility = NoGlass) {
                HigSheet(st, {}) { Column(Modifier.testTag("s").fillMaxSize().verticalScroll(scroll)) { Box(Modifier.height(3000.dp)) } }
            }
        }
        waitForIdle()
        onNodeWithTag("s").performTouchInput { down(center); moveBy(Offset(0f, -60f)); moveBy(Offset(0f, -200f)); up() }
        waitForIdle()
        assertTrue(scroll.value > 100, "Large 에서 위로 끌면 콘텐츠가 스크롤: ${scroll.value}")
        assertEquals(768f, st.heightPx, 1f)
        val before = scroll.value
        onNodeWithTag("s").performTouchInput { down(center); moveBy(Offset(0f, 60f)); moveBy(Offset(0f, 40f)) }
        assertTrue(scroll.value < before, "내용이 맨 위가 아니면 내용이 먼저 스크롤: $before -> ${scroll.value}")
        assertEquals(768f, st.heightPx, 1f)
        onNodeWithTag("s").performTouchInput { up() }
        waitForIdle()
    }

    @Test fun lowerSheetScrimSurvivesTopSheetRemoval() = runComposeUiTest {
        var top by mutableStateOf(true)
        val lower = state()
        val upper = state()
        setContent {
            HigTheme(darkTheme = false, accessibility = NoGlass) {
                HigSheet(lower, {}) { Box(Modifier.size(10.dp)) }
                if (top) HigSheet(upper, {}) { Box(Modifier.size(10.dp)) }
            }
        }
        waitForIdle()
        top = false
        waitForIdle()
        val px = onRoot().captureToImage().toPixelMap()[10, 10]
        assertTrue(px.red < 0.95f, "상단 시트가 빠져도 하단 시트의 스크림은 남아야 한다: ${px.red}")
    }
}
