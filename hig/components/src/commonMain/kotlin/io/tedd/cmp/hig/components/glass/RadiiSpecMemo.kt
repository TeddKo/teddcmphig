package io.tedd.cmp.hig.components.glass

import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.model.GlassSpec
import kotlin.math.roundToInt

/**
 * 위·아래 반경(dp)을 [step] 단위로 양자화해 같은 값이면 같은 [GlassSpec] 인스턴스를 돌려주는 기억 장치.
 * 반경이 프레임마다 변하는 시트가 그리기 단계에서 스펙을 새로 만들지 않게 한다(엔진 마스크 키 간격 이내로 양자화).
 */
@OptIn(ExperimentalGlassApi::class)
internal class RadiiSpecMemo(private val build: (CornerRadii) -> GlassSpec) {
    private var topKey = Int.MIN_VALUE
    private var bottomKey = Int.MIN_VALUE
    private var cached: GlassSpec? = null

    fun at(top: Float, bottom: Float, step: Float): GlassSpec {
        val t = (top / step).roundToInt()
        val b = (bottom / step).roundToInt()
        val hit = cached
        if (hit != null && t == topKey && b == bottomKey) return hit
        topKey = t
        bottomKey = b
        val radii = CornerRadii(t * step, t * step, b * step, b * step)
        return build(radii).also { cached = it }
    }
}
