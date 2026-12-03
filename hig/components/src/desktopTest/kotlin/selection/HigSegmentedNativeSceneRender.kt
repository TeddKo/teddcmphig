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
import io.tedd.cmp.hig.components.selection.HigSegmentedControl
import org.jetbrains.skia.EncodedImageFormat
import snapshot.SnapshotInter
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test

/**
 * iOS 프로브 장면(`tools/ios-probe/scenes/segmented.json`, 402x874 @3x, systemGroupedBackground; 362x32 세그먼트 3개를 y=300/400/500 에
 * 선택 0/1/2 로 배치)과 같은 장면을 렌더해 build/native-scenes/segmented.<light|dark>.png 로 쓴다. `tools/golden_compare.py` 입력용(단언 없음).
 */
class HigSegmentedNativeSceneRender {
    @AfterTest fun resetZeroLag() = snapshot.resetGlassZeroLag()
    private fun render(name: String, dark: Boolean) {
        System.setProperty("java.awt.headless", "true")
        val scene = ImageComposeScene(width = 1206, height = 2622, density = Density(3f)) {
            HigTheme(darkTheme = dark, fontFamily = SnapshotInter) {
                val bg = HigTheme.colors.systemGroupedBackground
                CompositionLocalProvider(LocalHigBackground provides bg) {
                    Box(Modifier.fillMaxSize().background(bg)) {
                        listOf(300, 400, 500).forEachIndexed { i, y ->
                            Box(Modifier.offset(20.dp, (y - 6).dp).width(362.dp)) {
                                HigSegmentedControl(i, {}) { segment("One"); segment("Two"); segment("Three") }
                            }
                        }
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
        val out = File(System.getProperty("hig.reportDir")).parentFile.resolve("native-scenes").also { it.mkdirs() }
        File(out, "$name.png").writeBytes(png)
    }

    @Test fun light() = render("segmented.light", false)
    @Test fun dark() = render("segmented.dark", true)
}
