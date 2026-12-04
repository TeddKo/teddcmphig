package io.tedd.cmp.hig.glass.decoration

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.SweepGradientShader
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.debug.GlassDebug
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.math.blurSigma
import io.tedd.cmp.hig.glass.model.RimStyle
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
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private const val Corners = 4
private const val Tl = 0
private const val Tr = 1
private const val Br = 2
private const val Bl = 3
private const val SampleStepDegrees = 9
private const val Diagonal = 0.70710678f
private val FlipX = floatArrayOf(1f, -1f, -1f, 1f)
private val FlipY = floatArrayOf(1f, 1f, -1f, -1f)

/** 코너 하나의 림 알파 셀 키. 반경은 4px, 확장은 1/16, 폭·소프트니스는 0.5px 단위. */
@ExperimentalGlassApi
data class RimCellKey(val r: Int, val tW: Int, val tH: Int, val width: Int, val softness: Int)

private class RimCell(val bitmap: ImageBitmap, val l: Int)

private fun rad(deg: Float): Float = deg * 0.017453292f

/** F10 세기: [d] = n·ℓ 에서 스타일별 색(프리멀티 아닌 색 + 알파). Lit 와 Ambient 는 |d| 에 비례하고 Flat 은 상수. */
private fun rimColor(style: RimStyle, d: Float, shade: Color = Color(0f, 0f, 0f), lit: Color = Color(1f, 1f, 1f)): Color = when (style) {
    RimStyle.Lit, RimStyle.LitOver -> Color(1f, 1f, 1f, 0.5f * abs(d))
    RimStyle.Ambient -> if (d >= 0f) lit.copy(alpha = 0.38f * abs(d)) else shade.copy(alpha = 0.38f * abs(d))
    RimStyle.Flat -> Color(1f, 1f, 1f, 0.38f)
}

/**
 * 코너 프레임(글래스 모서리 기준, 안쪽이 +x·+y) 의 점이 코어 모서리(ρ, ρ) 에서 본 각 [thetaDegrees](화면 좌표 시계 방향, 0 = +x)일 때의 림 색.
 * 바깥 법선은 각 방향이고 [corner] 의 뒤집기 부호로 글래스 좌표로 옮긴 뒤 빛 방향 ℓ = (cos 45°, sin 45°) 와 내적한다.
 */
internal fun rimCornerColor(style: RimStyle, corner: Int, thetaDegrees: Float, shade: Color = Color(0f, 0f, 0f), lit: Color = Color(1f, 1f, 1f)): Color {
    val t = rad(thetaDegrees)
    val d = Diagonal * (FlipX[corner] * cos(t) + FlipY[corner] * sin(t))
    return rimColor(style, d, shade, lit)
}

/** 변 [edge](0 위, 1 왼쪽, 2 아래, 3 오른쪽) 의 림 색. 법선이 축 방향이라 |d| 는 √½. */
internal fun rimEdgeColor(style: RimStyle, edge: Int, shade: Color = Color(0f, 0f, 0f), lit: Color = Color(1f, 1f, 1f)): Color =
    rimColor(style, if (edge == 0 || edge == 1) -Diagonal else Diagonal, shade, lit)

private class RimShade(val colors: List<Color>, val stops: List<Float>)

private fun buildShade(style: RimStyle, corner: Int, shade: Color, lit: Color): RimShade {
    val colors = ArrayList<Color>(20)
    val stops = ArrayList<Float>(20)
    fun add(deg: Float, c: Color) {
        colors += c
        stops += deg / 360f
    }
    val at270 = rimCornerColor(style, corner, 270f, shade, lit)
    val at180 = rimCornerColor(style, corner, 180f, shade, lit)
    add(0f, at270)
    add(90f, at270)
    add(90f, at180)
    var deg = 180
    while (deg <= 270) {
        add(deg.toFloat(), rimCornerColor(style, corner, deg.toFloat(), shade, lit))
        deg += SampleStepDegrees
    }
    add(360f, at270)
    return RimShade(colors, stops)
}

/** 스윕 그라디언트 셰이더 생성 시임. 호스트 시험은 null 을 돌려주는 대역을 쓴다. */
internal fun interface RimShaderMaker {
    fun make(center: Offset, colors: List<Color>, stops: List<Float>): Shader?
}

private val DefaultShaderMaker = RimShaderMaker { center, colors, stops -> SweepGradientShader(center, colors, stops) }

private fun insetSize(size: Size, inset: Float): Size = Size(max(size.width - 2f * inset, 0f), max(size.height - 2f * inset, 0f))

