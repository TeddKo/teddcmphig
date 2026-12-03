package presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.action.HigButtonRole
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigBackground
import io.tedd.cmp.hig.components.presentation.HigMenu
import io.tedd.cmp.hig.components.presentation.HigMenuScope
import io.tedd.cmp.hig.components.foundation.rememberHigAnchor
import io.tedd.cmp.hig.icons.HigIcons
import org.jetbrains.skia.EncodedImageFormat
import snapshot.SnapshotInter
import java.io.File
import kotlin.test.Test

/**
 * iOS 프로브 장면(`tools/ios-probe/scenes/menu*.json`, 402x874 @3x, systemGroupedBackground, 메뉴 열림)과 같은 장면을 렌더해
 * build/native-scenes/menu.<name>.<light|dark>.png 로 쓴다(`tools/golden_compare.py` 입력, 단언 없음).
 * 트리거 상단은 iOS 패널 상단(y=62)에 맞춘다.
 */
class MenuNativeSceneRender {
    private fun render(name: String, dark: Boolean, x: Int, w: Int, menu: HigMenuScope.() -> Unit) {
        System.setProperty("java.awt.headless", "true")
        val scene = ImageComposeScene(width = 1206, height = 2622, density = Density(3f)) {
            HigTheme(darkTheme = dark, fontFamily = SnapshotInter, hapticsEnabled = false) {
                val bg = HigTheme.colors.systemGroupedBackground
                CompositionLocalProvider(LocalHigBackground provides bg) {
                    Box(Modifier.fillMaxSize().background(bg)) {
                        val anchor = rememberHigAnchor()
                        Box(Modifier.offset(x.dp, 62.dp).size(w.dp, 44.dp).then(anchor.modifier))
                        HigMenu(true, {}, anchor, content = menu)
                    }
                }
            }
        }
        val png = try {
            repeat(4) { scene.render() }
            scene.render().encodeToData(EncodedImageFormat.PNG)!!.bytes
        } finally {
            scene.close()
        }
        val out = File(System.getProperty("hig.reportDir")).parentFile.resolve("native-scenes").also { it.mkdirs() }
        File(out, "$name.png").writeBytes(png)
    }

    private val actions: HigMenuScope.() -> Unit = {
        section("Manage photo") {
            item("Share", icon = HigIcons.Share) {}
            item("Unavailable", enabled = false) {}
        }
        section { item("Delete", icon = HigIcons.Delete, role = HigButtonRole.Destructive) {} }
    }
    private val popup: HigMenuScope.() -> Unit = {
        listOf("Name", "Date", "Size").forEach { item(it, checked = it == "Name") {} }
    }

    @Test fun menuLight() = render("menu.light", false, 20, 88, actions)
    @Test fun menuDark() = render("menu.dark", true, 20, 88, actions)
    @Test fun popupLight() = render("menu.popup.light", false, 282, 100, popup)
    @Test fun popupDark() = render("menu.popup.dark", true, 282, 100, popup)
}
