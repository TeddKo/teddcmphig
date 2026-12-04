package io.tedd.cmp.hig.glass.body

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntSize
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.model.Adjust
import io.tedd.cmp.hig.glass.model.BodyEffects
import io.tedd.cmp.hig.glass.model.GlassSpec
import io.tedd.cmp.hig.glass.model.Lens
import io.tedd.cmp.hig.glass.source.HideableLayer
import io.tedd.cmp.hig.glass.testing.FakeImageBitmap

internal fun spec(
    shape: CornerRadii = CornerRadii(24f, 24f, 24f, 24f),
    adjust: Adjust? = Adjust(0f, 1f, 1.5f),
    blur: Float = 8f,
    lens: Lens? = Lens(10f, 20f, 0f, false),
) = GlassSpec(shape, BodyEffects(adjust, blur, lens), null, null, null)

internal class FakeFactory : EffectChainFactory<String> {
    val plans = ArrayList<EffectChainPlan>()

    override fun create(plan: EffectChainPlan): String {
        plans += plan
        return "effect#${plans.size}"
    }
}

internal class FakeMasks(var exactBits: Int = 15) : CornerMaskResolver {
    var calls = 0
    private val bitmap = FakeImageBitmap(16, 16)

    override fun invoke(size: Size, radii: CornerRadii, out: CornerMaskSlots) {
        calls++
        out.exactBits = exactBits
        for (i in 0 until 4) {
            out.bitmap[i] = bitmap
            out.fx[i] = 16
            out.fy[i] = 16
        }
    }
}

internal class FakeHidden : HideableLayer {
    override var alpha: Float = 1f
}

internal class FakeImageLayerHost : ImageLayerHost<String> {
    val log = ArrayList<String>()
    val hidden = FakeHidden()
    var recordCount = 0
    var drawCount = 0
    var cachedDrawCount = 0
    var effectAssignments = 0
    var recordedSize: IntSize? = null
    var drawTransform: io.tedd.cmp.hig.glass.testing.Affine? = null
    override val hideable: HideableLayer get() = hidden
    override var effect: String? = null
        set(value) {
            effectAssignments++
            field = value
        }

    override fun record(scope: DrawScope, size: IntSize, block: DrawScope.() -> Unit) {
        recordCount++
        recordedSize = size
        log += "record"
        scope.block()
    }

    override fun drawCached(scope: DrawScope, size: IntSize) {
        cachedDrawCount++
        draw(scope)
    }

    override fun draw(scope: DrawScope) {
        drawCount++
        drawTransform = (scope.drawContext.canvas as? io.tedd.cmp.hig.glass.testing.FakeCanvas)?.current?.copy()
        log += "draw"
    }

    override fun release() {
        log += "release"
    }
}
