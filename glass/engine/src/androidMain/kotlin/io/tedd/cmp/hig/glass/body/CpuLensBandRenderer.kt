package io.tedd.cmp.hig.glass.body

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Matrix
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.math.dispersionKappa
import io.tedd.cmp.hig.glass.math.dispersionWeights
import io.tedd.cmp.hig.glass.math.lensOffset
import io.tedd.cmp.hig.glass.math.radialTerms
import io.tedd.cmp.hig.glass.mesh.shaderMatrix
import io.tedd.cmp.hig.glass.snapshot.SnapPerf
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

private val TapOffsets = floatArrayOf(1f, 2f / 3f, 1f / 3f, 0f, -1f / 3f, -2f / 3f, -1f)

/**
 * Android 23~28 렌즈 본체. GL·AGSL 셰이더와 같은 식(`lensOffset`·`radialTerms`·7표본 분산·반경 채널별 연속 표집)을
 * 렌즈가 닿는 화소마다 CPU 에서 역방향 표집으로 계산해 한 장의 비트맵으로 그린다. 안쪽 항등은 셰이더 사각형 1회.
 * 변위는 세기·이득에 선형이라 키(크기·반경·깊이·분산·장)별로 단위 변위를 한 번만 계산하고 프레임마다 곱해 표집만 한다.
 * 스냅샷·위치·이득이 그대로면 직전 결과 비트맵을 다시 그리기만 한다.
 */
@OptIn(ExperimentalGlassApi::class)
internal class CpuLensBandRenderer(override val counters: BandCounters = BandCounters()) : BandRenderer {
    private val matrix = Matrix()
    private var params: BandParams? = null
    private var built: BandParams? = null
    private var count = 0
    private var index = IntArray(0)
    private var sx = FloatArray(0)
    private var sy = FloatArray(0)
    private var dx = FloatArray(0)
    private var dy = FloatArray(0)
    private var sg = FloatArray(0)
    private var maxReachX = 0f
    private var maxReachY = 0f
    private var region = IntArray(0)
    private var out = IntArray(0)
    private var regionW = 0
    private var regionH = 0
    private var regionX = 0
    private var regionY = 0
    private var lastBitmap: Any? = null
    private var lastTx = Float.NaN
    private var lastTy = Float.NaN
    private var lastScale = Float.NaN
    private var lastScaleY = Float.NaN
    private var lastGain = Float.NaN
    private var lastRx = Int.MIN_VALUE
    private var lastRy = Int.MIN_VALUE
    private var fr = 0f
    private var fg = 0f
    private var fb = 0f
    private var fa = 0f
    private val taps = Array(7) { FloatArray(4) }

    override fun update(params: BandParams) {
        this.params = params
    }

    private fun ensure(p: BandParams) {
        if (built == p) return
        val w = ceil(p.size.width).toInt()
        val h = ceil(p.size.height).toInt()
        if (w <= 0 || h <= 0) {
            count = 0
            built = p
            return
        }
        val cap = w * h
        if (index.size < cap) {
            index = IntArray(cap)
            sx = FloatArray(cap)
            sy = FloatArray(cap)
            dx = FloatArray(cap)
            dy = FloatArray(cap)
            sg = FloatArray(cap)
        }
        val hx = p.size.width / 2f
        val hy = p.size.height / 2f
        var n = 0
        var mx = 0f
        var my = 0f
        val field = p.field
        for (y in 0 until h) {
            for (x in 0 until w) {
                val px = x + 0.5f - hx
                val py = y + 0.5f - hy
                if (field != null) {
                    val t = radialTerms(px, py, hx, hy, p.radii, field, p.density, 1f)
                    index[n] = y * w + x
                    sx[n] = t.shift.x
                    sy[n] = t.shift.y
                    dx[n] = t.split.x
                    dy[n] = t.split.y
                    sg[n] = t.sigma
                    mx = max(mx, abs(t.shift.x) + abs(t.split.x) * 0.5f + t.sigma * RadialTailSigmas)
                    my = max(my, abs(t.shift.y) + abs(t.split.y) * 0.5f + t.sigma * RadialTailSigmas)
                    n++
                } else {
                    val su = lensOffset(px, py, hx, hy, p.radii, p.depth, 1f, p.bias)
                    if (su.x == 0f && su.y == 0f) continue
                    val k = if (p.dispersion) dispersionKappa(px, py, hx, hy) * p.dispersionGain else 0f
                    index[n] = y * w + x
                    sx[n] = su.x
                    sy[n] = su.y
                    dx[n] = su.x * k
                    dy[n] = su.y * k
                    mx = max(mx, abs(su.x) + abs(su.x * k))
                    my = max(my, abs(su.y) + abs(su.y * k))
                    n++
                }
            }
        }
        count = n
        maxReachX = mx
        maxReachY = my
        built = p
        counters.meshRebuilds++
        lastBitmap = null
    }

