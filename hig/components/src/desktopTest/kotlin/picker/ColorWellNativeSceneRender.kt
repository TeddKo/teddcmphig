package picker

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.picker.ColorWellBody
import org.jetbrains.skia.EncodedImageFormat
import snapshot.SnapshotInter
import java.io.File
import kotlin.test.Test

/**
 * iOS 프로브 장면 `tools/ios-probe/scenes/colorwell.json`(402x874 @3x, systemGroupedBackground, 우물 프레임 187,420,28,28, 색 #33C759)과
 * 같은 장면을 build/native-scenes/colorwell.<light|dark>.png 로 쓴다. `tools/golden_compare.py` 입력용(단언 없음).
 */
class ColorWellNativeSceneRender {
    private fun render(name: String, dark: Boolean) {
        System.setProperty("java.awt.headless", "true")
        val scene = ImageComposeScene(width = 1206, height = 2622, density = Density(3f)) {
            HigTheme(darkTheme = dark, fontFamily = SnapshotInter) {
                val bg = HigTheme.colors.systemGroupedBackground
                Box(Modifier.fillMaxSize().background(bg)) {
                    Box(Modifier.offset(187.dp, 420.dp)) { ColorWellBody(Color(0.2f, 0.78f, 0.35f)) }
                }
            }
        }
        val png = try {
            repeat(2) { scene.render() }
            scene.render().encodeToData(EncodedImageFormat.PNG)!!.bytes
        } finally {
            scene.close()
        }
        val out = File(System.getProperty("hig.reportDir")).resolve("../native-scenes").canonicalFile.also { it.mkdirs() }
        File(out, "$name.png").writeBytes(png)
    }

    @Test fun light() = render("colorwell.light", false)
    @Test fun dark() = render("colorwell.dark", true)
}
