package foundation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import io.tedd.cmp.hig.components.action.HigButton
import io.tedd.cmp.hig.components.action.HigPullDownButton
import io.tedd.cmp.hig.components.foundation.HigGlassContainer
import io.tedd.cmp.hig.components.foundation.HigGlassTint
import io.tedd.cmp.hig.components.foundation.HigScaffold
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigGlassTint
import io.tedd.cmp.hig.components.foundation.step
import io.tedd.cmp.hig.components.navigation.HigNavigationBar
import kotlin.test.Test
import kotlin.test.assertEquals

/** 공개 컴포넌트의 glassTint 가 서브트리 Local 로 전달되고 테마 값을 덮어쓰는지, 생략 시 부모 값을 상속하는지 확인한다. */
@OptIn(ExperimentalTestApi::class)
class GlassTintPropagationTest {
    @Composable
    private fun Probe(out: (Int) -> Unit) {
        val step = LocalHigGlassTint.current.step
        SideEffect { out(step) }
    }

    @Test fun paramOverridesTheme() = runComposeUiTest {
        var seen = -1
        setContent { HigTheme(glassTint = HigGlassTint.Tinted) { HigButton(onClick = {}, glassTint = HigGlassTint.Clear) { Probe { seen = it } } } }
        waitForIdle()
        assertEquals(0, seen)
    }

    @Test fun omittedParamInheritsTheme() = runComposeUiTest {
        var seen = -1
        setContent { HigTheme(glassTint = HigGlassTint.Tinted) { HigButton(onClick = {}) { Probe { seen = it } } } }
        waitForIdle()
        assertEquals(20, seen)
    }

    @Test fun childInheritsParentTint() = runComposeUiTest {
        var bar = -1
        var pullDown = -1
        var container = -1
        var scaffold = -1
        setContent {
            HigTheme {
                HigNavigationBar("t", glassTint = HigGlassTint.Clear, leading = { Probe { bar = it } })
                HigPullDownButton({ Probe { pullDown = it } }, glassTint = HigGlassTint.Tinted) {}
                HigGlassContainer({}, glassTint = HigGlassTint.Clear) { Probe { container = it } }
                HigScaffold(glassTint = HigGlassTint.Tinted, bottomBar = { Probe { scaffold = it } }) {}
            }
        }
        waitForIdle()
        assertEquals(listOf(0, 20, 0, 20), listOf(bar, pullDown, container, scaffold))
    }
}
