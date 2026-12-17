package foundation

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import io.tedd.cmp.hig.components.foundation.HigGlassTint
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigGlassTint
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class HigGlassTintThemeTest {
    @Test fun themeDefaultIsDefaultTint() = runComposeUiTest {
        var seen: HigGlassTint? = null
        setContent { HigTheme { seen = HigTheme.glassTint } }
        assertEquals(HigGlassTint.Default, seen)
    }

    @Test fun localDefaultIsDefaultTintOutsideTheme() = runComposeUiTest {
        var seen: HigGlassTint? = null
        setContent { seen = LocalHigGlassTint.current }
        assertEquals(HigGlassTint.Default, seen)
    }

    @Test fun themeProvidesGivenTint() = runComposeUiTest {
        var seen: HigGlassTint? = null
        setContent { HigTheme(glassTint = HigGlassTint.Tinted) { seen = HigTheme.glassTint } }
        assertEquals(HigGlassTint.Tinted, seen)
    }
}
