package io.tedd.cmp.hig.glass.decoration

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.debug.GlassDebug
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.math.blurSigma
import io.tedd.cmp.hig.glass.shape.TileRasterizer
import io.tedd.cmp.hig.glass.shape.appendSegments
import io.tedd.cmp.hig.glass.shape.cornerExtension
import io.tedd.cmp.hig.glass.shape.cornerFootprint
import io.tedd.cmp.hig.glass.shape.outlineSegments
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign

/** 장식 종류. 바깥 그림자(F11), 안쪽 그림자(F12). 림(F10)은 코너 셀 구조의 [RimCache] 가 맡는다. */
@ExperimentalGlassApi
enum class DecorationKind { OuterShadow, InnerShadow }

/** 코너 하나의 양자화 값. r 은 4px 단위, 확장 비율은 1/16 단위. */
@ExperimentalGlassApi
data class DecorationCorner(val r: Int, val tW: Int, val tH: Int)

/**
 * 장식 타일 키. 반경 4px·확장 1/16·크기 계열 0.5px 양자화. 알파(π)는 키에 없고 그릴 때 곱함.
 * radius 는 그림자 반경, softness 는 키 호환용으로 0.
 */
@ExperimentalGlassApi
data class DecorationKey(
    val kind: DecorationKind,
    val tl: DecorationCorner,
    val tr: DecorationCorner,
    val br: DecorationCorner,
    val bl: DecorationCorner,
    val radius: Int,
    val softness: Int,
    val offsetX: Int,
    val offsetY: Int,
    val argb: Int,
)

private fun half(v: Float): Int = (v * 2f).roundToInt()

private fun corner(r: Float, w: Float, h: Float): DecorationCorner {
    val rq = (r / 4f).roundToInt()
    val px = rq * 4f
    return DecorationCorner(rq, (cornerExtension(px, w / 2f) * 16f).roundToInt(), (cornerExtension(px, h / 2f) * 16f).roundToInt())
}

/** 글래스 크기·반경(px)·장식 값(px)에서 양자화 키를 만듦. 반경은 0 ~ min(w, h)/2 로 자른 뒤 양자화. */
@ExperimentalGlassApi
fun decorationKey(
    kind: DecorationKind,
    w: Float,
    h: Float,
    radii: CornerRadii,
    radius: Float,
    softness: Float,
    offsetX: Float,
    offsetY: Float,
    argb: Int,
): DecorationKey {
    val m = max(min(w, h) / 2f, 0f)
    return DecorationKey(
        kind,
        corner(radii.tl.coerceIn(0f, m), w, h),
        corner(radii.tr.coerceIn(0f, m), w, h),
        corner(radii.br.coerceIn(0f, m), w, h),
        corner(radii.bl.coerceIn(0f, m), w, h),
        half(radius),
        half(softness),
        half(offsetX),
        half(offsetY),
        argb,
    )
}

/**
 * 타일 배치. 기준 단위는 px, 비트맵은 기준 × scale.
 * 가로·세로 inset 은 각 축 코너 발자국(+ 번짐 pad)이라 가늘고 긴 캡슐도 코너 조각이 눌리지 않고,
 * 모든 경계가 비트맵 화소 정수에 놓여 가운데 한 줄이 비트맵 1화소로 남는다.
 */
internal class TileSpec(
    val refWidth: Float,
    val refHeight: Float,
    val insetX: Float,
    val insetY: Float,
    val pad: Float,
    val scale: Float,
    val bitmapWidth: Int,
    val bitmapHeight: Int,
    val interiorWidth: Float,
    val interiorHeight: Float,
)

private fun corners(key: DecorationKey) = arrayOf(key.tl, key.tr, key.br, key.bl)

private fun ceilTo(v: Float, step: Int): Float = ceil(v / step) * step

