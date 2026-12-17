package foundation

import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import io.tedd.cmp.hig.components.foundation.HigGlassMaterial
import io.tedd.cmp.hig.components.foundation.HigGlassShape
import io.tedd.cmp.hig.components.foundation.rememberButtonGlassSpec
import io.tedd.cmp.hig.components.foundation.rememberTintFill
import io.tedd.cmp.hig.components.glass.GlassPresets
import io.tedd.cmp.hig.components.glass.RadiiSpecMemo
import io.tedd.cmp.hig.components.navigation.rememberTabCopySpec
import io.tedd.cmp.hig.components.navigation.rememberTabPlatterSpec
import io.tedd.cmp.hig.components.presentation.rememberSheetPanelMemo
import io.tedd.cmp.hig.glass.math.CornerRadii
import kotlin.test.Test
import kotlin.test.assertNotSame
import kotlin.test.assertSame

/** 실행 중 다크·재질·틴트 단계가 바뀌면 글래스 스펙 기억(remember)이 새 값으로 다시 만들어지는지 확인한다. 키가 빠지면 이전 값이 남는다. */
@OptIn(ExperimentalTestApi::class)
class GlassTintRememberKeyTest {
    @Test fun buttonSpecRekeysOnStepDarkAndMaterial() = runComposeUiTest {
        var step by mutableStateOf(20)
        var dark by mutableStateOf(false)
        var material by mutableStateOf(HigGlassMaterial.Regular)
        var spec = rememberless()
        setContent { spec = rememberButtonGlassSpec(HigGlassShape.Capsule, step, dark, material) }
        waitForIdle()
        val first = spec
        dark = true
        waitForIdle()
        assertNotSame(first, spec, "dark 키")
        val afterDark = spec
        material = HigGlassMaterial.Clear
        waitForIdle()
        assertNotSame(afterDark, spec, "material 키")
        val afterMaterial = spec
        step = 0
        waitForIdle()
        assertNotSame(afterMaterial, spec, "step 키")
    }

    @Test fun tintFillRekeysOnStep() = runComposeUiTest {
        var step by mutableStateOf(0)
        var fill: Any? = null
        setContent { fill = rememberTintFill(Color.Red, step) }
        waitForIdle()
        val first = fill
        waitForIdle()
        assertSame(first, fill)
        step = 20
        waitForIdle()
        assertNotSame(first, fill, "step 키")
    }

    @Test fun tabPlatterAndCopyRekeyOnStepAndDark() = runComposeUiTest {
        var step by mutableStateOf(20)
        var dark by mutableStateOf(false)
        var platter = rememberless()
        var copy: Any? = null
        setContent {
            platter = rememberTabPlatterSpec(false, step, dark)
            copy = rememberTabCopySpec(false, step, dark)
        }
        waitForIdle()
        val p0 = platter
        val c0 = copy
        dark = true
        waitForIdle()
        assertNotSame(p0, platter, "플래터 dark 키")
        assertNotSame(c0, copy, "사본 dark 키")
        val p1 = platter
        val c1 = copy
        step = 0
        waitForIdle()
        assertNotSame(p1, platter, "플래터 step 키")
        assertNotSame(c1, copy, "사본 step 키")
    }

    @Test fun sheetPanelMemoRekeysOnStepAndDark() = runComposeUiTest {
        var step by mutableStateOf(20)
        var dark by mutableStateOf(false)
        val shape = CornerRadii(16f, 16f, 0f, 0f)
        var memo = RadiiSpecMemo { GlassPresets.panel(it) }
        setContent { memo = rememberSheetPanelMemo(step, dark) }
        waitForIdle()
        assertSame(GlassPresets.sheetPanel(shape, 20, false), memo.at(16f, 0f, 1f))
        dark = true
        waitForIdle()
        assertSame(GlassPresets.sheetPanel(shape, 20, true), memo.at(16f, 0f, 1f), "dark 키")
        step = 0
        waitForIdle()
        assertSame(GlassPresets.sheetPanel(shape, 0, true), memo.at(16f, 0f, 1f), "step 키")
    }

    private fun rememberless() = GlassPresets.button()
}
