package io.tedd.cmp.hig.glass.body

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix as AndroidMatrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.os.Build
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas

private const val CropSlotCount = 3
private const val MaxArms = 16
private const val ShaderCacheSize = 4

/** 채널 패스용 페인트: 표본 가중치 스케일·알파 상수 1 색필터 + 첫 표본은 `SRC`, 나머지는 `ADD`, 비트맵 필터링 켬. */
internal fun newChannelPaint(channel: BandChannel): Paint {
    val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    paint.isFilterBitmap = true
    paint.xfermode = PorterDuffXfermode(if (channel.add) PorterDuff.Mode.ADD else PorterDuff.Mode.SRC)
    if (channel.tap >= 0) paint.colorFilter = ColorMatrixColorFilter(ColorMatrix(channelColorMatrix(channel)))
    return paint
}

private class ShaderSlot(val shader: BitmapShader) {
    val linear = FloatArray(4).also { it.fill(Float.NaN) }
}

private class CropSlots {
    val bitmaps = arrayOfNulls<Bitmap>(CropSlotCount)
    var slot = -1
    var width = 0
    var height = 0
}

/**
 * [NativeCanvasPort] 의 `android.graphics` 구현. 셰이더·페인트·행렬·크롭 비트맵을 재사용해 프레임당 할당이 없고,
 * 비트맵 `recycle()` 는 부르지 않음. 셰이더는 비트맵마다 한 번만 만들고 로컬 행렬은 선형부(배율)가 바뀔 때만 갱신한다.
 * 프레임마다 움직이는 이동 t 는 로컬 행렬에 넣지 않고(`setLocalMatrix` 는 네이티브 셰이더를 다시 만든다) 사각형은 캔버스 이동,
 * 정점은 표본 좌표에서 t 를 빼는 방식으로 적용한다.
 */
internal class AndroidCanvasPort : NativeCanvasPort {
    private var canvas: Canvas? = null
    private val shaderCache = BitmapShaderCache<Bitmap, ShaderSlot>(ShaderCacheSize) {
        ShaderSlot(BitmapShader(it, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP))
    }
    private val local = AndroidMatrix()
    private val values = FloatArray(9)
    private val parts = FloatArray(6)
    private var texWork = FloatArray(0)
    private val rectPaint = Paint(Paint.FILTER_BITMAP_FLAG).also { it.isFilterBitmap = true }
    private val vertexPaints = Array(BandChannel.entries.size) { newChannelPaint(BandChannel.entries[it]) }
    private val meshPaints = Array(BandChannel.entries.size) { newChannelPaint(BandChannel.entries[it]) }
    private val crops = arrayOfNulls<CropSlots>(MaxArms)

    override fun begin(scope: DrawScope) {
        canvas = scope.drawContext.canvas.nativeCanvas
    }

    override fun end() {
        canvas = null
    }

    private fun bind(snap: SourceInput.Snapshot, matrix: Matrix): BitmapShader {
        val slot = shaderCache.get(snap.bitmap.asAndroidBitmap())
        val shader = slot.shader
        splitAffine(matrix, parts)
        val applied = slot.linear
        if (applied[0] != parts[0] || applied[1] != parts[1] || applied[2] != parts[2] || applied[3] != parts[3]) {
            values[0] = parts[0]
            values[1] = parts[1]
            values[2] = 0f
            values[3] = parts[2]
            values[4] = parts[3]
            values[5] = 0f
            values[6] = 0f
            values[7] = 0f
            values[8] = 1f
            local.setValues(values)
            shader.setLocalMatrix(local)
            applied[0] = parts[0]
            applied[1] = parts[1]
            applied[2] = parts[2]
            applied[3] = parts[3]
        }
        return shader
    }

