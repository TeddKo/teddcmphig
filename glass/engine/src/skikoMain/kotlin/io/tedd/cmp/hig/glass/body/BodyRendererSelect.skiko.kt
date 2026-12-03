package io.tedd.cmp.hig.glass.body

import androidx.compose.ui.graphics.GraphicsContext
import io.tedd.cmp.hig.glass.shape.CornerMaskCache

internal actual fun selectBodyRenderer(context: GraphicsContext, masks: CornerMaskCache): GlassBodyRenderer =
    ShaderBodyRenderer(GraphicsImageLayerHost(context.createGraphicsLayer(), context), masks::resolveSlots, SkslEffectFactory())

@io.tedd.cmp.hig.glass.ExperimentalGlassApi
actual val glassLensFadeCrossover: Boolean = false
