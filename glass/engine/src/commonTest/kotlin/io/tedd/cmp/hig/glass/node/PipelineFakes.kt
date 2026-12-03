package io.tedd.cmp.hig.glass.node

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import io.tedd.cmp.hig.glass.body.GlassBodyRenderer
import io.tedd.cmp.hig.glass.body.SourceInput
import io.tedd.cmp.hig.glass.body.Transform14
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.model.BodyEffects
import io.tedd.cmp.hig.glass.model.GlassSpec
import io.tedd.cmp.hig.glass.model.Lens
import io.tedd.cmp.hig.glass.model.Rim
import io.tedd.cmp.hig.glass.model.RimStyle
import io.tedd.cmp.hig.glass.model.Shadow
import io.tedd.cmp.hig.glass.source.HideableLayer
import io.tedd.cmp.hig.glass.testing.FakeCanvas

internal class FakeHiddenLayer : HideableLayer {
    override var alpha: Float = 1f
}

internal class LoggingLayer(private val name: String, private val log: MutableList<String>, private val canvas: FakeCanvas) : NodeLayer {
    val hidden = FakeHiddenLayer()
    var records = 0
    var densityRecords = 0
    var draws = 0
    var lastDrawScaleX = 1f
    override val hideable: HideableLayer get() = hidden

    override fun record(density: Density, layoutDirection: LayoutDirection, size: IntSize, block: DrawScope.() -> Unit) {
        records++
        densityRecords++
        log += "record:$name"
        CanvasDrawScope().draw(density, layoutDirection, canvas, Size(size.width.toFloat(), size.height.toFloat()), block)
        log += "end:$name"
    }

    override fun record(scope: DrawScope, size: IntSize, block: DrawScope.() -> Unit) {
        records++
        log += "record:$name"
        CanvasDrawScope().draw(scope, scope.layoutDirection, canvas, Size(size.width.toFloat(), size.height.toFloat()), block)
        log += "end:$name"
    }

    override fun draw(scope: DrawScope) {
        draws++
        lastDrawScaleX = canvas.current.a
        log += "draw:$name"
    }

    override fun release() {
        log += "release:$name"
    }
}

internal class FakeRenderer(
    override val liveLayerReference: Boolean,
    private val log: MutableList<String>,
    override val readsEverySourceLive: Boolean = false,
) : GlassBodyRenderer {
    val image = FakeHiddenLayer()
    var draws = 0
    var onDraw: () -> Unit = {}
    var updates = 0
    var rebuilds = 0
    var lastInputs: List<SourceInput> = emptyList()
    var lastGs: List<Pair<Float, Float>> = emptyList()
    override var hasOutput = true
    var lastProgress = 0f
    var lastTransform = Transform14()
    private var lastSpec: GlassSpec? = null
    private var lastSize = Size.Unspecified

    override val rebuildCount: Int get() = rebuilds
    override val hiddenLayers: List<HideableLayer> = if (liveLayerReference) listOf(image) else emptyList()

    override fun update(spec: GlassSpec, size: Size, density: Float, rtl: Boolean): Boolean {
        updates++
        val changed = spec != lastSpec || size != lastSize
        lastSpec = spec
        lastSize = size
        if (changed) rebuilds++
        return changed
    }

    override fun draw(scope: DrawScope, inputs: List<SourceInput>, transform: Transform14, progress: Float, behind: (DrawScope.() -> Unit)?) {
        draws++
        onDraw()
        log += "renderer"
        lastInputs = ArrayList(inputs)
        lastGs = inputs.map { it.g.x to it.g.y }
        lastProgress = progress
        lastTransform = transform
        behind?.invoke(scope)
    }

    override fun release() = Unit
}

internal fun sampleSpec(
    lens: Lens? = Lens(10f, 20f, 0f, false),
    shadow: Boolean = true,
    rim: Boolean = true,
    radius: Float = 24f,
    blur: Float = 0f,
): GlassSpec = GlassSpec(
    shape = CornerRadii(radius, radius, radius, radius),
    body = BodyEffects(null, blur, lens),
    rim = if (rim) Rim(RimStyle.Lit, 1.5f, 0.75f, 1f) else null,
    shadow = if (shadow) Shadow(24f, 0f, 4f, Color(0f, 0f, 0f, 0.1f), 1f) else null,
    innerShadow = if (rim) Shadow(8f, 0f, 4f, Color(0f, 0f, 0f, 0.15f), 1f) else null,
)
