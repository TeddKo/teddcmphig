package io.tedd.cmp.hig.glass.decoration

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.model.RimStyle
import io.tedd.cmp.hig.glass.testing.FakeCanvas
import io.tedd.cmp.hig.glass.testing.FakePaint
import io.tedd.cmp.hig.glass.testing.FakeRasterizer
import io.tedd.cmp.hig.glass.testing.ManualDispatcher
import io.tedd.cmp.hig.glass.testing.drainAll
import io.tedd.cmp.hig.glass.testing.withFakeScope
import kotlinx.coroutines.CoroutineScope
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RimCacheTest {
    private val main = ManualDispatcher()
    private val worker = ManualDispatcher()
    private val rasterizer = FakeRasterizer(worker)
    private val canvas = FakeCanvas()
    private var shaderCalls = 0
    private val cache = RimCache(rasterizer, CoroutineScope(main), worker, ::FakePaint) { _, _, _ ->
        shaderCalls++
        null
    }

    private fun draw(w: Float, h: Float, r: CornerRadii, style: RimStyle = RimStyle.Lit, alpha: Float = 1f, width: Float = 1.5f) {
        canvas.reset()
        withFakeScope(Size(w, h), canvas) { cache.draw(this, Size(w, h), r, width, 0.75f, style, alpha) }
    }

    private fun radii(v: Float) = CornerRadii(v, v, v, v)

    @Test
    fun symmetricGlass_oneCellSharedByAllFourCorners() {
        draw(900f, 600f, radii(144f))
        drainAll(main, worker)
        assertEquals(1, rasterizer.calls)
        draw(900f, 600f, radii(144f))
        assertEquals(8, canvas.imageDraws.size)
        assertEquals(1, canvas.imageDraws.map { it.image }.toSet().size)
        assertEquals(0, rasterizer.offWorkerCalls)
    }

    @Test
    fun cornersAreMirroredAndEdgesStretchedOnePixelStrips() {
        draw(900f, 600f, radii(144f))
        drainAll(main, worker)
        draw(900f, 600f, radii(144f))
        val flips = canvas.imageDraws.map { (it.transform.a < 0f) to (it.transform.d < 0f) }
        assertEquals(2, flips.count { it.first && !it.second })
        assertEquals(2, flips.count { !it.first && it.second })
        val strips = canvas.imageDraws.filter { it.src.width == 1 || it.src.height == 1 }
        assertEquals(4, strips.size)
    }

    @Test
    fun heightChanges_regenerateNothingWhenCornerKeysStable() {
        draw(900f, 800f, radii(144f))
        drainAll(main, worker)
        val calls = rasterizer.calls
        for (i in 0 until 120) {
            draw(900f, 800f - i * 2f, radii(144f))
            assertEquals(8, canvas.imageDraws.size, "frame $i")
            assertEquals(0, worker.pending)
        }
        assertEquals(calls, rasterizer.calls)
    }

    @Test
    fun sheetSweep_cellsStayFarBelowFullTileMemory() {
        for (i in 0..119) {
            val f = i / 119f
            val top = 144f - 30f * f
            val bottom = 144f + 42f * f
            draw(1080f, 1500f, CornerRadii(top, top, bottom, bottom))
            drainAll(main, worker)
        }
        val bytes = rasterizer.sizes.sumOf { it.width * it.height }
        assertTrue(rasterizer.calls in 6..24, "cells=${rasterizer.calls}")
        assertTrue(bytes <= 1_500_000, "bytes=$bytes")
        assertEquals(0, rasterizer.offWorkerCalls)
    }

    @Test
    fun missingCell_drawsNothingUntilReadyAndRequestsOnce() {
        draw(900f, 300f, radii(144f))
        draw(900f, 300f, radii(144f))
        assertEquals(0, canvas.imageDraws.size)
        drainAll(main, worker)
        assertEquals(1, rasterizer.calls)
    }

    @Test
    fun degenerateInputs_drawNothing() {
        draw(0f, 100f, radii(10f))
        draw(Float.NaN, 100f, radii(10f))
        draw(900f, 300f, radii(144f), width = 0f)
        draw(900f, 300f, radii(144f), alpha = 0f)
        assertEquals(0, canvas.imageDraws.size)
        assertEquals(0, worker.pending + main.pending)
    }

    private class CoupledPaint(private val base: FakePaint = FakePaint()) : Paint by base {
        override var color: Color
            get() = base.color
            set(value) {
                base.color = value
            }
        override var alpha: Float
            get() = base.color.alpha
            set(value) {
                base.color = base.color.copy(alpha = value)
            }
    }

    @Test
    fun 실제_페인트처럼_색과_알파가_묶여도_변_띠는_변_세기와_림_알파를_곱한_값으로_그려진다() {
        val coupled = RimCache(rasterizer, CoroutineScope(main), worker, ::CoupledPaint) { _, _, _ -> null }
        fun drawCoupled(alpha: Float) {
            canvas.reset()
            withFakeScope(Size(900f, 600f), canvas) { coupled.draw(this, Size(900f, 600f), radii(144f), 1.5f, 0.75f, RimStyle.Lit, alpha) }
        }
        drawCoupled(0.5f)
        drainAll(main, worker)
        drawCoupled(0.5f)
        val strips = canvas.imageDraws.filter { it.src.width == 1 || it.src.height == 1 }
        val corners = canvas.imageDraws - strips.toSet()
        assertEquals(4, strips.size)
        assertEquals(4, corners.size)
        for (d in strips) assertEquals(0.35355f * 0.5f, d.color.alpha, 2e-3f)
        for (d in corners) assertEquals(0.5f, d.color.alpha, 2e-3f)
    }

    @Test
    fun blendAndAlpha_perStyle() {
        draw(900f, 300f, radii(144f))
        drainAll(main, worker)
        draw(900f, 300f, radii(144f), RimStyle.Lit, alpha = 0.5f)
        assertTrue(canvas.imageDraws.all { it.blendMode == BlendMode.Plus })
        draw(900f, 300f, radii(144f), RimStyle.Flat)
        assertTrue(canvas.imageDraws.all { it.blendMode == BlendMode.Plus })
        draw(900f, 300f, radii(144f), RimStyle.Ambient)
        assertTrue(canvas.imageDraws.all { it.blendMode == BlendMode.SrcOver })
    }

    @Test
    fun shaders_builtOncePerStyleAndRho_notPerFrame() {
        draw(900f, 300f, radii(144f))
        drainAll(main, worker)
        draw(900f, 300f, radii(144f))
        val first = shaderCalls
        assertEquals(4, first)
        for (i in 0 until 60) draw(900f, 300f, radii(144f), alpha = 1f - i / 100f)
        assertEquals(first, shaderCalls)
        draw(900f, 300f, radii(144f), RimStyle.Ambient)
        assertEquals(8, shaderCalls)
    }

    @Test
    fun shade_litCornersFollowAbsoluteDirectionalDot() {
        val br = rimCornerColor(RimStyle.Lit, corner = 2, thetaDegrees = 225f)
        val tl = rimCornerColor(RimStyle.Lit, corner = 0, thetaDegrees = 225f)
        val tr = rimCornerColor(RimStyle.Lit, corner = 1, thetaDegrees = 225f)
        assertEquals(0.5f, br.alpha, 4e-3f)
        assertEquals(0.5f, tl.alpha, 4e-3f)
        assertEquals(0f, tr.alpha, 1e-3f)
        assertEquals(0.35355f, rimCornerColor(RimStyle.Lit, corner = 0, thetaDegrees = 180f).alpha, 1e-3f)
    }

    @Test
    fun shade_ambientDarkAwayFromLight_flatConstant() {
        val away = rimCornerColor(RimStyle.Ambient, corner = 0, thetaDegrees = 225f)
        val toward = rimCornerColor(RimStyle.Ambient, corner = 2, thetaDegrees = 225f)
        assertEquals(Color(0f, 0f, 0f, 0.38f), away)
        assertEquals(Color(1f, 1f, 1f, 0.38f), toward)
        assertEquals(Color(1f, 1f, 1f, 0.38f), rimCornerColor(RimStyle.Flat, corner = 0, thetaDegrees = 200f))
    }

    @Test
    fun shade_edgeColorsUseAxisNormals() {
        assertEquals(0.35355f, rimEdgeColor(RimStyle.Lit, edge = 0).alpha, 1e-3f)
        assertEquals(Color(0f, 0f, 0f, 0.26870f), rimEdgeColor(RimStyle.Ambient, edge = 0).copy(alpha = 0.26870f))
        assertEquals(1f, rimEdgeColor(RimStyle.Ambient, edge = 2).red)
        assertEquals(1f, rimEdgeColor(RimStyle.Ambient, edge = 3).red)
        assertEquals(0f, rimEdgeColor(RimStyle.Ambient, edge = 1).red)
    }

    @Test
    fun ambientRimUsesCustomShadeAndLitColors() {
        val shade = Color(0f, 0.6f, 0.7f)
        val lit = Color(0.8f, 0.85f, 1f)
        val top = rimEdgeColor(RimStyle.Ambient, edge = 0, shade = shade, lit = lit)
        assertEquals(0f, top.red, 1e-6f)
        assertEquals(0.6f, top.green, 5e-3f)
        assertEquals(0.26870f, top.alpha, 5e-3f)
        val bottom = rimEdgeColor(RimStyle.Ambient, edge = 2, shade = shade, lit = lit)
        assertEquals(0.8f, bottom.red, 5e-3f)
    }
}
