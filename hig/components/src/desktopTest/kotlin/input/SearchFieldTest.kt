package input

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.input.HigSearchField
import io.tedd.cmp.hig.components.input.HigSearchFieldStyle
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import io.tedd.cmp.hig.tokens.a11y.HigContentSize
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class SearchFieldTest {
    @Test fun clearButtonAppearsWithTextAndEmptiesQuery() = runComposeUiTest {
        val s = TextFieldState("hello")
        setContent { HigTheme(darkTheme = false, accessibility = HigAccessibility()) { HigSearchField(s, Modifier.width(360.dp)) } }
        onNodeWithContentDescription("Clear text").assertIsDisplayed().performClick()
        waitForIdle()
        assertEquals("", s.text.toString())
        assertTrue(onAllNodesWithContentDescription("Clear text").fetchSemanticsNodes().isEmpty())
    }

    @Test fun noClearButtonWhenEmpty() = runComposeUiTest {
        val s = TextFieldState()
        setContent { HigTheme(darkTheme = false, accessibility = HigAccessibility()) { HigSearchField(s, Modifier.width(360.dp)) } }
        assertTrue(onAllNodesWithContentDescription("Clear text").fetchSemanticsNodes().isEmpty())
    }

    @Test fun cancelAppearsOnlyWhileActiveAndClearsAndDeactivates() = runComposeUiTest {
        val s = TextFieldState("query")
        var active by mutableStateOf(false)
        setContent { HigTheme(darkTheme = false, accessibility = HigAccessibility(reduceMotion = true)) { HigSearchField(s, Modifier.width(360.dp), active = active, onActiveChange = { active = it }) } }
        assertTrue(onAllNodesWithContentDescription("Cancel").fetchSemanticsNodes().isEmpty())
        active = true
        waitForIdle()
        onNodeWithContentDescription("Cancel").assertIsDisplayed()
        assertEquals(Role.Button, onNodeWithContentDescription("Cancel").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Role))
        onNodeWithContentDescription("Cancel").performClick()
        waitForIdle()
        assertEquals("", s.text.toString())
        assertEquals(false, active)
        assertTrue(onAllNodesWithContentDescription("Cancel").fetchSemanticsNodes().isEmpty())
    }

    @Test fun glassFieldIs44HighAndFillIs36() = runComposeUiTest {
        setContent {
            HigTheme(darkTheme = false, accessibility = HigAccessibility()) {
                Column {
                    HigSearchField(TextFieldState("a"), Modifier.width(360.dp).testTag("g"))
                    HigSearchField(TextFieldState("a"), Modifier.width(360.dp).testTag("f"), style = HigSearchFieldStyle.Fill)
                }
            }
        }
        assertEquals(44f, onNodeWithTag("g").getUnclippedBoundsInRoot().height.value, 0.5f)
        assertEquals(36f, onNodeWithTag("f").getUnclippedBoundsInRoot().height.value, 0.5f)
    }


    // 스냅샷

    private val size = DpSize(402.dp, 360.dp)

    @Composable
    private fun Scene(reduce: Boolean) {
        val c = HigTheme.colors
        Column(Modifier.fillMaxSize().background(c.systemBackground).padding(8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            HigSearchField(remember { TextFieldState() })
            HigSearchField(remember { TextFieldState("Hello") })
            HigSearchField(remember { TextFieldState("Hello") }, active = true)
            HigSearchField(remember { TextFieldState() }, style = HigSearchFieldStyle.Fill)
            HigSearchField(remember { TextFieldState("Hello") }, active = true, style = HigSearchFieldStyle.Fill)
        }
    }

    private fun render(id: String, dark: Boolean = false, acc: HigAccessibility = HigAccessibility(), dir: LayoutDirection? = null) =
        snapshot("search-$id", size, warmupFrames = 30) {
            HigTheme(darkTheme = dark, accessibility = acc.copy(reduceMotion = true), fontFamily = SnapshotInter, layoutDirection = dir) { Scene(true) }
        }

    @Test fun light() = render("light")
    @Test fun dark() = render("dark", dark = true)
    @Test fun lightHighContrast() = render("light-ic", acc = HigAccessibility(increaseContrast = true))
    @Test fun ax5() = render("ax5", acc = HigAccessibility(contentSize = HigContentSize.AX5))
    @Test fun rtl() = render("rtl", dir = LayoutDirection.Rtl)
    @Test fun reduceTransparency() = render("rt", acc = HigAccessibility(reduceTransparency = true))

    /** tools/ios-probe/scenes/searchfield.json 의 bar/barText/barCancel 캡슐 위치(바 56pt 안 y+6, x 8)와 같은 402x874 장면. */
    @Test fun scene() = snapshot("scene-searchfield", DpSize(402.dp, 874.dp), warmupFrames = 30) {
        HigTheme(darkTheme = false, accessibility = HigAccessibility(reduceMotion = true), fontFamily = SnapshotInter) {
            Box(Modifier.fillMaxSize().background(HigTheme.colors.systemBackground)) {
                HigSearchField(remember { TextFieldState() }, Modifier.offset(8.dp, 206.dp).width(386.dp))
                HigSearchField(remember { TextFieldState("Hello") }, Modifier.offset(8.dp, 286.dp).width(386.dp))
                HigSearchField(remember { TextFieldState("Hello") }, Modifier.offset(8.dp, 366.dp).width(386.dp), active = true)
            }
        }
    }
}
