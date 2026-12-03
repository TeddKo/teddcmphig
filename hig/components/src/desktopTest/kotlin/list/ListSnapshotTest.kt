package list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.list.HigList
import io.tedd.cmp.hig.components.list.HigListRow
import io.tedd.cmp.hig.components.list.HigListStyle
import io.tedd.cmp.hig.components.list.HigRowIcon
import io.tedd.cmp.hig.components.list.RowAccessory
import io.tedd.cmp.hig.components.list.disclosureGroup
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import io.tedd.cmp.hig.tokens.a11y.HigContentSize
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/** tools/ios-probe/scenes/list.*.json(SwiftUI List) 과 같은 내용. */
@Composable
internal fun NativeListContent(style: HigListStyle, group: Boolean? = null) {
    HigList(style = style) {
        section(header = "Header") {
            row { HigListRow("First row") }
            row { HigListRow("Second row", accessory = RowAccessory.Chevron, onClick = {}) }
            row { HigListRow("Toggle row", accessory = RowAccessory.Toggle(true) {}) }
        }
        section {
            row { HigListRow("Value row", accessory = RowAccessory.Value("Detail", chevron = false)) }
            row { HigListRow("Checked row", accessory = RowAccessory.Checkmark, selected = true, onClick = {}) }
        }
        section(header = "Another section", footer = "Footer text for section") {
            row { HigListRow("Icon row", icon = { HigRowIcon(HigIcons.StarFilled, Color(0xFFFF9500)) }) }
            row { HigListRow("Last row") }
            if (group != null) disclosureGroup(group, {}, "Group", key = "g") {
                row("c1") { HigListRow("Child 1") }
            }
        }
    }
}

class ListSnapshotTest {
    private val size = DpSize(402.dp, 874.dp)

    private fun render(
        id: String, style: HigListStyle = HigListStyle.InsetGrouped, dark: Boolean = false,
        acc: HigAccessibility = HigAccessibility(), dir: LayoutDirection? = null, group: Boolean? = null,
    ) = snapshot("list-$id", size, warmupFrames = 20) {
        HigTheme(darkTheme = dark, accessibility = acc, fontFamily = SnapshotInter, layoutDirection = dir) {
            val bg = if (style == HigListStyle.Plain) io.tedd.cmp.hig.components.foundation.HigTheme.colors.systemBackground
            else io.tedd.cmp.hig.components.foundation.HigTheme.colors.systemGroupedBackground
            Box(Modifier.fillMaxSize().background(bg)) {
                Box(Modifier.offset(0.dp, 100.dp).size(402.dp, 600.dp)) { NativeListContent(style, group) }
            }
        }
    }

    @Test fun light() = render("light")
    @Test fun dark() = render("dark", dark = true)
    @Test fun lightHighContrast() = render("light-ic", acc = HigAccessibility(increaseContrast = true))
    @Test fun ax5() = render("ax5", acc = HigAccessibility(contentSize = HigContentSize.AX5))
    @Test fun rtl() = render("rtl", dir = LayoutDirection.Rtl)
    @Test fun plain() = render("plain", style = HigListStyle.Plain)
    @Test fun grouped() = render("grouped", style = HigListStyle.Grouped)
    @Test fun disclosureExpanded() = render("disclosure-open", group = true)
}
