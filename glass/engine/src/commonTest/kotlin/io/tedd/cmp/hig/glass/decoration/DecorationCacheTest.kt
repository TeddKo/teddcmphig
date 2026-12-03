package io.tedd.cmp.hig.glass.decoration

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.testing.FakeCanvas
import io.tedd.cmp.hig.glass.testing.FakePaint
import io.tedd.cmp.hig.glass.testing.FakeRasterizer
import io.tedd.cmp.hig.glass.testing.ManualDispatcher
import io.tedd.cmp.hig.glass.testing.drainAll
import io.tedd.cmp.hig.glass.testing.withFakeScope
import kotlinx.coroutines.CoroutineScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class DecorationCacheTest {
    private val main = ManualDispatcher()
    private val worker = ManualDispatcher()
    private val rasterizer = FakeRasterizer(worker)
    private val canvas = FakeCanvas()
    private val cache = DecorationCache(rasterizer, CoroutineScope(main), worker, ::FakePaint)
    private val black = Color(0f, 0f, 0f, 0.1f).toArgb()

    private fun shadowKey(w: Float, h: Float, radii: CornerRadii) =
        decorationKey(DecorationKind.OuterShadow, w, h, radii, radius = 72f, softness = 0f, offsetX = 0f, offsetY = 12f, argb = black)

    private fun draw(w: Float, h: Float, key: DecorationKey, alpha: Float = 1f) {
        canvas.reset()
        withFakeScope(Size(w, h), canvas) { cache.draw(this, Size(w, h), key, alpha) }
    }

    @Test
    fun key_radiusQuantizedTo4px_tTo16th() {
        val a = shadowKey(1080f, 1500f, CornerRadii(144f, 144f, 144f, 144f))
        val b = shadowKey(1080f, 1500f, CornerRadii(145.9f, 144f, 144f, 144f))
        val c = shadowKey(1080f, 1500f, CornerRadii(148f, 144f, 144f, 144f))
        assertEquals(a, b)
        assertNotEquals(a, c)
        val small = shadowKey(300f, 200f, CornerRadii(48f, 48f, 48f, 48f))
        assertEquals(16, small.tl.tW)
        val tight = shadowKey(100f, 100f, CornerRadii(40f, 40f, 40f, 40f))
        assertEquals(4, tight.tl.tW)
    }

    @Test
    fun nineSlice_eightPiecesTileWithoutOverlapOrGap() {
        val pieces = nineSliceRects(Size(1000f, 800f), Size(300f, 300f), 100f)
        assertEquals(8, pieces.size)
        val dstArea = pieces.sumOf { (it.second.width * it.second.height).toDouble() }
        assertEquals(1000.0 * 800.0 - 800.0 * 600.0, dstArea, 1e-3)
        for (i in pieces.indices) for (j in i + 1 until pieces.size) {
            assertTrue(!overlaps(pieces[i].second, pieces[j].second), "dst $i/$j")
            assertTrue(!overlaps(pieces[i].first, pieces[j].first), "src $i/$j")
        }
        val corner = pieces.first { it.second.left == 0f && it.second.top == 0f }
        assertEquals(Rect(0f, 0f, 100f, 100f), corner.first)
        val top = pieces.first { it.second.top == 0f && it.second.left == 100f }
        assertEquals(Rect(100f, 0f, 200f, 100f), top.first)
        assertEquals(Rect(100f, 0f, 900f, 100f), top.second)
    }

    private fun overlaps(a: Rect, b: Rect) = a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom

    @Test
    fun nineSlice_degenerateSizesDrawNothing() {
        assertTrue(nineSliceRects(Size(0f, 100f), Size(300f, 300f), 100f).isEmpty())
        assertTrue(nineSliceRects(Size(-3f, 100f), Size(300f, 300f), 100f).isEmpty())
        assertTrue(nineSliceRects(Size(Float.NaN, 100f), Size(300f, 300f), 100f).isEmpty())
    }

    @Test
    fun nineSlice_smallDestinationShrinksInsetEvenly() {
        val pieces = nineSliceRects(Size(150f, 150f), Size(300f, 300f), 100f)
        val dstArea = pieces.sumOf { (it.second.width * it.second.height).toDouble() }
        assertTrue(dstArea <= 150.0 * 150.0 + 1e-3)
        for (i in pieces.indices) for (j in i + 1 until pieces.size) assertTrue(!overlaps(pieces[i].second, pieces[j].second))
    }

    @Test
    fun sizeAndHeightChanges_generateNothingWhenKeyStable() {
        val radii = CornerRadii(144f, 144f, 186f, 186f)
        draw(1080f, 1500f, shadowKey(1080f, 1500f, radii))
        drainAll(main, worker)
        val callsAfterWarm = rasterizer.calls
        assertEquals(1, callsAfterWarm)
        for (i in 0 until 120) {
            val w = 1080f - i
            val h = 1500f - i * 4f
            draw(w, h, shadowKey(w, h, radii))
            assertEquals(8, canvas.imageDraws.size, "frame $i")
            assertEquals(0, worker.pending)
        }
        assertEquals(callsAfterWarm, rasterizer.calls)
    }

    @Test
    fun piChange_onlyChangesAlpha() {
        val key = shadowKey(1080f, 1500f, CornerRadii(144f, 144f, 144f, 144f))
        draw(1080f, 1500f, key)
        drainAll(main, worker)
        draw(1080f, 1500f, key, alpha = 0.25f)
        val first = canvas.imageDraws.map { it.color.alpha }.toSet()
        draw(1080f, 1500f, key, alpha = 0.75f)
        val second = canvas.imageDraws.map { it.color.alpha }.toSet()
        val base = Color(black).alpha
        assertEquals(1, first.size)
        assertEquals(1, second.size)
        assertEquals(base * 0.25f, first.single(), 0.003f)
        assertEquals(base * 0.75f, second.single(), 0.003f)
        assertEquals(1, rasterizer.calls)
    }

    @Test
    fun sheetSweep_keysAt4pxStayWithinMemoryBudget() {
        for (i in 0..119) {
            val f = i / 119f
            val top = 144f - 30f * f
            val bottom = 144f + 42f * f
            val key = shadowKey(1080f, 1500f, CornerRadii(top, top, bottom, bottom))
            draw(1080f, 1500f, key)
            drainAll(main, worker)
        }
        assertTrue(rasterizer.calls in 15..20, "keys=${rasterizer.calls}")
        val bytes = rasterizer.sizes.sumOf { it.width * it.height }
        assertTrue(bytes <= 5_000_000, "bytes=$bytes")
        assertEquals(0, rasterizer.offWorkerCalls)
    }

    @Test
    fun missingKey_usesNearestExistingTileUntilReady() {
        val a = shadowKey(1080f, 1500f, CornerRadii(144f, 144f, 144f, 144f))
        val b = shadowKey(1080f, 1500f, CornerRadii(152f, 152f, 152f, 152f))
        draw(1080f, 1500f, a)
        drainAll(main, worker)
        draw(1080f, 1500f, a)
        val ready = canvas.imageDraws[0].image
        draw(1080f, 1500f, b)
        assertEquals(8, canvas.imageDraws.size)
        assertTrue(canvas.imageDraws.all { it.image === ready })
        drainAll(main, worker)
        draw(1080f, 1500f, b)
        assertTrue(canvas.imageDraws.all { it.image !== ready })
        assertEquals(2, rasterizer.calls)
    }

    @Test
    fun missingKeyWithOtherBlurAndOffset_usesNearestTileInsteadOfBlank() {
        val radii = CornerRadii(144f, 144f, 144f, 144f)
        val a = decorationKey(DecorationKind.InnerShadow, 1080f, 1500f, radii, radius = 32f, softness = 0f, offsetX = 0f, offsetY = 24f, argb = black)
        val b = decorationKey(DecorationKind.InnerShadow, 1080f, 1500f, radii, radius = 30f, softness = 0f, offsetX = 0f, offsetY = 23f, argb = black)
        draw(1080f, 1500f, a)
        drainAll(main, worker)
        draw(1080f, 1500f, a)
        val ready = canvas.imageDraws[0].image
        draw(1080f, 1500f, b)
        assertEquals(8, canvas.imageDraws.size)
        assertTrue(canvas.imageDraws.all { it.image === ready })
    }

    @Test
    fun missingKeyFarFromEveryTile_staysBlankInsteadOfBorrowingAFarTile() {
        val radii = CornerRadii(144f, 144f, 144f, 144f)
        val near = decorationKey(DecorationKind.OuterShadow, 1080f, 1500f, radii, radius = 72f, softness = 0f, offsetX = 0f, offsetY = 12f, argb = black)
        val farBlur = decorationKey(DecorationKind.OuterShadow, 1080f, 1500f, radii, radius = 8f, softness = 0f, offsetX = 0f, offsetY = 12f, argb = black)
        val flipped = decorationKey(DecorationKind.OuterShadow, 1080f, 1500f, radii, radius = 72f, softness = 0f, offsetX = 0f, offsetY = -12f, argb = black)
        assertTrue(decorationParamsClose(near, near.copy(radius = near.radius + 16)))
        assertTrue(!decorationParamsClose(near, near.copy(radius = near.radius + 17)))
        assertTrue(!decorationParamsClose(near, farBlur))
        assertTrue(!decorationParamsClose(near, flipped))
        draw(1080f, 1500f, near)
        drainAll(main, worker)
        draw(1080f, 1500f, farBlur)
        assertEquals(0, canvas.imageDraws.size)
    }

    @Test
    fun noTileAtAll_drawsNothingAndRequestsOnce() {
        val key = shadowKey(1080f, 1500f, CornerRadii(144f, 144f, 144f, 144f))
        draw(1080f, 1500f, key)
        draw(1080f, 1500f, key)
        assertEquals(0, canvas.imageDraws.size)
        drainAll(main, worker)
        assertEquals(1, rasterizer.calls)
    }

    @Test
    fun degenerateSize_drawsNothingAndRequestsNothing() {
        val key = shadowKey(1080f, 1500f, CornerRadii(144f, 144f, 144f, 144f))
        draw(0f, 100f, key)
        draw(-1f, 100f, key)
        draw(Float.NaN, 100f, key)
        assertEquals(0, canvas.imageDraws.size)
        assertEquals(0, worker.pending + main.pending)
        assertEquals(0, rasterizer.calls)
    }

    @Test
    fun tileSpec_shadowDownscalesAndFitsBudget() {
        val key = shadowKey(1080f, 1500f, CornerRadii(186f, 186f, 186f, 186f))
        val spec = tileSpec(key)
        assertEquals(0.25f, spec.scale)
        assertTrue(spec.bitmapWidth * spec.bitmapHeight <= 300_000, "bytes=${spec.bitmapWidth * spec.bitmapHeight}")
        assertEquals(spec.insetX * 2 + 1f / spec.scale, spec.refWidth, 1e-3f)
    }

    private fun capsuleRadii(w: Float, h: Float) = minOf(w, h).let { CornerRadii(it / 2f, it / 2f, it / 2f, it / 2f) }

    private fun warmDraw(w: Float, h: Float, key: DecorationKey) {
        draw(w, h, key)
        drainAll(main, worker)
        draw(w, h, key)
    }

    @Test
    fun 캡슐_그림자_모서리_조각은_늘이거나_눌리지_않고_원본_배율로_놓인다() {
        val w = 1000f
        val h = 217f
        val key = decorationKey(DecorationKind.OuterShadow, w, h, capsuleRadii(w, h), 168f, 0f, 0f, 14f, black)
        warmDraw(w, h, key)
        val spec = tileSpec(key)
        val pad = spec.pad
        val dstW = w + 2f * pad
        val dstH = h + 2f * pad
        val corners = canvas.imageDraws.filter {
            val l = it.dstOffset.x
            val t = it.dstOffset.y
            (l == 0 || l + it.dstSize.width == dstW.toInt()) && (t == 0 || t + it.dstSize.height == dstH.toInt())
        }
        assertEquals(4, corners.size)
        for (c in corners) {
            assertEquals(c.src.width / spec.scale, c.dstSize.width.toFloat(), 1.5f, "가로 배율")
            assertEquals(c.src.height / spec.scale, c.dstSize.height.toFloat(), 1.5f, "세로 배율")
        }
    }

    @Test
    fun 캡슐_그림자_구멍은_글래스_외곽선_범위에_놓인다() {
        val w = 1000f
        val h = 217f
        val key = decorationKey(DecorationKind.OuterShadow, w, h, capsuleRadii(w, h), 168f, 0f, 0f, 14f, black)
        warmDraw(w, h, key)
        val spec = tileSpec(key)
        val dstH = h + 2f * spec.pad
        val topPieces = canvas.imageDraws.filter { it.dstOffset.y == 0 }
        val rowEnd = topPieces.maxOf { it.dstSize.height }
        val holeTop = spec.pad * (rowEnd / (spec.insetY))
        assertEquals(spec.pad, holeTop, 1.5f, "구멍 윗변이 글래스 윗변과 일치")
        assertTrue(rowEnd.toFloat() <= dstH / 2f + 1f)
    }

    @Test
    fun 모든_배율에서_중앙_한_줄도_원본_조각_크기가_0이_되지_않는다() {
        for (radius in listOf(24f, 36f, 84f, 168f)) {
            for ((w, h) in listOf(1000f to 217f, 315f to 171f, 217f to 217f, 120f to 400f, 63f to 28f)) {
                val key = decorationKey(DecorationKind.OuterShadow, w, h, capsuleRadii(w, h), radius, 0f, 0f, 14f, black)
                val fresh = DecorationCache(FakeRasterizer(worker), CoroutineScope(main), worker, ::FakePaint)
                canvas.reset()
                withFakeScope(Size(w, h), canvas) { fresh.draw(this, Size(w, h), key, 1f) }
                drainAll(main, worker)
                canvas.reset()
                withFakeScope(Size(w, h), canvas) { fresh.draw(this, Size(w, h), key, 1f) }
                assertTrue(canvas.imageDraws.isNotEmpty(), "r=$radius $w x $h")
                for (d in canvas.imageDraws) {
                    assertTrue(d.src.width > 0 && d.src.height > 0, "r=$radius $w x $h src=${d.src}")
                }
            }
        }
    }

    @Test
    fun paintTint_usesKeyColor() {
        val key = shadowKey(1080f, 1500f, CornerRadii(144f, 144f, 144f, 144f))
        draw(1080f, 1500f, key)
        drainAll(main, worker)
        draw(1080f, 1500f, key)
        assertEquals(Color(black), canvas.imageDraws[0].color)
    }

    @Test
    fun 래스터_예외는_실패로_세고_다음_그리기에서_재시도된다() {
        val counters = io.tedd.cmp.hig.glass.debug.RecordingGlassCounters()
        val saved = io.tedd.cmp.hig.glass.debug.GlassDebug.counters
        io.tedd.cmp.hig.glass.debug.GlassDebug.counters = counters
        try {
            val key = shadowKey(300f, 200f, CornerRadii(48f, 48f, 48f, 48f))
            rasterizer.failures = 1
            draw(300f, 200f, key)
            drainAll(main, worker)
            assertEquals(1, counters.snapshotBuckets().getValue("default").tileFailures)
            draw(300f, 200f, key)
            drainAll(main, worker)
            assertEquals(1, counters.snapshotBuckets().getValue("default").decorationTiles)
            assertEquals(2, rasterizer.calls)
        } finally {
            io.tedd.cmp.hig.glass.debug.GlassDebug.counters = saved
        }
    }
    private fun geometry(cache: DecorationCache, w: Float, h: Float, key: DecorationKey): List<List<Int>> {
        canvas.reset()
        withFakeScope(Size(w, h), canvas) { cache.draw(this, Size(w, h), key, 1f) }
        return canvas.imageDraws.map { listOf(it.src.width, it.src.height, it.dstOffset.x, it.dstOffset.y, it.dstSize.width, it.dstSize.height) }
    }

    @Test
    fun 같은_크기에서_다른_키_타일이_번갈아_그려져도_조각_배치는_그_타일_기준이다() {
        val w = 150f
        val h = 100f
        val radii = capsuleRadii(w, h)
        val outer = decorationKey(DecorationKind.OuterShadow, w, h, radii, 8f, 0f, 0f, 1.3f, black)
        val inner = decorationKey(DecorationKind.InnerShadow, w, h, radii, 8f, 0f, 0f, 8f, black)
        warmDraw(w, h, outer)
        warmDraw(w, h, inner)
        val alone = DecorationCache(FakeRasterizer(worker), CoroutineScope(main), worker, ::FakePaint)
        geometry(alone, w, h, outer)
        drainAll(main, worker)
        val expected = geometry(alone, w, h, outer)
        geometry(cache, w, h, inner)
        assertEquals(expected, geometry(cache, w, h, outer))
    }
}
