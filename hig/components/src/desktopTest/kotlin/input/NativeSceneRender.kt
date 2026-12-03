package input

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.input.HigSecureField
import io.tedd.cmp.hig.components.input.HigTextEditor
import io.tedd.cmp.hig.components.input.HigTextField
import io.tedd.cmp.hig.components.input.HigTextFieldStyle
import org.jetbrains.skia.EncodedImageFormat
import snapshot.SnapshotInter
import java.io.File
import kotlin.test.Test

/**
 * scenes/text-fields.json 을 402x874pt, density 3 으로 렌더해 build/native-compare/ours-<변형>.png 로 쓴다.
 * 비교는 `tools/golden_compare.py` 로 iOS 프로브 렌더와 수행(검증 없음).
 */
class NativeSceneRender {
    @Test fun light() = render("light", dark = false)
    @Test fun dark() = render("dark", dark = true)

    private fun render(name: String, dark: Boolean) {
        System.setProperty("java.awt.headless", "true")
        val scene = ImageComposeScene(402 * 3, 874 * 3, Density(3f)) {
            HigTheme(darkTheme = dark, fontFamily = SnapshotInter) {
                Box(Modifier.fillMaxSize().background(io.tedd.cmp.hig.components.foundation.HigTheme.colors.systemBackground)) {
                    fun at(y: Int, w: Int = 370, h: Int) = Modifier.offset(16.dp, y.dp).size(w.dp, h.dp)
                    HigTextField(remember { TextFieldState() }, at(100, h = 34), placeholder = "Placeholder")
                    HigTextField(remember { TextFieldState("Hello world") }, at(150, h = 34))
                    HigTextField(remember { TextFieldState() }, at(200, h = 22), placeholder = "Placeholder", style = HigTextFieldStyle.Plain)
                    HigTextField(remember { TextFieldState("Hello world") }, at(240, h = 22), style = HigTextFieldStyle.Plain)
                    HigSecureField(remember { TextFieldState("secret1") }, at(280, h = 34), revealLastTyped = false)
                    HigTextEditor(remember { TextFieldState("Line one\nLine two\nLine three") }, at(340, h = 120))
                }
            }
        }
        val png = try { scene.render().encodeToData(EncodedImageFormat.PNG)!!.bytes } finally { scene.close() }
        val dir = File(System.getProperty("hig.reportDir")).parentFile.resolve("native-compare").also { it.mkdirs() }
        File(dir, "ours-$name.png").writeBytes(png)
    }
}
