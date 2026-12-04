package io.tedd.cmp.hig.glass.node

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidatePlacement
import androidx.compose.ui.unit.Constraints
import io.tedd.cmp.hig.glass.model.Shadow
import kotlin.math.abs
import kotlin.math.ceil

/**
 * 노드 알파가 1 미만일 때 노드 그리기를 감싸는 오프스크린 층의 경계.
 * 컴포즈 층 알파는 층을 노드 크기에 묶어 노드 밖으로 번지는 바깥 그림자를 사각형으로 잘라내므로, 엔진이 그림자 번짐 반경(반경 2배 + 오프셋)만큼 넓힌 경계로 직접 연다.
 * 그림자가 없거나 알파가 0 이면 노드 경계 그대로.
 */
internal fun fadeLayerBounds(size: Size, shadow: Shadow?, density: Float): Rect {
    val pad = if (shadow == null || !(shadow.alpha > 0f)) 0f else ceil((2f * shadow.radius + maxOf(abs(shadow.offsetX), abs(shadow.offsetY))) * density)
    return Rect(0f - pad, 0f - pad, size.width + pad, size.height + pad)
}

/**
 * [inner] 를 실행한 뒤 알파만 1 로 되돌리는 층 블록. 알파는 [GlassPipeline] 이 넓힌 경계의 오프스크린 층으로 따로 적용한다.
 * 배율·이동·피벗 등 나머지 값은 그대로 두며, 같은 [inner] 를 감싼 인스턴스는 서로 같아 한정자 갱신이 변경으로 보이지 않는다.
 * JS 대상은 함수 인터페이스 구현을 금지하므로 층 블록 자체가 아니라 층을 여는 한정자 요소로 구현.
 */
internal data class AlphaFreeLayerBlock(private val inner: GraphicsLayerScope.() -> Unit) : ModifierNodeElement<AlphaFreeLayerNode>() {
    /** [inner] 실행 뒤 알파만 1 로 되돌림. */
    fun invoke(scope: GraphicsLayerScope) {
        scope.inner()
        scope.alpha = 1f
    }

    override fun create(): AlphaFreeLayerNode = AlphaFreeLayerNode(this)

    override fun update(node: AlphaFreeLayerNode) = node.update(this)
}

/** [AlphaFreeLayerBlock] 의 층을 여는 배치 노드. */
internal class AlphaFreeLayerNode(private var block: AlphaFreeLayerBlock) : Modifier.Node(), LayoutModifierNode {
    private var layerBlock: GraphicsLayerScope.() -> Unit = layerBlockOf(block)

    /** 감싼 블록 교체와 재배치 요청. */
    fun update(next: AlphaFreeLayerBlock) {
        if (next == block) return
        block = next
        layerBlock = layerBlockOf(next)
        invalidatePlacement()
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) { placeable.placeWithLayer(0, 0, layerBlock = layerBlock) }
    }
}

private fun layerBlockOf(block: AlphaFreeLayerBlock): GraphicsLayerScope.() -> Unit = { block.invoke(this) }
