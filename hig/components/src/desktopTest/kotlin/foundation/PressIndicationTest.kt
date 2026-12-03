package foundation

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.down
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.up
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigPressIndication
import io.tedd.cmp.hig.components.foundation.HigTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class PressIndicationTest {
    @Test
    fun themeProvidesHigPressIndication() = runComposeUiTest {
        var seen: Any? = null
        setContent { HigTheme { seen = LocalIndication.current } }
        assertTrue(seen === HigPressIndication, "LocalIndication=$seen")
    }

    @Test
    fun pressHighlightStaysInsideRoundedShape() = runComposeUiTest {
        var pressedOnce by mutableStateOf(false)
        setContent {
            HigTheme(darkTheme = false) {
                Box(Modifier.testTag("outer").size(120.dp).background(Color.Red), contentAlignment = androidx.compose.ui.Alignment.Center) {
                    Box(
                        Modifier.testTag("card").size(100.dp).clip(RoundedCornerShape(40.dp)).background(Color.White)
                            .clickable { pressedOnce = true },
                    )
                }
            }
        }
        fun px(x: Int, y: Int, img: androidx.compose.ui.graphics.ImageBitmap) = IntArray(1).also { img.readPixels(it, x, y, 1, 1) }[0]
        val before = onNodeWithTag("outer").captureToImage()
        val w = before.width
        val cardCorner = (w / 2 - (50 * density.density).toInt() + 2)
        val cornerBefore = px(cardCorner, cardCorner, before)
        val centerBefore = px(w / 2, w / 2, before)
        onNodeWithTag("card").performTouchInput { down(center) }
        waitForIdle()
        val during = onNodeWithTag("outer").captureToImage()
        assertEquals(cornerBefore, px(cardCorner, cardCorner, during), message = "모서리 바깥 픽셀이 눌림 중 변함")
        assertNotEquals(centerBefore, px(w / 2, w / 2, during), message = "눌림 표시 없음")
        onNodeWithTag("card").performTouchInput { up() }
    }
}
