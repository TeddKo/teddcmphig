package io.tedd.cmp.hig.glass.math

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.model.RadialField
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** 네 모서리 반경, 순서 좌상·우상·우하·좌하. 단위는 쓰는 쪽 규약(수식 코어는 px, 값 모델은 dp). */
@Immutable
@ExperimentalGlassApi
data class CornerRadii(val tl: Float, val tr: Float, val br: Float, val bl: Float)

private val DispersionWeights: Array<FloatArray> = arrayOf(
    floatArrayOf(2f / 7f, 2f / 7f, 2f / 7f, 0f, 0f, 0f, 1f / 7f),
    floatArrayOf(0f, 1f / 7f, 2f / 7f, 2f / 7f, 2f / 7f, 0f, 0f),
    floatArrayOf(0f, 0f, 0f, 0f, 1f / 3f, 1f / 3f, 1f / 3f),
    floatArrayOf(1f / 7f, 1f / 7f, 1f / 7f, 1f / 7f, 1f / 7f, 1f / 7f, 1f / 7f),
)

private val DispersionTapJ = floatArrayOf(-1f, -1f / 3f, 1f / 3f, 1f)

private val DispersionTapWeights: Array<FloatArray> = arrayOf(
    floatArrayOf(1f / 7f, 0f, 1f / 2f),
    floatArrayOf(0f, 3f / 7f, 1f / 2f),
    floatArrayOf(3f / 7f, 1f / 2f, 0f),
    floatArrayOf(3f / 7f, 1f / 14f, 0f),
)

/** 중심 좌표 (px, py) 가 속한 사분면의 반경(F1). px 0 은 오른쪽, py 0 은 위쪽으로 취급. */
internal fun selectRadius(px: Float, py: Float, radii: CornerRadii): Float =
    if (px >= 0f) (if (py <= 0f) radii.tr else radii.br) else (if (py <= 0f) radii.tl else radii.bl)

/** 각 반경을 0 ~ min(w, h)/2 로 자른 값(F1). */
internal fun clampRadii(r: CornerRadii, w: Float, h: Float): CornerRadii {
    val m = max(min(w, h) / 2f, 0f)
    return CornerRadii(r.tl.coerceIn(0f, m), r.tr.coerceIn(0f, m), r.br.coerceIn(0f, m), r.bl.coerceIn(0f, m))
}

/** 둥근 사각 거리장(F2). 안쪽이 음수. */
internal fun signedDistance(px: Float, py: Float, hx: Float, hy: Float, r: Float): Float {
    val qx = abs(px) - (hx - r)
    val qy = abs(py) - (hy - r)
    val mx = max(qx, 0f)
    val my = max(qy, 0f)
    return sqrt(mx * mx + my * my) + min(max(qx, qy), 0f) - r
}

private fun sgn(v: Float): Float = if (v > 0f) 1f else if (v < 0f) -1f else 0f

/** 둥근 사각 거리장의 바깥쪽 단위 법선(F4). 곡선 구간은 반경 1.5배 안쪽 기준점에서 뻗는 방향, 직선 구간은 축 방향이며 중심선 위는 영 벡터. */
internal fun lensNormal(px: Float, py: Float, hx: Float, hy: Float, r: Float): Offset {
    val rho = min(1.5f * r, min(hx, hy))
    val qx = abs(px) - (hx - rho)
    val qy = abs(py) - (hy - rho)
    if (qx >= 0f || qy >= 0f) {
        val mx = max(qx, 0f)
        val my = max(qy, 0f)
        val len = sqrt(mx * mx + my * my)
        return if (len > 0f) Offset(sgn(px) * mx / len, sgn(py) * my / len) else Offset.Zero
    }
    val e = if (qx >= qy) 1f else 0f
    return Offset(sgn(px) * e, sgn(py) * (1f - e))
}

