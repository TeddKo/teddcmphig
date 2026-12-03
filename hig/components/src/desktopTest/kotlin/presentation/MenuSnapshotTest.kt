package presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.action.HigButtonRole
import io.tedd.cmp.hig.components.action.HigPopUpButton
import io.tedd.cmp.hig.components.action.HigPullDownButton
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.presentation.HigMenu
import io.tedd.cmp.hig.components.presentation.MenuRowLayout
import io.tedd.cmp.hig.components.presentation.higContextMenuImpl
import io.tedd.cmp.hig.components.foundation.rememberHigAnchor
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import io.tedd.cmp.hig.tokens.a11y.HigContentSize
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/** 메뉴/팝업/컨텍스트 메뉴 스냅샷. 열린 상태로 시작([HigMenu] expanded 초기값 = true)하므로 애니메이션 없이 결정적이다. */
class MenuSnapshotTest {
    private val size = DpSize(402.dp, 520.dp)

    @Composable
    private fun Backdrop(content: @Composable () -> Unit) {
        val c = HigTheme.colors
        Box(Modifier.fillMaxSize().background(c.systemGroupedBackground)) {
            Column(Modifier.fillMaxSize()) {
                listOf(c.systemBlue, c.systemOrange, c.systemGreen, c.systemPink, c.systemIndigo, c.systemTeal, c.systemYellow).forEach {
                    Box(Modifier.fillMaxWidth().height(70.dp).background(it.copy(alpha = 0.55f)))
                }
            }
            content()
        }
    }

    private fun scene(
        id: String,
        dark: Boolean = false,
        acc: HigAccessibility = HigAccessibility(),
        dir: LayoutDirection? = null,
        content: @Composable () -> Unit,
    ) {
        snapshot("menu-$id", size, warmupFrames = 4) {
            HigTheme(darkTheme = dark, accessibility = acc, fontFamily = SnapshotInter, layoutDirection = dir, hapticsEnabled = false) {
                Backdrop(content)
            }
        }
    }

    @Composable
    private fun PullDownOpen(top: Int = 60, start: Int = 20) {
        val anchor = rememberHigAnchor()
        Box(Modifier.offset(start.dp, top.dp)) {
            Box(anchor.modifier.size(88.dp, 44.dp))
            HigText("Actions", Modifier.padding(10.dp), color = HigTheme.colors.accent)
        }
        HigMenu(true, {}, anchor) {
            section("Manage photo") {
                item("Share", icon = HigIcons.Share) {}
                item("Unavailable", enabled = false) {}
            }
            section {
                item("Delete", icon = HigIcons.Delete, role = HigButtonRole.Destructive) {}
            }
        }
    }

    @Test fun light() = scene("light") { PullDownOpen() }
    @Test fun dark() = scene("dark", dark = true) { PullDownOpen() }
    @Test fun lightIncreaseContrast() = scene("light-ic", acc = HigAccessibility(increaseContrast = true)) { PullDownOpen() }
    @Test fun ax5() = scene("ax5", acc = HigAccessibility(contentSize = HigContentSize.AX5)) { PullDownOpen() }
    @Test fun rtl() = scene("rtl", dir = LayoutDirection.Rtl) { PullDownOpen() }
    @Test fun reduceTransparency() = scene("reduce-transparency", acc = HigAccessibility(reduceTransparency = true)) { PullDownOpen() }

    @Test fun flipsUpNearBottom() = scene("flip-up") { PullDownOpen(top = 440) }
    @Test fun endAlignsNearRightEdge() = scene("flip-end") { PullDownOpen(start = 300) }

    @Test fun popUpLight() = scene("popup-light") { PopUpOpen() }
    @Test fun popUpDark() = scene("popup-dark", dark = true) { PopUpOpen() }

    @Composable
    private fun PopUpOpen() {
        val anchor = rememberHigAnchor()
        Box(Modifier.fillMaxWidth().padding(top = 60.dp, end = 20.dp), contentAlignment = Alignment.TopEnd) {
            Box(anchor.modifier.size(120.dp, 44.dp))
        }
        HigMenu(true, {}, anchor) {
            listOf("Name", "Date").forEach { item(it, checked = it == "Name") {} }
        }
    }

    @Test fun popUpTrigger() = scene("popup-trigger") {
        Box(Modifier.fillMaxWidth().padding(top = 60.dp, end = 20.dp), contentAlignment = Alignment.TopEnd) {
            HigPopUpButton("Name", listOf("Name", "Date"), {}, { it })
        }
        Box(Modifier.padding(top = 130.dp, start = 20.dp)) { HigPullDownButton({ HigText("Actions") }) { item("One") {} } }
    }

    @Test fun submenuAndControlRows() = scene("controls") {
        val anchor = rememberHigAnchor()
        Box(Modifier.offset(20.dp, 60.dp).size(88.dp, 44.dp).then(anchor.modifier))
        HigMenu(true, {}, anchor) {
            controlRow(MenuRowLayout.Medium) {
                item("Copy", icon = HigIcons.Copy) {}
                item("Edit", icon = HigIcons.Edit) {}
                item("Delete", icon = HigIcons.Delete, role = HigButtonRole.Destructive) {}
            }
            submenu("More", icon = HigIcons.More) { item("Child") {} }
        }
    }

    @Test fun contextMenuLifted() = scene("context") {
        Box(Modifier.offset(20.dp, 100.dp).size(220.dp, 90.dp).higContextMenuImpl(true, null, "Show Menu", true) {
            item("Copy", icon = HigIcons.Copy) {}
            item("Share", icon = HigIcons.Share) {}
            item("Delete", icon = HigIcons.Delete, role = HigButtonRole.Destructive) {}
        }.background(HigTheme.colors.secondarySystemGroupedBackground)) { HigText("Photo", Modifier.padding(16.dp)) }
    }
}
