package foundation

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.ScrollState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.tedd.cmp.hig.components.foundation.HigScrollReporter
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalScrollReporter
import io.tedd.cmp.hig.components.foundation.ReportScroll
import io.tedd.cmp.hig.components.foundation.higTouchTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class FoundationMiscTest {
    @Test
    fun touchTargetGrowsSmallContentTo44() = runComposeUiTest {
        setContent {
            HigTheme { Box(Modifier.testTag("t").higTouchTarget()) { Box(Modifier.size(20.dp)) } }
        }
        val b = onNodeWithTag("t").getUnclippedBoundsInRoot()
        assertEquals(44f, b.width.value, 0.5f)
        assertEquals(44f, b.height.value, 0.5f)
    }

    @Test
    fun touchTargetKeepsLargeContent() = runComposeUiTest {
        setContent { HigTheme { Box(Modifier.testTag("t").higTouchTarget()) { Box(Modifier.size(60.dp)) } } }
        assertEquals(60f, onNodeWithTag("t").getUnclippedBoundsInRoot().width.value, 0.5f)
    }

    @Test
    fun scrollReporterTracksFirstScrollerOnly() = runComposeUiTest {
        val reporter = HigScrollReporter()
        val first = ScrollState(0)
        val second = ScrollState(0)
        var showFirst by mutableStateOf(true)
        setContent {
            CompositionLocalProvider(LocalScrollReporter provides reporter) {
                if (showFirst) ReportScroll(first)
                ReportScroll(second)
            }
        }
        assertFalse(reporter.isScrolledPastTop)
        runOnIdle { kotlinx.coroutines.runBlocking { second.scrollTo(0) } }
        assertEquals(0, reporter.offsetPx)
        showFirst = false
        waitForIdle()
        assertFalse(reporter.isScrolledPastTop)
        assertEquals(0, reporter.offsetPx)
    }
}
