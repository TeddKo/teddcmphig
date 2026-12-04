package io.tedd.cmp.hig.glass.body

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntSize
import io.tedd.cmp.hig.glass.model.Adjust
import io.tedd.cmp.hig.glass.model.Lens
import io.tedd.cmp.hig.glass.testing.FakeCanvas
import io.tedd.cmp.hig.glass.testing.FakeImageBitmap
import io.tedd.cmp.hig.glass.testing.FakePaint
import io.tedd.cmp.hig.glass.testing.withFakeScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ShaderBodyRendererTest {
    private val host = FakeImageLayerHost()
    private val factory = FakeFactory()
    private val renderer = ShaderBodyRenderer(host, FakeMasks(), factory, ::FakePaint)
    private val canvas = FakeCanvas()
    private val size = Size(300f, 200f)
    private val bitmap = FakeImageBitmap(150, 100)

    private val transform = Transform14()

    private fun frame(g: Offset, behind: (DrawScope.() -> Unit)? = null) {
        val input = SourceInput.Snapshot(bitmap, Offset.Zero, 0.5f).also { it.g = g }
        withFakeScope(size, canvas) { renderer.draw(this, listOf(input), transform, 1f, behind) }
    }

    @Test
    fun update_trueOnlyWhenKeyChanges_positionNeverMatters() {
        val s = spec()
        assertTrue(renderer.update(s, size, 2f, false))
        assertFalse(renderer.update(s, size, 2f, false))
        for (i in 0 until 120) {
            assertFalse(renderer.update(spec(), size, 2f, false))
            frame(Offset(i.toFloat(), i * 2f))
        }
        assertEquals(1, factory.plans.size)
        assertEquals(1, host.effectAssignments)
    }

    @Test
    fun draw_frozenWindow_usesCachedLayerDraw() {
        var frozen = true
        renderer.attachFrozen { frozen }
        renderer.update(spec(), size, 2f, false)
        frame(Offset(10f, 20f))
        assertEquals(1, host.cachedDrawCount)
        frozen = false
        frame(Offset(10f, 20f))
        assertEquals(1, host.cachedDrawCount)
        assertEquals(2, host.drawCount)
    }

    @Test
    fun draw_notFrozenByDefault_neverUsesCachedLayerDraw() {
        renderer.update(spec(), size, 2f, false)
        frame(Offset(10f, 20f))
        assertEquals(0, host.cachedDrawCount)
    }

    @Test
    fun draw_beforeUpdate_drawsNothing() {
        frame(Offset.Zero)
        assertEquals(0, host.recordCount)
        assertEquals(0, host.drawCount)
    }

    @Test
    fun draw_recordsImageLayerOnce_noSaveLayerNoOffscreen() {
        renderer.update(spec(), size, 2f, false)
        frame(Offset(10f, 20f))
        assertEquals(1, host.recordCount)
        assertEquals(1, host.drawCount)
        assertEquals(0, canvas.saveLayerBounds.size)
        assertEquals(0, canvas.clipPathCount)
        assertEquals(300, host.recordedSize?.width)
        assertEquals(200, host.recordedSize?.height)
        assertEquals("effect#1", host.effect)
    }

    @Test
    fun draw_behindBeforeInput() {
        renderer.update(spec(), size, 2f, false)
        val order = ArrayList<String>()
        frame(Offset.Zero) { order += "behind:${canvas.imageDraws.size}" }
        order += "input:${canvas.imageDraws.size}"
        assertEquals(listOf("behind:0", "input:1"), order)
    }

    @Test
    fun draw_snapshotInputDrawn() {
        renderer.update(spec(), size, 2f, false)
        frame(Offset(5f, 5f))
        val d = canvas.imageDraws.single()
        assertSame(bitmap, d.image)
        assertEquals(150, d.src.width)
    }

    @Test
    fun nullLens_effectStillBuiltWithMask() {
        renderer.update(spec(lens = null), size, 2f, false)
        frame(Offset.Zero)
        assertEquals(ChainStage.LensMask, factory.plans.single().stages.last())
        assertEquals(1, host.drawCount)
    }

    @Test
    fun hiddenLayers_exactlyTheImageLayer() {
        assertEquals(1, renderer.hiddenLayers.size)
        assertSame(host.hideable, renderer.hiddenLayers.single())
    }

    @Test
    fun release_clearsEffectAndReleasesHost() {
        renderer.update(spec(), size, 2f, false)
        frame(Offset.Zero)
        renderer.release()
        assertNull(host.effect)
        assertEquals("release", host.log.last())
        frame(Offset.Zero)
        assertEquals(1, host.drawCount)
    }

    @Test
    fun rebuild_reassignsEffect() {
        renderer.update(spec(blur = 4f), size, 2f, false)
        frame(Offset.Zero)
        renderer.update(spec(blur = 12f), size, 2f, false)
        frame(Offset.Zero)
        assertEquals("effect#2", host.effect)
        assertEquals(2, host.effectAssignments)
    }

    @Test
    fun multiInput_drawnInLayerOrder_eachWithOwnOrigin() {
        renderer.update(spec(), size, 2f, false)
        val lower = SourceInput.Snapshot(FakeImageBitmap(100, 100), Offset.Zero, 1f).also { it.g = Offset(10f, 10f) }
        val upper = SourceInput.Snapshot(FakeImageBitmap(50, 50), Offset.Zero, 1f).also { it.g = Offset(30f, 40f) }
        withFakeScope(size, canvas) { renderer.draw(this, listOf(lower, upper), transform, 1f, null) }
        assertEquals(2, canvas.imageDraws.size)
        assertSame(lower.bitmap, canvas.imageDraws[0].image)
        assertSame(upper.bitmap, canvas.imageDraws[1].image)
        assertEquals(-10f, canvas.imageDraws[0].transform.map(0f, 0f).x, 1e-4f)
        assertEquals(-30f, canvas.imageDraws[1].transform.map(0f, 0f).x, 1e-4f)
        assertEquals(1, host.recordCount)
    }

    @Test
    fun f14_inverseMapsGlassLocalToSourcePoint() {
        val glass = Size(40f, 24f)
        val unit = SourceInput.Snapshot(FakeImageBitmap(400, 400), Offset.Zero, 1f).also { it.g = Offset(100f, 50f) }
        val t = Transform14().also {
            it.scaleX = 1.5f
            it.scaleY = 1.5f
            it.pivot = Offset(20f, 12f)
        }
        val r = ShaderBodyRenderer(FakeImageLayerHost(), FakeMasks(), FakeFactory(), ::FakePaint)
        r.update(spec(blur = 0f, adjust = null, lens = null), glass, 1f, false)
        withFakeScope(glass, canvas) { r.draw(this, listOf(unit), t, 1f, null) }
        val m = canvas.imageDraws.single().transform
        val a = m.map(90f, 44f)
        val b = m.map(120f, 62f)
        assertEquals(0f, a.x, 1e-3f)
        assertEquals(0f, a.y, 1e-3f)
        assertEquals(20f, b.x, 1e-3f)
        assertEquals(12f, b.y, 1e-3f)
    }

    @Test
    fun f14_zeroScaleDrawsNothing() {
        renderer.update(spec(), size, 2f, false)
        val t = Transform14().also { it.scaleX = 0f }
        val input = SourceInput.Snapshot(bitmap, Offset.Zero, 1f)
        withFakeScope(size, canvas) { renderer.draw(this, listOf(input), t, 1f, null) }
        assertEquals(0, canvas.imageDraws.size)
    }

    @Test
    fun pad_colorPlusBlurWithShallowLens_extendsLayerAndShiftsSource() {
        val glass = Size(120f, 60f)
        val padded = FakeImageLayerHost()
        val r = ShaderBodyRenderer(padded, FakeMasks(), FakeFactory(), ::FakePaint)
        r.update(spec(adjust = Adjust(0f, 1f, 1.5f), blur = 8f, lens = Lens(7.2f, 10f, 0f, false)), glass, 3f, false)
        val input = SourceInput.Snapshot(FakeImageBitmap(300, 300), Offset.Zero, 1f).also { it.g = Offset.Zero }
        withFakeScope(glass, canvas) { r.draw(this, listOf(input), transform, 1f, null) }
        assertEquals(124, padded.recordedSize?.width)
        assertEquals(64, padded.recordedSize?.height)
        val origin = padded.drawTransform?.map(0f, 0f)
        assertEquals(-2f, origin?.x ?: Float.NaN, 1e-4f)
        assertEquals(-2f, origin?.y ?: Float.NaN, 1e-4f)
        assertEquals(2.4f, canvas.imageDraws.single().transform.map(0f, 0f).x, 1e-3f)
    }

    @Test
    fun pad_zeroWhenLensDeeperThanBlur_orBlurWithoutColor() {
        val glass = Size(120f, 60f)
        val a = FakeImageLayerHost()
        val ra = ShaderBodyRenderer(a, FakeMasks(), FakeFactory(), ::FakePaint)
        ra.update(spec(adjust = Adjust(0f, 1f, 1.5f), blur = 8f, lens = Lens(12f, 10f, 0f, false)), glass, 3f, false)
        val b = FakeImageLayerHost()
        val rb = ShaderBodyRenderer(b, FakeMasks(), FakeFactory(), ::FakePaint)
        rb.update(spec(adjust = null, blur = 8f, lens = null), glass, 3f, false)
        val input = SourceInput.Snapshot(FakeImageBitmap(300, 300), Offset.Zero, 1f)
        withFakeScope(glass, canvas) {
            ra.draw(this, listOf(input), transform, 1f, null)
            rb.draw(this, listOf(input), transform, 1f, null)
        }
        assertEquals(IntSize(120, 60), a.recordedSize)
        assertEquals(IntSize(120, 60), b.recordedSize)
    }

    @Test
    fun pad_uniformReflectsPadOffset() {
        val glass = Size(120f, 60f)
        val f = FakeFactory()
        val r = ShaderBodyRenderer(FakeImageLayerHost(), FakeMasks(), f, ::FakePaint)
        r.update(spec(adjust = Adjust(0f, 1f, 1.5f), blur = 8f, lens = Lens(7.2f, 10f, 0f, false)), glass, 3f, false)
        assertEquals(2.4f, f.plans.single().uniforms.pad[0], 1e-3f)
        assertEquals(2.4f, f.plans.single().uniforms.pad[1], 1e-3f)
    }
}
