package io.tedd.cmp.hig.glass.overscroll

import kotlin.math.E
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln

/** 스트레치 한 조각: 출력 구간 [out0, out1] 이 원본 구간 [src0, src1] 을 선형 확대해 그려짐. */
internal data class StretchSlice(val out0: Float, val out1: Float, val src0: Float, val src1: Float)

/**
 * Android 12 스트레치 수식 모음.
 * 상수 출처: AOSP android.widget.EdgeEffect (android-36.1 소스, 개별 항목 주석 없이 이름 동일),
 * androidx.compose.foundation EdgeEffectCompat·AndroidOverscroll (1.12.0 소스).
 * 화면 변환의 위치별 강도 보간 형태는 HWUI StretchEffect.cpp 발췌만 확인됨, 세부 곡선은 미확인.
 */
internal object StretchMath {
    const val LinearStretchIntensity = 0.016f
    const val ExpStretchIntensity = 0.016f
    const val ScrollDistAffectedByExpStretch = 0.33f
    const val NaturalFrequency = 24.657
    const val DampingRatio = 0.98
    const val OnAbsorbVelocityAdjustment = 13f
    const val LinearVelocityTakeOver = 200f
    const val LinearDistanceTakeOver = 8.0
    const val VelocityThreshold = 0.01
    const val ValueThreshold = 0.001
    const val InterpolationStrength = 0.7f
    const val FlingDestretchFactor = 4f
    const val SliceCount = 24

    private const val Inflection = 0.35f
    private const val GravityEarth = 9.80665f
    private const val InchesPerMeter = 39.37f
    private val DecelerationRate = ln(0.78) / ln(0.9)
    private val DecelMinusOne = DecelerationRate - 1.0

    /** 정규화 당김 거리(0..1) → 스트레치 강도. EdgeEffect.dampStretchVector 와 동일. */
    fun dampStretchVector(normalized: Float): Float {
        val sign = if (normalized > 0f) 1f else -1f
        val overscroll = abs(normalized)
        val linear = LinearStretchIntensity * overscroll
        val scalar = E / ScrollDistAffectedByExpStretch
        val expo = ExpStretchIntensity * (1 - exp(-overscroll * scalar))
        return sign * (linear + expo.toFloat())
    }

    /** OverScroller 스플라인 감속 기준 플링 이동 거리(px). Compose EdgeEffectCompat.flingDistance 와 동일. */
    fun flingDistance(velocity: Float, density: Float, scrollFriction: Float): Float {
        val coefficient = (GravityEarth * InchesPerMeter * density * 160f * 0.84f).toDouble()
        val l = ln(Inflection * abs(velocity) / (scrollFriction * coefficient))
        return (scrollFriction * coefficient * exp(DecelerationRate / DecelMinusOne * l)).toFloat()
    }

    /**
     * 시작 가장자리 고정 기준 출력 위치 → 원본 위치.
     * 끝단 보정 distanceStretched = extent / (1 + overscroll) 는 HWUI 발췌 확인, 위치 가중은 선형 보간(미확인).
     */
    fun sourceAt(out: Float, extent: Float, overscroll: Float): Float {
        val stretched = extent / (1f + overscroll)
        val offset = extent - out
        val variation = (1f - InterpolationStrength) + InterpolationStrength * (offset / extent)
        return stretched - offset / (1f + overscroll * variation)
    }

    /** 가장자리 쪽 side(+1 시작, -1 끝) 기준 균등 분할 조각 목록. out/src 모두 오름차순. */
    fun slices(extent: Float, overscroll: Float, side: Int, count: Int = SliceCount): List<StretchSlice> {
        val list = List(count) { i ->
            val o0 = extent * i / count
            val o1 = extent * (i + 1) / count
            val s0 = sourceAt(o0, extent, overscroll)
            val s1 = sourceAt(o1, extent, overscroll)
            if (side >= 0) StretchSlice(o0, o1, s0, s1) else StretchSlice(extent - o1, extent - o0, extent - s1, extent - s0)
        }
        return if (side >= 0) list else list.asReversed()
    }
}