    override fun draw(port: NativeCanvasPort, snap: SourceInput.Snapshot, g: Offset, s14: Float, pivot: Offset, amplitude: Float, alpha: Float, s14y: Float) {
        val p = params ?: return
        shaderMatrix(g, snap.origin, snap.scale, s14, pivot, matrix, s14y)
        val t = SnapPerf.begin("lens.rect")
        port.drawShaderRect(snap, matrix, p.size.width, p.size.height, alpha)
        SnapPerf.end("lens.rect", t)
        counters.rects++
        if (alpha < 1f || quantizePi(amplitude) == 0) return
        try {
            drawLens(port, snap, p, s14, s14y)
        } catch (e: OutOfMemoryError) {
            releaseBuffers()
        }
    }

    /** 힙이 모자라 렌즈 버퍼를 만들지 못한 프레임은 안쪽 항등만 남기고 버퍼를 비워 다음 프레임에 다시 시도한다. */
    private fun releaseBuffers() {
        built = null
        index = IntArray(0)
        sx = FloatArray(0)
        sy = FloatArray(0)
        dx = FloatArray(0)
        dy = FloatArray(0)
        sg = FloatArray(0)
        region = IntArray(0)
        out = IntArray(0)
        wt = FloatArray(0)
        wtBuilt = null
        lastBitmap = null
        count = 0
    }

    private fun drawLens(port: NativeCanvasPort, snap: SourceInput.Snapshot, p: BandParams, s14: Float, s14y: Float) {
        val field = p.field
        val gain = if (field != null) p.fieldGain else p.amount
        if (!(gain != 0f)) return
        val te = SnapPerf.begin("lens.ensure")
        ensure(p)
        SnapPerf.end("lens.ensure", te)
        if (count == 0) return
        val w = ceil(p.size.width).toInt()
        val h = ceil(p.size.height).toInt()
        val scx = snap.scale * (if (s14 > 0f) s14 else 1f)
        val scy = snap.scale * (if (s14y > 0f) s14y else 1f)
        val v = matrix.values
        val tx = v[12]
        val ty = v[13]
        val bw = snap.bitmap.width
        val bh = snap.bitmap.height
        val rx0 = max(floor((-maxReachX * abs(gain) - 2f - tx) * scx).toInt() - 1, 0)
        val ry0 = max(floor((-maxReachY * abs(gain) - 2f - ty) * scy).toInt() - 1, 0)
        val rx1 = min(ceil((w + maxReachX * abs(gain) + 2f - tx) * scx).toInt() + 2, bw)
        val ry1 = min(ceil((h + maxReachY * abs(gain) + 2f - ty) * scy).toInt() + 2, bh)
        if (rx1 <= rx0 || ry1 <= ry0) return
        val fresh = snap.bitmap !== lastBitmap || tx != lastTx || ty != lastTy || scx != lastScale || scy != lastScaleY || gain != lastGain || rx0 != lastRx || ry0 != lastRy
        if (SnapPerf.enabled) android.util.Log.i("cmphig-perf", "sp lens fresh=$fresh tx=$tx ty=$ty bmp=${System.identityHashCode(snap.bitmap) and 0xfff}")
        if (fresh) {
            val tf = SnapPerf.begin("lens.fresh")
            regionW = rx1 - rx0
            regionH = ry1 - ry0
            regionX = rx0
            regionY = ry0
            if (region.size < regionW * regionH) region = IntArray(regionW * regionH)
            port.readRegion(snap, rx0, ry0, regionW, regionH, region)
            counters.pixelReads++
            if (out.size < w * h) out = IntArray(w * h)
            java.util.Arrays.fill(out, 0, w * h, 0)
            if (field != null) sampleField(w, gain, tx, ty, scx, scy) else sampleLens(w, gain, tx, ty, scx, scy, p.dispersion)
            lastBitmap = snap.bitmap
            lastTx = tx
            lastTy = ty
            lastScale = scx
            lastScaleY = scy
            lastGain = gain
            lastRx = rx0
            lastRy = ry0
            SnapPerf.end("lens.fresh", tf, "g${System.identityHashCode(this) and 0xfff} ${w}x$h n=$count region=${regionW}x$regionH")
        }
        val td = SnapPerf.begin("lens.upload")
        port.drawLensPixels(out, w, h, fresh)
        SnapPerf.end("lens.upload", td)
    }

