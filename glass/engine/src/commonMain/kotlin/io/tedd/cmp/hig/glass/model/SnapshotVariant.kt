package io.tedd.cmp.hig.glass.model

import androidx.compose.ui.graphics.GraphicsLayerScope
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.source.GlassSource

/** 스냅샷에 반영되는 층 변환 서명. */
@ExperimentalGlassApi
data class LayerKey(
    val source: GlassSource,
    val scaleX: Float,
    val scaleY: Float,
    val translationX: Float,
    val translationY: Float,
    val rotationZ: Float,
    val alpha: Float,
)

/** 스냅샷 내용 동일성 키: 색 조정·블러(dp)·층 변환. 굴절은 스냅샷에 굽지 않으므로 제외. */
@ExperimentalGlassApi
data class SnapshotKey(val adjust: Adjust, val blur: Float, val layers: List<LayerKey>)

/** 누름 진행도 pi 에서 평가한 스냅샷 변형. */
@ExperimentalGlassApi
data class SnapshotVariant(val pi: Float, val key: SnapshotKey)

private val NeutralAdjust = Adjust(0f, 1f, 1f)

private fun layerKey(layer: SourceLayer, pi: Float, scope: RecordingLayerScope): LayerKey {
    scope.reset()
    layer.transform?.invoke(scope, pi)
    return LayerKey(layer.source, scope.scaleX, scope.scaleY, scope.translationX, scope.translationY, scope.rotationZ, scope.alpha)
}

private fun snapshotKey(spec: GlassSpec?, sources: GlassSources, pi: Float, scope: RecordingLayerScope): SnapshotKey =
    SnapshotKey(
        adjust = spec?.body?.adjust?.takeUnless { it.isNoOp } ?: NeutralAdjust,
        blur = spec?.body?.blur?.coerceAtLeast(0f) ?: 0f,
        layers = sources.layers.map { layerKey(it, pi, scope) },
    )

/**
 * pi = 0·1 로 평가한 스냅샷 키가 같으면 변형 하나, 다르면 Rest(0)·Press(1) 둘.
 * 두 평가 모두 스펙이 null 이면 빈 목록.
 */
@ExperimentalGlassApi
fun snapshotVariants(spec: (Float) -> GlassSpec?, sources: GlassSources): List<SnapshotVariant> {
    val s0 = spec(0f)
    val s1 = spec(1f)
    if (s0 == null && s1 == null) return emptyList()
    val scope = RecordingLayerScope()
    val k0 = snapshotKey(s0, sources, 0f, scope)
    val k1 = snapshotKey(s1, sources, 1f, scope)
    return if (k0 == k1) listOf(SnapshotVariant(0f, k0)) else listOf(SnapshotVariant(0f, k0), SnapshotVariant(1f, k1))
}