/** 렌즈 굴절 변위 s·u(F4). 깊이·세기가 0 이하이거나 입력이 퇴화·NaN 이면 영 벡터. */
internal fun lensOffset(
    px: Float,
    py: Float,
    hx: Float,
    hy: Float,
    radii: CornerRadii,
    depth: Float,
    amount: Float,
    centerBias: Float,
): Offset {
    if (!(hx > 0f && hy > 0f && depth > 0f && amount != 0f) || px.isNaN() || py.isNaN()) return Offset.Zero
    val minHalf = min(hx, hy)
    val r = selectRadius(px, py, radii).coerceIn(0f, minHalf)
    val f = signedDistance(px, py, hx, hy, r)
    if (-f >= depth) return Offset.Zero
    val t = 1f + min(f, 0f) / depth
    val s = -amount * (1f - sqrt(max(1f - t * t, 0f)))
    val n = lensNormal(px, py, hx, hy, r)
    var nx = n.x
    var ny = n.y
    if (centerBias != 0f) {
        val pl = sqrt(px * px + py * py)
        if (pl > 0f) {
            nx += centerBias * px / pl
            ny += centerBias * py / pl
        }
    }
    val ul = sqrt(nx * nx + ny * ny)
    if (ul <= 0f) return Offset.Zero
    return Offset(s * nx / ul, s * ny / ul)
}

/**
 * 반경 표 보간. 표는 u = 0, [step], 2·[step], … 의 매듭값이며 마지막 매듭 뒤에는 0 으로 이어진다(셰이더의 삼각 가중 합과 같은 식).
 * u 가 음수면 첫 매듭값, 마지막 매듭에서 [step] 이상 지나면 0.
 */
internal fun fieldLookup(table: FloatArray, step: Float, u: Float): Float {
    if (!(step > 0f) || u.isNaN()) return 0f
    val x = max(u, 0f) / step
    val i = x.toInt()
    if (i >= table.size) return 0f
    val t = x - i
    val next = if (i + 1 < table.size) table[i + 1] else 0f
    return table[i] * (1f - t) + next * t
}

/** 반경 굴절장 한 점의 결과. [shift] 는 G 채널 표본 변위, [split] 은 R−B 변위 차 벡터, [sigma] 는 띠 블러 σ 이며 모두 px. */
internal class FieldTerms(val shift: Offset, val split: Offset, val sigma: Float)

/**
 * 반경 굴절장(F4 확장). 변위 = [gain]·(중심 배율항 (scale − 1)·p + g(u)·n), u 는 림에서 안쪽 거리이고 g 는 부호가 바뀔 수 있다.
 * 분산은 R−B 차 벡터 (splitX(u)·n.y, splitY(u)·n.x), 블러는 σ(u) 표 값이며 채널별 연속 표집([io.tedd.cmp.hig.glass.body.radialSampleSource])이 쓴다.
 * 표·거리는 dp 값에 [density] 를 곱해 px 로 쓴다. 이득 0 이하이거나 입력이 퇴화·NaN 이면 영.
 */
@OptIn(ExperimentalGlassApi::class)
internal fun radialTerms(
    px: Float,
    py: Float,
    hx: Float,
    hy: Float,
    radii: CornerRadii,
    field: RadialField,
    density: Float,
    gain: Float,
): FieldTerms {
    val zero = FieldTerms(Offset.Zero, Offset.Zero, 0f)
    if (!(hx > 0f && hy > 0f && gain > 0f && density > 0f) || px.isNaN() || py.isNaN()) return zero
    val r = selectRadius(px, py, radii).coerceIn(0f, min(hx, hy))
    val u = max(-signedDistance(px, py, hx, hy, r), 0f)
    val step = field.step * density
    val n = lensNormal(px, py, hx, hy, r)
    val g = fieldLookup(field.shift, step, u) * density
    val shift = Offset(gain * ((field.scaleX - 1f) * px + g * n.x), gain * ((field.scaleY - 1f) * py + g * n.y))
    val split = Offset(gain * fieldLookup(field.splitX, step, u) * density * n.y, gain * fieldLookup(field.splitY, step, u) * density * n.x)
    return FieldTerms(shift, split, gain * fieldLookup(field.blur, step, u) * density)
}