    private fun fetch(bx: Float, by: Float) {
        val fx = bx - 0.5f - regionX
        val fy = by - 0.5f - regionY
        val x0f = floor(fx)
        val y0f = floor(fy)
        val ax = fx - x0f
        val ay = fy - y0f
        val x0 = min(max(x0f.toInt(), 0), regionW - 1)
        val y0 = min(max(y0f.toInt(), 0), regionH - 1)
        val x1 = min(x0 + 1, regionW - 1)
        val y1 = min(y0 + 1, regionH - 1)
        val c00 = region[y0 * regionW + x0]
        val c10 = region[y0 * regionW + x1]
        val c01 = region[y1 * regionW + x0]
        val c11 = region[y1 * regionW + x1]
        val w00 = (1f - ax) * (1f - ay)
        val w10 = ax * (1f - ay)
        val w01 = (1f - ax) * ay
        val w11 = ax * ay
        fa = (c00 ushr 24) * w00 + (c10 ushr 24) * w10 + (c01 ushr 24) * w01 + (c11 ushr 24) * w11
        fr = ((c00 shr 16) and 0xFF) * w00 + ((c10 shr 16) and 0xFF) * w10 + ((c01 shr 16) and 0xFF) * w01 + ((c11 shr 16) and 0xFF) * w11
        fg = ((c00 shr 8) and 0xFF) * w00 + ((c10 shr 8) and 0xFF) * w10 + ((c01 shr 8) and 0xFF) * w01 + ((c11 shr 8) and 0xFF) * w11
        fb = (c00 and 0xFF) * w00 + (c10 and 0xFF) * w10 + (c01 and 0xFF) * w01 + (c11 and 0xFF) * w11
    }

    private fun pack(r: Float, g: Float, b: Float, a: Float): Int =
        ((a + 0.5f).toInt().coerceIn(0, 255) shl 24) or ((r + 0.5f).toInt().coerceIn(0, 255) shl 16) or
            ((g + 0.5f).toInt().coerceIn(0, 255) shl 8) or (b + 0.5f).toInt().coerceIn(0, 255)

    private fun sampleLens(w: Int, amount: Float, tx: Float, ty: Float, scx: Float, scy: Float, dispersion: Boolean) {
        val weights = dispersionWeights()
        for (i in 0 until count) {
            val idx = index[i]
            val x = idx % w
            val y = idx / w
            val cx = x + 0.5f + sx[i] * amount
            val cy = y + 0.5f + sy[i] * amount
            if (!dispersion) {
                fetch((cx - tx) * scx, (cy - ty) * scy)
                out[idx] = pack(fr, fg, fb, fa)
                continue
            }
            val ddx = dx[i] * amount
            val ddy = dy[i] * amount
            for (j in 0 until 7) {
                fetch((cx + TapOffsets[j] * ddx - tx) * scx, (cy + TapOffsets[j] * ddy - ty) * scy)
                val t = taps[j]
                t[0] = fr
                t[1] = fg
                t[2] = fb
                t[3] = fa
            }
            var r = 0f
            var gg = 0f
            var b = 0f
            var a = 0f
            for (j in 0 until 7) {
                r += weights[0][j] * taps[j][0]
                gg += weights[1][j] * taps[j][1]
                b += weights[2][j] * taps[j][2]
                a += weights[3][j] * taps[j][3]
            }
            out[idx] = pack(r, gg, b, a)
        }
    }

