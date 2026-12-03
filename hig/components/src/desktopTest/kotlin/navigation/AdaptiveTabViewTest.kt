package navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.adaptive.HigAdaptiveTabView
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class AdaptiveTabViewTest {
    private val reduced = HigAccessibility(reduceMotion = true)

    @Test fun compactShowsTabBarAndContentForSelectedKey() = runComposeUiTest {
        setContent {
            HigTheme(accessibility = reduced) {
                Box(Modifier.size(402.dp, 874.dp)) {
                    HigAdaptiveTabView("explore", {}, windowInsets = WindowInsets(0), tabs = {
                        tab("home", "Home", HigIcons.Home)
                        tab("explore", "Explore", HigIcons.Search)
                    }) { HigText("page:$it") }
                }
            }
        }
        onNodeWithText("page:explore").assertExists()
        onNodeWithText("Home").assertExists()
    }

    @Test fun compactTapReportsTabKey() = runComposeUiTest {
        var picked: Any? = null
        setContent {
            HigTheme(accessibility = reduced) {
                Box(Modifier.size(402.dp, 874.dp)) {
                    HigAdaptiveTabView("home", { picked = it }, windowInsets = WindowInsets(0), tabs = {
                        tab("home", "Home", HigIcons.Home)
                        tab("explore", "Explore", HigIcons.Search)
                    }) { HigText("page:$it") }
                }
            }
        }
        onNodeWithText("Explore").performClick()
        assertEquals("explore", picked)
    }

    @Test fun regularShowsSidebarRowsAndDetail() = runComposeUiTest {
        var picked: Any? = null
        setContent {
            HigTheme(accessibility = reduced) {
                Box(Modifier.size(820.dp, 1180.dp)) {
                    HigAdaptiveTabView("home", { picked = it }, windowInsets = WindowInsets(0), tabs = {
                        tab("home", "Home", HigIcons.Home)
                        tab("explore", "Explore", HigIcons.Search, badge = "3")
                    }) { HigText("page:$it") }
                }
            }
        }
        onNodeWithText("page:home").assertExists()
        assertEquals(1, onAllNodes(hasText("Explore")).fetchSemanticsNodes().size)
        onNodeWithText("Explore").performClick()
        assertEquals("explore", picked)
    }
}
