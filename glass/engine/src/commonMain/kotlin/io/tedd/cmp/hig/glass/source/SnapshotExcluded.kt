package io.tedd.cmp.hig.glass.source

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireGraphicsContext
import io.tedd.cmp.hig.glass.ExperimentalGlassApi

/** 자기 층에 기록되어 조상 소스의 스냅샷을 구울 때만 숨겨지는 서브트리. 화면과 33+ 층 직접 참조에는 그대로 보인다. */
@OptIn(ExperimentalGlassApi::class)
internal class SnapshotExcludedNode(var except: GlassSource?) : Modifier.Node(), DrawModifierNode, GlassMember {
    private var layer: GraphicsLayer? = null
    private var membership: SourceMembership? = null
    override var hiddenLayers: List<HideableLayer> = emptyList()
        private set

    override fun readsSource(source: GlassSource): Boolean = source !== except

    override fun onAttach() {
        val created = requireGraphicsContext().createGraphicsLayer()
        layer = created
        hiddenLayers = listOf(created.asHideable())
        membership = SourceMembership(this).also { it.bind(ancestorGlassSources()) }
    }

    override fun rebindSources() {
        membership?.bind(ancestorGlassSources())
    }

    override fun onDetach() {
        membership?.clear()
        membership = null
        hiddenLayers = emptyList()
        layer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        layer = null
    }

    override fun ContentDrawScope.draw() {
        val recorded = layer
        if (recorded == null) {
            drawContent()
            return
        }
        val scope = this
        recorded.record { scope.drawContent() }
        drawLayer(recorded)
    }
}

@OptIn(ExperimentalGlassApi::class)
internal data class SnapshotExcludedElement(private val except: GlassSource?) : ModifierNodeElement<SnapshotExcludedNode>() {
    override fun create() = SnapshotExcludedNode(except)

    override fun update(node: SnapshotExcludedNode) {
        if (node.except === except) return
        node.except = except
        node.rebindSources()
    }
}

/**
 * 스냅샷 경로(API 23~28)가 조상 소스를 구울 때 이 서브트리를 빼는 한정자. 소스 안에서 움직이거나 투명도가 바뀌는 내용(예: 렌즈로 바뀌는 선택 알약)이
 * 늦게 도착한 스냅샷에 옛 위치·옛 색으로 구워져 렌즈 안쪽에서 번쩍이는 것을 막는다. [except] 소스의 스냅샷에서는 숨기지 않는다(예: 렌즈가 오버레이로 직접 읽는 트랙 소스). 이 내용이 바뀌는 동안 소스를 읽는 글래스는 렌즈 진행도에 따른 투명도 등으로 살아 있는 내용과 따로 이어 붙여야 한다.
 */
@ExperimentalGlassApi
fun Modifier.glassSnapshotExcluded(except: GlassSource? = null): Modifier = this then SnapshotExcludedElement(except)
