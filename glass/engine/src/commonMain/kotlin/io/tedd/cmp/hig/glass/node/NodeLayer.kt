package io.tedd.cmp.hig.glass.node

import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import io.tedd.cmp.hig.glass.debug.GlassDebug
import io.tedd.cmp.hig.glass.source.HideableLayer
import io.tedd.cmp.hig.glass.source.asHideable

/** 노드 소유 층 하나의 기록·재생 시임. 호스트 시험이 연산 순서를 기록하는 대역으로 바꾼다. */
internal interface NodeLayer {
    val hideable: HideableLayer

    fun record(density: Density, layoutDirection: LayoutDirection, size: IntSize, block: DrawScope.() -> Unit)

    /** [scope] 의 캔버스를 층으로 돌려 기록. [block] 안의 `drawContent()` 가 층에 기록되려면 이 경로여야 한다. */
    fun record(scope: DrawScope, size: IntSize, block: DrawScope.() -> Unit)

    fun draw(scope: DrawScope)

    fun release()
}

/** [GraphicsLayer] 기반 [NodeLayer]. [context] 가 있으면 [release] 때 층을 반납하고 없으면(외부 소유 층) 아무것도 하지 않는다. */
internal class GraphicsNodeLayer(private val layer: GraphicsLayer, private val context: GraphicsContext?) : NodeLayer {
    override val hideable: HideableLayer = layer.asHideable()

    override fun record(density: Density, layoutDirection: LayoutDirection, size: IntSize, block: DrawScope.() -> Unit) {
        GlassDebug.counters.onLayerRecord()
        layer.record(density, layoutDirection, size, block)
    }

    override fun record(scope: DrawScope, size: IntSize, block: DrawScope.() -> Unit) {
        GlassDebug.counters.onLayerRecord()
        with(scope) { layer.record(size, block) }
    }

    override fun draw(scope: DrawScope) {
        scope.drawLayer(layer)
    }

    override fun release() {
        context?.releaseGraphicsLayer(layer)
    }
}

/**
 * 글래스 노드가 소유한 층 6개. 본체 층 [body] 는 [under] → [content] → [over] 를 재생하는 합성 단위이고 숨김 대상이 아니다.
 * 숨김 대상은 노드 소유 층 − [content] − [body] 곧 [shadow]·[under]·[over]·[decor].
 */
internal class NodeLayers(
    val shadow: NodeLayer,
    val under: NodeLayer,
    val content: NodeLayer,
    val over: NodeLayer,
    val body: NodeLayer,
    val decor: NodeLayer,
) {
    val hidden: List<HideableLayer> = listOf(shadow.hideable, under.hideable, over.hideable, decor.hideable)

    fun release() {
        shadow.release()
        under.release()
        content.release()
        over.release()
        body.release()
        decor.release()
    }

    companion object {
        fun create(context: GraphicsContext) = NodeLayers(
            GraphicsNodeLayer(context.createGraphicsLayer(), context),
            GraphicsNodeLayer(context.createGraphicsLayer(), context),
            GraphicsNodeLayer(context.createGraphicsLayer(), context),
            GraphicsNodeLayer(context.createGraphicsLayer(), context),
            GraphicsNodeLayer(context.createGraphicsLayer(), context),
            GraphicsNodeLayer(context.createGraphicsLayer(), context),
        )
    }
}
