package io.tedd.cmp.hig.glass.body

import android.os.Build
import androidx.compose.ui.graphics.GraphicsContext
import io.tedd.cmp.hig.glass.gl.GlBodyRenderer
import io.tedd.cmp.hig.glass.gl.GlFallback
import io.tedd.cmp.hig.glass.gl.GlThread
import io.tedd.cmp.hig.glass.shape.CornerMaskCache

internal actual fun selectBodyRenderer(context: GraphicsContext, masks: CornerMaskCache): GlassBodyRenderer {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        return ShaderBodyRenderer(GraphicsImageLayerHost(context.createGraphicsLayer(), context), masks::resolveSlots, AgslEffectFactory())
    }
    val engine = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !GlFallback.tripped) GlThread.engine else null
    return if (engine != null) {
        GlBodyRenderer(GraphicsImageLayerHost(context.createGraphicsLayer(), context), masks::resolveSlots, engine)
    } else {
        createSnapshotBodyRenderer()
    }
}

@io.tedd.cmp.hig.glass.ExperimentalGlassApi
actual val glassLensFadeCrossover: Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
