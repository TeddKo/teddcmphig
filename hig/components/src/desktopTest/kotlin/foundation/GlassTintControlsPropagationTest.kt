package foundation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.Modifier
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.action.HigBackButton
import io.tedd.cmp.hig.components.action.HigButton
import io.tedd.cmp.hig.components.action.HigButtonStyle
import io.tedd.cmp.hig.components.action.HigFloatingButton
import io.tedd.cmp.hig.components.action.HigIconButton
import io.tedd.cmp.hig.components.action.HigPullDownButton
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigGlassContainer
import io.tedd.cmp.hig.components.foundation.HigGlassTint
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigGlassTint
import io.tedd.cmp.hig.components.foundation.step
import io.tedd.cmp.hig.components.input.HigSearchField
import io.tedd.cmp.hig.components.navigation.HigNavBarButton
import io.tedd.cmp.hig.components.navigation.HigNavBarGroup
import io.tedd.cmp.hig.components.navigation.HigNavigationBar
import io.tedd.cmp.hig.components.navigation.HigSplitView
import io.tedd.cmp.hig.components.navigation.HigTabBar
import io.tedd.cmp.hig.components.navigation.HigToolbar
import io.tedd.cmp.hig.components.presentation.HigConfirmationDialog
import io.tedd.cmp.hig.components.presentation.HigPopover
import io.tedd.cmp.hig.components.presentation.HigSheet
import io.tedd.cmp.hig.components.presentation.rememberHigSheetState
import io.tedd.cmp.hig.components.foundation.rememberHigAnchor
import io.tedd.cmp.hig.components.presentation.PopoverCompactAdaptation
import io.tedd.cmp.hig.components.navigation.LocalNavBarVertical
import io.tedd.cmp.hig.icons.HigIcons
import org.jetbrains.skia.EncodedImageFormat
import snapshot.resetGlassZeroLag
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** 슬롯이 없는 글래스 버튼과 슬롯이 있는 그룹·분할 뷰의 glassTint 가 글래스 렌더·자식 Local 에 전달되고, 생략 시 테마를 상속하는지 확인한다. */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class GlassTintControlsPropagationTest {
    private val frames = LongArray(40) { 16_666_667L * (it + 1) }

    @Composable
    private fun Checker() {
        Box(
            Modifier.fillMaxSize().drawBehind {
                val cell = 8f
                drawRect(Color(red = 0.95f, green = 0.3f, blue = 0.25f))
                var y = 0
                while (y * cell < size.height) {
                    var x = 0
                    while (x * cell < size.width) {
                        if ((x + y) % 2 == 0) drawRect(Color(red = 0.15f, green = 0.35f, blue = 0.9f), Offset(x * cell, y * cell), Size(cell, cell))
                        x++
                    }
                    y++
                }
            },
        )
    }

    private fun render(themeTint: HigGlassTint, afterFirstFrame: (ImageComposeScene) -> Unit = {}, content: @Composable () -> Unit): ByteArray {
        System.setProperty("java.awt.headless", "true")
        val scene = ImageComposeScene(width = 600, height = 360, density = Density(3f)) {
            HigTheme(darkTheme = false, hapticsEnabled = false, glassTint = themeTint) {
                HigGlassContainer({ Checker() }, Modifier.fillMaxSize()) { Box(Modifier.align(Alignment.Center)) { content() } }
            }
        }
        return try {
            scene.render(frames.first())
            afterFirstFrame(scene)
            frames.drop(1).dropLast(1).forEach { scene.render(it) }
            checkNotNull(scene.render(frames.last()).encodeToData(EncodedImageFormat.PNG)).bytes
        } finally {
            scene.close()
            resetGlassZeroLag()
        }
    }

    private fun check(control: @Composable (HigGlassTint?) -> Unit) {
        val clear = render(HigGlassTint.Default) { control(HigGlassTint.Clear) }
        val tinted = render(HigGlassTint.Default) { control(HigGlassTint.Tinted) }
        assertFalse(clear.contentEquals(tinted), "glassTint 인자가 렌더에 반영되지 않음")
        assertContentEquals(tinted, render(HigGlassTint.Tinted) { control(null) }, "생략 시 테마 강도를 상속하지 않음")
        assertContentEquals(clear, render(HigGlassTint.Clear) { control(null) }, "생략 시 테마 강도를 상속하지 않음")
    }

    @Test fun iconButtonFollowsParamAndInheritsTheme() = check { g ->
        if (g == null) HigIconButton({}, HigIcons.Plus, "p") else HigIconButton({}, HigIcons.Plus, "p", glassTint = g)
    }

    @Test fun floatingButtonFollowsParamAndInheritsTheme() = check { g ->
        if (g == null) HigFloatingButton({}, HigIcons.Plus, "p") else HigFloatingButton({}, HigIcons.Plus, "p", glassTint = g)
    }

    @Test fun backButtonFollowsParamAndInheritsTheme() = check { g ->
        if (g == null) HigBackButton({}) else HigBackButton({}, glassTint = g)
    }

    @Test fun navBarGroupFollowsParamAndInheritsTheme() = check { g ->
        if (g == null) HigNavBarGroup { HigNavBarButton(HigIcons.Plus, "p", {}) } else HigNavBarGroup(glassTint = g) { HigNavBarButton(HigIcons.Plus, "p", {}) }
    }

    @Test fun navBarGroupVerticalFollowsParamAndInheritsTheme() = check { g ->
        CompositionLocalProvider(LocalNavBarVertical provides true) {
            if (g == null) HigNavBarGroup { HigNavBarButton(HigIcons.Plus, "p", {}) } else HigNavBarGroup(glassTint = g) { HigNavBarButton(HigIcons.Plus, "p", {}) }
        }
    }

    private fun renderOpenMenu(themeTint: HigGlassTint, pullDownTint: HigGlassTint?): ByteArray = render(
        themeTint,
        afterFirstFrame = { scene ->
            val trigger = Offset(300f, 180f)
            scene.sendPointerEvent(PointerEventType.Press, trigger)
            scene.sendPointerEvent(PointerEventType.Release, trigger)
        },
    ) {
        if (pullDownTint == null) HigPullDownButton({ HigText("Menu") }) { item("One") {} } else HigPullDownButton({ HigText("Menu") }, glassTint = pullDownTint) { item("One") {} }
    }

    @Test fun pullDownMenuPanelGlassFollowsParam() {
        val viaParam = renderOpenMenu(HigGlassTint.Default, HigGlassTint.Tinted)
        assertFalse(viaParam.contentEquals(renderOpenMenu(HigGlassTint.Default, null)), "메뉴가 열리지 않았거나 강도가 렌더에 반영되지 않음")
        assertContentEquals(renderOpenMenu(HigGlassTint.Tinted, null), viaParam, "HigMenu 가 glassTint 제공 블록 밖에 있음")
    }

    @Composable
    private fun Probe(out: (Int) -> Unit) {
        val step = LocalHigGlassTint.current.step
        SideEffect { out(step) }
    }

    private fun inheritsTheme(control: @Composable (probe: @Composable () -> Unit) -> Unit) = runComposeUiTest {
        var step = -1
        setContent { HigTheme(glassTint = HigGlassTint.Tinted) { control { Probe { step = it } } } }
        waitForIdle()
        assertEquals(HigGlassTint.Tinted.step, step, "glassTint 생략 시 테마 강도를 상속하지 않음")
    }

    @Test fun tabBarDefaultInheritsTheme() = inheritsTheme { probe ->
        HigTabBar(0, {}, accessory = probe, windowInsets = WindowInsets(0)) { item(HigIcons.Plus, "p") }
    }

    @Test fun navigationBarDefaultInheritsTheme() = inheritsTheme { probe ->
        HigNavigationBar("t", windowInsets = WindowInsets(0), trailing = { probe() })
    }

    @Test fun sheetDefaultInheritsTheme() = inheritsTheme { probe ->
        HigSheet(rememberHigSheetState(), {}) { probe() }
    }

    @Test fun popoverDefaultInheritsTheme() = inheritsTheme { probe ->
        HigPopover(true, {}, rememberHigAnchor(), compactAdaptation = PopoverCompactAdaptation.Popover) { probe() }
    }

    @Test fun toolbarFollowsParamAndInheritsTheme() = check { g ->
        if (g == null) HigToolbar(windowInsets = WindowInsets(0)) { group { button(HigIcons.Plus, "p") {} } }
        else HigToolbar(windowInsets = WindowInsets(0), glassTint = g) { group { button(HigIcons.Plus, "p") {} } }
    }

    @Test fun searchFieldFollowsParamAndInheritsTheme() = check { g ->
        if (g == null) HigSearchField(TextFieldState(), Modifier.width(300.dp)) else HigSearchField(TextFieldState(), Modifier.width(300.dp), glassTint = g)
    }

    @Test fun confirmationDialogFollowsParamAndInheritsTheme() = check { g ->
        if (g == null) HigConfirmationDialog(true, {}, "t", "m") { action("OK") } else HigConfirmationDialog(true, {}, "t", "m", glassTint = g) { action("OK") }
    }

    @Test fun textButtonFollowsParamAndInheritsTheme() = check { g ->
        if (g == null) HigButton("b", {}, style = HigButtonStyle.Glass) else HigButton("b", {}, style = HigButtonStyle.Glass, glassTint = g)
    }

    @Test fun navBarGroupAndSplitViewProvideTintToContent() = runComposeUiTest {
        var group = -1
        var groupInherited = -1
        var split = -1
        var splitInherited = -1
        var vertical = -1
        var verticalInherited = -1
        setContent {
            HigTheme(glassTint = HigGlassTint.Tinted) {
                HigNavBarGroup(glassTint = HigGlassTint.Clear) { Probe { group = it } }
                HigNavBarGroup { Probe { groupInherited = it } }
                CompositionLocalProvider(LocalNavBarVertical provides true) {
                    HigNavBarGroup(glassTint = HigGlassTint.Clear) { Probe { vertical = it } }
                    HigNavBarGroup { Probe { verticalInherited = it } }
                }
                HigSplitView(glassTint = HigGlassTint.Clear, sidebar = { Probe { split = it } }, detail = {})
                HigSplitView(sidebar = { Probe { splitInherited = it } }, detail = {})
            }
        }
        waitForIdle()
        assertEquals(listOf(0, 20, 0, 20, 0, 20), listOf(group, groupInherited, split, splitInherited, vertical, verticalInherited))
    }
}
