package io.tedd.cmp.hig.glass.body

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.drawscope.DrawScope
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.model.Adjust
import io.tedd.cmp.hig.glass.model.Lens
import io.tedd.cmp.hig.glass.shape.CornerMaskCache
import io.tedd.cmp.hig.glass.testing.FakeCanvas
import io.tedd.cmp.hig.glass.testing.FakeImageBitmap
import io.tedd.cmp.hig.glass.testing.FakePaint
import io.tedd.cmp.hig.glass.testing.FakeRasterizer
import io.tedd.cmp.hig.glass.testing.ManualDispatcher
import io.tedd.cmp.hig.glass.testing.drainAll
import io.tedd.cmp.hig.glass.testing.withFakeScope
import kotlinx.coroutines.CoroutineScope
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class RectCall(val snap: SourceInput.Snapshot, val matrix: FloatArray, val w: Float, val h: Float, val alpha: Float)

internal class VerticesCall(
    val channel: BandChannel,
    val matrix: FloatArray,
    val vertexCount: Int,
    val verts: FloatArray,
    val texs: FloatArray,
    val indexCount: Int,
)

internal class MeshCall(val arm: Int, val meshW: Int, val meshH: Int, val verts: FloatArray, val channel: BandChannel)

internal class FakeCanvasPort : NativeCanvasPort {
    val rects = ArrayList<RectCall>()
    val vertices = ArrayList<VerticesCall>()
    val meshes = ArrayList<MeshCall>()
    val crops = ArrayList<Int>()
    val translates = ArrayList<Offset>()
    var pixelReads = 0
    var begins = 0
    var ends = 0
    var depth = 0

    val total: Int get() = rects.size + vertices.size + meshes.size + crops.size

    fun clear() {
        rects.clear()
        vertices.clear()
        meshes.clear()
        crops.clear()
        translates.clear()
    }

    override fun begin(scope: DrawScope) {
        begins++
    }

    override fun end() {
        ends++
    }

    override fun drawShaderRect(snap: SourceInput.Snapshot, matrix: Matrix, width: Float, height: Float, alpha: Float) {
        rects += RectCall(snap, matrix.values.copyOf(), width, height, alpha)
    }

    override fun drawVertices(
        snap: SourceInput.Snapshot,
        matrix: Matrix,
        channel: BandChannel,
        vertexCount: Int,
        verts: FloatArray,
        texs: FloatArray,
        indexCount: Int,
        indices: ShortArray,
    ) {
        vertices += VerticesCall(channel, matrix.values.copyOf(), vertexCount, verts, texs, indexCount)
    }

    override fun readPixels(snap: SourceInput.Snapshot): IntArray {
        pixelReads++
        return IntArray(snap.bitmap.width * snap.bitmap.height)
    }

    override fun writeCrop(arm: Int, pixels: IntArray, width: Int, height: Int) {
        crops += arm
    }

    override fun drawBitmapMesh(arm: Int, meshW: Int, meshH: Int, verts: FloatArray, channel: BandChannel) {
        meshes += MeshCall(arm, meshW, meshH, verts, channel)
    }

    override fun save() {
        depth++
    }

    override fun translate(dx: Float, dy: Float) {
        translates += Offset(dx, dy)
    }

    override fun restore() {
        depth--
    }
}

class SnapshotBodyOpsTest {
    private val port = FakeCanvasPort()
    private val canvas = FakeCanvas()
    private val size = Size(300f, 200f)
    private val bitmap = FakeImageBitmap(160, 120)
    private val snap = SourceInput.Snapshot(bitmap, Offset(-20f, -20f), 0.5f)

    private fun lens(dispersion: Boolean) = Lens(12f, 18f, 0f, dispersion)

    private fun vRenderer(dispersion: Boolean = true, s: Size = size): SnapshotBodyRenderer {
        val r = SnapshotBodyRenderer(VerticesBandRenderer(), port)
        r.update(spec(shape = CornerRadii(20f, 20f, 20f, 20f), adjust = null, blur = 0f, lens = lens(dispersion)), s, 1f, false)
        return r
    }

