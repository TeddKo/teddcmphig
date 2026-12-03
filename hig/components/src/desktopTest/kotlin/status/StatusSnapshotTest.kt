package status

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.status.HigActivitySize
import io.tedd.cmp.hig.components.status.HigActivitySpokes
import io.tedd.cmp.hig.components.status.HigBadge
import io.tedd.cmp.hig.components.status.HigBadgeSize
import io.tedd.cmp.hig.components.status.HigContentUnavailable
import io.tedd.cmp.hig.components.status.HigProgressBar
import io.tedd.cmp.hig.components.status.HigProgressBarIndeterminate
import io.tedd.cmp.hig.components.status.HigProgressCircle
import io.tedd.cmp.hig.components.status.HigProgressSize
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import io.tedd.cmp.hig.tokens.a11y.HigContentSize
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/** 상태 컴포넌트 스냅샷: light / dark / 고대비 / AX5 / RTL. */
class StatusSnapshotTest {
    private val size = DpSize(300.dp, 520.dp)

    @Composable
    private fun Scene() {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            HigProgressBar(0.5f)
            HigProgressBar(0f)
            HigProgressBar(1f)
            HigProgressBarIndeterminate(
                0.25f, Modifier.fillMaxWidth().height(4.dp), HigTheme.colors.fill, HigTheme.colors.accent,
                rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == LayoutDirection.Rtl,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                HigProgressCircle(0.25f)
                HigProgressCircle(0.75f, size = HigProgressSize.Large)
                HigActivitySpokes(0, Modifier, HigActivitySize.Regular, HigTheme.colors.systemGray)
                HigActivitySpokes(3, Modifier, HigActivitySize.Large, HigTheme.colors.systemGray)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                HigBadge("1"); HigBadge("12"); HigBadge("99+"); HigBadge(null)
                HigBadge("New", size = HigBadgeSize.Regular); HigBadge(5, size = HigBadgeSize.Regular)
            }
            HigContentUnavailable("No Results", icon = HigIcons.Search, description = "Try a new search.")
            HigContentUnavailable("No Results", description = "Try a new search.") { HigBadge("Try Again", size = HigBadgeSize.Regular) }
        }
    }

    private fun render(
        id: String, dark: Boolean = false, acc: HigAccessibility = HigAccessibility(), dir: LayoutDirection? = null,
    ) = snapshot("status-$id", size) {
        HigTheme(darkTheme = dark, accessibility = acc, fontFamily = SnapshotInter, layoutDirection = dir) { Scene() }
    }

    @Test fun light() = render("light")
    @Test fun dark() = render("dark", dark = true)
    @Test fun lightHighContrast() = render("light-ic", acc = HigAccessibility(increaseContrast = true))
    @Test fun darkHighContrast() = render("dark-ic", dark = true, acc = HigAccessibility(increaseContrast = true))
    @Test fun ax5() = render("ax5", acc = HigAccessibility(contentSize = HigContentSize.AX5))
    @Test fun rtl() = render("rtl", dir = LayoutDirection.Rtl)
}