private fun insetRadii(r: CornerRadii, inset: Float): CornerRadii =
    CornerRadii(max(r.tl - inset, 0f), max(r.tr - inset, 0f), max(r.br - inset, 0f), max(r.bl - inset, 0f))

private fun halfUnits(v: Float): Int = (v * 2f).roundToInt()

/**
 * 림(F10) 코너 셀 캐시와 그리기. 알파 셀은 코너 모양(반경 4px·확장 1/16)과 폭·소프트니스별로 하나이고 네 코너가 뒤집어 공유하며
 * 장면 한 개당 메모리가 전체 타일 대비 코너 셀 수준으로 줄어든다. 변 8조각 중 4개는 셀의 가장자리 1px 줄을 늘려 그린다.
 * 방향 세기는 코너마다 스윕 그라디언트 셰이더를 페인트에 걸어 알파 셀에 곱하고(ALPHA_8 은 페인트 셰이더로 채색), 변은 축 법선 상수색이다.
 * 셰이더는 (스타일, ρ=min(w,h)/2 1px) 키로 한 번만 만든다. 래스터는 워커에서 키당 1회.
 */
@ExperimentalGlassApi
class RimCache internal constructor(
    private val rasterizer: TileRasterizer,
    private val mainScope: CoroutineScope,
    private val worker: CoroutineDispatcher,
    private val newPaint: () -> Paint = ::Paint,
    private val shaderMaker: RimShaderMaker = DefaultShaderMaker,
) {
    constructor(
        rasterizer: TileRasterizer,
        mainScope: CoroutineScope,
        worker: CoroutineDispatcher,
        newPaint: () -> Paint = ::Paint,
    ) : this(rasterizer, mainScope, worker, newPaint, DefaultShaderMaker)

    private val cells = HashMap<RimCellKey, RimCell>()
    private val pending = HashSet<RimCellKey>()
    private val inbox = PublishInbox<RimCellKey, RimCell>()
    private val paint by lazy(LazyThreadSafetyMode.NONE) { newPaint() }

    /** 래스터 결과가 아직 그리기 스레드로 반영되지 않은 키가 있는지. 정지 화면에서는 결과 도착이 다시 그리기를 일으키지 않아 노드가 이 값으로 재그리기를 이어 간다. */
    internal val hasPending: Boolean get() = pending.isNotEmpty()

    private var memoSize = Size.Unspecified
    private val memoRadii = FloatArray(Corners) { Float.NaN }
    private var memoWidth = Float.NaN
    private var memoSoftness = Float.NaN
    private val memoCells = arrayOfNulls<RimCell>(Corners)
    private val memoExact = BooleanArray(Corners)
    private val memoKeys = arrayOfNulls<RimCellKey>(Corners)
    private var rimAlpha = 1f

    private val shaders = arrayOfNulls<Shader>(Corners)
    private var shadeStyle: RimStyle? = null
    private var shadeDark = Color(0f, 0f, 0f)
    private var shadeLit = Color(1f, 1f, 1f)
    private var shadeRho = -1
    private var shadersBuilt = false

    /** 지금까지 생성된 셀 비트맵 바이트 합(ALPHA_8). */
    val bytes: Long get() {
        drain()
        return cells.values.sumOf { it.l.toLong() * it.l }
    }

    fun draw(
        scope: DrawScope,
        size: Size,
        radii: CornerRadii,
        width: Float,
        softness: Float,
        style: RimStyle,
        alpha: Float,
        insetPx: Float = 0f,
        shade: Color = Color(0f, 0f, 0f),
        lit: Color = Color(1f, 1f, 1f),
    ) {
        if (insetPx > 0f) {
            val canvas = scope.drawContext.canvas
            canvas.save()
            canvas.translate(insetPx, insetPx)
            draw(scope, insetSize(size, insetPx), insetRadii(radii, insetPx), width, softness, style, alpha, 0f, shade, lit)
            canvas.restore()
            return
        }
        val w = size.width
        val h = size.height
        if (!(w > 0f && h > 0f) || w.isInfinite() || h.isInfinite() || !(width > 0f) || !(alpha > 0f)) return
        val minDim = min(w, h)
        val band = ceil(min(width, minDim / 2f))
        resolve(size, radii, band, softness)
        val tl = memoCells[Tl] ?: return
        val tr = memoCells[Tr] ?: return
        val br = memoCells[Br] ?: return
        val bl = memoCells[Bl] ?: return
        ensureShaders(style, (minDim / 2f).roundToInt(), shade, lit)
        paint.blendMode = if (style == RimStyle.Ambient || style == RimStyle.LitOver) BlendMode.SrcOver else BlendMode.Plus
        rimAlpha = alpha
        val canvas = scope.drawContext.canvas
        val xTl = min(tl.l.toFloat(), w / 2f).toInt()
        val xTr = min(tr.l.toFloat(), w / 2f).toInt()
        val xBr = min(br.l.toFloat(), w / 2f).toInt()
        val xBl = min(bl.l.toFloat(), w / 2f).toInt()
        val yTl = min(tl.l.toFloat(), h / 2f).toInt()
        val yTr = min(tr.l.toFloat(), h / 2f).toInt()
        val yBr = min(br.l.toFloat(), h / 2f).toInt()
        val yBl = min(bl.l.toFloat(), h / 2f).toInt()
        corner(canvas, Tl, tl, xTl, yTl, 0f, 0f)
        corner(canvas, Tr, tr, xTr, yTr, w, 0f)
        corner(canvas, Br, br, xBr, yBr, w, h)
        corner(canvas, Bl, bl, xBl, yBl, 0f, h)
        strip(canvas, style, shade, lit, 0, tl, true, xTl.toFloat(), 0f, w - xTl - xTr, 0f, false, false)
        strip(canvas, style, shade, lit, 1, tl, false, 0f, yTl.toFloat(), 0f, h - yTl - yBl, false, false)
        strip(canvas, style, shade, lit, 2, bl, true, xBl.toFloat(), h, w - xBl - xBr, 0f, false, true)
        strip(canvas, style, shade, lit, 3, tr, false, w, yTr.toFloat(), 0f, h - yTr - yBr, true, false)
    }

    private fun corner(canvas: Canvas, index: Int, cell: RimCell, cw: Int, ch: Int, ax: Float, ay: Float) {
        if (cw <= 0 || ch <= 0) return
        paint.color = Color(1f, 1f, 1f, rimAlpha)
        paint.shader = shaders[index]
        canvas.save()
        canvas.translate(ax, ay)
        canvas.scale(FlipX[index], FlipY[index])
        canvas.drawImageRect(cell.bitmap, IntOffset.Zero, IntSize(cw, ch), IntOffset.Zero, IntSize(cw, ch), paint)
        canvas.restore()
    }

    private fun strip(
        canvas: Canvas,
        style: RimStyle,
        shade: Color,
        lit: Color,
        edge: Int,
        cell: RimCell,
        alongX: Boolean,
        ax: Float,
        ay: Float,
        spanW: Float,
        spanH: Float,
        flipX: Boolean,
        flipY: Boolean,
    ) {
        val length = if (alongX) spanW else spanH
        if (!(length > 0f)) return
        paint.shader = null
        val edgeColor = rimEdgeColor(style, edge, shade, lit)
        paint.color = edgeColor.copy(alpha = edgeColor.alpha * rimAlpha)
        val l = cell.l
        canvas.save()
        canvas.translate(ax, ay)
        canvas.scale(if (flipX) -1f else 1f, if (flipY) -1f else 1f)
        if (alongX) {
            canvas.drawImageRect(cell.bitmap, IntOffset(l - 1, 0), IntSize(1, l), IntOffset.Zero, IntSize(length.roundToInt(), l), paint)
        } else {
            canvas.drawImageRect(cell.bitmap, IntOffset(0, l - 1), IntSize(l, 1), IntOffset.Zero, IntSize(l, length.roundToInt()), paint)
        }
        canvas.restore()
    }

    private fun ensureShaders(style: RimStyle, rho: Int, shade: Color, lit: Color) {
        if (shadersBuilt && shadeStyle == style && shadeRho == rho && shadeDark == shade && shadeLit == lit) return
        val center = Offset(rho.toFloat(), rho.toFloat())
        for (i in 0 until Corners) {
            val built = buildShade(style, i, shade, lit)
            shaders[i] = shaderMaker.make(center, built.colors, built.stops)
        }
        shadeStyle = style
        shadeDark = shade
        shadeLit = lit
        shadeRho = rho
        shadersBuilt = true
    }

    private fun resolve(size: Size, radii: CornerRadii, band: Float, softness: Float) {
        if (size == memoSize && radii.tl == memoRadii[Tl] && radii.tr == memoRadii[Tr] && radii.br == memoRadii[Br] &&
            radii.bl == memoRadii[Bl] && band == memoWidth && softness == memoSoftness && allExact()
        ) {
            return
        }
        drain()
        memoSize = size
        memoRadii[Tl] = radii.tl
        memoRadii[Tr] = radii.tr
        memoRadii[Br] = radii.br
        memoRadii[Bl] = radii.bl
        memoWidth = band
        memoSoftness = softness
        val m = max(min(size.width, size.height) / 2f, 0f)
        for (i in 0 until Corners) {
            val r = memoRadii[i].coerceIn(0f, m)
            val rq = (r / 4f).roundToInt()
            val px = rq * 4f
            val key = cellKey(size, r, band, softness)
            memoKeys[i] = key
            val exact = cells[key]
            memoExact[i] = exact != null
            memoCells[i] = exact ?: run {
                request(key)
                nearest(key)
            }
        }
    }

    private fun cellKey(size: Size, radius: Float, band: Float, softness: Float): RimCellKey {
        val rq = (radius / 4f).roundToInt()
        val px = rq * 4f
        return RimCellKey(
            rq,
            (cornerExtension(px, size.width / 2f) * 16f).roundToInt(),
            (cornerExtension(px, size.height / 2f) * 16f).roundToInt(),
            halfUnits(band),
            halfUnits(softness),
        )
    }

    /** 주어진 반경 목록·크기·림 값(px)에서 쓰일 셀 키를 미리 생성 요청. */
    fun prewarm(size: Size, radii: List<CornerRadii>, width: Float, softness: Float, insetPx: Float = 0f) {
        if (insetPx > 0f) {
            prewarm(insetSize(size, insetPx), radii.map { insetRadii(it, insetPx) }, width, softness)
            return
        }
        val w = size.width
        val h = size.height
        if (!(w > 0f && h > 0f) || w.isInfinite() || h.isInfinite() || !(width > 0f)) return
        val minDim = min(w, h)
        val band = ceil(min(width, minDim / 2f))
        val m = minDim / 2f
        for (r in radii) {
            for (v in floatArrayOf(r.tl, r.tr, r.br, r.bl)) request(cellKey(size, v.coerceIn(0f, m), band, softness))
        }
    }

    private fun allExact(): Boolean {
        for (i in 0 until Corners) if (!memoExact[i]) return false
        return true
    }

    private fun nearest(key: RimCellKey): RimCell? {
        var best: RimCell? = null
        var bestCost = Int.MAX_VALUE
        for ((k, v) in cells) {
            if (k.width != key.width || k.softness != key.softness) continue
            val cost = abs(k.r - key.r) * 64 + abs(k.tW - key.tW) + abs(k.tH - key.tH)
            if (cost < bestCost) {
                bestCost = cost
                best = v
            }
        }
        return best
    }

    private fun drain() = inbox.drain { key, cell ->
        pending.remove(key)
        if (cell != null) {
            cells[key] = cell
        }
    }

    private fun request(key: RimCellKey) {
        drain()
        if (key in cells || !pending.add(key)) return
        val l = cellSize(key)
        mainScope.launch {
            val bitmap = guardedRaster({ inbox.post(key, null) }) {
                withContext(worker) { rasterizer.alpha8(l, l) { rasterCell(this, key, l) } }
            } ?: return@launch
            inbox.post(key, RimCell(bitmap, l))
            GlassDebug.counters.onTile(false)
        }
    }
}

