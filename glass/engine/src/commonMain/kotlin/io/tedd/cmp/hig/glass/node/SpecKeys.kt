package io.tedd.cmp.hig.glass.node

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toArgb
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.body.radiiPx
import io.tedd.cmp.hig.glass.decoration.DecorationCache
import io.tedd.cmp.hig.glass.decoration.DecorationKey
import io.tedd.cmp.hig.glass.decoration.DecorationKind
import io.tedd.cmp.hig.glass.decoration.RimCache
import io.tedd.cmp.hig.glass.decoration.decorationKey
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.math.clampRadii
import io.tedd.cmp.hig.glass.model.GlassSpec
import io.tedd.cmp.hig.glass.shape.CornerMaskCache

/** 스펙·크기·밀도에서 정해지는 장식 캐시 키 묶음. 그리기 경로와 사전 생성이 같은 값을 쓴다. */
@ExperimentalGlassApi
internal class SpecKeys(
    val radii: CornerRadii,
    val shadow: DecorationKey?,
    val inner: DecorationKey?,
    val rimWidthPx: Float,
    val rimSoftnessPx: Float,
    val rimInsetPx: Float = 0f,
) {
    companion object {
        fun of(spec: GlassSpec, size: Size, density: Float, rtl: Boolean): SpecKeys {
            val radii = clampRadii(spec.radiiPx(density, rtl), size.width, size.height)
            val w = size.width
            val h = size.height
            val shadow = spec.shadow?.let {
                decorationKey(DecorationKind.OuterShadow, w, h, radii, it.radius * density, 0f, it.offsetX * density, it.offsetY * density, it.color.toArgb())
            }
            val inner = spec.innerShadow?.let {
                decorationKey(DecorationKind.InnerShadow, w, h, radii, it.radius * density, 0f, it.offsetX * density, it.offsetY * density, it.color.toArgb())
            }
            return SpecKeys(radii, shadow, inner, (spec.rim?.width ?: 0f) * density, (spec.rim?.softness ?: 0f) * density, (spec.rim?.inset ?: 0f) * density)
        }
    }
}

/** [specs] 각각이 [size] 에서 쓰는 코너 마스크·그림자·림 키를 미리 생성 요청한다. 래스터는 각 캐시의 워커에서 키당 1회. */
@ExperimentalGlassApi
internal fun prewarmShapes(
    masks: CornerMaskCache,
    decorations: DecorationCache,
    rims: RimCache,
    specs: List<GlassSpec>,
    size: Size,
    density: Float,
    rtl: Boolean,
) {
    for (spec in specs) {
        val keys = SpecKeys.of(spec, size, density, rtl)
        masks.prewarm(listOf(keys.radii), size)
        val shadow = keys.shadow
        val inner = keys.inner
        if (shadow != null) decorations.prewarm(listOf(shadow))
        if (inner != null) decorations.prewarm(listOf(inner))
        if (spec.rim != null) rims.prewarm(size, listOf(keys.radii), keys.rimWidthPx, keys.rimSoftnessPx, keys.rimInsetPx)
    }
}
