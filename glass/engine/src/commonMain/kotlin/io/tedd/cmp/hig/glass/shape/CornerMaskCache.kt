package io.tedd.cmp.hig.glass.shape

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.body.CornerMaskSlots
import io.tedd.cmp.hig.glass.debug.GlassDebug
import io.tedd.cmp.hig.glass.decoration.PublishInbox
import io.tedd.cmp.hig.glass.decoration.guardedRaster
import io.tedd.cmp.hig.glass.math.CornerRadii
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

/** 알파 전용·ARGB 타일 래스터 계약. 호출은 항상 워커 디스패처에서만. */
@ExperimentalGlassApi
interface TileRasterizer {
    fun alpha8(w: Int, h: Int, draw: Canvas.() -> Unit): ImageBitmap
}

/** [ImageBitmap] 소프트웨어 캔버스에 그리는 기본 래스터. */
@ExperimentalGlassApi
object ImageBitmapRasterizer : TileRasterizer {
    override fun alpha8(w: Int, h: Int, draw: Canvas.() -> Unit): ImageBitmap =
        ImageBitmap(w, h, ImageBitmapConfig.Alpha8).also { androidx.compose.ui.graphics.Canvas(it).draw() }
}

private const val CornerCount = 4
private const val Tl = 0
private const val Tr = 1
private const val Br = 2
private const val Bl = 3
private const val MaxCross = 16
private const val MergedLayerArea = 1_000_000f

private fun packKey(rk: Int, twq: Int, thq: Int): Long = (rk.toLong() shl 16) or (twq.toLong() shl 8) or thq.toLong()
private fun keyR(k: Long): Int = (k shr 16).toInt()
private fun keyTw(k: Long): Int = ((k shr 8) and 0xFF).toInt()
private fun keyTh(k: Long): Int = (k and 0xFF).toInt()

/**
 * 연속 곡률 코너 알파 마스크 캐시와 합성기.
 * 키 = (반경 2px 양자화, tW·tH 1/16 양자화), 코너 4방향은 뒤집기로 공유. 래스터는 워커에서 키당 1회.
 * [mainScope] 는 결과를 받는 주 컨텍스트, [worker] 는 래스터 실행 디스패처.
 */
