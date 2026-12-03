package io.tedd.cmp.hig.tokens.shape

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * 연속 곡률(G2) 모서리 한 개의 기하.
 *
 * 모서리를 따라 `직선 -> 3차 베지어(곡률 0 -> 1/r) -> 원호(반지름 r) -> 3차 베지어(1/r -> 0) -> 직선` 으로 구성한다.
 * 좌표는 모서리 꼭짓점이 원점이고 X, Y 가 두 변을 따라 꼭짓점에서 멀어지는 거리다. 변 위의 시작점은 (p, 0), 끝점은 (0, p).
 * 원호 중심은 (u*r, u*r), 원호 각도는 alpha, 베지어 제어점은 변 위의 (p, 0), (p-c, 0), (p-e, 0) 과 원호 시작점 A.
 *
 * 상수 [FULL_ALPHA], [FULL_LAMBDA], [FULL_CENTER] 는 iOS 26.5 `cornerCurve = .continuous` / SwiftUI `RoundedRectangle(style: .continuous)`
 * 렌더의 가장자리 면적 커버리지를 최소제곱으로 적합한 값이다(tools/ios-probe `shape`, 변 위 연장 p 는 반지름의 약 1.91배).
 */
internal class ContinuousCorner(val r: Double, smoothing: Double) {
    val p: Double
    private val ax: Double
    private val ay: Double
    private val c: Double
    private val e: Double
    private val tx: Double
    private val ty: Double
    private val arcK: Double

    init {
        val s = smoothing.coerceIn(0.0, 1.0)
        if (r <= 0.0) {
            p = 0.0; ax = 0.0; ay = 0.0; c = 0.0; e = 0.0; tx = 0.0; ty = 0.0; arcK = 0.0
        } else {
            val alpha = PI / 2 - s * (PI / 2 - FULL_ALPHA)
            val phi = -PI / 4 + alpha / 2
            val beta = -phi
            val u = 1.0 + s * (FULL_CENTER - 1.0)
            ax = r * (u + sin(phi))
            ay = r * (u - cos(phi))
            tx = -cos(phi)
            ty = -sin(phi)
            arcK = 4.0 / 3.0 * tan(alpha / 4) * r
            if (beta < 1e-6) {
                e = 0.0; c = 0.0; p = ax
            } else {
                val d = ay / sin(beta)
                e = 1.5 * d * d / (r * (1 - FULL_LAMBDA) * sin(beta))
                c = FULL_LAMBDA * e
                p = ax + e + d * cos(beta)
            }
        }
    }

    /**
     * 시계 방향 진행 기준으로 이 모서리를 [path] 에 추가한다. 현재 점은 변 1 위의 시작점(꼭짓점 + p*a)이라고 가정하지 않고 lineTo 로 이동한다.
     * a: 꼭짓점에서 먼저 만나는 변의 단위 방향, b: 이어지는 변의 단위 방향.
     */
    fun appendTo(path: Path, cx: Float, cy: Float, ax_: Float, ay_: Float, bx: Float, by: Float) {
        fun pt(x: Double, y: Double) = Offset(cx + (x * bx + y * ax_).toFloat(), cy + (x * by + y * ay_).toFloat())
        path.lineTo(pt(0.0, p).x, pt(0.0, p).y)
        if (r <= 0.0) return
        val aPrimeX = ay
        val aPrimeY = ax
        if (e > 0.0) {
            val a1 = pt(0.0, p - c); val a2 = pt(0.0, p - e); val a3 = pt(aPrimeX, aPrimeY)
            path.cubicTo(a1.x, a1.y, a2.x, a2.y, a3.x, a3.y)
        }
        val k1 = pt(aPrimeX + arcK * ty, aPrimeY + arcK * tx)
        val k2 = pt(ax + arcK * tx, ay + arcK * ty)
        val a = pt(ax, ay)
        path.cubicTo(k1.x, k1.y, k2.x, k2.y, a.x, a.y)
        if (e > 0.0) {
            val b1 = pt(p - e, 0.0); val b2 = pt(p - c, 0.0); val b3 = pt(p, 0.0)
            path.cubicTo(b1.x, b1.y, b2.x, b2.y, b3.x, b3.y)
        }
    }

    companion object {
        const val FULL_CENTER = 1.00064479
        const val FULL_ALPHA = 0.35706428
        const val FULL_LAMBDA = 0.7876829

        /** smoothing 1, 반지름 [r] 일 때의 변 위 연장 길이 대비 비율. */
        val FULL_EXTENT: Double = ContinuousCorner(1.0, 1.0).p

        /** 변 위 연장이 [maxExtent] 를 넘지 않도록 smoothing 을 줄인다(원호 한계 p = r). */
        fun smoothingFor(r: Double, smoothing: Double, maxExtent: Double): Double {
            if (ContinuousCorner(r, smoothing).p <= maxExtent) return smoothing
            var lo = 0.0
            var hi = smoothing
            repeat(30) {
                val mid = (lo + hi) / 2
                if (ContinuousCorner(r, mid).p <= maxExtent) lo = mid else hi = mid
            }
            return lo
        }
    }
}
