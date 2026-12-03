package io.tedd.cmp.hig.glass.snapshot

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Picture
import android.graphics.Shader
import android.os.Build
import android.util.Log
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import io.tedd.cmp.hig.glass.body.BandChannel
import io.tedd.cmp.hig.glass.body.newChannelPaint
import androidx.compose.ui.graphics.Color as ComposeColor

/** 스냅샷 비트맵 공급 방식. */
internal enum class CopyVariant { HardwareBitmap, SoftwareCopy }

/** 스냅샷 생성 때 블러·색을 굽는 방식. */
internal enum class BlurBake { RenderEffect, Cpu }

/** 탐침 검사 결과. null 은 해당 API 에서 검사하지 않았음. */
internal data class ProbeResult(
    val hardwarePixelsMatch: Boolean?,
    val colorFilterAddHonored: Boolean?,
    val blurBaked: Boolean?,
    val threw: Boolean,
) {
    companion object {
        val Unrun = ProbeResult(null, null, null, false)
        val Failed = ProbeResult(null, null, null, true)
    }
}

/** [chooseVariant]·[chooseBlurBake] 의 선택 묶음. */
internal data class ProbeChoice(val copy: CopyVariant, val blur: BlurBake)

/** 하드웨어 비트맵은 화소 일치와 채널 ADD 준수가 모두 확인되고 예외가 없을 때만. 그 밖은 소프트웨어 `copy`. */
internal fun chooseVariant(r: ProbeResult): CopyVariant =
    if (!r.threw && r.hardwarePixelsMatch == true && r.colorFilterAddHonored == true) CopyVariant.HardwareBitmap else CopyVariant.SoftwareCopy

/** `renderEffect` 블러가 구워짐이 확인되고 예외가 없을 때만 `RenderEffect`, 그 밖은 CPU 통일. */
internal fun chooseBlurBake(r: ProbeResult): BlurBake =
    if (!r.threw && r.blurBaked == true) BlurBake.RenderEffect else BlurBake.Cpu

internal fun choose(r: ProbeResult): ProbeChoice = ProbeChoice(chooseVariant(r), chooseBlurBake(r))

/**
 * 첫 사용 때 [probe] 를 한 번만 실행하고 선택을 보관. 예외는 소프트웨어 선택으로 흡수.
 * 메인 스레드 전용(동시 첫 호출 직렬화 없음).
 */
internal class LazyCapability(private val probe: suspend () -> ProbeResult) {
    private var cached: ProbeChoice? = null

    suspend fun choice(): ProbeChoice {
        cached?.let { return it }
        val result = try {
            probe()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            ProbeResult.Failed
        }
        return choose(result).also { cached = it }
    }
}

private const val Edge = 8
private const val Tolerance = 3

private fun pattern(): Bitmap {
    val bitmap = Bitmap.createBitmap(Edge, Edge, Bitmap.Config.ARGB_8888)
    for (y in 0 until Edge) for (x in 0 until Edge) bitmap.setPixel(x, y, Color.rgb(x * 32 + 16, y * 32 + 16, ((x + y) % 2) * 100 + 60))
    return bitmap
}

private fun close(a: Int, b: Int): Boolean =
    Math.abs(Color.red(a) - Color.red(b)) <= Tolerance &&
        Math.abs(Color.green(a) - Color.green(b)) <= Tolerance &&
        Math.abs(Color.blue(a) - Color.blue(b)) <= Tolerance

private fun sameAsPattern(result: Bitmap, expected: Bitmap): Boolean {
    for (y in 0 until Edge) for (x in 0 until Edge) if (!close(result.getPixel(x, y), expected.getPixel(x, y))) return false
    return true
}

