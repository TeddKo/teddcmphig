package io.tedd.cmp.hig.glass.shape

import androidx.compose.ui.graphics.Path
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.math.CornerRadii
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val Theta = 0.39269908169872414
private val CosT = cos(Theta)
private val SinT = sin(Theta)
private val CosTwoT = cos(2.0 * Theta)
private const val ExtensionRatio = 2.0 / 3.0
private val RootTwo = sqrt(2.0)

/** 외곽선 종류. 특수 경우(직사각형·원)는 곡선 조립을 하지 않음. */
internal enum class OutlineKind { Empty, Rect, Circle, Path }

/** 반경을 0 ~ min(w, h)/2 로 자른 뒤 외곽선 종류 판정(F9 특수 경우). */
internal fun outlineKind(w: Float, h: Float, tl: Float, tr: Float, br: Float, bl: Float): OutlineKind {
    if (!(w > 0f && h > 0f) || w.isInfinite() || h.isInfinite()) return OutlineKind.Empty
    val m = min(w, h) / 2f
    val a = tl.coerceIn(0f, m)
    val b = tr.coerceIn(0f, m)
    val c = br.coerceIn(0f, m)
    val d = bl.coerceIn(0f, m)
    if (a == 0f && b == 0f && c == 0f && d == 0f) return OutlineKind.Rect
    if (w == h && a == m && b == m && c == m && d == m) return OutlineKind.Circle
    return OutlineKind.Path
}

/** 변 쪽 확장 비율 t = clamp((반변 − R)/R, 0, 1). R 이 0 이하면 0. */
internal fun cornerExtension(radius: Float, halfSide: Float): Float =
    if (radius <= 0f) 0f else ((halfSide - radius) / radius).coerceIn(0f, 1f)

/** 코너 하나가 변 방향으로 차지하는 길이 R(1 + 2t/3). */
internal fun cornerFootprint(radius: Float, t: Float): Float =
    if (radius <= 0f) 0f else radius * (1f + ExtensionRatio.toFloat() * t)

private fun cubicF(k: Double, kappa: Double): Double =
    6.551298552220698 * kappa * kappa * kappa - 15.727860337816827 * kappa * kappa +
        (12.515016653380224 - (3.0 - 2.0 * RootTwo) * k) * kappa - 3.3374073877457655

/** 전이 곡률 κ(k): 3차식의 유일한 실근. */
internal fun transitionCurvature(k: Double): Double {
    var lo = 0.5
    var hi = 2.0
    val flo = cubicF(k, lo)
    repeat(80) {
        val mid = (lo + hi) / 2.0
        if ((cubicF(k, mid) <= 0.0) == (flo <= 0.0)) lo = mid else hi = mid
    }
    return (lo + hi) / 2.0
}

private fun largestCubicRoot(a2: Double, a1: Double, a0: Double): Double {
    val p = a1 - a2 * a2 / 3.0
    val q = 2.0 * a2 * a2 * a2 / 27.0 - a2 * a1 / 3.0 + a0
    val disc = (q / 2.0) * (q / 2.0) + (p / 3.0) * (p / 3.0) * (p / 3.0)
    val y = if (disc > 0.0) {
        val r = sqrt(disc)
        cbrt(-q / 2.0 + r) + cbrt(-q / 2.0 - r)
    } else {
        val m = 2.0 * sqrt(-p / 3.0)
        val phi = acos((3.0 * q / (p * m)).coerceIn(-1.0, 1.0))
        m * cos(phi / 3.0)
    }
    return y - a2 / 3.0
}

private class Side(val kappa: Double, val x3: Double, val y3: Double, val x2: Double, val x1: Double)

private fun side(k: Double): Side {
    val kappa = transitionCurvature(k)
    val invRoot = 1.0 / RootTwo
    val x3 = invRoot + (SinT - invRoot) / kappa
    val y3 = (1.0 - invRoot) + (invRoot - CosT) / kappa
    val x2 = x3 - y3 * CosT / SinT
    val x1 = x2 - 1.5 * kappa * y3 * y3 / (SinT * SinT * SinT)
    return Side(kappa, x3, y3, x2, x1)
}

/**
 * 우상단 코너의 정규화 제어점 P0..P9 (x, y 교대 20개, R = 1, 국소 틀).
 * tW 는 윗변 쪽, tH 는 오른변 쪽 확장 비율.
 */
