package status

import androidx.compose.foundation.layout.size
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.status.HigActivityIndicator
import io.tedd.cmp.hig.components.status.HigActivitySize
import io.tedd.cmp.hig.components.status.HigBadge
import io.tedd.cmp.hig.components.status.HigBadgeSize
import io.tedd.cmp.hig.components.status.HigContentUnavailable
import io.tedd.cmp.hig.components.status.HigProgressBar
import io.tedd.cmp.hig.components.status.HigProgressCircle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class StatusSemanticsTest {
    @Test
    fun determinateBarExposesRange() = runComposeUiTest {
        setContent { HigTheme { HigProgressBar(0.4f, Modifier.testTag("p")) } }
        val info = onNodeWithTag("p").fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]
        assertEquals(0.4f, info.current, 1e-4f)
        assertEquals(0f..1f, info.range)
    }

    @Test
    fun indeterminateBarAndSpinnerExposeIndeterminate() = runComposeUiTest {
        setContent {
            HigTheme {
                HigProgressBar(null, Modifier.testTag("p"))
                HigActivityIndicator(Modifier.testTag("a"))
            }
        }
        for (tag in listOf("p", "a")) {
            val info = onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]
            assertEquals(ProgressBarRangeInfo.Indeterminate, info)
        }
    }

    @Test
    fun progressClampsOutOfRange() = runComposeUiTest {
        setContent { HigTheme { HigProgressCircle(3f, Modifier.testTag("c")) } }
        assertEquals(1f, onNodeWithTag("c").fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current)
    }

    @Test
    fun barAndSpinnerNativeGeometry() = runComposeUiTest {
        setContent {
            HigTheme {
                HigProgressBar(0.5f, Modifier.testTag("bar").size(width = 200.dp, height = 4.dp))
                HigActivityIndicator(Modifier.testTag("r"))
                HigActivityIndicator(Modifier.testTag("l"), HigActivitySize.Large)
            }
        }
        assertEquals(4f, onNodeWithTag("bar").getUnclippedBoundsInRoot().height.value, 0.5f)
        assertEquals(20f, onNodeWithTag("r").getUnclippedBoundsInRoot().width.value, 0.5f)
        assertEquals(37f, onNodeWithTag("l").getUnclippedBoundsInRoot().width.value, 0.5f)
    }

    @Test
    fun badgeGeometry() = runComposeUiTest {
        setContent {
            HigTheme {
                HigBadge("1", Modifier.testTag("one"))
                HigBadge("99+", Modifier.testTag("many"))
                HigBadge(0, Modifier.testTag("zero"))
                HigBadge("N", Modifier.testTag("reg"), size = HigBadgeSize.Regular)
            }
        }
        val one = onNodeWithTag("one").getUnclippedBoundsInRoot()
        assertEquals(one.height.value, one.width.value, 0.5f)
        assertEquals(18.3f, one.height.value, 0.5f)
        assertTrue(onNodeWithTag("many").getUnclippedBoundsInRoot().width.value > one.width.value)
        assertEquals(0, onAllNodesWithTag("zero").fetchSemanticsNodes().size)
        assertEquals(24f, onNodeWithTag("reg").getUnclippedBoundsInRoot().height.value, 0.5f)
    }

    @Test
    fun contentUnavailableTitleIsHeading() = runComposeUiTest {
        setContent { HigTheme { HigContentUnavailable("Empty", Modifier.testTag("c"), description = "d") } }
        onNodeWithTag("c").assertExists()
        val titleNode = onNodeWithTag("c").fetchSemanticsNode().children.first { SemanticsProperties.Heading in it.config }
        assertTrue(SemanticsProperties.Heading in titleNode.config)
    }

    @Test
    fun spinnerAndIndeterminateBarRedrawEveryFrame() = runComposeUiTest {
        var spinner = 0
        var bar = 0
        mainClock.autoAdvance = false
        setContent {
            HigTheme {
                HigActivityIndicator(Modifier.drawBehind { spinner++ })
                HigProgressBar(null, Modifier.drawBehind { bar++ })
            }
        }
        mainClock.advanceTimeByFrame()
        val s0 = spinner
        val b0 = bar
        mainClock.advanceTimeBy(400)
        assertTrue(spinner > s0, "스피너는 그리기 단계에서 프레임마다 다시 그려져야 한다")
        assertTrue(bar > b0, "미정 막대는 그리기 단계에서 프레임마다 다시 그려져야 한다")
    }
}
