package io.tedd.cmp.hig.glass.body

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Matrix
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.mesh.RingMesh
import io.tedd.cmp.hig.glass.mesh.shaderMatrix

/**
 * Android 29~32 고리 그리기. 안쪽은 `BitmapShader` 사각형 1회, 고리는 `drawVertices` 채널 패스 1~3회.
 * 정점·표본 좌표는 키(크기·반경·깊이·세기·분산·π 단계)가 같으면 재사용하고 프레임마다 바뀌는 것은 셰이더 행렬뿐.
 * 고리 메시를 겹으로 늘릴 때를 대비해 그리기는 [layers] 순회로 작성.
 */
@OptIn(ExperimentalGlassApi::class)
internal class VerticesBandRenderer(override val counters: BandCounters = BandCounters()) : BandRenderer {
    private val layers = arrayOf(RingMesh())
    private val matrix = Matrix()
    private var params: BandParams? = null
    private var builtParams: BandParams? = null
    private var builtStep = -1

    override fun update(params: BandParams) {
        this.params = params
    }

    private fun ensureMesh(step: Int) {
        val p = params ?: return
        val old = builtParams
        if (old == p && builtStep == step) return
        val amount = p.amount * step / PiSteps
        val ring = layers[0]
        if (old != null && builtStep == step && old.sameLens(p)) {
            ring.resize(p.size.width - old.size.width, p.size.height - old.size.height)
        }
        ring.layout(p.size, p.radii, p.depth, amount, p.bias, p.dispersion, MeshMargin, p.dispersionGain)
        builtParams = p
        builtStep = step
        counters.meshRebuilds = ring.rebuildCount
    }

    override fun draw(port: NativeCanvasPort, snap: SourceInput.Snapshot, g: Offset, s14: Float, pivot: Offset, amplitude: Float, alpha: Float, s14y: Float) {
        val sm = (s14 + s14y) / 2f
        val p = params ?: return
        shaderMatrix(g, snap.origin, snap.scale, sm, pivot, matrix)
        port.drawShaderRect(snap, matrix, p.size.width, p.size.height, alpha)
        counters.rects++
        val step = quantizePi(amplitude)
        if (alpha < 1f || step == 0) return
        ensureMesh(step)
        for (i in layers.indices) {
            val ring = layers[i]
            if (ring.vertexCount == 0 || ring.indexCount == 0) continue
            val channels = ring.texs.size
            for (c in 0 until channels) {
                val channel = if (channels == 1) BandChannel.Whole else ChannelOrder[c]
                port.drawVertices(snap, matrix, channel, ring.vertexCount, ring.verts, ring.texs[c], ring.indexCount, ring.indices)
                counters.verticesCalls++
            }
        }
    }
}
