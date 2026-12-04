package io.tedd.cmp.hig.components.selection

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import io.tedd.cmp.hig.components.foundation.thumbReach
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

/** iOS 26.5 UISlider 실측(goldens/ios-native/metrics.json, K §3). 단위 dp(= pt). */
internal object SliderMetrics {
    const val HeightDp = 34f
    const val TrackHeightDp = 6f
    const val ThumbWidthDp = 37f
    const val ThumbHeightDp = 24f
    const val LensWidthDp = 57.4f
    const val LensHeightDp = 37.2f
    const val BleedDp = 12f
    const val IconGapDp = 8f
    const val SlopDp = 10f
    const val HitRadiusDp = 22f
}

/** 값 -> 0..1 위치. 범위가 퇴화(min == max)하면 0. */
internal fun sliderFraction(value: Float, min: Float, max: Float): Float =
    if (max <= min) 0f else ((value - min) / (max - min)).coerceIn(0f, 1f)

internal fun sliderValue(fraction: Float, min: Float, max: Float): Float =
    min + fraction.coerceIn(0f, 1f) * (max - min)

/** [steps] = 양 끝 사이의 중간 정지점 수(Material 규약). 0 이면 연속. */
internal fun snapFraction(fraction: Float, steps: Int): Float {
    val f = fraction.coerceIn(0f, 1f)
    if (steps <= 0) return f
    val n = steps + 1
    return (f * n).roundToInt().toFloat() / n
}

/** 썸 중심의 컨트롤 시작점 기준 x(px). 썸이 양 끝에서 트랙 밖으로 나가지 않도록 이동 범위는 `폭 - 썸 폭`. RTL 은 시작이 오른쪽. */
internal fun sliderThumbCenterX(fraction: Float, widthPx: Float, thumbWidthPx: Float, rtl: Boolean): Float {
    val x = thumbWidthPx / 2 + (widthPx - thumbWidthPx) * fraction
    return if (rtl) widthPx - x else x
}

/**
 * 채움 트랙 끝의 컨트롤 시작점 기준 x(px). [centerX] 는 화면 기준 썸(렌즈) 중심(끝 넘김 오프셋 포함).
 * iOS 26.5 UISlider 실측: 중간은 썸 중심, 썸 중심이 양 끝 정지 위치에서 [FillRampRatio] x 썸 폭 안쪽으로 들어오면 트랙 끝까지 선형으로 이어져
 * 최솟값은 채움 없음, 최댓값은 가득 참.
 */
internal fun sliderFillEndX(centerX: Float, widthPx: Float, thumbWidthPx: Float, rtl: Boolean): Float {
    val c = if (rtl) widthPx - centerX else centerX
    val ramp = thumbWidthPx * FillRampRatio
    val half = thumbWidthPx / 2
    val startT = ((c - half) / ramp).coerceIn(0f, 1f)
    val endT = ((widthPx - half - c) / ramp).coerceIn(0f, 1f)
    val x = widthPx - (widthPx - c * startT) * endT
    return if (rtl) widthPx - x else x
}

/** 채움 끝이 트랙 끝으로 이어지는 구간 폭의 썸 폭 대비 비(iOS 실측 18.5px@3x = 37pt / 6). */
internal const val FillRampRatio = 1f / 6f

/**
 * 끝 넘김 오프셋(px, 화면 기준 부호). 드래그 목표 썸 중심 [targetCenterX] 가 이동 범위를 넘은 거리 o 에 대해 `d(1 - e^(-o/k))`.
 * iOS 26.5 UISlider 실측: d = 썸 폭 x [FillRampRatio](6.2pt), k = [OverdragDecayDp].
 */
internal fun sliderOverdrag(targetCenterX: Float, widthPx: Float, thumbWidthPx: Float, density: Float): Float {
    val half = thumbWidthPx / 2
    val over = when {
        targetCenterX < half -> targetCenterX - half
        targetCenterX > widthPx - half -> targetCenterX - (widthPx - half)
        else -> return 0f
    }
    val d = thumbWidthPx * FillRampRatio
    val m = d * (1f - exp(-abs(over) / (OverdragDecayDp * density)))
    return if (over < 0f) -m else m
}