    private fun mRenderer(dispersion: Boolean = true): SnapshotBodyRenderer {
        val r = SnapshotBodyRenderer(MeshBandRenderer(), port)
        r.update(spec(shape = CornerRadii(20f, 20f, 20f, 20f), adjust = null, blur = 0f, lens = lens(dispersion)), Size(120f, 80f), 1f, false)
        return r
    }

    private fun SnapshotBodyRenderer.frame(g: Offset, s: Size = size, behind: (DrawScope.() -> Unit)? = null) {
        snap.g = g
        withFakeScope(s, canvas) { draw(this, listOf(snap), Transform14(), progress, behind) }
    }

    @Test
    fun v_sustainedDrag120Frames_oneRectAndThreeChannelPassesInOrder() {
        val r = vRenderer()
        var firstVerts: FloatArray? = null
        val matrices = HashSet<List<Float>>()
        for (f in 0 until 120) {
            port.clear()
            r.frame(Offset(10f + f * 1.3f, 40f + f * 0.7f))
            assertEquals(1, port.rects.size)
            assertEquals(4, port.vertices.size)
            assertEquals(listOf(BandChannel.Tap0, BandChannel.Tap1, BandChannel.Tap2, BandChannel.Tap3), port.vertices.map { it.channel })
            assertEquals(listOf(false, true, true, true), port.vertices.map { it.channel.add })
            if (firstVerts == null) firstVerts = port.vertices[0].verts
            assertSame(firstVerts, port.vertices[0].verts)
            matrices += port.rects[0].matrix.toList()
        }
        assertEquals(120, matrices.size)
        assertEquals(1, (r.band as VerticesBandRenderer).counters.meshRebuilds)
        assertEquals(0, canvas.saveLayerBounds.size)
    }

    @Test
    fun v_dispersionOff_singleVerticesPass_whole() {
        val r = vRenderer(dispersion = false)
        r.frame(Offset.Zero)
        assertEquals(listOf(BandChannel.Whole), port.vertices.map { it.channel })
        assertEquals(1, port.rects.size)
    }

    @Test
    fun v_interiorMatrixEqualsRingMatrix_andF14Values() {
        val s = Size(40f, 24f)
        val r = SnapshotBodyRenderer(VerticesBandRenderer(), port)
        r.update(spec(shape = CornerRadii(12f, 12f, 12f, 12f), adjust = null, blur = 0f, lens = lens(true)), s, 1f, false)
        val t = Transform14().also {
            it.scaleX = 1.5f
            it.scaleY = 1.5f
            it.pivot = Offset(20f, 12f)
        }
        val unit = SourceInput.Snapshot(FakeImageBitmap(400, 300), Offset.Zero, 1f).also { it.g = Offset(100f, 50f) }
        withFakeScope(s, canvas) { r.draw(this, listOf(unit), t, 1f, null) }
        val interior = port.rects.single().matrix
        for (v in port.vertices) assertTrue(v.matrix.contentEquals(interior))
        val m = Matrix(interior)
        val a = m.map(Offset(90f, 44f))
        val b = m.map(Offset(120f, 62f))
        assertTrue(abs(a.x) < 1e-3f && abs(a.y) < 1e-3f, "a=$a")
        assertTrue(abs(b.x - 20f) < 1e-3f && abs(b.y - 12f) < 1e-3f, "b=$b")
    }

    @Test
    fun idle_noSnapshot_drawsNothing() {
        val r = vRenderer()
        withFakeScope(size, canvas) { r.drawBlend(this, null, null, Offset.Zero, null) }
        assertEquals(0, port.total)
    }

    @Test
    fun blend_pi1_pressRingOnly_pi0_restIdentityOnly() {
        val r = vRenderer()
        val press = SourceInput.Snapshot(FakeImageBitmap(160, 120), Offset(-20f, -20f), 0.5f)
        val rest = SourceInput.Snapshot(FakeImageBitmap(40, 30), Offset(-20f, -20f), 0.25f)
        r.progress = 1f
        withFakeScope(size, canvas) { r.drawBlend(this, press, rest, Offset.Zero, null) }
        assertEquals(1, port.rects.size)
        assertSame(press, port.rects[0].snap)
        assertEquals(4, port.vertices.size)
        port.clear()
        r.progress = 0f
        withFakeScope(size, canvas) { r.drawBlend(this, press, rest, Offset.Zero, null) }
        assertEquals(1, port.rects.size)
        assertSame(rest, port.rects[0].snap)
        assertEquals(0, port.vertices.size)
    }

