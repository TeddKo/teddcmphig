package io.tedd.cmp.hig.glass.snapshot

import android.os.Build
import androidx.compose.ui.graphics.GraphicsContext
import io.tedd.cmp.hig.glass.gl.GlFallback
import io.tedd.cmp.hig.glass.gl.GlThread
import kotlinx.coroutines.Dispatchers

internal actual fun createWindowSnapshotter(context: GraphicsContext): Snapshotter {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU && !GlFallback.tripped) GlThread.warmUp()
    val capability = LazyCapability { CapabilityProbe.run(context) }
    return BakingSnapshotter(createAndroidSnapshotter(), { capability.choice() }, Dispatchers.Default, { context })
}
