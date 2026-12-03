package io.tedd.cmp.hig.glass.mesh

import androidx.compose.ui.geometry.Offset
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.math.clampRadii
import io.tedd.cmp.hig.glass.math.dispersionKappa
import io.tedd.cmp.hig.glass.math.foldDepth
import io.tedd.cmp.hig.glass.math.foldMinDepth
import io.tedd.cmp.hig.glass.math.lensOffset
import io.tedd.cmp.hig.glass.math.selectRadius
import io.tedd.cmp.hig.glass.math.signedDistance
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** 굴절 접힘 가지: B1 = 깊이 [0, d*](바깥 쪽, 최강 굴절), B2 = 깊이 [d*, D](안쪽). */
@ExperimentalGlassApi
enum class Branch { B1, B2 }

/**
 * 한 채널의 정방향 굴절 F4(분산 채널은 F5 의 중심 표본 계수 j 포함) 입력 묶음. 좌표는 글래스 중심 기준 px.
 * [j] 가 0 이면 분산 없음.
 */
internal class LensParams(
    val hx: Float,
    val hy: Float,
    radii: CornerRadii,
    val depth: Float,
    val amount: Float,
    val bias: Float,
    val j: Float,
) {
    val radii: CornerRadii = clampRadii(radii, hx * 2f, hy * 2f)
    private val minHalf = min(hx, hy)

    /** 정방향 F4_c: p 가 표본하는 위치 q. */
    fun forward(px: Float, py: Float): Offset {
        val off = lensOffset(px, py, hx, hy, radii, depth, amount, bias)
        val k = if (j == 0f) 1f else 1f + j * dispersionKappa(px, py, hx, hy)
        return Offset(px + off.x * k, py + off.y * k)
    }

    /** 외곽선으로부터 안쪽 깊이(바깥은 음수). */
    fun depthOf(x: Float, y: Float): Float = -signedDistance(x, y, hx, hy, selectRadius(x, y, radii).coerceIn(0f, minHalf))

    /** 점 (x, y) 에서의 채널 실효 세기 A·(1 + j·κd). */
    fun amountAt(x: Float, y: Float): Float = if (j == 0f) amount else amount * (1f + j * dispersionKappa(x, y, hx, hy))
}

private const val GradientEps = 0.5f
private const val BisectionSteps = 30
private const val NewtonSteps = 6
private const val NewtonDiffEps = 0.05f
private const val ResidualTolerance = 0.25f

internal fun outwardNormal(lp: LensParams, x: Float, y: Float): Offset {
    val gx = lp.depthOf(x - GradientEps, y) - lp.depthOf(x + GradientEps, y)
    val gy = lp.depthOf(x, y - GradientEps) - lp.depthOf(x, y + GradientEps)
    val len = sqrt(gx * gx + gy * gy)
    return if (len > 1e-6f) Offset(gx / len, gy / len) else Offset.Zero
}

private class FoldInfo(val dStar: Float, val qMin: Float, val qMaxB1: Float)

private fun foldAlongNormal(lp: LensParams, q: Offset, n: Offset, dq: Float): FoldInfo {
    var a = max(lp.amountAt(q.x, q.y), 1e-3f)
    for (iter in 0 until 3) {
        val d = foldDepth(lp.depth, a)
        a = max(lp.amountAt(q.x + n.x * (dq - d), q.y + n.y * (dq - d)), 1e-3f)
    }
    val a0 = max(lp.amountAt(q.x + n.x * dq, q.y + n.y * dq), 1e-3f)
    return FoldInfo(foldDepth(lp.depth, a), foldMinDepth(lp.depth, a), a0)
}

private fun residualAlongNormal(lp: LensParams, q: Offset, n: Offset, dq: Float, lineDepth: Float): Float {
    val p = Offset(q.x + n.x * (dq - lineDepth), q.y + n.y * (dq - lineDepth))
    val f = lp.forward(p.x, p.y)
    return dq - lp.depthOf(f.x, f.y)
}

