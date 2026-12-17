package presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import io.tedd.cmp.hig.components.foundation.HigGlassTint
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.HigOverlay
import io.tedd.cmp.hig.components.foundation.HigOverlayHost
import io.tedd.cmp.hig.components.foundation.HigRootLayer
import io.tedd.cmp.hig.components.foundation.LocalHigGlassTint
import io.tedd.cmp.hig.components.foundation.LocalOverlayHost
import io.tedd.cmp.hig.components.foundation.rememberHigAnchor
import io.tedd.cmp.hig.components.foundation.step
import io.tedd.cmp.hig.components.glass.GlassPresets
import io.tedd.cmp.hig.components.presentation.HigAlert
import io.tedd.cmp.hig.components.presentation.HigPopover
import io.tedd.cmp.hig.components.presentation.HigSheet
import io.tedd.cmp.hig.components.presentation.PopoverCompactAdaptation
import io.tedd.cmp.hig.components.presentation.rememberHigSheetState
import io.tedd.cmp.hig.components.presentation.rememberSheetPrewarmSpecs
import io.tedd.cmp.hig.components.presentation.sheetPrewarmSpecs
import io.tedd.cmp.hig.components.presentation.morphPanelSpec
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.model.GlassSpec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame

/** 오버레이 호스트로 띄워진 패널 서브트리가 호출 측 단계를 읽는지, 반경 가변 패널이 고정 단계에서 스펙을 재사용하는지 확인한다. */
@OptIn(ExperimentalTestApi::class)
class GlassTintPanelTest {
    @Composable
    private fun Probe(out: (Int) -> Unit) {
        val step = LocalHigGlassTint.current.step
        SideEffect { out(step) }
    }

    @Test fun overlayReceivesTint() = runComposeUiTest {
        var alert = -1
        var sheet = -1
        var popover = -1
        var inherited = -1
        setContent {
            HigTheme {
                HigAlert(true, {}, "t", glassTint = HigGlassTint.Clear, textField = { Probe { alert = it } }) { action("OK") }
                HigSheet(rememberHigSheetState(), {}, glassTint = HigGlassTint.Tinted) { Probe { sheet = it } }
                val anchor = rememberHigAnchor()
                HigPopover(true, {}, anchor, compactAdaptation = PopoverCompactAdaptation.Popover, glassTint = HigGlassTint.Amount(0.25f)) { Probe { popover = it } }
            }
            HigTheme(glassTint = HigGlassTint.Tinted) {
                HigAlert(true, {}, "t", textField = { Probe { inherited = it } }) { action("OK") }
            }
        }
        waitForIdle()
        assertEquals(listOf(0, 20, 5, 20), listOf(alert, sheet, popover, inherited))
    }

    @Test fun morphPanelNoNewSpecAtFixedStep() {
        val first = morphPanelSpec(30f, 5, false)
        repeat(100) { assertSame(first, morphPanelSpec(30.1f, 5, false)) }
        val sweep = (0..64).map { morphPanelSpec(it * 0.5f, 5, true) }
        repeat(2) { for (i in 0..64) assertSame(sweep[i], morphPanelSpec(i * 0.5f, 5, true)) }
        assertNotSame(first, morphPanelSpec(30f, 6, false))
        assertNotSame(first, morphPanelSpec(30f, 5, true))
    }

    @Test fun morphPanelHalfDpRadiiDoNotCollide() {
        assertNotSame(morphPanelSpec(12.5f, 5, false), morphPanelSpec(13f, 5, false))
        assertEquals(12.5f, morphPanelSpec(12.5f, 5, false).shape.tl)
    }

    @Test fun overlayEntryStableWithinStep() = runComposeUiTest {
        var amount by mutableStateOf(0.50f)
        var host: HigOverlayHost? = null
        setContent {
            HigTheme {
                host = LocalOverlayHost.current
                CompositionLocalProvider(LocalHigGlassTint provides HigGlassTint.Amount(amount)) { HigOverlay(true, {}) {} }
            }
        }
        waitForIdle()
        val first = host!!.entries.single().glassTint
        amount = 0.51f
        waitForIdle()
        assertEquals(first, host!!.entries.single().glassTint)
        amount = 0.8f
        waitForIdle()
        assertEquals(16, host!!.entries.single().glassTint.step)
    }

    @Test fun rootLayerReceivesCallerTint() = runComposeUiTest {
        var inside = -1
        setContent {
            HigTheme {
                CompositionLocalProvider(LocalHigGlassTint provides HigGlassTint.Amount(0.25f)) {
                    HigRootLayer(true) { Probe { inside = it } }
                }
            }
        }
        waitForIdle()
        assertEquals(5, inside)
    }

    @Test fun rootLayerEntryStableWithinStep() = runComposeUiTest {
        var amount by mutableStateOf(0.50f)
        var host: HigOverlayHost? = null
        setContent {
            HigTheme {
                host = LocalOverlayHost.current
                CompositionLocalProvider(LocalHigGlassTint provides HigGlassTint.Amount(amount)) { HigRootLayer(true) {} }
            }
        }
        waitForIdle()
        val first = host!!.layers.single().glassTint
        amount = 0.51f
        waitForIdle()
        assertEquals(first, host!!.layers.single().glassTint)
        amount = 0.8f
        waitForIdle()
        assertEquals(16, host!!.layers.single().glassTint.step)
    }

    @Test fun sheetPrewarmSpecsFollowStep() {
        for (dark in booleanArrayOf(false, true)) {
            val clear = sheetPrewarmSpecs(false, 2f, 0, dark)
            val tinted = sheetPrewarmSpecs(false, 2f, 20, dark)
            val default = sheetPrewarmSpecs(false, 2f, 10, dark)
            clear.forEach { assertSame(GlassPresets.sheetPanel(it.shape, 0, dark), it) }
            tinted.forEach { assertSame(GlassPresets.sheetPanel(it.shape, 20, dark), it) }
            default.forEach { assertSame(GlassPresets.sheetPanel(it.shape), it) }
            assertNotSame(clear.first(), tinted.first())
            assertNotSame(clear.first(), default.first())
        }
    }

    @Test fun sheetPrewarmSpecsRekeyOnStepAndDarkChange() = runComposeUiTest {
        var step by mutableStateOf(0)
        var dark by mutableStateOf(false)
        var specs = emptyList<GlassSpec>()
        setContent { specs = rememberSheetPrewarmSpecs(false, 2f, step, dark) }
        waitForIdle()
        specs.forEach { assertSame(GlassPresets.sheetPanel(it.shape, 0, false), it) }
        step = 20
        waitForIdle()
        specs.forEach { assertSame(GlassPresets.sheetPanel(it.shape, 20, false), it) }
        dark = true
        waitForIdle()
        specs.forEach { assertSame(GlassPresets.sheetPanel(it.shape, 20, true), it) }
    }

    @Test fun morphPanelDefaultStepIsLegacySpec() {
        for (r in listOf(0f, 16f, 32f)) assertSame(GlassPresets.panel(CornerRadii(r, r, r, r)), morphPanelSpec(r, 10, false))
    }
}
