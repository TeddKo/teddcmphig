package foundation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigGlassContainer
import io.tedd.cmp.hig.components.foundation.HigGlassShape
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.LocalGlassSource
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.higGlass
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/** 글래스 정상 경로 / 투명도 줄이기 폴백 / 백드롭 null(소스 안) 폴백. 글래스는 여러 프레임 진행 후에만 그려지므로 40프레임 고정 타임스탬프로 렌더. */
class GlassFallbackSnapshotTest {
    private val size = DpSize(220.dp, 120.dp)
    private val frames = LongArray(40) { 16_666_667L * (it + 1) }

    @Composable
    private fun Pattern() {
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color(0xFFFF3B30), Color(0xFF007AFF), Color(0xFF34C759)))))
    }

    @Composable
    private fun Button() {
        Box(Modifier.size(120.dp, 44.dp).higGlass(HigGlassShape.Capsule), contentAlignment = Alignment.Center) {
            HigText("Glass")
        }
    }

    private fun scene(id: String, acc: HigAccessibility = HigAccessibility(), body: @Composable () -> Unit) {
        snapshot("glass-$id", size, frameNanos = frames) {
            HigTheme(darkTheme = false, accessibility = acc, fontFamily = SnapshotInter, content = body)
        }
    }

    @Test
    fun glassOverContainer() = scene("regular") {
        HigGlassContainer({ Pattern() }, Modifier.fillMaxSize()) { Box(Modifier.align(Alignment.Center)) { Button() } }
    }

    @Test
    fun reduceTransparencyFallsBackToOpaque() = scene("reduce-transparency", HigAccessibility(reduceTransparency = true)) {
        HigGlassContainer({ Pattern() }, Modifier.fillMaxSize()) { Box(Modifier.align(Alignment.Center)) { Button() } }
    }

    @Test
    fun nullBackdropFallsBackToOpaque() = scene("null-backdrop") {
        CompositionLocalProvider(LocalGlassSource provides null) {
            Box(Modifier.fillMaxSize()) { Pattern(); Row(Modifier.align(Alignment.Center).padding(4.dp)) { Button() } }
        }
    }

    @Test
    fun overlayEntryGetsOverlayBackdropGlass() = scene("overlay") {
        Pattern()
        io.tedd.cmp.hig.components.foundation.HigOverlay(visible = true, onDismissRequest = {}) {
            Box(Modifier.align(Alignment.Center)) { Button() }
        }
    }
}
