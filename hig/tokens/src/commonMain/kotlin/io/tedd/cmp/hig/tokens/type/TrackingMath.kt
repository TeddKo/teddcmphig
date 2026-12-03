package io.tedd.cmp.hig.tokens.type

import kotlin.math.exp

/**
 * CMP iOS 는 SF 의 trak·광학 크기를 적용하지 않음(스파이크 K4). 17pt 이하는 HIG 트래킹 표를 그대로 쓰고,
 * 그 위는 네이티브와의 글자당 폭 차이 실측 보정표를 선형 보간함. 반환 단위 pt/자.
 */
internal object IosTracking {
    private val measured = arrayOf(17f to -0.432f, 20f to -0.708f, 22f to -0.894f, 28f to -1.152f, 34f to -1.482f)
    private const val EmBeyondTable = -0.0436f

    fun trackingPt(sizePt: Float, higTrackingPt: Float): Float {
        if (sizePt <= measured.first().first) return higTrackingPt
        val last = measured.last()
        if (sizePt > last.first) return EmBeyondTable * sizePt
        val i = measured.indexOfFirst { it.first >= sizePt }
        val (x0, y0) = measured[i - 1]
        val (x1, y1) = measured[i]
        return y0 + (y1 - y0) * (sizePt - x0) / (x1 - x0)
    }
}

/** Inter 공개 동적 메트릭 tracking(em) = -0.0223 + 0.185·e^(-0.1745·size). 반환 단위 pt/자. */
internal object InterTracking {
    fun trackingPt(sizePt: Float): Float = (-0.0223f + 0.185f * exp(-0.1745f * sizePt)) * sizePt
}