internal fun cornerControlPoints(tW: Double, tH: Double): DoubleArray {
    val kH = ExtensionRatio * tW
    val kV = ExtensionRatio * tH
    val h = side(kH)
    val v = side(kV)
    val p = DoubleArray(20)
    fun put(i: Int, x: Double, y: Double) {
        p[i * 2] = x
        p[i * 2 + 1] = y
    }
    put(0, -kH, 0.0)
    put(1, h.x1, 0.0)
    put(2, h.x2, 0.0)
    put(3, h.x3, h.y3)
    put(6, 1.0 - v.y3, 1.0 - v.x3)
    put(7, 1.0, 1.0 - v.x2)
    put(8, 1.0, 1.0 - v.x1)
    put(9, 1.0, 1.0 + kV)
    val dx = p[12] - p[6]
    val dy = p[13] - p[7]
    val gamma = SinT * dx - CosT * dy
    val delta = SinT * dy - CosT * dx
    val l3: Double
    val l6: Double
    if (tW == tH) {
        l3 = (-CosTwoT + sqrt(CosTwoT * CosTwoT - 6.0 * h.kappa * gamma)) / (3.0 * h.kappa)
        l6 = l3
    } else {
        val a = 1.5 * h.kappa
        val b = 1.5 * v.kappa
        val pp = 2.0 * delta / b
        val qq = CosTwoT * CosTwoT * CosTwoT / (a * b * b)
        val rq = (a * delta * delta + gamma * CosTwoT * CosTwoT) / (a * b * b)
        val z = largestCubicRoot(-pp / 2.0, -rq, pp * rq / 2.0 - qq * qq / 8.0)
        val u = sqrt(2.0 * z - pp)
        l6 = (u - sqrt(u * u - 4.0 * (z + qq / (2.0 * u)))) / 2.0
        l3 = -(delta + b * l6 * l6) / CosTwoT
    }
    put(4, p[6] + l3 * CosT, p[7] + l3 * SinT)
    put(5, p[12] - l6 * SinT, p[13] - l6 * CosT)
    return p
}

/** 코너 곡선(P0..P9)과 원호·직선 외곽선 사이의 최대 이탈(R = 1 기준). 확정값 확인용. */
internal fun maxArcDeviation(tW: Double, tH: Double): Double {
    val p = cornerControlPoints(tW, tH)
    var e = 0.0
    val segs = intArrayOf(0, 3, 3, 6, 6, 9)
    for (s in 0 until 3) {
        val i0 = segs[s * 2]
        for (step in 0..400) {
            val t = step / 400.0
            val m = 1.0 - t
            val b0 = m * m * m
            val b1 = 3.0 * m * m * t
            val b2 = 3.0 * m * t * t
            val b3 = t * t * t
            val u = b0 * p[i0 * 2] + b1 * p[i0 * 2 + 2] + b2 * p[i0 * 2 + 4] + b3 * p[i0 * 2 + 6]
            val v = b0 * p[i0 * 2 + 1] + b1 * p[i0 * 2 + 3] + b2 * p[i0 * 2 + 5] + b3 * p[i0 * 2 + 7]
            val d = if (v >= 1.0) abs(u - 1.0) else if (u <= 0.0) abs(v) else abs(hypot(u, v - 1.0) - 1.0)
            e = max(e, d)
        }
    }
    return e
}

private class SegmentWriter(val out: FloatArray) {
    var n = 0
    fun put(x: Float, y: Float) {
        out[n++] = x
        out[n++] = y
    }
    fun cubic(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
        put(x1, y1)
        put(x2, y2)
        put(x3, y3)
    }
}

private fun mapX(corner: Int, w: Float, r: Float, u: Double): Float =
    if (corner == 0 || corner == 3) (r - u * r).toFloat() else (w - r + u * r).toFloat()

private fun mapY(corner: Int, h: Float, r: Float, v: Double): Float =
    if (corner == 0 || corner == 1) (v * r).toFloat() else (h - v * r).toFloat()

private fun emitCorner(sw: SegmentWriter, corner: Int, w: Float, h: Float, r: Float, pts: DoubleArray, forward: Boolean) {
    fun px(i: Int) = mapX(corner, w, r, pts[i * 2])
    fun py(i: Int) = mapY(corner, h, r, pts[i * 2 + 1])
    if (forward) {
        for (s in 0 until 3) {
            val b = s * 3
            sw.cubic(px(b + 1), py(b + 1), px(b + 2), py(b + 2), px(b + 3), py(b + 3))
        }
    } else {
        for (s in 2 downTo 0) {
            val b = s * 3
            sw.cubic(px(b + 2), py(b + 2), px(b + 1), py(b + 1), px(b), py(b))
        }
    }
}

private val Zero = DoubleArray(20)

private fun emitLineTo(sw: SegmentWriter, x: Float, y: Float) {
    val sx = sw.out[sw.n - 2]
    val sy = sw.out[sw.n - 1]
    sw.cubic(sx, sy, x, y, x, y)
}