/** 분산 표본 위치 [j] 의 변위 배율 `1 + j·gain·κ`. [gain] 1 이 기본 간격이고 0 이면 분산 없음. */
internal fun dispersionScale(kappa: Float, j: Float, gain: Float): Float = 1f + j * gain * kappa

/** 분산 비율 κd = px·py/(hx·hy)(F5). */
internal fun dispersionKappa(px: Float, py: Float, hx: Float, hy: Float): Float = px * py / (hx * hy)

/** 분산 7표본(j = +1, +2/3, +1/3, 0, -1/3, -2/3, -1) 채널별 가중치, 행 순서 R·G·B·A. 공유 상수라 수정 금지. */
internal fun dispersionWeights(): Array<FloatArray> = DispersionWeights

/** 스냅샷 경로 분산 근사 4표본의 위치 j(채널 공통). 7표본 정본([dispersionWeights])의 근사이며 공유 상수라 수정 금지. */
internal fun dispersionTapJ(): FloatArray = DispersionTapJ

/** 4표본 근사의 표본별 채널 가중치, 행 순서 표본(-1, -1/3, 1/3, 1)·열 R·G·B. 채널마다 합 1, 7표본 대비 계단 응답 최대 오차 1/6. */
internal fun dispersionTapWeights(): Array<FloatArray> = DispersionTapWeights

/** 블러 반경 r(px) 의 σ(공통 식). r 이 0 이하면 0 = 블러 없음. */
internal fun blurSigma(r: Float): Float = if (r > 0f) 0.57735f * r + 0.5f else 0f

/**
 * 색 조정(F6) 4x5 행렬, 행 우선, 오프셋 열은 0~1 정규화 값(Compose `ColorMatrix` 의 0~255 오프셋은 호출 쪽에서 환산).
 * 비프리멀티 색에 적용.
 */
internal fun adjustMatrix(b: Float, c: Float, s: Float): FloatArray {
    val m = FloatArray(20)
    val w0 = (1f - s) * 0.213f
    val w1 = (1f - s) * 0.715f
    val w2 = (1f - s) * 0.072f
    val off = 0.5f - 0.5f * c + b
    for (i in 0 until 3) {
        m[i * 5] = c * (w0 + if (i == 0) s else 0f)
        m[i * 5 + 1] = c * (w1 + if (i == 1) s else 0f)
        m[i * 5 + 2] = c * (w2 + if (i == 2) s else 0f)
        m[i * 5 + 4] = off
    }
    m[18] = 1f
    return m
}

/**
 * 행 py 의 항등(안쪽) 구간 반폭 X(F4.1), 한 반(좌 또는 우)의 반경 r 기준. 안쪽 화소가 없어 행 전체가 띠면 -1.
 */
internal fun bandHalfWidth(py: Float, hx: Float, hy: Float, r: Float, depth: Float): Float {
    val inner = r - depth
    val qy = abs(py) - (hy - r)
    if (qy > inner) return -1f
    val x = if (qy >= 0f) hx - r + sqrt(max(inner * inner - qy * qy, 0f)) else hx - r + inner
    return if (x < 0f) -1f else x
}

/** 접힘이 시작되는 깊이 d*(표본 깊이 d + A·m(d) 의 극소점). */
internal fun foldDepth(depth: Float, amount: Float): Float {
    if (!(depth > 0f && amount > 0f)) return 0f
    val k = amount / depth
    return depth * (1f - 1f / sqrt(1f + k * k))
}

/** 접힘 극소점에서 표본이 닿는 최소 깊이 q_min. */
internal fun foldMinDepth(depth: Float, amount: Float): Float {
    if (!(depth > 0f && amount > 0f)) return 0f
    val k = amount / depth
    val t = 1f / sqrt(1f + k * k)
    return depth * (1f - t) + amount * (1f - k * t)
}
