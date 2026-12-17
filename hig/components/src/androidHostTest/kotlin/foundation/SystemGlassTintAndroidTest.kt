package io.tedd.cmp.hig.components.foundation

import androidx.compose.runtime.SideEffect
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.tedd.cmp.hig.components.glassshot.GlassShotActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class SystemGlassTintAndroidTest {
    @get:Rule val rule = createAndroidComposeRule<GlassShotActivity>()

    @Test fun themeDefaultIsDefaultTint() {
        var seen: HigGlassTint? = null
        rule.setContent {
            HigTheme {
                val tint = LocalHigGlassTint.current
                SideEffect { seen = tint }
            }
        }
        rule.waitForIdle()
        assertEquals(HigGlassTint.Default, seen)
    }
}