    override fun drawShaderRect(snap: SourceInput.Snapshot, matrix: Matrix, width: Float, height: Float, alpha: Float) {
        val c = canvas ?: return
        val shader = bind(snap, matrix)
        if (rectPaint.shader !== shader) rectPaint.shader = shader
        rectPaint.alpha = (alpha.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
        val tx = parts[4]
        val ty = parts[5]
        c.save()
        c.translate(tx, ty)
        c.drawRect(-tx, -ty, width - tx, height - ty, rectPaint)
        c.restore()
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
        val c = canvas ?: return
        val paint = vertexPaints[channel.ordinal]
        val shader = bind(snap, matrix)
        if (paint.shader !== shader) paint.shader = shader
        val count = vertexCount * 2
        if (texWork.size < count) texWork = FloatArray(count)
        offsetPairs(texs, texWork, count, -parts[4], -parts[5])
        c.drawVertices(Canvas.VertexMode.TRIANGLES, count, verts, 0, texWork, 0, null, 0, indices, 0, indexCount, paint)
    }

    override fun readPixels(snap: SourceInput.Snapshot): IntArray {
        val bitmap = snap.bitmap.asAndroidBitmap()
        val readable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) {
            checkNotNull(bitmap.copy(Bitmap.Config.ARGB_8888, false)) { "스냅샷 되읽기 실패" }
        } else {
            bitmap
        }
        val out = IntArray(readable.width * readable.height)
        readable.getPixels(out, 0, readable.width, 0, 0, readable.width, readable.height)
        return out
    }

    override fun writeCrop(arm: Int, pixels: IntArray, width: Int, height: Int) {
        val slots = crops[arm] ?: CropSlots().also { crops[arm] = it }
        if (slots.width != width || slots.height != height) {
            slots.bitmaps.fill(null)
            slots.width = width
            slots.height = height
        }
        slots.slot = (slots.slot + 1) % CropSlotCount
        val bitmap = slots.bitmaps[slots.slot] ?: Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { slots.bitmaps[slots.slot] = it }
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
        bitmap.prepareToDraw()
    }

    override fun drawBitmapMesh(arm: Int, meshW: Int, meshH: Int, verts: FloatArray, channel: BandChannel) {
        val c = canvas ?: return
        val slots = crops[arm] ?: return
        val bitmap = slots.bitmaps[slots.slot] ?: return
        c.drawBitmapMesh(bitmap, meshW, meshH, verts, 0, null, 0, meshPaints[channel.ordinal])
    }

    private var readableOf: Bitmap? = null
    private var readable: Bitmap? = null
    private val lensBitmaps = arrayOfNulls<Bitmap>(CropSlotCount)
    private var lensSlot = -1
    private var lensW = 0
    private var lensH = 0
    private val lensPaint = Paint()

    override fun readRegion(snap: SourceInput.Snapshot, x: Int, y: Int, w: Int, h: Int, out: IntArray) {
        val bitmap = snap.bitmap.asAndroidBitmap()
        val source = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) {
            if (readableOf !== bitmap) {
                readable = checkNotNull(bitmap.copy(Bitmap.Config.ARGB_8888, false)) { "스냅샷 되읽기 실패" }
                readableOf = bitmap
            }
            checkNotNull(readable)
        } else {
            bitmap
        }
        source.getPixels(out, 0, w, x, y, w, h)
    }

    override fun drawLensPixels(pixels: IntArray, w: Int, h: Int, fresh: Boolean) {
        val c = canvas ?: return
        if (lensW != w || lensH != h) {
            lensBitmaps.fill(null)
            lensW = w
            lensH = h
            lensSlot = -1
        }
        if (fresh || lensSlot < 0) {
            lensSlot = (lensSlot + 1) % CropSlotCount
            val bitmap = lensBitmaps[lensSlot] ?: Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { lensBitmaps[lensSlot] = it }
            bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
            bitmap.prepareToDraw()
        }
        val bitmap = lensBitmaps[lensSlot] ?: return
        c.drawBitmap(bitmap, 0f, 0f, lensPaint)
    }

    override fun save() {
        canvas?.save()
    }

    override fun translate(dx: Float, dy: Float) {
        canvas?.translate(dx, dy)
    }

    override fun restore() {
        canvas?.restore()
    }
}
