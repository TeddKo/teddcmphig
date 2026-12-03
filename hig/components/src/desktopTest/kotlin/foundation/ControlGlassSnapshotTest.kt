package foundation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.ControlGlassBox
import io.tedd.cmp.hig.components.foundation.GlassWhite
import io.tedd.cmp.hig.components.glass.GlassPresets
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.higLens
import io.tedd.cmp.hig.components.foundation.rememberControlGlass
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import snapshot.SnapshotInter
import snapshot.snapshot
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlin.test.Test

/** G3 로컬 렌즈: 트랙(소스) 위 렌즈 진행도 0/0.5/1 과 투명도 줄이기 폴백. */
class ControlGlassSnapshotTest {
    @Composable
    private fun Control(progress: Float) {
        val glass = rememberControlGlass()
        val ready = remember { mutableStateOf(false) }
        ControlGlassBox(
            glass, Modifier.size(63.dp, 28.dp),
            source = { Box(Modifier.size(63.dp, 28.dp).background(Color(0xFF34C759), RoundedCornerShape(50))) },
        ) {
            Box(
                Modifier.align(Alignment.CenterStart).offset(x = 12.dp).requiredSize(57.dp, 37.dp)
                    .higLens(
                        spec = { GlassPresets.sliderThumb(it) }, progress = { progress }, hold = null, fill = GlassWhite,
                        surface = { pi -> drawRect(GlassWhite, alpha = GlassPresets.thumbSurfaceAlpha(pi)) },
                        layerBlock = {}, overlay = glass.track, outputReady = ready,
                    ),
            )
        }
    }

    private fun scene(id: String, progress: Float, acc: HigAccessibility = HigAccessibility()) {
        snapshot("control-glass-$id", DpSize(120.dp, 70.dp), warmupFrames = 2) {
            HigTheme(darkTheme = false, accessibility = acc, fontFamily = SnapshotInter) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Control(progress) }
            }
        }
    }

    @Test fun rest() = scene("rest", 0f)
    @Test fun half() = scene("half", 0.5f)
    @Test fun lens() = scene("lens", 1f)
    @Test fun reduceTransparency() = scene("reduce-transparency", 1f, HigAccessibility(reduceTransparency = true))
}
