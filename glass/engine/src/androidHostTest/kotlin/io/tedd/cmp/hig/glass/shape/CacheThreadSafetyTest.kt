package io.tedd.cmp.hig.glass.shape

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.testing.FakeCanvas
import io.tedd.cmp.hig.glass.testing.FakeImageBitmap
import io.tedd.cmp.hig.glass.testing.FakePaint
import io.tedd.cmp.hig.glass.testing.withFakeScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 메인 스코프가 Unconfined 라 워커 스레드에서 재개되는 환경에서도 캐시 맵 갱신이 그리기 스레드 안에서만 일어남을 검증.
 */
class CacheThreadSafetyTest {
    private object InstantRasterizer : TileRasterizer {
        override fun alpha8(w: Int, h: Int, draw: Canvas.() -> Unit): ImageBitmap = FakeImageBitmap(w, h)
    }

    @Test
    fun cornerMaskCache_drawWhileWorkersPublish_noConcurrentModification() {
        val pool = Executors.newFixedThreadPool(4)
        try {
            val cache = CornerMaskCache(InstantRasterizer, CoroutineScope(Dispatchers.Unconfined), pool.asCoroutineDispatcher(), ::FakePaint)
            val canvas = FakeCanvas()
            var frames = 0
            val deadline = System.nanoTime() + 3_000_000_000L
            while (System.nanoTime() < deadline) {
                val r = 2f + (frames % 400) * 2f
                val w = 900f + (frames / 400) * 7f
                canvas.reset()
                withFakeScope(Size(w, 900f), canvas) { cache.drawMasked(this, Size(w, 900f), CornerRadii(r, r, r, r)) { } }
                frames++
            }
            assertTrue(frames > 0)
            assertEquals(0, canvas.depth)
        } finally {
            pool.shutdown()
        }
    }
}
