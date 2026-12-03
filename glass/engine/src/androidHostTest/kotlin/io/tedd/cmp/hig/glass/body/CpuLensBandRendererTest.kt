package io.tedd.cmp.hig.glass.body

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.drawscope.DrawScope
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.testing.FakeImageBitmap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val Solid = 0xFF336699.toInt()

private class PixelPort : NativeCanvasPort {
    var drawn: IntArray? = null
    var drawnW = 0
    var rects = 0

    override fun begin(scope: DrawScope) {}

    override fun end() {}

    override fun drawShaderRect(snap: SourceInput.Snapshot, matrix: Matrix, width: Float, height: Float, alpha: Float) {
        rects++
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
    ) {}

    override fun readPixels(snap: SourceInput.Snapshot): IntArray = IntArray(0)

    override fun readRegion(snap: SourceInput.Snapshot, x: Int, y: Int, w: Int, h: Int, out: IntArray) {
        out.fill(Solid, 0, w * h)
    }

    override fun drawLensPixels(pixels: IntArray, w: Int, h: Int, fresh: Boolean) {
        drawn = pixels.copyOf(w * h)
        drawnW = w
    }

    override fun writeCrop(arm: Int, pixels: IntArray, width: Int, height: Int) {}

    override fun drawBitmapMesh(arm: Int, meshW: Int, meshH: Int, verts: FloatArray, channel: BandChannel) {}

    override fun save() {}

    override fun translate(dx: Float, dy: Float) {}

    override fun restore() {}
}

class CpuLensBandRendererTest {
    private val port = PixelPort()
    private val snap = SourceInput.Snapshot(FakeImageBitmap(200, 160), Offset.Zero, 1f)

    private fun draw(renderer: CpuLensBandRenderer, amplitude: Float) =
        renderer.draw(port, snap, Offset(40f, 40f), 1f, Offset.Zero, amplitude, 1f)

    @Test
    fun uniformSourceStaysUniformInsideBandAndEmptyOutside() {
        val renderer = CpuLensBandRenderer()
        renderer.update(BandParams(Size(100f, 60f), CornerRadii(30f, 30f, 30f, 30f), 12f, 18f, 0f, true))
        draw(renderer, 1f)
        val pixels = checkNotNull(port.drawn)
        assertTrue(pixels.any { it != 0 })
        for (p in pixels) if (p != 0) assertEquals(Solid, p)
        assertEquals(0, pixels[30 * port.drawnW + 50])
    }

    @Test
    fun zeroAmplitudeDrawsOnlyIdentity() {
        val renderer = CpuLensBandRenderer()
        renderer.update(BandParams(Size(100f, 60f), CornerRadii(30f, 30f, 30f, 30f), 12f, 18f, 0f, true))
        draw(renderer, 0f)
        assertEquals(1, port.rects)
        assertEquals(null, port.drawn)
    }

    @Test
    fun negativeAmountStillProducesPixels() {
        val renderer = CpuLensBandRenderer()
        renderer.update(BandParams(Size(100f, 60f), CornerRadii(30f, 30f, 30f, 30f), 12f, -6f, 0f, false))
        draw(renderer, 1f)
        assertTrue(checkNotNull(port.drawn).any { it != 0 })
    }
}