@ExperimentalGlassApi
class CornerMaskCache(
    private val rasterizer: TileRasterizer,
    private val mainScope: CoroutineScope,
    private val worker: CoroutineDispatcher,
    private val newPaint: () -> Paint = ::Paint,
) {
    private val masks = HashMap<Long, ImageBitmap>()
    private val pending = HashSet<Long>()
    private val inbox = PublishInbox<Long, ImageBitmap>()
    private val layerPaint by lazy(LazyThreadSafetyMode.NONE) { newPaint() }
    private val maskPaint by lazy(LazyThreadSafetyMode.NONE) { newPaint().also { it.blendMode = BlendMode.DstIn } }

    /** 래스터 결과가 아직 그리기 스레드로 반영되지 않은 키가 있는지. 정지 화면에서는 결과 도착이 다시 그리기를 일으키지 않아 노드가 이 값으로 재그리기를 이어 간다. */
    internal val hasPending: Boolean get() = pending.isNotEmpty()

    private var layoutW = Float.NaN
    private var layoutH = Float.NaN
    private val layoutRadii = FloatArray(CornerCount) { Float.NaN }
    private val active = BooleanArray(CornerCount)
    private val keys = LongArray(CornerCount)
    private val fx = IntArray(CornerCount)
    private val fy = IntArray(CornerCount)
    private val regionL = FloatArray(CornerCount)
    private val regionT = FloatArray(CornerCount)
    private val regionR = FloatArray(CornerCount)
    private val regionB = FloatArray(CornerCount)
    private val regionRects = arrayOfNulls<Rect>(CornerCount)
    private val cross = FloatArray(MaxCross * 4)
    private var crossCount = 0
    private val xs = FloatArray(6)
    private val ys = FloatArray(6)
    private val slotKey = LongArray(CornerCount) { -1L }
    private val slotMask = arrayOfNulls<ImageBitmap>(CornerCount)
    private val slotExact = BooleanArray(CornerCount)

    /**
     * 본체 층을 코너 `saveLayer` 4장 + 가운데 직접 재생으로 마스크해 그림.
     * 이웃한 코너 영역이 맞닿으면(캡슐·원) 맞닿은 경계가 소수 화소 이동 때 이음매로 비치므로 전체 한 장 `saveLayer` 에 코너 마스크 4개를 곱함.
     * 맞닿지 않아도 면적이 [MergedLayerArea] 이하이면 코너 4곳을 `saveLayer` 1장에 모으고 가운데는 레이어 밖 직접 재생, 초과면 코너마다 1장씩 씀.
     */
    fun drawMasked(scope: DrawScope, size: Size, radii: CornerRadii, body: GraphicsLayer) {
        drawMasked(scope, size, radii) { drawLayer(body) }
    }

    internal fun drawMasked(scope: DrawScope, size: Size, radii: CornerRadii, drawBody: DrawScope.() -> Unit) {
        val w = size.width
        val h = size.height
        if (!(w > 0f && h > 0f) || w.isInfinite() || h.isInfinite()) return
        updateLayout(w, h, radii)
        val canvas = scope.drawContext.canvas
        if (regionsTouch()) {
            canvas.saveLayer(Rect(0f, 0f, w, h), layerPaint)
            scope.drawBody()
            for (i in 0 until CornerCount) {
                if (!active[i]) continue
                val mask = resolveMask(i) ?: continue
                canvas.save()
                canvas.clipRect(regionL[i], regionT[i], regionR[i], regionB[i])
                drawMask(canvas, i, mask, w, h)
                canvas.restore()
            }
            canvas.restore()
            return
        }
        var layered = false
        val merged = w * h <= MergedLayerArea
        for (i in 0 until CornerCount) {
            if (!active[i]) continue
            val mask = resolveMask(i) ?: continue
            val bounds = regionRects[i] ?: continue
            if (!merged) canvas.saveLayer(bounds, layerPaint) else if (!layered) {
                canvas.saveLayer(Rect(0f, 0f, w, h), layerPaint)
                layered = true
            }
            canvas.save()
            canvas.clipRect(bounds.left, bounds.top, bounds.right, bounds.bottom)
            scope.drawBody()
            drawMask(canvas, i, mask, w, h)
            canvas.restore()
            if (!merged) canvas.restore()
        }
        if (layered) canvas.restore()
        for (c in 0 until crossCount) {
            canvas.save()
            canvas.clipRect(cross[c * 4], cross[c * 4 + 1], cross[c * 4 + 2], cross[c * 4 + 3])
            scope.drawBody()
            canvas.restore()
        }
    }

    private fun drawMask(canvas: Canvas, i: Int, mask: ImageBitmap, w: Float, h: Float) {
        canvas.save()
        val left = i == Tl || i == Bl
        val top = i == Tl || i == Tr
        canvas.translate(if (left) fx[i].toFloat() else w - fx[i], if (top) 0f else h)
        canvas.scale(if (left) -1f else 1f, if (top) 1f else -1f)
        canvas.drawImageRect(
            image = mask,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(mask.width, mask.height),
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(fx[i], fy[i]),
            paint = maskPaint,
        )
        canvas.restore()
    }

    private fun regionsTouch(): Boolean =
        active[Tl] && active[Tr] && regionR[Tl] >= regionL[Tr] ||
            active[Bl] && active[Br] && regionR[Bl] >= regionL[Br] ||
            active[Tl] && active[Bl] && regionB[Tl] >= regionT[Bl] ||
            active[Tr] && active[Br] && regionB[Tr] >= regionT[Br]

    /**
     * 셰이더 마스크 곱용으로 코너 4슬롯의 마스크·발자국을 채움. 키 정확 일치만 [CornerMaskSlots.exactBits] 에 표시되고
     * 미생성 키는 가장 가까운 마스크(없으면 null)로 대신하며 생성을 요청한다.
     */
    internal fun resolveSlots(size: Size, radii: CornerRadii, out: CornerMaskSlots) {
        out.exactBits = 0
        val w = size.width
        val h = size.height
        if (!(w > 0f && h > 0f) || w.isInfinite() || h.isInfinite()) {
            for (i in 0 until CornerCount) out.bitmap[i] = null
            return
        }
        updateLayout(w, h, radii)
        for (i in 0 until CornerCount) {
            val mask = if (active[i]) resolveMask(i) else null
            out.bitmap[i] = mask
            out.fx[i] = fx[i]
            out.fy[i] = fy[i]
            if (mask != null && slotExact[i]) out.exactBits = out.exactBits or (1 shl i)
        }
    }

    /** 주어진 반경 목록과 글래스 크기에서 쓰일 키를 attach 유휴에 미리 생성 요청. */
    fun prewarm(radii: List<CornerRadii>, size: Size) {
        val w = size.width
        val h = size.height
        if (!(w > 0f && h > 0f)) return
        val m = min(w, h) / 2f
        for (r in radii) {
            for (v in floatArrayOf(r.tl, r.tr, r.br, r.bl)) {
                val radius = v.coerceIn(0f, m)
                val rk = (radius / 2f).roundToInt()
                if (rk <= 0) continue
                val rq = rk * 2f
                request(packKey(rk, (cornerExtension(rq, w / 2f) * 16f).roundToInt(), (cornerExtension(rq, h / 2f) * 16f).roundToInt()))
            }
        }
    }

    private fun updateLayout(w: Float, h: Float, r: CornerRadii) {
        if (w == layoutW && h == layoutH && r.tl == layoutRadii[Tl] && r.tr == layoutRadii[Tr] && r.br == layoutRadii[Br] && r.bl == layoutRadii[Bl]) return
        layoutW = w
        layoutH = h
        layoutRadii[Tl] = r.tl
        layoutRadii[Tr] = r.tr
        layoutRadii[Br] = r.br
        layoutRadii[Bl] = r.bl
        val m = min(w, h) / 2f
        for (i in 0 until CornerCount) {
            val radius = layoutRadii[i].coerceIn(0f, m)
            val rk = if (radius > 0f) (radius / 2f).roundToInt() else 0
            active[i] = rk > 0
            if (!active[i]) {
                fx[i] = 0
                fy[i] = 0
                continue
            }
            val rq = rk * 2f
            val twq = (cornerExtension(rq, w / 2f) * 16f).roundToInt()
            val thq = (cornerExtension(rq, h / 2f) * 16f).roundToInt()
            keys[i] = packKey(rk, twq, thq)
            fx[i] = ceil(cornerFootprint(rq, twq / 16f)).toInt()
            fy[i] = ceil(cornerFootprint(rq, thq / 16f)).toInt()
        }
        var xEndTl = fx[Tl].toFloat()
        var xStartTr = w - fx[Tr]
        if (fx[Tl] + fx[Tr] > w) {
            xEndTl = floor(w / 2f)
            xStartTr = xEndTl
        }
        var xEndBl = fx[Bl].toFloat()
        var xStartBr = w - fx[Br]
        if (fx[Bl] + fx[Br] > w) {
            xEndBl = floor(w / 2f)
            xStartBr = xEndBl
        }
        var yEndTl = fy[Tl].toFloat()
        var yStartBl = h - fy[Bl]
        if (fy[Tl] + fy[Bl] > h) {
            yEndTl = floor(h / 2f)
            yStartBl = yEndTl
        }
        var yEndTr = fy[Tr].toFloat()
        var yStartBr = h - fy[Br]
        if (fy[Tr] + fy[Br] > h) {
            yEndTr = floor(h / 2f)
            yStartBr = yEndTr
        }
        setRegion(Tl, 0f, 0f, xEndTl, yEndTl)
        setRegion(Tr, xStartTr, 0f, w, yEndTr)
        setRegion(Br, xStartBr, yStartBr, w, h)
        setRegion(Bl, 0f, yStartBl, xEndBl, h)
        buildCross(w, h)
        for (i in 0 until CornerCount) {
            slotKey[i] = -1L
            slotMask[i] = null
        }
    }

    private fun setRegion(i: Int, l: Float, t: Float, r: Float, b: Float) {
        if (!active[i]) {
            regionL[i] = 0f
            regionT[i] = 0f
            regionR[i] = 0f
            regionB[i] = 0f
            regionRects[i] = null
            return
        }
        regionL[i] = l
        regionT[i] = t
        regionR[i] = r
        regionB[i] = b
        regionRects[i] = Rect(l, t, r, b)
    }

    private fun covered(cx: Float, cy: Float): Boolean {
        for (i in 0 until CornerCount) {
            if (active[i] && cx > regionL[i] && cx < regionR[i] && cy > regionT[i] && cy < regionB[i]) return true
        }
        return false
    }

    private fun sortedUnique(src: FloatArray, vararg values: Float) {
        for (i in values.indices) src[i] = values[i]
        for (i in 1 until 6) {
            val v = src[i]
            var j = i - 1
            while (j >= 0 && src[j] > v) {
                src[j + 1] = src[j]
                j--
            }
            src[j + 1] = v
        }
    }

    private fun buildCross(w: Float, h: Float) {
        sortedUnique(xs, 0f, regionR[Tl], regionR[Bl], regionL[Tr], regionL[Br], w)
        sortedUnique(ys, 0f, regionB[Tl], regionB[Tr], regionT[Bl], regionT[Br], h)
        crossCount = 0
        var prevStart = -1
        var prevCount = 0
        for (j in 0 until 5) {
            val y0 = ys[j]
            val y1 = ys[j + 1]
            if (y1 <= y0) continue
            val cy = (y0 + y1) / 2f
            val rowStart = crossCount
            var runStart = Float.NaN
            var runEnd = 0f
            for (i in 0 until 5) {
                val x0 = xs[i]
                val x1 = xs[i + 1]
                if (x1 <= x0) continue
                if (!covered((x0 + x1) / 2f, cy)) {
                    if (runStart.isNaN()) runStart = x0
                    runEnd = x1
                } else if (!runStart.isNaN()) {
                    pushRun(runStart, runEnd, y0, y1, prevStart, prevCount)
                    runStart = Float.NaN
                }
            }
            if (!runStart.isNaN()) pushRun(runStart, runEnd, y0, y1, prevStart, prevCount)
            prevStart = rowStart
            prevCount = crossCount - rowStart
        }
    }

    private fun pushRun(x0: Float, x1: Float, y0: Float, y1: Float, prevStart: Int, prevCount: Int) {
        if (x1 <= x0) return
        for (k in prevStart until prevStart + prevCount) {
            if (k >= 0 && cross[k * 4] == x0 && cross[k * 4 + 2] == x1 && cross[k * 4 + 3] == y0) {
                cross[k * 4 + 3] = y1
                return
            }
        }
        if (crossCount < MaxCross) {
            cross[crossCount * 4] = x0
            cross[crossCount * 4 + 1] = y0
            cross[crossCount * 4 + 2] = x1
            cross[crossCount * 4 + 3] = y1
            crossCount++
        }
    }

    private fun resolveMask(i: Int): ImageBitmap? {
        val key = keys[i]
        if (slotKey[i] == key && slotExact[i]) return slotMask[i]
        drain()
        val exact = masks[key]
        slotKey[i] = key
        if (exact != null) {
            slotMask[i] = exact
            slotExact[i] = true
            return exact
        }
        request(key)
        slotExact[i] = false
        slotMask[i] = nearest(key)
        return slotMask[i]
    }

    private fun nearest(key: Long): ImageBitmap? {
        var best: ImageBitmap? = null
        var bestCost = Int.MAX_VALUE
        for ((k, v) in masks) {
            val cost = abs(keyR(k) - keyR(key)) * 64 + abs(keyTw(k) - keyTw(key)) + abs(keyTh(k) - keyTh(key))
            if (cost < bestCost) {
                bestCost = cost
                best = v
            }
        }
        return best
    }

    private fun drain() = inbox.drain { key, bitmap ->
        pending.remove(key)
        if (bitmap != null) {
            masks[key] = bitmap
        }
    }

    private fun request(key: Long) {
        drain()
        if (key in masks || !pending.add(key)) return
        val rq = keyR(key) * 2f
        val twq = keyTw(key)
        val thq = keyTh(key)
        val tileW = ceil(cornerFootprint(rq, twq / 16f)).toInt()
        val tileH = ceil(cornerFootprint(rq, thq / 16f)).toInt()
        mainScope.launch {
            val bitmap = guardedRaster({ inbox.post(key, null) }) {
                withContext(worker) {
                    rasterizer.alpha8(tileW, tileH) { drawMaskTile(this, rq, twq / 16f, thq / 16f, tileW, tileH) }
                }
            } ?: return@launch
            inbox.post(key, bitmap)
            GlassDebug.counters.onTile(true)
        }
    }
}

private fun drawMaskTile(canvas: Canvas, radius: Float, tW: Float, tH: Float, tileW: Int, tileH: Int) {
    val path = continuousCornerPath(radius, tW, tH)
    val footprintW = cornerFootprint(radius, tW)
    val shift = tileW - footprintW
    path.lineTo(footprintW, tileH.toFloat())
    path.lineTo(-shift, tileH.toFloat())
    path.lineTo(-shift, 0f)
    path.close()
    val paint = Paint()
    paint.isAntiAlias = true
    canvas.translate(shift, 0f)
    canvas.drawPath(path, paint)
}
