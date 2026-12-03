package presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.action.HigButtonRole
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigBackground
import io.tedd.cmp.hig.components.presentation.HigAlert
import io.tedd.cmp.hig.components.presentation.HigConfirmationDialog
import io.tedd.cmp.hig.components.presentation.HigPopover
import io.tedd.cmp.hig.components.foundation.HigAnchor
import io.tedd.cmp.hig.components.presentation.PopoverCompactAdaptation
import androidx.compose.foundation.layout.padding
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Surface
import snapshot.SnapshotInter
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test

/**
 * iOS 프로브 장면(`tools/ios-probe/scenes/{alert.*,confirmation.*,popover.*}.json`, 402x874 @3x, systemGroupedBackground)과 같은 장면을
 * (알림은 iOS 가 안전 영역 중앙(상 62·하 34 -> 중심 +14pt)에 놓으므로 [yOffset] 만큼 창을 아래로 늘려 맞춘 뒤 위 874pt 만 쓴다) build/native-scenes/<scene>.png 로 쓴다(`tools/golden_compare.py` 입력, 단언 없음).
 */
class PresentationNativeSceneRender {
    @AfterTest fun resetZeroLag() = snapshot.resetGlassZeroLag()
    private fun render(name: String, dark: Boolean, yOffset: Int = 0, overlay: @Composable () -> Unit) {
        System.setProperty("java.awt.headless", "true")
        val scene = ImageComposeScene(width = 1206, height = 2622 + yOffset * 6, density = Density(3f)) {
            HigTheme(darkTheme = dark, fontFamily = SnapshotInter) {
                val bg = HigTheme.colors.systemGroupedBackground
                CompositionLocalProvider(LocalHigBackground provides bg) {
                    Box(Modifier.fillMaxSize().background(bg))
                    overlay()
                }
            }
        }
        val png = try {
            listOf(0L, 300_000_000L, 1_000_000_000L, 2_000_000_000L).forEach { scene.render(it) }
            run {
                val img = scene.render(3_000_000_000L)
                val surface = Surface.makeRasterN32Premul(1206, 2622)
                surface.canvas.drawImage(img, 0f, 0f)
                surface.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)!!.bytes
            }
        } finally {
            scene.close()
        }
        val out = File(System.getProperty("hig.reportDir")).parentFile.resolve("native-scenes").also { it.mkdirs() }
        File(out, "$name.png").writeBytes(png)
    }

    @Composable private fun Two() = HigAlert(true, {}, "Save changes?", "Your edits will be lost if you do not save them.") {
        action("Cancel", HigButtonRole.Cancel); action("Save")
    }
    @Composable private fun Three() = HigAlert(true, {}, "Save changes?", "Your edits will be lost if you do not save them.") {
        action("Cancel", HigButtonRole.Cancel); action("Delete", HigButtonRole.Destructive); action("Save")
    }
    @Composable private fun Conf() {
        val a = HigAnchor().apply { bounds = Rect(201f * 3, 332f * 3, 201f * 3, 332f * 3) }
        HigConfirmationDialog(true, {}, "Manage photo", "Choose an action.", anchor = a) {
            action("Copy"); action("Delete", HigButtonRole.Destructive); action("Cancel", HigButtonRole.Cancel)
        }
    }
    @Composable private fun Pop() {
        val a = HigAnchor().apply { bounds = Rect(201f * 3, 437f * 3, 201f * 3, 437f * 3) }
        HigPopover(true, {}, a, compactAdaptation = PopoverCompactAdaptation.Popover) { HigText("The arrow points to the anchor.", Modifier.padding(16.dp)) }
    }

    @Test fun alertTwoLight() = render("alert.two.light", false, 14) { Two() }
    @Test fun alertTwoDark() = render("alert.two.dark", true, 14) { Two() }
    @Test fun alertThreeLight() = render("alert.three.light", false, 14) { Three() }
    @Test fun confirmationLight() = render("confirmation.light", false) { Conf() }
    @Test fun confirmationDark() = render("confirmation.dark", true) { Conf() }
    @Test fun popoverLight() = render("popover.light", false) { Pop() }
}