    @Test
    fun blend_midPi_pressRingThenRestIdentityWithAlphaOneMinusPi() {
        val r = vRenderer()
        val press = SourceInput.Snapshot(FakeImageBitmap(160, 120), Offset(-20f, -20f), 0.5f)
        val rest = SourceInput.Snapshot(FakeImageBitmap(40, 30), Offset(-20f, -20f), 0.25f)
        r.progress = 0.25f
        withFakeScope(size, canvas) { r.drawBlend(this, press, rest, Offset.Zero, null) }
        assertEquals(2, port.rects.size)
        assertSame(press, port.rects[0].snap)
        assertEquals(1f, port.rects[0].alpha)
        assertSame(rest, port.rects[1].snap)
        assertEquals(0.75f, port.rects[1].alpha)
        assertEquals(4, port.vertices.size)
    }

    @Test
    fun blend_midPi_restAndPressShareSameGlassPositionMatrix() {
        val r = vRenderer()
        val press = SourceInput.Snapshot(FakeImageBitmap(160, 120), Offset(-20f, -20f), 0.5f)
        val rest = SourceInput.Snapshot(FakeImageBitmap(160, 120), Offset(-20f, -20f), 0.5f)
        r.progress = 0.5f
        withFakeScope(size, canvas) { r.drawBlend(this, press, rest, Offset(33f, 17f), null) }
        assertEquals(2, port.rects.size)
        assertTrue(port.rects[0].matrix.contentEquals(port.rects[1].matrix))
        assertEquals(1, port.begins)
        assertEquals(1, port.ends)
    }

    @Test
    fun blend_midPi_alphasSumToOneAcrossInteriorImages() {
        val r = vRenderer()
        val press = SourceInput.Snapshot(FakeImageBitmap(160, 120), Offset(-20f, -20f), 0.5f)
        val rest = SourceInput.Snapshot(FakeImageBitmap(160, 120), Offset(-20f, -20f), 0.5f)
        for (pi in listOf(0.1f, 0.3f, 0.7f, 0.9f)) {
            port.clear()
            r.progress = pi
            withFakeScope(size, canvas) { r.drawBlend(this, press, rest, Offset.Zero, null) }
            assertEquals(1f, port.rects[0].alpha)
            assertEquals(1f - pi, port.rects[1].alpha, 1e-6f)
        }
    }

    @Test
    fun v_piAmplitudeChangesRebuildMeshOnlyOnQuantizedSteps() {
        val r = vRenderer()
        val band = r.band as VerticesBandRenderer
        r.progress = 1f
        r.frame(Offset.Zero)
        val full = band.counters.meshRebuilds
        for (i in 0 until 30) {
            r.progress = 1f - i * 0.002f
            r.frame(Offset.Zero)
        }
        assertTrue(band.counters.meshRebuilds - full <= 2, "rebuilds=${band.counters.meshRebuilds}")
    }

    @Test
    fun v_sheetHeightChange_usesResizeNotRebuild() {
        val r = SnapshotBodyRenderer(VerticesBandRenderer(), port)
        val band = r.band as VerticesBandRenderer
        val s = spec(shape = CornerRadii(20f, 20f, 20f, 20f), adjust = null, blur = 0f, lens = lens(false))
        for (f in 0 until 120) {
            val sz = Size(300f, 100f + f)
            r.update(s, sz, 1f, false)
            r.frame(Offset.Zero, sz)
        }
        assertEquals(1, band.counters.meshRebuilds)
        assertEquals(120, port.rects.size)
    }

    @Test
    fun cornerMasks_composedByCornerMaskCache_oneSaveLayerAndFourDstIn_perFrame() {
        val main = ManualDispatcher()
        val worker = ManualDispatcher()
        val cache = CornerMaskCache(FakeRasterizer(worker), CoroutineScope(main), worker, ::FakePaint)
        val r = vRenderer()
        val radii = CornerRadii(20f, 20f, 20f, 20f)
        withFakeScope(size, canvas) { cache.drawMasked(this, size, radii) { } }
        drainAll(main, worker)
        for (f in 0 until 5) {
            canvas.reset()
            port.clear()
            withFakeScope(size, canvas) { cache.drawMasked(this, size, radii) { } }
            r.frame(Offset(f.toFloat(), 0f))
            assertEquals(1, canvas.saveLayerBounds.size)
            assertEquals(4, canvas.imageDraws.size)
        }
    }

