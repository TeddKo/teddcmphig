package io.tedd.cmp.hig.glass.node

import androidx.compose.runtime.MutableState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.model.GlassSources
import io.tedd.cmp.hig.glass.model.GlassSpec
import io.tedd.cmp.hig.glass.snapshot.GlassWindowHold
import io.tedd.cmp.hig.glass.source.GlassSource

/** 변환이 없는 노드의 격리용 빈 블록. 항상 같은 인스턴스여야 한정자 갱신이 변경으로 보이지 않는다. */
internal val EmptyLayerBlock: GraphicsLayerScope.() -> Unit = {}

/**
 * 글래스 면 한정자.
 * 모든 값은 람다이며 그리기 단계에서 읽는다.
 *
 * - [progress]: 누름 진행도 π(0..1). 스냅샷 변형(Rest·Press) 평가용이고 엔진은 의미를 모른다.
 * - [spec]: π 에서 평가한 시각 값. null 이면 글래스 없이 behind·surface·내용·front 만 그린다.
 * - [layerBlock]: 노드 자신의 변환(F14). 배율·피벗은 소스 역변환에 쓰인다. 알파는 컴포즈 층이 아니라 [GlassPipeline] 이 그림자 번짐까지 담는 경계로 적용한다(컴포즈 층 알파는 그림자를 노드 크기 사각형으로 자른다). null 이어도 격리용 층은 항상 둔다(무효화가 조상 층으로 번지는 것을 차단).
 * - [reach]: 글래스가 연속 동작 중 덮을 수 있는 이동 범위(루트 좌표 px). 엔진이 소스별 루트 원점으로 변환하고 현재 경계를 합친다. null 이면 소스 전체.
 * - [export], [exportDraw]: 이 노드 출력을 다른 글래스의 소스로 내보내는 소스와 π 인자 기록 람다.
 * - [hold]: attach 때 멤버 소스·export 를 등록할 창 홀드.
 * - [behind]·[surface]·[front]: 본체 아래·위·맨 앞 그리기. 눌림 광은 [surface] 의 마지막 항목(내용 아래)에 그린다.
 * - [staticShadow]: 켜면 바깥 그림자를 [layerBlock] 배율의 역으로 그려 눌림 배율에도 그림자 크기가 변하지 않는다(그림자는 노드 층 안에서 기록되어 층 배율을 따라가므로).
 * - [hideOwnContent]: 켜면 소스 사본을 뜰 때 이 글래스의 자식(content 층)도 숨겨, 자기 글리프가 자기 렌즈 배경에 남아 이동 중 낡은 사본으로 따라붙는 잔상을 막는다. 렌즈가 형제 내용을 굴절해야 하는 면(탭 바 등)은 켜지 않는다.
 * - [sourceOnly]: 켜면 이 노드 출력이 화면에 직접 보이지 않고 조상 소스를 읽는 다른 글래스에만 쓰임을 뜻한다. 그런 글래스가 모두 비활성(스펙 null)이면 GL 본체 렌더를 건너뛴다.
 */
@ExperimentalGlassApi
fun Modifier.glass(
    sources: GlassSources,
    progress: () -> Float,
    spec: (pi: Float) -> GlassSpec?,
    layerBlock: (GraphicsLayerScope.() -> Unit)? = null,
    reach: (() -> Rect?)? = null,
    export: GlassSource? = null,
    exportDraw: (DrawScope.(pi: Float) -> Unit)? = null,
    hold: GlassWindowHold? = null,
    behind: (DrawScope.() -> Unit)? = null,
    surface: (DrawScope.() -> Unit)? = null,
    front: (DrawScope.() -> Unit)? = null,
    staticShadow: Boolean = false,
    sourceOnly: Boolean = false,
    hideOwnContent: Boolean = false,
): Modifier = glassReporting(sources, progress, spec, layerBlock, reach, export, exportDraw, hold, behind, surface, front, staticShadow, sourceOnly, null, hideOwnContent)

/**
 * [glass] 와 같되 본체 출력이 지금 그릴 수 있는 상태인지를 [outputReady] 에 알린다. 값은 그리기 단계에서 갱신되며 읽는 쪽도 그리기 람다 안에서만 읽어야 재구성이 없다.
 * 스냅샷·셰이더 경로는 글래스를 그린 뒤 항상 true 이고, GL 경로는 첫 출력 전이나 렌더가 멈춰 그릴 출력이 없는 동안 false 이다. 글래스를 그리지 않는 프레임(스펙 null)에서는 바꾸지 않으며 노드가 떼어지면 false 로 되돌린다.
 */
@ExperimentalGlassApi
fun Modifier.glassReporting(
    sources: GlassSources,
    progress: () -> Float,
    spec: (pi: Float) -> GlassSpec?,
    layerBlock: (GraphicsLayerScope.() -> Unit)?,
    reach: (() -> Rect?)?,
    export: GlassSource?,
    exportDraw: (DrawScope.(pi: Float) -> Unit)?,
    hold: GlassWindowHold?,
    behind: (DrawScope.() -> Unit)?,
    surface: (DrawScope.() -> Unit)?,
    front: (DrawScope.() -> Unit)?,
    staticShadow: Boolean,
    sourceOnly: Boolean,
    outputReady: MutableState<Boolean>?,
    hideOwnContent: Boolean = false,
): Modifier {
    return this.then(layerBlock?.let { AlphaFreeLayerBlock(it) } ?: Modifier.graphicsLayer(EmptyLayerBlock)) then GlassElement(sources, progress, spec, layerBlock, reach, export, exportDraw, hold, behind, surface, front, staticShadow, sourceOnly, outputReady, hideOwnContent)
}
