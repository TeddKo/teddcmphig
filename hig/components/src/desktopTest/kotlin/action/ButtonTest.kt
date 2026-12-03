package action

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.tedd.cmp.hig.components.action.HigBackButton
import io.tedd.cmp.hig.components.action.HigButton
import io.tedd.cmp.hig.components.action.HigButtonRole
import io.tedd.cmp.hig.components.action.HigButtonSize
import io.tedd.cmp.hig.components.action.HigButtonStyle
import io.tedd.cmp.hig.components.action.HigFloatingButton
import io.tedd.cmp.hig.components.action.HigIconButton
import io.tedd.cmp.hig.components.action.buttonColors
import io.tedd.cmp.hig.components.action.glassGrow
import io.tedd.cmp.hig.components.foundation.HigGlassContainer
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import io.tedd.cmp.hig.tokens.a11y.HigContentSize
import io.tedd.cmp.hig.tokens.color.higColors
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class ButtonTest {
    @Test fun colorsFollowRoleAndState() {
        val c = higColors(false, false)
        assertEquals(c.accent, buttonColors(HigButtonStyle.Filled, null, HigButtonRole.Normal, true, c).container)
        assertEquals(c.systemRed, buttonColors(HigButtonStyle.Filled, null, HigButtonRole.Destructive, true, c).container)
        assertEquals(c.systemRed, buttonColors(HigButtonStyle.Plain, null, HigButtonRole.Destructive, true, c).content)
        assertEquals(c.quaternaryFill, buttonColors(HigButtonStyle.Filled, null, HigButtonRole.Normal, false, c).container)
        assertEquals(c.tertiaryLabel, buttonColors(HigButtonStyle.Filled, null, HigButtonRole.Normal, false, c).content)
        assertEquals(c.label, buttonColors(HigButtonStyle.Glass, null, HigButtonRole.Normal, true, c).content)
        assertEquals(Color.White, buttonColors(HigButtonStyle.ProminentGlass, null, HigButtonRole.Normal, true, c).content)
    }

    @Test fun glassGrowMatchesNative() {
        assertEquals(17f, glassGrow(1f, false).first.value, 0.01f)
        assertEquals(0f, glassGrow(0f, false).first.value, 0.01f)
        assertEquals(12.5f, glassGrow(1f, true).second.value, 0.01f)
    }

    @Test fun touchTargetsAtLeast44() = runComposeUiTest {
        setContent {
            HigTheme(hapticsEnabled = false) {
                Column {
                    HigButton("A", {}, Modifier.testTag("s"), size = HigButtonSize.Small)
                    HigIconButton({}, HigIcons.Plus, "Add", Modifier.testTag("i"))
                    HigBackButton({}, Modifier.testTag("b"))
                    HigFloatingButton({}, HigIcons.Plus, "Compose", Modifier.testTag("f"), size = io.tedd.cmp.hig.components.action.HigFloatingSize.Small)
                }
            }
        }
        for (t in listOf("s", "i", "b", "f")) {
            val b = onNodeWithTag(t).getUnclippedBoundsInRoot()
            assertTrue(b.width.value >= 43.9f && b.height.value >= 43.9f, "$t touch target $b")
        }
    }

    @Test fun semanticsRoleLabelAndDisabled() = runComposeUiTest {
        var clicks = 0
        setContent {
            HigTheme(hapticsEnabled = false) {
                Column {
                    HigIconButton({ clicks++ }, HigIcons.Plus, "Add", Modifier.testTag("i"))
                    HigBackButton({}, Modifier.testTag("b"))
                    HigButton("Go", { clicks += 10 }, Modifier.testTag("d"), enabled = false)
                }
            }
        }
        val i = onNodeWithTag("i")
        i.assertHasClickAction().performClick()
        assertEquals(1, clicks)
        assertEquals(Role.Button, i.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Role))
        assertEquals(listOf("Add"), i.fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription))
        assertEquals(listOf("Back"), onNodeWithTag("b").fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription))
        onNodeWithTag("d").assertIsNotEnabled()
    }

    @Test fun pressAndReleaseDoNotCrashAndSettle() = runComposeUiTest {
        val src = MutableInteractionSource()
        mainClock.autoAdvance = false
        setContent {
            HigTheme(hapticsEnabled = false) {
                HigButton({}, Modifier.testTag("g"), style = HigButtonStyle.Glass, interactionSource = src) { Box(Modifier.size(40.dp)) }
            }
        }
        val press = PressInteraction.Press(Offset.Zero)
        runOnIdle { kotlinx.coroutines.runBlocking { src.emit(press) } }
        mainClock.advanceTimeBy(600)
        runOnIdle { kotlinx.coroutines.runBlocking { src.emit(PressInteraction.Release(press)) } }
        mainClock.advanceTimeBy(1500)
        onNodeWithTag("g").assertHasClickAction()
    }

    @Composable
    private fun Scene(dark: Boolean) {
        val bg = if (dark) Color.Black else Color.White
        HigGlassContainer(background = { Box(Modifier.size(402.dp, 874.dp).background(bg)) }) {
            Box(Modifier.size(402.dp, 700.dp)) {
                fun Modifier.at(x: Int, y: Int, h: Float, w: Float = 0f) = offset(x.dp - (if (w > 0f) (44f - w).coerceAtLeast(0f) / 2 else 0f).dp, y.dp - ((44f - h).coerceAtLeast(0f) / 2).dp)
                HigButtonStyle.entries.forEachIndexed { r, st ->
                    HigButtonSize.entries.forEachIndexed { c, sz ->
                        Box(Modifier.at(20 + c * 125, 70 + r * 75, sz.height.value)) { HigButton("Button", {}, style = st, size = sz) }
                    }
                }
                Box(Modifier.at(20, 520, 34.333f)) { HigButton("Button", {}, role = HigButtonRole.Destructive) }
                Box(Modifier.at(145, 520, 34.333f)) { HigButton("Button", {}, style = HigButtonStyle.Tinted, role = HigButtonRole.Destructive) }
                Box(Modifier.at(270, 520, 34.333f)) { HigButton("Button", {}, enabled = false) }
                Box(Modifier.at(20, 595, 34.333f, 34.333f)) { HigIconButton({}, HigIcons.ChevronBackward, "Back") }
                Box(Modifier.at(145, 595, 50.333f, 50.333f)) { HigIconButton({}, HigIcons.Plus, "Add", style = HigButtonStyle.ProminentGlass, size = HigButtonSize.Large) }
                Box(Modifier.at(270, 595, 34.333f)) { HigButton("Button", {}, icon = HigIcons.Plus) }
            }
        }
    }

    private fun render(id: String, dark: Boolean = false, acc: HigAccessibility = HigAccessibility(), dir: LayoutDirection? = null) =
        snapshot("button-$id", DpSize(402.dp, 874.dp), warmupFrames = 2) {
            HigTheme(darkTheme = dark, accessibility = acc, fontFamily = SnapshotInter, layoutDirection = dir, hapticsEnabled = false) { Scene(dark) }
        }

    @Test fun light() = render("light", acc = HigAccessibility())
    @Test fun dark() = render("dark", dark = true)
    @Test fun lightIc() = render("light-ic", acc = HigAccessibility(increaseContrast = true))
    @Test fun ax5() = render("ax5", acc = HigAccessibility(contentSize = HigContentSize.AX5))
    @Test fun rtl() = render("rtl", dir = LayoutDirection.Rtl)
    @Test fun reduceTransparency() = render("rt", acc = HigAccessibility(reduceTransparency = true))
}
