package io.tedd.cmp.hig.glass.shape

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.testing.FakeCanvas
import io.tedd.cmp.hig.glass.testing.FakePaint
import io.tedd.cmp.hig.glass.testing.FakeRasterizer
import io.tedd.cmp.hig.glass.testing.ManualDispatcher
import io.tedd.cmp.hig.glass.testing.drainAll
import io.tedd.cmp.hig.glass.testing.withFakeScope
import kotlinx.coroutines.CoroutineScope
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class CornerMaskCacheTest {
    private val main = ManualDispatcher()
    private val worker = ManualDispatcher()
    private val rasterizer = FakeRasterizer(worker)
    private val canvas = FakeCanvas()
    private val cache = CornerMaskCache(rasterizer, CoroutineScope(main), worker, ::FakePaint)
    private var bodyCalls = 0

    private fun frame(w: Float, h: Float, radii: CornerRadii) {
        canvas.reset()
        bodyCalls = 0
        withFakeScope(Size(w, h), canvas) { cache.drawMasked(this, Size(w, h), radii) { bodyCalls++ } }
    }

    private fun warm(w: Float, h: Float, radii: CornerRadii) {
        frame(w, h, radii)
        drainAll(main, worker)
    }

    private fun uniform(r: Float) = CornerRadii(r, r, r, r)

    @Test
    fun zeroRadii_skipsMaskEntirely() {
        frame(300f, 200f, uniform(0f))
        assertEquals(0, canvas.saveLayerBounds.size)
        assertEquals(0, canvas.imageDraws.size)
        assertEquals(1, bodyCalls)
        assertEquals(0, rasterizer.calls)
        assertEquals(0, worker.pending)
    }

    @Test
    fun circle_usesOneLayerWithFourQuadrantMasks() {
        warm(100f, 100f, uniform(50f))
        frame(100f, 100f, uniform(50f))
        assertEquals(1, canvas.saveLayerBounds.size)
        assertEquals(4, canvas.imageDraws.size)
        assertEquals(1, rasterizer.calls)
        assertEquals(50, rasterizer.sizes[0].width)
        assertEquals(50, rasterizer.sizes[0].height)
    }

    @Test
    fun steadyFrames_fourSaveLayersFourDstInZeroRasterZeroClipPath_over120FramesWithResize() {
        val radii = CornerRadii(144f, 144f, 186f, 186f)
        warm(1080f, 1500f, radii)
        val callsAfterWarm = rasterizer.calls
        frame(1080f, 1500f, radii)
        val baseline = canvas.saveLayerBounds.map { it.width to it.height }
        for (i in 0 until 120) {
            frame(1080f, 1500f - i * 4f, radii)
            assertEquals(4, canvas.saveLayerBounds.size, "frame $i")
            assertEquals(4, canvas.imageDraws.size)
            assertTrue(canvas.imageDraws.all { it.blendMode == BlendMode.DstIn })
            assertEquals(0, canvas.clipPathCount)
            assertEquals(baseline, canvas.saveLayerBounds.map { it.width to it.height }, "layer size must not depend on height")
            assertEquals(0, worker.pending)
            assertEquals(0, canvas.depth)
        }
        assertEquals(callsAfterWarm, rasterizer.calls)
    }

    @Test
    fun capsuleOddHeight_oneFullLayer_maskRegionsSplitAtFloorWithoutOverlapOrGap() {
        val w = 40f
        val h = 11f
        warm(w, h, uniform(5.5f))
        frame(w, h, uniform(5.5f))
        val layers = canvas.saveLayerBounds
        assertEquals(1, layers.size)
        assertTrue(layers[0].left == 0f && layers[0].top == 0f && layers[0].right == w && layers[0].bottom == h)
        val covered = Array(h.toInt()) { IntArray(w.toInt()) }
        for (r in canvas.clipRects) {
            for (y in ceil(r.top).toInt() until floor(r.bottom).toInt()) {
                for (x in ceil(r.left).toInt() until floor(r.right).toInt()) covered[y][x]++
            }
        }
        for (y in 0 until h.toInt()) for (x in 0 until w.toInt()) assertTrue(covered[y][x] <= 1, "cell $x,$y")
        assertTrue(covered[0][0] == 1 && covered[h.toInt() - 1][w.toInt() - 1] == 1)
    }

    @Test
    fun smallGlassWithGap_mergesCornersIntoOneLayerAndLargeGlassKeepsOnePerCorner() {
        warm(200f, 120f, uniform(20f))
        frame(200f, 120f, uniform(20f))
        assertEquals(1, canvas.saveLayerBounds.size)
        assertEquals(4, canvas.imageDraws.size)
        assertTrue(canvas.imageDraws.all { it.blendMode == BlendMode.DstIn })
        assertEquals(0, canvas.depth)
        warm(1080f, 1500f, uniform(144f))
        frame(1080f, 1500f, uniform(144f))
        assertEquals(4, canvas.saveLayerBounds.size)
        assertEquals(0, canvas.depth)
    }

    @Test
    fun asymmetricRadii_regionsTileTheGlassExactlyOnce() {
        val w = 360f
        val h = 500f
        warm(w, h, CornerRadii(48f, 48f, 62f, 62f))
        frame(w, h, CornerRadii(48f, 48f, 62f, 62f))
        val covered = Array(h.toInt()) { IntArray(w.toInt()) }
        for (r in canvas.clipRects) {
            for (y in ceil(r.top).toInt() until floor(r.bottom).toInt()) {
                for (x in ceil(r.left).toInt() until floor(r.right).toInt()) covered[y][x]++
            }
        }
        for (y in 0 until h.toInt()) for (x in 0 until w.toInt()) assertEquals(1, covered[y][x], "cell $x,$y")
        assertTrue(canvas.clipRects.size - 4 <= 7)
    }

    @Test
    fun sheetShapeSweep_generationBoundedByKeysAndMemory() {
        for (i in 0..119) {
            val f = i / 119f
            val top = 144f - 30f * f
            val bottom = 144f + 42f * f
            frame(1080f, 1500f, CornerRadii(top, top, bottom, bottom))
            drainAll(main, worker)
        }
        assertTrue(rasterizer.calls == 37, "keys=${rasterizer.calls}")
        val bytes = rasterizer.sizes.sumOf { it.width * it.height }
        assertTrue(bytes <= 4_000_000, "bytes=$bytes")
        assertEquals(0, rasterizer.offWorkerCalls)
    }

    @Test
    fun missingKey_drawsWithNearestExistingKeyUntilReady() {
        warm(1080f, 1500f, uniform(144f))
        frame(1080f, 1500f, uniform(144f))
        val ready = canvas.imageDraws[0].image
        frame(1080f, 1500f, uniform(150f))
        assertEquals(4, canvas.imageDraws.size)
        assertSame(ready, canvas.imageDraws[0].image)
        assertEquals(1, worker.pending + main.pending)
        drainAll(main, worker)
        frame(1080f, 1500f, uniform(150f))
        assertNotEquals(ready, canvas.imageDraws[0].image)
        assertEquals(2, rasterizer.calls)
    }

    @Test
    fun missingKeyWithoutAnyMask_skipsCornerRegionsAndStillDrawsCross() {
        frame(300f, 200f, uniform(24f))
        assertEquals(0, canvas.saveLayerBounds.size)
        assertEquals(0, canvas.imageDraws.size)
        assertTrue(bodyCalls >= 1)
        assertEquals(0, rasterizer.calls)
    }

    @Test
    fun prewarm_createsKeysOnWorkerOnly() {
        cache.prewarm(listOf(uniform(144f), CornerRadii(144f, 144f, 186f, 186f)), Size(1080f, 1500f))
        assertEquals(0, rasterizer.calls)
        drainAll(main, worker)
        assertEquals(2, rasterizer.calls)
        assertEquals(0, rasterizer.offWorkerCalls)
        frame(1080f, 1500f, CornerRadii(144f, 144f, 186f, 186f))
        assertEquals(4, canvas.saveLayerBounds.size)
        assertEquals(0, worker.pending)
        assertEquals(2, rasterizer.calls)
    }

    @Test
    fun duplicateRequests_coalesceToOneRaster() {
        for (i in 0 until 10) frame(1080f, 1500f, uniform(144f))
        drainAll(main, worker)
        assertEquals(1, rasterizer.calls)
    }

    @Test
    fun invalidSizes_drawNothing() {
        frame(0f, 100f, uniform(10f))
        frame(-4f, 100f, uniform(10f))
        frame(Float.NaN, 100f, uniform(10f))
        assertEquals(0, canvas.saveLayerBounds.size)
        assertEquals(0, bodyCalls)
        assertEquals(0, rasterizer.calls)
    }

    @Test
    fun 래스터_예외는_삼키고_실패로_세며_대기_키를_비워_재시도된다() {
        val counters = io.tedd.cmp.hig.glass.debug.RecordingGlassCounters()
        val saved = io.tedd.cmp.hig.glass.debug.GlassDebug.counters
        io.tedd.cmp.hig.glass.debug.GlassDebug.counters = counters
        try {
            rasterizer.failures = 1
            warm(100f, 100f, uniform(50f))
            assertEquals(1, counters.snapshotBuckets().getValue("default").tileFailures)
            assertEquals(0, counters.snapshotBuckets().getValue("default").maskTiles)
            warm(100f, 100f, uniform(50f))
            assertEquals(1, counters.snapshotBuckets().getValue("default").maskTiles)
            assertEquals(2, rasterizer.calls)
        } finally {
            io.tedd.cmp.hig.glass.debug.GlassDebug.counters = saved
        }
    }
}
