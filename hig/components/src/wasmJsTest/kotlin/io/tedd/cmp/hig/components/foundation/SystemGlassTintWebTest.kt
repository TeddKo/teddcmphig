package io.tedd.cmp.hig.components.foundation

import androidx.compose.runtime.SideEffect
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SystemGlassTintWebTest {
    @Test fun themeDefaultIsDefaultTint() = runComposeUiTest {
        var seen: HigGlassTint? = null
        setContent {
            HigTheme {
                val tint = LocalHigGlassTint.current
                SideEffect { seen = tint }
            }
        }
        waitForIdle()
        assertEquals(HigGlassTint.Default, seen)
    }
}