internal fun tileSpec(key: DecorationKey): TileSpec {
    var footprintX = 0f
    var footprintY = 0f
    for (c in corners(key)) {
        val r = c.r * 4f
        footprintX = max(footprintX, cornerFootprint(r, c.tW / 16f))
        footprintY = max(footprintY, cornerFootprint(r, c.tH / 16f))
    }
    val radiusPx = key.radius / 2f
    val offset = max(abs(key.offsetX), abs(key.offsetY)) / 2f
    val rawPad: Float
    val reachIn: Float
    val scale: Float
    when (key.kind) {
        DecorationKind.OuterShadow -> {
            rawPad = ceil(2f * radiusPx + offset)
            reachIn = 0f
            scale = shadowScale(radiusPx)
        }
        DecorationKind.InnerShadow -> {
            rawPad = 0f
            reachIn = ceil(offset + 3f * blurSigma(radiusPx))
            scale = shadowScale(radiusPx)
        }
    }
    val step = (1f / scale).roundToInt()
    val pad = ceilTo(rawPad, step)
    val lx = ceilTo(max(footprintX, reachIn), step)
    val ly = ceilTo(max(footprintY, reachIn), step)
    val interiorW = 2f * lx + step
    val interiorH = 2f * ly + step
    val refW = interiorW + 2f * pad
    val refH = interiorH + 2f * pad
    return TileSpec(refW, refH, lx + pad, ly + pad, pad, scale, (refW * scale).roundToInt(), (refH * scale).roundToInt(), interiorW, interiorH)
}

private fun shadowScale(radiusPx: Float): Float {
    val sigma = blurSigma(radiusPx)
    return if (sigma >= 16f) 0.25f else if (sigma >= 8f) 0.5f else 1f
}

/** 가장 가까운 타일을 고를 때 번짐·오프셋 차이(반픽셀 단위) 한 칸의 비용. 코너 모양이 같은 타일을 먼저 고르도록 코너 거리보다 작게 둔다. */
private const val ParamWeight = 16

/** 가장 가까운 타일로 대신 그릴 수 있는 번짐·오프셋 차이(반픽셀 단위 합)의 상한. 넘으면 모양이 크게 달라 비워 둔다. */
private const val MaxParamDelta = 16

/** [a] 타일을 [b] 키의 대용으로 쓸 수 있는지. 오프셋 부호가 같고 번짐·오프셋 차이 합이 [MaxParamDelta] 이하일 때만 true. */
internal fun decorationParamsClose(a: DecorationKey, b: DecorationKey): Boolean =
    sign(a.offsetX.toFloat()) == sign(b.offsetX.toFloat()) && sign(a.offsetY.toFloat()) == sign(b.offsetY.toFloat()) &&
        abs(a.radius - b.radius) + abs(a.softness - b.softness) + abs(a.offsetX - b.offsetX) + abs(a.offsetY - b.offsetY) <= MaxParamDelta

private class Entry(val bitmap: ImageBitmap, val spec: TileSpec)

/**
 * 장식(그림자·림·안쪽 그림자) 알파 타일 캐시와 9분할 그리기.
 * 타일은 기준 사각형 하나를 키별 1회 워커에서 래스터(ALPHA_8, 색은 그릴 때 페인트로),
 * 크기 변화는 늘려 그리기, π 는 알파만 곱함. 새 키는 완성 전 가장 가까운 기존 타일로 그린다. π 에 따라 번짐·오프셋이 매 프레임 바뀌는 그림자도 같은 종류의 기존 타일이 있으면 비지 않는다.
 */
