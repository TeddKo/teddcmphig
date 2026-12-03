package foundation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigDivider
import io.tedd.cmp.hig.components.foundation.HigIcon
import io.tedd.cmp.hig.components.foundation.HigLabel
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import io.tedd.cmp.hig.tokens.a11y.HigContentSize
import io.tedd.cmp.hig.tokens.type.HigTextStyle
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/** 테마 전환 스냅샷: light / dark / 고대비 / AX5 / RTL. */
class ThemeSnapshotTest {
    private val size = DpSize(260.dp, 220.dp)

    @Composable
    private fun Scene() {
        Column(Modifier.padding(16.dp)) {
            HigText("Large Title", style = HigTextStyle.Title2, emphasized = true)
            HigText("Body text on system background", style = HigTextStyle.Body)
            HigText("Secondary footnote", style = HigTextStyle.Footnote, color = HigTheme.colors.secondaryLabel)
            HigDivider(Modifier.padding(vertical = 8.dp), inset = 16.dp)
            HigLabel("Settings", HigIcons.ChevronForward.imageVector())
            HigIcon(HigIcons.ChevronForward, null, tint = HigTheme.colors.accent)
        }
    }

    private fun render(
        id: String, dark: Boolean = false, acc: HigAccessibility = HigAccessibility(),
        dir: LayoutDirection? = null,
    ) = snapshot("theme-$id", size) {
        HigTheme(darkTheme = dark, accessibility = acc, fontFamily = SnapshotInter, layoutDirection = dir) { Scene() }
    }

    @Test fun light() = render("light")
    @Test fun dark() = render("dark", dark = true)
    @Test fun lightHighContrast() = render("light-ic", acc = HigAccessibility(increaseContrast = true))
    @Test fun darkHighContrast() = render("dark-ic", dark = true, acc = HigAccessibility(increaseContrast = true))
    @Test fun ax5() = render("ax5", acc = HigAccessibility(contentSize = HigContentSize.AX5))
    @Test fun rtl() = render("rtl", dir = LayoutDirection.Rtl)
}
