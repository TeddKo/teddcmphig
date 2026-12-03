package foundation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.selection.HigSegmentedControl
import io.tedd.cmp.hig.components.selection.HigSlider
import io.tedd.cmp.hig.components.selection.HigToggle
import kotlin.test.Test
import kotlin.test.assertEquals
import org.jetbrains.skia.Bitmap

/**
 * 컨트롤이 시스템 배경과 다른 면(카드) 위에 있어도 컨트롤 bounds 바깥(bleed 영역)에 불투명 사각형이 비치지 않는다.
 * 테마 기본 [io.tedd.cmp.hig.components.foundation.LocalHigBackground] 는 systemBackground 라 카드 색과 다르다.
 */
class ControlSurfaceRegressionTest {
    private fun assertNoRectBehind(control: @Composable (Modifier) -> Unit) {
        val density = 2f
        var bounds = Rect.Zero
        var card = 0
        val scene = ImageComposeScene(240, 160, Density(density)) {
            HigTheme(darkTheme = false) {
                card = HigTheme.colors.secondarySystemBackground.toArgb()
                Box(Modifier.fillMaxSize().background(HigTheme.colors.secondarySystemBackground), contentAlignment = Alignment.Center) {
                    control(Modifier.onGloballyPositioned { bounds = it.boundsInRoot() })
                }
            }
        }
        val bmp = Bitmap()
        try {
            repeat(3) { scene.render() }
            bmp.allocPixels(scene.render().imageInfo)
            scene.render().readPixels(bmp)
        } finally { scene.close(); snapshot.resetGlassZeroLag() }
        val pad = (10 * density).toInt()
        var bad = 0
        for (y in 0 until bmp.height) for (x in 0 until bmp.width) {
            val inRing = x >= bounds.left - pad && x < bounds.right + pad && y >= bounds.top - pad && y < bounds.bottom + pad &&
                !(x >= bounds.left && x < bounds.right && y >= bounds.top && y < bounds.bottom)
            if (inRing && bmp.getColor(x, y) != card) bad++
        }
        assertEquals(0, bad, "bounds 바깥 링에 카드 색이 아닌 픽셀 $bad 개(불투명 소스가 화면에 그려짐)")
    }

    @Test fun toggle() = assertNoRectBehind { HigToggle(true, {}, it) }
    @Test fun slider() = assertNoRectBehind { HigSlider(0.4f, {}, it.width(160.dp)) }
    @Test fun segmented() = assertNoRectBehind { HigSegmentedControl(0, {}, it.width(180.dp)) { segment("One"); segment("Two"); segment("Three") } }
}
