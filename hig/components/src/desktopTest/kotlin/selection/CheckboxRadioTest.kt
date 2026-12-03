package selection

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.ExperimentalTestApi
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
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigHaptics
import io.tedd.cmp.hig.components.selection.HigCheckbox
import io.tedd.cmp.hig.components.selection.HigRadioButton
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import io.tedd.cmp.hig.tokens.a11y.HigContentSize
import io.tedd.cmp.hig.tokens.haptics.HigHaptics
import io.tedd.cmp.hig.tokens.haptics.HigImpact
import io.tedd.cmp.hig.tokens.haptics.HigNotification
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test
import kotlin.test.assertEquals

private class CountingHaptics : HigHaptics {
    var selections = 0
    override fun selection() { selections++ }
    override fun impact(style: HigImpact, intensity: Float) {}
    override fun notification(type: HigNotification) {}
}

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class CheckboxRadioSemanticsTest {
    @Test
    fun checkboxExposesRoleAndTriState() = runComposeUiTest {
        var state by mutableStateOf(ToggleableState.Indeterminate)
        setContent { HigTheme { HigCheckbox(state, onClick = {}, Modifier.testTag("c")) } }
        val node = onNodeWithTag("c").fetchSemanticsNode()
        assertEquals(Role.Checkbox, node.config.getOrNull(SemanticsProperties.Role))
        assertEquals(ToggleableState.Indeterminate, node.config.getOrNull(SemanticsProperties.ToggleableState))
        state = ToggleableState.On
        waitForIdle()
        assertEquals(ToggleableState.On, onNodeWithTag("c").fetchSemanticsNode().config.getOrNull(SemanticsProperties.ToggleableState))
    }

    @Test
    fun checkboxClickTogglesAndFiresHaptic() = runComposeUiTest {
        val haptics = CountingHaptics()
        var checked by mutableStateOf(false)
        setContent {
            HigTheme { CompositionLocalProvider(LocalHigHaptics provides haptics) {
                HigCheckbox(checked, { checked = it }, Modifier.testTag("c"))
            } }
        }
        onNodeWithTag("c").performClick()
        assertEquals(true, checked)
        assertEquals(1, haptics.selections)
    }

    @Test
    fun checkboxHas44ptTarget() = runComposeUiTest {
        setContent { HigTheme { HigCheckbox(false, {}, Modifier.testTag("c")) } }
        val b = onNodeWithTag("c").getUnclippedBoundsInRoot()
        assertEquals(44f, b.width.value, 0.5f)
        assertEquals(44f, b.height.value, 0.5f)
    }

    @Test
    fun disabledCheckboxIgnoresClick() = runComposeUiTest {
        val haptics = CountingHaptics()
        var clicks = 0
        setContent {
            HigTheme { CompositionLocalProvider(LocalHigHaptics provides haptics) {
                HigCheckbox(false, { clicks++ }, Modifier.testTag("c"), enabled = false)
            } }
        }
        onNodeWithTag("c").assertIsNotEnabled()
        onNodeWithTag("c").performClick()
        assertEquals(0, clicks)
        assertEquals(0, haptics.selections)
    }

    @Test
    fun radioExposesRoleSelectedAndSelects() = runComposeUiTest {
        val haptics = CountingHaptics()
        var sel by mutableStateOf(0)
        setContent {
            HigTheme { CompositionLocalProvider(LocalHigHaptics provides haptics) {
                Column(Modifier.selectableGroup()) {
                    HigRadioButton(sel == 0, { sel = 0 }, Modifier.testTag("r0"))
                    HigRadioButton(sel == 1, { sel = 1 }, Modifier.testTag("r1"))
                }
            } }
        }
        val n0 = onNodeWithTag("r0").fetchSemanticsNode().config
        assertEquals(Role.RadioButton, n0.getOrNull(SemanticsProperties.Role))
        assertEquals(true, n0.getOrNull(SemanticsProperties.Selected))
        onNodeWithTag("r1").performClick()
        assertEquals(1, sel)
        assertEquals(1, haptics.selections)
        assertEquals(false, onNodeWithTag("r0").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected))
    }

    @Test
    fun radioHas44ptTarget() = runComposeUiTest {
        setContent { HigTheme { HigRadioButton(false, {}, Modifier.testTag("r")) } }
        val b = onNodeWithTag("r").getUnclippedBoundsInRoot()
        assertEquals(44f, b.width.value, 0.5f)
        assertEquals(44f, b.height.value, 0.5f)
    }
}

/** 체크박스·라디오 스냅샷: light / dark / 고대비 / AX5 / RTL × 상태. 네이티브 골든 없음(자체 스냅샷). */
class CheckboxRadioSnapshotTest {
    private val size = DpSize(300.dp, 330.dp)

    @Composable
    private fun Scene() {
        Column(Modifier.padding(12.dp)) {
            HigCheckbox(false, {}, label = { HigText("Unchecked") })
            HigCheckbox(true, {}, label = { HigText("Checked") })
            HigCheckbox(ToggleableState.Indeterminate, {}, label = { HigText("Mixed") })
            HigCheckbox(true, {}, enabled = false, label = { HigText("Disabled on") })
            HigCheckbox(false, {}, enabled = false, label = { HigText("Disabled off") })
            HigCheckbox(true, {}, size = 32.dp, label = { HigText("Large 32") })
            HigRadioButton(false, {}, label = { HigText("Radio off") })
            HigRadioButton(true, {}, label = { HigText("Radio on") })
            HigRadioButton(true, {}, enabled = false, label = { HigText("Radio disabled") })
        }
    }

    private fun render(
        id: String, dark: Boolean = false, acc: HigAccessibility = HigAccessibility(),
        dir: LayoutDirection? = null,
    ) = snapshot("checkbox-radio-$id", size) {
        HigTheme(darkTheme = dark, accessibility = acc, fontFamily = SnapshotInter, layoutDirection = dir) {
            Scene()
        }
    }

    @Test fun light() = render("light")
    @Test fun dark() = render("dark", dark = true)
    @Test fun lightHighContrast() = render("light-ic", acc = HigAccessibility(increaseContrast = true))
    @Test fun darkHighContrast() = render("dark-ic", dark = true, acc = HigAccessibility(increaseContrast = true))
    @Test fun ax5() = render("ax5", acc = HigAccessibility(contentSize = HigContentSize.AX5))
    @Test fun rtl() = render("rtl", dir = LayoutDirection.Rtl)
}