@ExperimentalGlassApi
class DecorationCache(
    private val rasterizer: TileRasterizer,
    private val mainScope: CoroutineScope,
    private val worker: CoroutineDispatcher,
    private val newPaint: () -> Paint = ::Paint,
) {
    private val tiles = HashMap<DecorationKey, Entry>()
    private val pending = HashSet<DecorationKey>()
    private val inbox = PublishInbox<DecorationKey, Entry>()
    private val paint by lazy(LazyThreadSafetyMode.NONE) { newPaint() }

    /** 래스터 결과가 아직 그리기 스레드로 반영되지 않은 키가 있는지. 정지 화면에서는 결과 도착이 다시 그리기를 일으키지 않아 노드가 이 값으로 재그리기를 이어 간다. */
    internal val hasPending: Boolean get() = pending.isNotEmpty()

    private var memoKey: DecorationKey? = null
    private var memoEntry: Entry? = null
    private var memoExact = false
    private var memoSize = Size.Unspecified
    private var sliceEntry: Entry? = null
    private var memoSlices = IntArray(0)
    private var memoCount = 0

    /** 지금까지 생성된 타일의 비트맵 바이트 합(ALPHA_8). */
    val bytes: Long get() {
        drain()
        return tiles.values.sumOf { it.spec.bitmapWidth.toLong() * it.spec.bitmapHeight }
    }

    fun draw(scope: DrawScope, size: Size, key: DecorationKey, alphaPi: Float) {
        if (!(size.width > 0f && size.height > 0f) || !(alphaPi > 0f)) return
        val entry = resolve(key) ?: return
        if (size != memoSize || entry !== sliceEntry) layoutSlices(size, entry)
        val color = Color(key.argb)
        paint.color = color.copy(alpha = color.alpha * alphaPi)
        val canvas = scope.drawContext.canvas
        val bitmap = entry.bitmap
        canvas.save()
        canvas.translate(-entry.spec.pad, -entry.spec.pad)
        for (i in 0 until memoCount) {
            val o = i * 8
            canvas.drawImageRect(
                image = bitmap,
                srcOffset = IntOffset(memoSlices[o], memoSlices[o + 1]),
                srcSize = IntSize(memoSlices[o + 2], memoSlices[o + 3]),
                dstOffset = IntOffset(memoSlices[o + 4], memoSlices[o + 5]),
                dstSize = IntSize(memoSlices[o + 6], memoSlices[o + 7]),
                paint = paint,
            )
        }
        canvas.restore()
    }

    private fun layoutSlices(size: Size, entry: Entry) {
        val spec = entry.spec
        val dst = Size(size.width + 2f * spec.pad, size.height + 2f * spec.pad)
        val pieces = nineSliceRects(dst, Size(spec.refWidth, spec.refHeight), spec.insetX, spec.insetY)
        val kx = entry.bitmap.width / spec.refWidth
        val ky = entry.bitmap.height / spec.refHeight
        if (memoSlices.size < pieces.size * 8) memoSlices = IntArray(pieces.size * 8)
        for ((i, p) in pieces.withIndex()) {
            val s = p.first
            val d = p.second
            val sl = (s.left * kx).roundToInt()
            val st = (s.top * ky).roundToInt()
            val dl = d.left.roundToInt()
            val dt = d.top.roundToInt()
            val o = i * 8
            memoSlices[o] = sl
            memoSlices[o + 1] = st
            memoSlices[o + 2] = (s.right * kx).roundToInt() - sl
            memoSlices[o + 3] = (s.bottom * ky).roundToInt() - st
            memoSlices[o + 4] = dl
            memoSlices[o + 5] = dt
            memoSlices[o + 6] = d.right.roundToInt() - dl
            memoSlices[o + 7] = d.bottom.roundToInt() - dt
        }
        memoCount = pieces.size
        memoSize = size
        sliceEntry = entry
    }

    /** 주어진 키의 타일을 미리 생성 요청. */
    fun prewarm(keys: List<DecorationKey>) {
        for (key in keys) request(key)
    }

    private fun resolve(key: DecorationKey): Entry? {
        if (key == memoKey && memoExact) return memoEntry
        drain()
        val exact = tiles[key]
        memoKey = key
        if (exact != null) {
            memoExact = true
            memoEntry = exact
            return exact
        }
        request(key)
        memoExact = false
        memoEntry = nearest(key)
        memoSize = Size.Unspecified
        return memoEntry
    }

    private fun nearest(key: DecorationKey): Entry? {
        var best: Entry? = null
        var bestCost = Int.MAX_VALUE
        for ((k, v) in tiles) {
            if (k.kind != key.kind || k.argb != key.argb || !decorationParamsClose(k, key)) continue
            val cost = distance(k.tl, key.tl) + distance(k.tr, key.tr) + distance(k.br, key.br) + distance(k.bl, key.bl) +
                ParamWeight * (abs(k.radius - key.radius) + abs(k.softness - key.softness) + abs(k.offsetX - key.offsetX) + abs(k.offsetY - key.offsetY))
            if (cost < bestCost) {
                bestCost = cost
                best = v
            }
        }
        return best
    }

    private fun distance(a: DecorationCorner, b: DecorationCorner) = abs(a.r - b.r) * 64 + abs(a.tW - b.tW) + abs(a.tH - b.tH)

    private fun drain() = inbox.drain { key, entry ->
        pending.remove(key)
        if (entry != null) {
            tiles[key] = entry
        }
    }

    private fun request(key: DecorationKey) {
        drain()
        if (key in tiles || !pending.add(key)) return
        val spec = tileSpec(key)
        mainScope.launch {
            val bitmap = guardedRaster({ inbox.post(key, null) }) {
                withContext(worker) {
                    rasterizer.alpha8(spec.bitmapWidth, spec.bitmapHeight) { rasterTile(this, key, spec) }
                }
            } ?: return@launch
            inbox.post(key, Entry(bitmap, spec))
            GlassDebug.counters.onTile(false)
        }
    }
}

