package selection

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigBackground
import io.tedd.cmp.hig.components.selection.HigSlider
import org.jetbrains.skia.EncodedImageFormat
import snapshot.SnapshotInter
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test

/**
 * iOS 프로브 장면(`tools/ios-probe/scenes/slider.v{0,30,100}.json`, 402x874 @3x, systemGroupedBackground, 슬라이더 프레임 20,420,362x34)과
 * 같은 장면을 렌더해 build/native-scenes/slider.v<N>.<light|dark>.png 로 쓴다. `tools/golden_compare.py` 입력용(단언 없음).
 */
class HigSliderNativeSceneRender {
    @AfterTest fun resetZeroLag() = snapshot.resetGlassZeroLag()
    private fun render(name: String, value: Float, dark: Boolean) {
        System.setProperty("java.awt.headless", "true")
        val scene = ImageComposeScene(width = 1206, height = 2622, density = Density(3f)) {
            HigTheme(darkTheme = dark, fontFamily = SnapshotInter) {
                val bg = HigTheme.colors.systemGroupedBackground
                CompositionLocalProvider(LocalHigBackground provides bg) {
                    Box(Modifier.fillMaxSize().background(bg)) {
                        Box(Modifier.offset(20.dp, 415.dp)) { HigSlider(value, {}, Modifier.width(362.dp)) }
                    }
                }
            }
        }
        val png = try {
            repeat(3) { scene.render() }
            scene.render().encodeToData(EncodedImageFormat.PNG)!!.bytes
        } finally {
            scene.close()
        }
        val out = File(System.getProperty("hig.reportDir")).resolve("../native-scenes").canonicalFile.also { it.mkdirs() }
        File(out, "$name.png").writeBytes(png)
    }

    @Test fun v0Light() = render("slider.v0.light", 0f, false)
    @Test fun v30Light() = render("slider.v30.light", 0.3f, false)
    @Test fun v100Light() = render("slider.v100.light", 1f, false)
    @Test fun v0Dark() = render("slider.v0.dark", 0f, true)
    @Test fun v30Dark() = render("slider.v30.dark", 0.3f, true)
    @Test fun v100Dark() = render("slider.v100.dark", 1f, true)
}
