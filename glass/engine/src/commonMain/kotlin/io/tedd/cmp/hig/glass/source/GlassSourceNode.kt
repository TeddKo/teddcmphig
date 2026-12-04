package io.tedd.cmp.hig.glass.source

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.TraversableNode
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.debug.GlassDebug

@ExperimentalGlassApi
internal class GlassSourceNode(var source: GlassSource) :
    Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode, TraversableNode {
    override val traverseKey: Any get() = Key

    override fun ContentDrawScope.draw() {
        val scope = this
        if (source.consumePrime()) source.layer.record { }
        source.layer.record { scope.drawContent() }
        drawLayer(source.layer)
        source.onRecorded()
        GlassDebug.counters.onSourceDraw()
    }

    /**
     * 소스 인스턴스 교체. 멤버 글래스는 attach 때 한 번만 조상 소스에 등록되므로 옛 소스에 남은 멤버를 새 소스로 갈아끼운다.
     * 그렇지 않으면 새 소스가 층을 기록할 때 멤버 층을 숨기지 못해 글래스가 자기 층을 자기 안에 그리는 순환이 생긴다.
     */
    internal fun swapSource(next: GlassSource) {
        val previous = source
        if (previous === next) return
        source = next
        for (member in previous.membersSnapshot()) member.rebindSources()
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        source.moveTo(coordinates.positionInRoot())
    }

    companion object {
        val Key = Any()
    }
}

@ExperimentalGlassApi
internal data class GlassSourceElement(val source: GlassSource) : ModifierNodeElement<GlassSourceNode>() {
    override fun create() = GlassSourceNode(source)

    override fun update(node: GlassSourceNode) = node.swapSource(source)
}
