package selection

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigBackground
import io.tedd.cmp.hig.components.selection.HigToggle
import org.jetbrains.skia.EncodedImageFormat
import snapshot.SnapshotInter
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test

/**
 * iOS 프로브 장면(`tools/ios-probe/scenes/toggle.{on,off}.json`, 402x874 @3x, systemGroupedBackground)과 같은 장면을 렌더해
 * build/native-scenes/toggle.<on|off>.<light|dark>.png 로 쓴다. `tools/golden_compare.py` 입력용(비교 자체는 리포트 참조, 단언 없음).
 */
class HigToggleNativeSceneRender {
    @AfterTest fun resetZeroLag() = snapshot.resetGlassZeroLag()
    private fun render(name: String, checked: Boolean, dark: Boolean) {
        System.setProperty("java.awt.headless", "true")
        val scene = ImageComposeScene(width = 1206, height = 2622, density = Density(3f)) {
            HigTheme(darkTheme = dark, fontFamily = SnapshotInter) {
                val bg = io.tedd.cmp.hig.components.foundation.HigTheme.colors.systemGroupedBackground
                CompositionLocalProvider(LocalHigBackground provides bg) {
                    Box(Modifier.fillMaxSize().background(bg)) {
                        Box(Modifier.offset(169.dp, 415.dp)) { HigToggle(checked, {}) }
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

    @Test fun onLight() = render("toggle.on.light", true, false)
    @Test fun offLight() = render("toggle.off.light", false, false)
    @Test fun onDark() = render("toggle.on.dark", true, true)
    @Test fun offDark() = render("toggle.off.dark", false, true)
}
