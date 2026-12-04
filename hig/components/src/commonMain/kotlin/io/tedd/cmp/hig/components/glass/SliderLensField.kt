package io.tedd.cmp.hig.components.glass

import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.model.RadialField
import kotlin.math.max
import kotlin.math.sqrt

/**
 * 슬라이더 썸 렌즈의 반경 굴절장. 굴절 변위는 깊이·세기 렌즈 곡선 `-amount·(1 - sqrt(1 - t²))`(t = 1 - u/depth)을 49매듭으로 옮긴 값이고,
 * 분산(R−B 변위 차)은 iOS 26.5 UV 맵 실측 탭 칩 곡선([TabChipField])을 [splitScale] 배·[splitStretch] 분의 1 폭으로 줄여 얇은 림 띠로 쓴다.
 * 블러와 중심 배율은 없다.
 */
@OptIn(ExperimentalGlassApi::class)
internal object SliderLensField {
    private const val Step = 0.5f
    private const val Knots = RadialField.Knots

    /** 렌즈 곡선의 림에서 안쪽 거리 [u] 에서의 법선 변위(dp). 깊이 [depth] 보다 안쪽은 0. */
    internal fun lensShift(u: Float, depth: Float, amount: Float): Float {
        if (depth <= 0f || u >= depth) return 0f
        val t = 1f - max(u, 0f) / depth
        return -amount * (1f - sqrt(max(1f - t * t, 0f)))
    }

    /** [table] 을 u 축으로 [stretch] 배 압축하고 [scale] 배한 49매듭. */
    internal fun squeeze(table: FloatArray, scale: Float, stretch: Float): FloatArray = FloatArray(Knots) { i ->
        val x = i * stretch
        val lo = x.toInt()
        if (lo >= table.size) 0f else {
            val t = x - lo
            val next = if (lo + 1 < table.size) table[lo + 1] else 0f
            scale * (table[lo] * (1f - t) + next * t)
        }
    }

    fun build(depth: Float, amount: Float, splitScale: Float, splitStretch: Float): RadialField {
        val base = TabChipField.field
        return RadialField(
            Step,
            FloatArray(Knots) { lensShift(it * Step, depth, amount) },
            squeeze(base.splitX, splitScale, splitStretch),
            squeeze(base.splitY, splitScale, splitStretch),
            FloatArray(Knots),
            1f,
            1f,
        )
    }
}
