package input

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigIcon
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.input.ClearButtonMode
import io.tedd.cmp.hig.components.input.HigSecureField
import io.tedd.cmp.hig.components.input.HigTextEditor
import io.tedd.cmp.hig.components.input.HigTextField
import io.tedd.cmp.hig.components.input.HigTextFieldStyle
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import io.tedd.cmp.hig.tokens.a11y.HigContentSize
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/** 텍스트 입력 스냅샷: light / dark / 고대비 / AX5 / RTL x 상태. */
class TextInputSnapshotTest {
    private val size = DpSize(300.dp, 470.dp)

    @Composable
    private fun Scene() {
        Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val w = Modifier.fillMaxWidth()
            HigTextField(remember { TextFieldState() }, w, placeholder = "Placeholder")
            HigTextField(remember { TextFieldState("Hello world") }, w, clearButton = ClearButtonMode.Always)
            HigTextField(remember { TextFieldState("Invalid") }, w, isError = true)
            HigTextField(remember { TextFieldState("Disabled") }, w, enabled = false)
            HigTextField(
                remember { TextFieldState("Search") }, w,
                leading = { HigIcon(HigIcons.Search, null, size = 18.dp) },
                trailing = { HigIcon(HigIcons.Info, null, size = 18.dp) },
            )
            HigTextField(remember { TextFieldState() }, w, placeholder = "Plain", style = HigTextFieldStyle.Plain)
            Box(w.background(HigTheme.colors.systemGroupedBackground).padding(vertical = 4.dp)) {
                HigTextField(remember { TextFieldState("Grouped row") }, w, style = HigTextFieldStyle.Grouped)
            }
            HigSecureField(remember { TextFieldState("secret1") }, w, revealLastTyped = false, revealToggle = true)
            HigTextEditor(
                remember { TextFieldState("Line one\nLine two\nLine three") }, w.size(width = 268.dp, height = 90.dp),
                style = HigTextFieldStyle.RoundedBorder,
            )
        }
    }

    private fun render(
        id: String, dark: Boolean = false, acc: HigAccessibility = HigAccessibility(),
        dir: LayoutDirection? = null,
    ) = snapshot("text-input-$id", size) {
        HigTheme(darkTheme = dark, accessibility = acc, fontFamily = SnapshotInter, layoutDirection = dir) {
            Box { Scene() }
        }
    }

    @Test fun light() = render("light")
    @Test fun dark() = render("dark", dark = true)
    @Test fun lightHighContrast() = render("light-ic", acc = HigAccessibility(increaseContrast = true))
    @Test fun darkHighContrast() = render("dark-ic", dark = true, acc = HigAccessibility(increaseContrast = true))
    @Test fun ax5() = render("ax5", acc = HigAccessibility(contentSize = HigContentSize.AX5))
    @Test fun rtl() = render("rtl", dir = LayoutDirection.Rtl)
}