internal const val OverdragDecayDp = 9f

/**
 * 드래그 중 목표 썸 중심 x(화면 기준 px). iOS 26.5 UISlider 실측: 썸은 손가락 변위를 1:1 이 아니라 `이동 범위 / 컨트롤 폭`(= (폭 - 썸 폭) / 폭) 배로 따라가며,
 * 기준점 [baselineX] 는 터치 시작점에서 [SliderMetrics.SlopDp] 만큼 간 지점이라 시작 때 썸이 점프하지 않는다.
 */
internal fun sliderDragTargetX(startCenterX: Float, baselineX: Float, x: Float, widthPx: Float, thumbWidthPx: Float): Float =
    startCenterX + (x - baselineX) * (widthPx - thumbWidthPx) / widthPx

/** 포인터 x -> 0..1 위치(역변환). [grabOffset] = 썸을 잡은 지점과 썸 중심의 차(썸 위에서 잡으면 점프하지 않게). */
internal fun sliderPointerFraction(x: Float, grabOffset: Float, widthPx: Float, thumbWidthPx: Float, rtl: Boolean): Float {
    val travel = widthPx - thumbWidthPx
    if (travel <= 0f) return 0f
    val px = if (rtl) widthPx - (x - grabOffset) else x - grabOffset
    return ((px - thumbWidthPx / 2) / travel).coerceIn(0f, 1f)
}

/** 포인터 위치에서 가장 가까운 썸(동률이면 포인터가 있는 쪽, 둘이 같은 자리면 포인터 쪽). */
internal fun nearestThumb(fraction: Float, fractions: List<Float>): Int {
    if (fractions.size < 2) return 0
    val d0 = abs(fraction - fractions[0])
    val d1 = abs(fraction - fractions[1])
    return when {
        d0 < d1 -> 0
        d1 < d0 -> 1
        else -> if (fraction > fractions[0]) 1 else 0
    }
}

/** 두 썸이 교차하지 않도록 [index] 썸의 위치를 다른 썸까지로 제한한다. */
internal fun constrainThumb(index: Int, fraction: Float, fractions: List<Float>): Float {
    val f = fraction.coerceIn(0f, 1f)
    if (fractions.size < 2) return f
    return if (index == 0) f.coerceAtMost(fractions[1]) else f.coerceAtLeast(fractions[0])
}

/** 키보드 한 번에 움직이는 위치 크기: 스텝이 있으면 1스텝, 없으면 1%(큰 이동 10%). */
internal fun sliderKeyStep(steps: Int, large: Boolean): Float = when {
    steps > 0 -> (1f / (steps + 1)) * if (large) maxOf(1, (steps + 1) / 10) else 1
    else -> if (large) 0.1f else 0.01f
}

/** 햅틱 판정: 스텝 슬라이더는 정지점을 바꿀 때마다, 연속 슬라이더는 양 끝점에 닿을 때만(iOS UISlider). */
internal fun sliderHaptic(from: Float, to: Float, steps: Int): Boolean =
    from != to && (steps > 0 || to == 0f || to == 1f)

/** 슬라이더 썸 이동 범위(px): 컨트롤 경계를 눌린 렌즈 절반 크기만큼 넓힌 값. */
internal fun sliderThumbReach(bar: Rect, density: Float): Rect =
    thumbReach(bar, SliderMetrics.LensWidthDp * density, SliderMetrics.LensHeightDp * density)

/**
 * 트랙 소스에 그릴 불투명 미채움 트랙 색: 반투명 트랙을 면 색 [background] 위에 합성한 값.
 * 렌즈가 읽는 페이지 사본에는 드래그 중 낡은 채움이 남으므로 오버레이 트랙이 불투명해야 트랙 영역의 낡은 채움을 가린다.
 */
internal fun sliderOpaqueTrack(track: Color, background: Color): Color = track.compositeOver(background)