private fun blurPaint(radius: Float): Paint {
    val p = Paint()
    p.isAntiAlias = true
    if (radius > 0f) p.setMaskBlur(radius)
    return p
}

private fun rasterTile(canvas: Canvas, key: DecorationKey, spec: TileSpec) {
    val cs = corners(key)
    val r = FloatArray(4) { cs[it].r * 4f }
    val tW = FloatArray(4) { cs[it].tW / 16f }
    val tH = FloatArray(4) { cs[it].tH / 16f }
    val outline = Path().also { it.appendSegments(outlineSegments(spec.interiorWidth, spec.interiorHeight, r, tW, tH)) }
    val radiusPx = key.radius / 2f
    val ox = key.offsetX / 2f
    val oy = key.offsetY / 2f
    canvas.scale(spec.scale, spec.scale)
    canvas.translate(spec.pad, spec.pad)
    when (key.kind) {
        DecorationKind.OuterShadow -> {
            canvas.save()
            canvas.translate(ox, oy)
            canvas.drawPath(outline, blurPaint(radiusPx))
            canvas.restore()
            val clear = Paint()
            clear.isAntiAlias = true
            clear.blendMode = BlendMode.Clear
            canvas.drawPath(outline, clear)
        }
        DecorationKind.InnerShadow -> {
            val shifted = Path().also { it.addPath(outline, Offset(ox, oy)) }
            val region = Path.combine(PathOperation.Difference, outline, shifted)
            canvas.drawPath(region, blurPaint(radiusPx))
            canvas.eraseOutside(outline, max(spec.interiorWidth, spec.interiorHeight))
        }
    }
}

/**
 * [outline] 바깥을 안티앨리어싱 Clear 로 지움. `clipPath` 는 Android 27 이하 소프트웨어 캔버스에서 안티앨리어싱이 없어 계단이 생기므로 대신 쓴다.
 * [extent] 는 outline 이 차지하는 한 변의 최대 길이.
 */
internal fun Canvas.eraseOutside(outline: Path, extent: Float) {
    val frame = Path().also { it.addRect(Rect(-1f, -1f, extent + 1f, extent + 1f)) }
    val outside = Path.combine(PathOperation.Difference, frame, outline)
    val clear = Paint()
    clear.isAntiAlias = true
    clear.blendMode = BlendMode.Clear
    drawPath(outside, clear)
}