    @Test
    fun m_sustainedDrag120Frames_meshCountsCropsAndPixelReadOnce() {
        val r = mRenderer()
        val band = r.band as MeshBandRenderer
        var firstVerts: FloatArray? = null
        var cropFrames = 0
        for (f in 0 until 120) {
            port.clear()
            r.frame(Offset(10f + f * 1.3f, 40f + f * 0.7f), Size(120f, 80f))
            assertEquals(1, port.rects.size)
            assertTrue(port.meshes.isNotEmpty() && port.meshes.size <= 24, "meshes=${port.meshes.size}")
            assertTrue(port.crops.size <= 8, "crops=${port.crops.size}")
            if (port.crops.isNotEmpty()) cropFrames++
            assertEquals(port.crops.size, port.crops.toSet().size)
            if (firstVerts == null) firstVerts = port.meshes[0].verts
            assertSame(firstVerts, port.meshes[0].verts)
            assertEquals(1, port.translates.size)
            assertEquals(0, port.depth)
        }
        assertTrue(cropFrames > 60, "cropFrames=$cropFrames")
        assertEquals(1, port.pixelReads)
        assertEquals(0, port.vertices.size)
        assertEquals(1, band.counters.meshRebuilds)
    }

    @Test
    fun m_dispersion_fourTapsOrderedPerArm() {
        val r = mRenderer()
        r.frame(Offset.Zero, Size(120f, 80f))
        assertTrue(port.meshes.size % 4 == 0)
        assertEquals(listOf(BandChannel.Tap0, BandChannel.Tap1, BandChannel.Tap2, BandChannel.Tap3), port.meshes.take(4).map { it.channel })
    }

    @Test
    fun m_stillFrame_noCropRewrite_andInteriorMatrixMatchesV() {
        val r = mRenderer()
        r.frame(Offset(7f, 9f), Size(120f, 80f))
        val first = port.crops.size
        val m = port.rects[0].matrix.toList()
        port.clear()
        r.frame(Offset(7f, 9f), Size(120f, 80f))
        assertEquals(0, port.crops.size)
        assertTrue(first > 0)
        assertEquals(m, port.rects[0].matrix.toList())
        val v = vRenderer(s = Size(120f, 80f))
        port.clear()
        v.frame(Offset(7f, 9f), Size(120f, 80f))
        assertEquals(m, port.rects[0].matrix.toList())
    }

    @Test
    fun m_lensPresent_neverSkipsRefraction() {
        val r = mRenderer(dispersion = false)
        r.frame(Offset.Zero, Size(120f, 80f))
        assertTrue(port.meshes.isNotEmpty())
        assertNotEquals(0, port.meshes[0].meshW)
    }

    @Test
    fun behindDrawnBeforeBand() {
        val r = vRenderer()
        val order = ArrayList<String>()
        r.frame(Offset.Zero) { order += "behind:${port.total}" }
        assertEquals(listOf("behind:0"), order)
        assertTrue(port.total > 0)
    }

    @Test
    fun release_isSafeAndHiddenLayersEmpty() {
        val r = vRenderer()
        assertTrue(r.hiddenLayers.isEmpty())
        r.release()
        r.frame(Offset.Zero)
    }

    @Test
    fun adjustSpecOnlyChange_doesNotRebuildMesh() {
        val r = vRenderer()
        val band = r.band as VerticesBandRenderer
        r.frame(Offset.Zero)
        val n = band.counters.meshRebuilds
        r.update(spec(shape = CornerRadii(20f, 20f, 20f, 20f), adjust = Adjust(0f, 1f, 1.5f), blur = 8f, lens = lens(true)), size, 1f, false)
        r.frame(Offset.Zero)
        assertEquals(n, band.counters.meshRebuilds)
    }
}
