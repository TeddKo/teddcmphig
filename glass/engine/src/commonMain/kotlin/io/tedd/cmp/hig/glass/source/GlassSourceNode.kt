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

    override fun update(node: GlassSourceNode) {
        node.source = source
    }
}