private fun renderHardware(block: (Canvas) -> Unit): Bitmap {
    val picture = object : Picture() {
        override fun beginRecording(width: Int, height: Int): Canvas = Canvas()

        override fun endRecording() = Unit

        override fun getWidth(): Int = Edge

        override fun getHeight(): Int = Edge

        override fun requiresHardwareAcceleration(): Boolean = true

        override fun draw(canvas: Canvas) = block(canvas)
    }
    val hardware = Bitmap.createBitmap(picture, Edge, Edge, Bitmap.Config.HARDWARE)
    return checkNotNull(hardware.copy(Bitmap.Config.ARGB_8888, false)) { "탐침 되읽기 실패" }
}

private val QuadVerts = floatArrayOf(0f, 0f, Edge.toFloat(), 0f, Edge.toFloat(), Edge.toFloat(), 0f, Edge.toFloat())
private val QuadIndices = shortArrayOf(0, 1, 2, 0, 2, 3)

private fun drawQuad(canvas: Canvas, paint: Paint) {
    canvas.drawVertices(Canvas.VertexMode.TRIANGLES, QuadVerts.size, QuadVerts, 0, QuadVerts, 0, null, 0, QuadIndices, 0, QuadIndices.size, paint)
}

/**
 * 첫 R-Snapshot 글래스 attach 때 한 번 도는 기능 탐침(측정 아님). 8x8 알려진 패턴으로
 * (1) 하드웨어 비트맵 + `BitmapShader` + `drawVertices` 화소 일치, (2) 채널 색필터 + `ADD` 3채널 합성 준수,
 * (3) 31~32 층 `renderEffect` 블러가 `toImageBitmap` 결과에 구워지는지를 화소로 검사.
 * 실기기·에뮬레이터 검사는 리드 전용이며 호스트에서는 선택 함수만 시험한다.
 */
internal object CapabilityProbe {
    private const val Tag = "GlassProbe"

    suspend fun run(context: GraphicsContext): ProbeResult {
        var threw = false
        var hardware: Boolean? = null
        var colorFilter: Boolean? = null
        var blur: Boolean? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val expected = pattern()
                val source = checkNotNull(expected.copy(Bitmap.Config.HARDWARE, false)) { "하드웨어 사본 실패" }
                val shader = BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                val plain = Paint(Paint.FILTER_BITMAP_FLAG).also { it.shader = shader }
                hardware = sameAsPattern(renderHardware { drawQuad(it, plain) }, expected)
                val passes = arrayOf(BandChannel.Tap0, BandChannel.Tap1, BandChannel.Tap2, BandChannel.Tap3).map { newChannelPaint(it).also { p -> p.shader = shader } }
                colorFilter = sameAsPattern(renderHardware { c -> passes.forEach { drawQuad(c, it) } }, expected)
            } catch (e: Exception) {
                threw = true
                Log.w(Tag, "탐침 하드웨어 검사 예외", e)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                blur = blurBaked(context)
            } catch (e: Exception) {
                threw = true
                Log.w(Tag, "탐침 블러 검사 예외", e)
            }
        }
        val result = ProbeResult(hardware, colorFilter, blur, threw)
        Log.i(Tag, "탐침 결과 $result -> ${choose(result)}")
        return result
    }

    private suspend fun blurBaked(context: GraphicsContext): Boolean {
        val layer = context.createGraphicsLayer()
        try {
            layer.renderEffect = BlurEffect(2f, 2f, TileMode.Clamp)
            layer.record(Density(1f), LayoutDirection.Ltr, IntSize(Edge, Edge)) {
                drawRect(ComposeColor(1f, 1f, 1f, 1f), size = Size(Edge / 2f, Edge.toFloat()))
                drawRect(ComposeColor(0f, 0f, 0f, 1f), Offset(Edge / 2f, 0f), Size(Edge / 2f, Edge.toFloat()))
            }
            val image = layer.toImageBitmap()
            val buffer = IntArray(Edge * Edge)
            image.readPixels(buffer, 0, 0, Edge, Edge)
            val left = buffer[3] and 0xFF
            val right = buffer[4] and 0xFF
            return left < 250 && right > 5
        } finally {
            context.releaseGraphicsLayer(layer)
        }
    }
}