/**
 * 반경·확장 비율을 직접 받아 외곽선을 조립(장식 타일의 기준 사각형용). 코너 순서 좌상·우상·우하·좌하.
 * 결과 형식은 [continuousOutlineSegments] 와 같음.
 */
internal fun outlineSegments(w: Float, h: Float, r: FloatArray, tW: FloatArray, tH: FloatArray): FloatArray {
    val pts = Array(4) { if (r[it] <= 0f) Zero else cornerControlPoints(tW[it].toDouble(), tH[it].toDouble()) }
    val sw = SegmentWriter(FloatArray(2 + 6 * 16))
    sw.put(mapX(1, w, r[1], pts[1][0]), mapY(1, h, r[1], pts[1][1]))
    emitCorner(sw, 1, w, h, r[1], pts[1], true)
    emitLineTo(sw, mapX(2, w, r[2], pts[2][18]), mapY(2, h, r[2], pts[2][19]))
    emitCorner(sw, 2, w, h, r[2], pts[2], false)
    emitLineTo(sw, mapX(3, w, r[3], pts[3][0]), mapY(3, h, r[3], pts[3][1]))
    emitCorner(sw, 3, w, h, r[3], pts[3], true)
    emitLineTo(sw, mapX(0, w, r[0], pts[0][18]), mapY(0, h, r[0], pts[0][19]))
    emitCorner(sw, 0, w, h, r[0], pts[0], false)
    emitLineTo(sw, sw.out[0], sw.out[1])
    return sw.out
}

/**
 * 연속 곡률 외곽선(F9)의 조립 결과. [시작점 x, y] 뒤에 3차 베지어 (x1, y1, x2, y2, x3, y3) 반복.
 * 직선 구간은 제어점이 끝점인 퇴화 3차. 크기가 0 이하·NaN 이거나 특수 경우(직사각형·원)면 빈 배열.
 */
internal fun continuousOutlineSegments(w: Float, h: Float, tl: Float, tr: Float, br: Float, bl: Float): FloatArray {
    if (outlineKind(w, h, tl, tr, br, bl) != OutlineKind.Path) return FloatArray(0)
    val m = min(w, h) / 2f
    val r = floatArrayOf(tl.coerceIn(0f, m), tr.coerceIn(0f, m), br.coerceIn(0f, m), bl.coerceIn(0f, m))
    val tW = FloatArray(4) { cornerExtension(r[it], w / 2f) }
    val tH = FloatArray(4) { cornerExtension(r[it], h / 2f) }
    return outlineSegments(w, h, r, tW, tH)
}

internal fun Path.appendSegments(segs: FloatArray) {
    moveTo(segs[0], segs[1])
    var i = 2
    while (i < segs.size) {
        cubicTo(segs[i], segs[i + 1], segs[i + 2], segs[i + 3], segs[i + 4], segs[i + 5])
        i += 6
    }
    close()
}

/**
 * 코너 하나의 곡선 경로. 국소 틀: P0 = (0, 0), P9 = (R(1+kH), R(1+kV)), 곧 발자국 사각형의 왼쪽 위가 원점.
 * 마스크·장식 타일 래스터용(워커).
 */
@ExperimentalGlassApi
fun continuousCornerPath(radius: Float, tW: Float, tH: Float): Path {
    val path = Path()
    if (radius <= 0f) return path
    val p = cornerControlPoints(tW.toDouble(), tH.toDouble())
    val ox = radius * ExtensionRatio * tW
    fun x(i: Int) = (ox + p[i * 2] * radius).toFloat()
    fun y(i: Int) = (p[i * 2 + 1] * radius).toFloat()
    path.moveTo(x(0), y(0))
    for (s in 0 until 3) {
        val b = s * 3
        path.cubicTo(x(b + 1), y(b + 1), x(b + 2), y(b + 2), x(b + 3), y(b + 3))
    }
    return path
}

/** 글래스 전체 외곽선 경로(F9). 직사각형·원 특수 경우 포함. 워커·타일 래스터용. */
@ExperimentalGlassApi
fun continuousOutlinePath(w: Float, h: Float, radii: CornerRadii): Path {
    val path = Path()
    when (outlineKind(w, h, radii.tl, radii.tr, radii.br, radii.bl)) {
        OutlineKind.Empty -> Unit
        OutlineKind.Rect -> path.addRect(androidx.compose.ui.geometry.Rect(0f, 0f, w, h))
        OutlineKind.Circle -> path.addOval(androidx.compose.ui.geometry.Rect(0f, 0f, w, h))
        OutlineKind.Path -> path.appendSegments(continuousOutlineSegments(w, h, radii.tl, radii.tr, radii.br, radii.bl))
    }
    return path
}