    private var wt = FloatArray(0)
    private var lineStep = FloatArray(0)
    private var lineEx = FloatArray(0)
    private var lineEy = FloatArray(0)
    private var wtGain = Float.NaN
    private var wtBuilt: BandParams? = null

    private fun prepareField(gain: Float) {
        if (wtBuilt === built && wtGain == gain) return
        if (wt.size < count * RadialTapCount * 3) wt = FloatArray(count * RadialTapCount * 3)
        if (lineStep.size < count) {
            lineStep = FloatArray(count)
            lineEx = FloatArray(count)
            lineEy = FloatArray(count)
        }
        for (i in 0 until count) {
            val vx = dx[i] * gain
            val vy = dy[i] * gain
            val vl = sqrt(vx * vx + vy * vy)
            val a = 0.5f * vl
            val sig = max(sg[i] * gain, RadialSigmaFloor * a)
            val reach = a + RadialTailSigmas * sig
            if (reach < RadialMinReach) {
                lineStep[i] = -1f
                continue
            }
            lineEx[i] = if (vl > 0.0001f) vx / vl else 1f
            lineEy[i] = if (vl > 0.0001f) vy / vl else 0f
            val step = reach / RadialTapHalf
            lineStep[i] = step
            val inv = 1f / max(sig, 0.05f)
            var wr = 0f
            var wg = 0f
            var wb = 0f
            val base = i * RadialTapCount * 3
            for (k in 0 until RadialTapCount) {
                val xk = (k - RadialTapHalf) * step
                val qr = (xk - a) * inv
                val qg = xk * inv
                val qb = (xk + a) * inv
                val w0 = exp(-0.5f * qr * qr)
                val w1 = exp(-0.5f * qg * qg)
                val w2 = exp(-0.5f * qb * qb)
                wt[base + k * 3] = w0
                wt[base + k * 3 + 1] = w1
                wt[base + k * 3 + 2] = w2
                wr += w0
                wg += w1
                wb += w2
            }
            val ir = 1f / wr
            val ig = 1f / wg
            val ib = 1f / wb
            for (k in 0 until RadialTapCount) {
                wt[base + k * 3] *= ir
                wt[base + k * 3 + 1] *= ig
                wt[base + k * 3 + 2] *= ib
            }
        }
        wtBuilt = built
        wtGain = gain
    }

    private fun sampleField(w: Int, gain: Float, tx: Float, ty: Float, scx: Float, scy: Float) {
        prepareField(gain)
        for (i in 0 until count) {
            val idx = index[i]
            val x = idx % w
            val y = idx / w
            val cx = x + 0.5f + sx[i] * gain
            val cy = y + 0.5f + sy[i] * gain
            val step = lineStep[i]
            if (step < 0f) {
                fetch((cx - tx) * scx, (cy - ty) * scy)
                out[idx] = pack(fr, fg, fb, fa)
                continue
            }
            val ex = lineEx[i] * step
            val ey = lineEy[i] * step
            var sr = 0f
            var sgg = 0f
            var sb = 0f
            var aa = 0f
            val base = i * RadialTapCount * 3
            for (k in 0 until RadialTapCount) {
                val o = (k - RadialTapHalf).toFloat()
                fetch((cx + ex * o - tx) * scx, (cy + ey * o - ty) * scy)
                val w1 = wt[base + k * 3 + 1]
                sr += wt[base + k * 3] * fr
                sgg += w1 * fg
                sb += wt[base + k * 3 + 2] * fb
                aa += w1 * fa
            }
            out[idx] = pack(sr, sgg, sb, aa)
        }
    }
}
