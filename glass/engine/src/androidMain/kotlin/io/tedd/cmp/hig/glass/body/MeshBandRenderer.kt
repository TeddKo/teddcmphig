package io.tedd.cmp.hig.glass.body

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Matrix
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.mesh.Branch
import io.tedd.cmp.hig.glass.mesh.CropBuffers
import io.tedd.cmp.hig.glass.mesh.PieceMesh
import io.tedd.cmp.hig.glass.mesh.shaderMatrix

private const val Cell = 4
private const val ArmsPerBranch = 4
private val Branches = arrayOf(Branch.B1, Branch.B2)

/** 메시 한 겹: 팔 메시와 가지별 크롭 버퍼. 겹이 늘어도 그리기 순회가 그대로 쓰도록 분리. */
@OptIn(ExperimentalGlassApi::class)
private class MeshLayer {
    val piece = PieceMesh()
    val crops = arrayOfNulls<CropBuffers>(2)
}

/**
 * Android 23~28 팔 그리기. 안쪽은 29~32 와 같은 셰이더 행렬 L 의 사각형 1회, 고리는 가지·팔·채널별 `drawBitmapMesh`.
 * 팔 비트맵은 스냅샷 화소 배열에서 정수 원점으로 크롭한 복사본이며(원점 소수부는 `translate` 보정),
 * 스냅샷·크롭 원점·팔 목록이 그대로면 복사·업로드를 다시 하지 않음.
 * 정점 계산(뉴턴)은 키가 바뀔 때만 [PieceMesh.layout] 이 수행.
 */
@OptIn(ExperimentalGlassApi::class)
internal class MeshBandRenderer(override val counters: BandCounters = BandCounters()) : BandRenderer {
    private val layers = arrayOf(MeshLayer())
    private val matrix = Matrix()
    private var params: BandParams? = null
    private var builtParams: BandParams? = null
    private var builtStep = -1
    private var builtScale = 0f
    private var cropsDirty = true
    private var pixelsOf: Any? = null
    private var pixels = IntArray(0)
    private var pixelsWidth = 0
    private var lastOriginX = Int.MIN_VALUE
    private var lastOriginY = Int.MIN_VALUE

    override fun update(params: BandParams) {
        this.params = params
    }

    private fun ensureLayout(step: Int, scale: Float) {
        val p = params ?: return
        if (builtParams == p && builtStep == step && builtScale == scale) return
        val amount = p.amount * step / PiSteps
        for (i in layers.indices) {
            val layer = layers[i]
            layer.piece.layout(p.size, p.radii, p.depth, amount, p.bias, p.dispersion, scale, Cell, MeshMargin, p.dispersionGain)
            for (b in 0 until 2) layer.crops[b] = CropBuffers(layer.piece.arms(Branches[b]))
        }
        builtParams = p
        builtStep = step
        builtScale = scale
        cropsDirty = true
        counters.meshRebuilds++
    }

    override fun draw(port: NativeCanvasPort, snap: SourceInput.Snapshot, g: Offset, s14: Float, pivot: Offset, amplitude: Float, alpha: Float, s14y: Float) {
        val sm = (s14 + s14y) / 2f
        val p = params ?: return
        shaderMatrix(g, snap.origin, snap.scale, sm, pivot, matrix)
        port.drawShaderRect(snap, matrix, p.size.width, p.size.height, alpha)
        counters.rects++
        val step = quantizePi(amplitude)
        if (alpha < 1f || step == 0) return
        ensureLayout(step, snap.scale)
        if (snap.bitmap !== pixelsOf) {
            pixels = port.readPixels(snap)
            pixelsWidth = snap.bitmap.width
            pixelsOf = snap.bitmap
            counters.pixelReads++
            cropsDirty = true
        }
        for (i in layers.indices) drawLayer(port, layers[i], g, snap, sm, pivot)
    }

    private fun drawLayer(port: NativeCanvasPort, layer: MeshLayer, g: Offset, snap: SourceInput.Snapshot, s14: Float, pivot: Offset) {
        val piece = layer.piece
        piece.applyTransform(s14, pivot)
        piece.cropAt(g, snap.origin)
        val ox = piece.cropOriginX
        val oy = piece.cropOriginY
        val refresh = cropsDirty || ox != lastOriginX || oy != lastOriginY
        if (refresh) {
            for (b in 0 until 2) {
                val crops = layer.crops[b] ?: continue
                counters.cropBytes += crops.cropInto(pixels, pixelsWidth, ox, oy)
                val arms = piece.arms(Branches[b])
                for (a in arms.indices) {
                    val rect = arms[a].rect
                    port.writeCrop(b * ArmsPerBranch + a, crops.buffer(a), rect.width, rect.height)
                    counters.cropWrites++
                }
            }
            lastOriginX = ox
            lastOriginY = oy
            cropsDirty = false
        }
        port.save()
        port.translate(piece.cropShiftX, piece.cropShiftY)
        val channels = piece.channels
        for (b in 0 until 2) {
            val branch = Branches[b]
            val count = piece.armCount(branch)
            for (a in 0 until count) {
                val meshW = piece.meshW(a, branch)
                val meshH = piece.meshH(a, branch)
                for (c in 0 until channels) {
                    val channel = if (channels == 1) BandChannel.Whole else ChannelOrder[c]
                    port.drawBitmapMesh(b * ArmsPerBranch + a, meshW, meshH, piece.verts(a, branch, c), channel)
                    counters.meshCalls++
                }
            }
        }
        port.restore()
    }
}
