package io.tedd.cmp.hig.glass.node

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import io.tedd.cmp.hig.glass.model.RecordingLayerScope
import io.tedd.cmp.hig.glass.model.Shadow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class FadeLayerTest {
    private val black = Color(red = 0f, green = 0f, blue = 0f)

    @Test
    fun 그림자_없으면_노드_경계_그대로() {
        assertEquals(Rect(0f, 0f, 100f, 50f), fadeLayerBounds(Size(100f, 50f), null, 3f))
    }

    @Test
    fun 그림자_알파_0이면_노드_경계_그대로() {
        val s = Shadow(24f, 0f, 4f, black, 0f)
        assertEquals(Rect(0f, 0f, 100f, 50f), fadeLayerBounds(Size(100f, 50f), s, 3f))
    }

    @Test
    fun 그림자_번짐은_반경_2배_더하기_오프셋만큼_사방으로_넓힘() {
        val s = Shadow(27f, 0f, 7f, black, 1f)
        val pad = 2f * 27f * 2f + 7f * 2f
        assertEquals(Rect(-pad, -pad, 100f + pad, 50f + pad), fadeLayerBounds(Size(100f, 50f), s, 2f))
    }

    @Test
    fun 오프셋은_가로세로_큰_쪽을_쓴다() {
        val s = Shadow(10f, -9f, 4f, black, 1f)
        val pad = 20f + 9f
        assertEquals(Rect(-pad, -pad, 10f + pad, 10f + pad), fadeLayerBounds(Size(10f, 10f), s, 1f))
    }

    @Test
    fun 알파를_뺀_블록은_알파만_1로_고정하고_나머지_값은_보존() {
        val inner: GraphicsLayerScope.() -> Unit = { alpha = 0.3f; scaleX = 0.5f; translationY = 7f }
        val scope = RecordingLayerScope()
        AlphaFreeLayerBlock(inner).invoke(scope)
        assertEquals(1f, scope.alpha)
        assertEquals(0.5f, scope.scaleX)
        assertEquals(7f, scope.translationY)
    }

    @Test
    fun 같은_블록을_감싼_두_인스턴스는_같다() {
        val inner: GraphicsLayerScope.() -> Unit = { alpha = 0.3f }
        val other: GraphicsLayerScope.() -> Unit = { alpha = 0.3f }
        assertEquals(AlphaFreeLayerBlock(inner), AlphaFreeLayerBlock(inner))
        assertNotEquals(AlphaFreeLayerBlock(inner), AlphaFreeLayerBlock(other))
    }
}