private fun cellSize(key: RimCellKey): Int {
    val r = key.r * 4f
    val reach = ceil(key.width / 2f) + 3f * blurSigma(key.softness / 2f)
    return ceil(max(max(cornerFootprint(r, key.tW / 16f), cornerFootprint(r, key.tH / 16f)), reach)).toInt()
}

private fun rasterCell(canvas: Canvas, key: RimCellKey, l: Int) {
    val interior = 2f * l + 1f
    val r = floatArrayOf(key.r * 4f, key.r * 4f, key.r * 4f, key.r * 4f)
    val tW = floatArrayOf(key.tW / 16f, key.tW / 16f, key.tW / 16f, key.tW / 16f)
    val tH = floatArrayOf(key.tH / 16f, key.tH / 16f, key.tH / 16f, key.tH / 16f)
    val outline = Path().also { it.appendSegments(outlineSegments(interior, interior, r, tW, tH)) }
    val stroke = Paint()
    stroke.isAntiAlias = true
    if (key.softness > 0) stroke.setMaskBlur(key.softness / 2f)
    stroke.style = PaintingStyle.Stroke
    stroke.strokeWidth = 2f * ceil(key.width / 2f)
    canvas.drawPath(outline, stroke)
    canvas.eraseOutside(outline, interior)
}