internal fun newton(lp: LensParams, q: Offset, start: Offset, lo: Float, hi: Float): Offset? {
    val tolD = 0.05f * lp.depth + 0.5f
    var px = start.x
    var py = start.y
    var r = lp.forward(px, py)
    var rx = r.x - q.x
    var ry = r.y - q.y
    var err = rx * rx + ry * ry
    for (iter in 0 until NewtonSteps) {
        if (err < 1e-6f) break
        val f1 = lp.forward(px + NewtonDiffEps, py)
        val f2 = lp.forward(px, py + NewtonDiffEps)
        val j00 = (f1.x - r.x) / NewtonDiffEps
        val j10 = (f1.y - r.y) / NewtonDiffEps
        val j01 = (f2.x - r.x) / NewtonDiffEps
        val j11 = (f2.y - r.y) / NewtonDiffEps
        val det = j00 * j11 - j01 * j10
        if (abs(det) < 1e-6f) break
        val dx = -(j11 * rx - j01 * ry) / det
        val dy = -(-j10 * rx + j00 * ry) / det
        var t = 1f
        var accepted = false
        for (back in 0 until 5) {
            val nx = px + t * dx
            val ny = py + t * dy
            val depthN = lp.depthOf(nx, ny)
            if (depthN >= lo - tolD && depthN <= hi + tolD) {
                val rn = lp.forward(nx, ny)
                val ex = rn.x - q.x
                val ey = rn.y - q.y
                val e2 = ex * ex + ey * ey
                if (e2 < err) {
                    px = nx
                    py = ny
                    r = rn
                    rx = ex
                    ry = ey
                    err = e2
                    accepted = true
                    break
                }
            }
            t *= 0.5f
        }
        if (!accepted) break
    }
    val depthP = lp.depthOf(px, py)
    if (err > ResidualTolerance * ResidualTolerance || depthP < lo - tolD || depthP > hi + tolD) return null
    return Offset(px, py)
}

/**
 * 표본 위치 [q] 를 정방향 F4 로 만드는 화면 위치 p 의 가지별 해(중심 기준 px). 해가 없으면 null.
 * 초기값: B1 은 법선 위 깊이 0 쪽, B2 는 깊이 D 쪽에서 가지 구간 안 1차원 이분법으로 깊이를 정한 뒤 2차원 뉴턴으로 다듬음.
 */
internal fun inverseF4(q: Offset, branch: Branch, lp: LensParams): Offset? {
    val dq = lp.depthOf(q.x, q.y)
    val n = outwardNormal(lp, q.x, q.y)
    if (n == Offset.Zero) return null
    val fold = foldAlongNormal(lp, q, n, dq)
    val qMin = fold.qMin
    val qMax = if (branch == Branch.B1) fold.qMaxB1 else lp.depth
    val slack = 0.25f
    if (dq < qMin - slack || dq > qMax + slack) return null
    val dStar = fold.dStar
    val lo = if (branch == Branch.B1) 0f else dStar
    val hi = if (branch == Branch.B1) dStar else lp.depth
    val gLo = residualAlongNormal(lp, q, n, dq, lo)
    val gHi = residualAlongNormal(lp, q, n, dq, hi)
    var start: Offset? = null
    if (gLo == 0f) start = Offset(q.x + n.x * (dq - lo), q.y + n.y * (dq - lo))
    else if (gHi == 0f) start = Offset(q.x + n.x * (dq - hi), q.y + n.y * (dq - hi))
    else if ((gLo < 0f) != (gHi < 0f)) {
        var a = lo
        var b = hi
        var ga = gLo
        for (step in 0 until BisectionSteps) {
            val m = (a + b) * 0.5f
            val gm = residualAlongNormal(lp, q, n, dq, m)
            if ((gm < 0f) == (ga < 0f)) {
                a = m
                ga = gm
            } else {
                b = m
            }
        }
        val d = (a + b) * 0.5f
        start = Offset(q.x + n.x * (dq - d), q.y + n.y * (dq - d))
    }
    if (start != null) {
        val refined = newton(lp, q, start, lo, hi)
        if (refined != null) return refined
        val f = lp.forward(start.x, start.y)
        val ex = f.x - q.x
        val ey = f.y - q.y
        return if (ex * ex + ey * ey <= ResidualTolerance * ResidualTolerance) start else null
    }
    val a = newton(lp, q, Offset(q.x + n.x * (dq - lo), q.y + n.y * (dq - lo)), lo, hi)
    if (a != null) return a
    return newton(lp, q, Offset(q.x + n.x * (dq - hi), q.y + n.y * (dq - hi)), lo, hi)
}
