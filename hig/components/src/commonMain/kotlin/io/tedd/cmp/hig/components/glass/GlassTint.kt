package io.tedd.cmp.hig.components.glass

import io.tedd.cmp.hig.components.foundation.GlassTintDefaultStep
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.model.Adjust

/**
 * 프리셋 [preset] 의 틴트 단계 [step] 밝기 변화를 기존 Adjust(엔진 out = 대비·(x − 0.5) + 0.5 + 밝기)에 아핀 합성한 값. null 은 항등 Adjust 로 본다.
 * 표의 (k, β)는 0.5 기준 출력 y 에 out' = k·y + β 를 합성하는 값이며 단계 10 은 수신 객체(null 이면 항등 Adjust)를 그대로 돌려준다. 채도는 유지.
 * shortcut: 클램프는 단일 행렬 끝 1회만 적용하므로 포화색(y > 1) 영역은 적합 가정과 다를 수 있다.
 */
@OptIn(ExperimentalGlassApi::class)
internal fun Adjust?.tinted(preset: GlassTintPreset, step: Int, dark: Boolean): Adjust {
    if (step == GlassTintDefaultStep) return this ?: Adjust(0f, 1f, 1f)
    val base = this ?: Adjust(0f, 1f, 1f)
    val k = GlassTintTables.slope(preset, step, dark)
    val beta = GlassTintTables.intercept(preset, step, dark)
    val contrast = k * base.contrast
    val offset = k * (0.5f * (1f - base.contrast) + base.brightness) + beta
    return Adjust(offset - 0.5f * (1f - contrast), contrast, base.saturation)
}
