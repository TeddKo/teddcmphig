package io.tedd.cmp.hig.components.foundation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.glass.model.GlassSources
import io.tedd.cmp.hig.glass.model.GlassSpec
import io.tedd.cmp.hig.glass.model.SourceLayer
import io.tedd.cmp.hig.glass.node.glassReporting
import io.tedd.cmp.hig.glass.snapshot.GlassWindowHold
import io.tedd.cmp.hig.glass.source.GlassSource
import io.tedd.cmp.hig.glass.source.glassSource
import io.tedd.cmp.hig.glass.source.rememberGlassSource

/**
 * G3 로컬 컨트롤 소스. 컨트롤 하나의 트랙을 별도 소스로 기록해 썸 글래스가 [페이지, 트랙] 을 읽는다.
 */
@Stable
class ControlGlass internal constructor(internal val track: GlassSource) {
    internal val bounds = RootBounds()
}

@Composable
fun rememberControlGlass(): ControlGlass {
    val track = rememberGlassSource(Color.Transparent)
    return remember(track) { ControlGlass(track) }
}

/**
 * 컨트롤 레이아웃 컨테이너. 크기는 [modifier] 가 정한다(예: `Modifier.size(63.dp, 28.dp)`).
 * - [source]: 트랙(가운데 정렬, 트랙이 자기 크기를 직접 정한다). 트랙 소스는 [bleed] 만큼 사방으로 넓어져 컨트롤 자신의 크기·레이아웃에는 영향 없음.
 *   소스 노드는 격리 층 안에 있어 같은 컨트롤의 썸·라벨 무효화로 재기록되지 않는다. 드래그 중 바뀌는 트랙 내용은 `glassSourceVolatile` 로 따로 격리해야 한다.
 * - [content]: 글래스 형제. 소스 뒤에 그려지며 안에서 [higLens] 가 페이지와 이 트랙을 읽는다.
 */
@Composable
fun ControlGlassBox(
    glass: ControlGlass,
    modifier: Modifier = Modifier,
    bleed: Dp = 12.dp,
    source: @Composable BoxScope.() -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.trackRootBounds(glass.bounds)) {
        Box(Modifier.matchParentSize().graphicsLayer(IsolateLayer).bleedLayout(bleed).glassSource(glass.track)) {
            Box(Modifier.matchParentSize(), contentAlignment = Alignment.Center, content = source)
        }
        content()
    }
}

/** [color] 면을 칠하고 [LocalHigBackground] 를 갱신한다. 카드·그룹 섹션처럼 시스템 배경과 다른 면 위의 컨트롤이 실제 면 색을 백드롭으로 쓰게 한다. */
@Composable
fun HigSurface(color: Color, modifier: Modifier = Modifier, shape: Shape = RectangleShape, content: @Composable () -> Unit) {
    Box(modifier.background(color, shape)) {
        CompositionLocalProvider(LocalHigBackground provides color, content = content)
    }
}

/** 부모가 정한 고정 크기를 그대로 보고하되, 자식은 사방 [bleed] 만큼 크게 재서 음수 오프셋에 놓는다(소스 중심은 컨트롤 중심과 일치). */
internal fun Modifier.bleedLayout(bleed: Dp): Modifier = layout { measurable, constraints ->
    val b = bleed.roundToPx()
    val p = measurable.measure(Constraints.fixed(constraints.maxWidth + 2 * b, constraints.maxHeight + 2 * b))
    layout(constraints.maxWidth, constraints.maxHeight) { p.place(-b, -b) }
}

/**
 * 눌림·드래그 렌즈(썸·칩). 글래스는 항상 붙어 있고 면색 알파는 [surface] 가 π 로 줄인다(F17).
 * 크기는 고정이며 눌림 배율은 [layerBlock] 이 준다(노드는 자기 layerBlock 안에서만 배율을 안다). 읽는 소스는 페이지와 [overlay]([overlayTransform] 적용). [pageExtra] 가 있으면 페이지 바로 위에 겹쳐 읽는다(스크롤 에지 가림막).
 * [outputReady] 는 GL 본체 출력이 지금 그릴 수 있는 상태인지 엔진이 알리는 값이다. false 인 동안 [surface] 는 π 를 0 으로 받아 원래 면이 그대로 남고 true 가 되면 π 대로 줄어 렌즈와 교차한다. 쓰는 쪽도 원래 면 알파를 [lensShown] 으로 정하고 그리기 람다 안에서만 읽는다.
 * 투명도 줄이기이거나 소스가 없으면 글래스 없이 [fill] 채움만 그리고, [spec] 이 null 이면 글래스 없이 [surface] 만 그려 뒤의 면이 그대로 비친다. 람다는 모두 그리기 단계에서 읽는다.
 */
@Composable
internal fun Modifier.higLens(
    spec: (Float) -> GlassSpec?,
    progress: () -> Float,
    hold: GlassWindowHold?,
    fill: Color,
    surface: DrawScope.(Float) -> Unit,
    layerBlock: GraphicsLayerScope.() -> Unit,
    overlay: GlassSource? = null,
    overlayTransform: (GraphicsLayerScope.(Float) -> Unit)? = null,
    pageExtra: GlassSource? = null,
    container: RootBounds? = null,
    reachOf: ((Rect) -> Rect)? = null,
    outputReady: MutableState<Boolean>,
): Modifier {
    val page = LocalGlassSource.current
    val acc = HigTheme.accessibility
    val background = LocalHigBackground.current
    val currentProgress by rememberUpdatedState(progress)
    val currentSurface by rememberUpdatedState(surface)
    val currentLayer by rememberUpdatedState(layerBlock)
    val currentOverlay by rememberUpdatedState(overlayTransform)
    val stableProgress = remember { { currentProgress() } }
    val stableSurface = remember(outputReady) { val block: DrawScope.() -> Unit = { currentSurface(this, lensShown(outputReady.value, currentProgress())) }; block }
    val stableLayer = remember { val block: GraphicsLayerScope.() -> Unit = { currentLayer(this) }; block }
    val stableOverlay = remember(overlayTransform != null) {
        if (overlayTransform == null) null else { val block: GraphicsLayerScope.(Float) -> Unit = { pi -> currentOverlay?.invoke(this, pi) }; block }
    }
    val sources = remember(page, pageExtra, overlay, background, stableOverlay) {
        page?.let {
            GlassSources(listOfNotNull(SourceLayer(it, null), pageExtra?.let { e -> SourceLayer(e, null) }, overlay?.let { o -> SourceLayer(o, stableOverlay) }), background)
        }
    }
    if (acc.reduceTransparency || sources == null) return this.background(fill, CapsuleShape)
    val reach = remember(container, reachOf) {
        if (container == null || reachOf == null) null else { val block: () -> Rect? = { container.get()?.let(reachOf) }; block }
    }
    return this.glassReporting(sources, stableProgress, spec, stableLayer, reach, null, null, hold, null, stableSurface, null, false, false, outputReady)
}

/** 원래 면(썸·필)과 렌즈의 교차에 쓰는 진행도. 렌즈 출력이 아직 없으면 0 이라 원래 면 알파가 1 로 남고, 있으면 [pi] 그대로. */
internal fun lensShown(outputReady: Boolean, pi: Float): Float = if (outputReady) pi else 0f

private val CapsuleShape = RoundedCornerShape(percent = 50)

/** 눌림 진행도 [l] 에서 [rest] 크기가 [pressed] 크기로 커지는 배율. */
internal fun lensScale(l: Float, rest: Float, pressed: Float): Float = 1f + (pressed / rest - 1f) * l
