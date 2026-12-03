package io.tedd.cmp.hig.sample.catalog

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.action.HigButton
import io.tedd.cmp.hig.components.action.HigButtonStyle
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.input.HigTextField
import io.tedd.cmp.hig.components.presentation.HigSheet
import io.tedd.cmp.hig.components.presentation.SheetDetent
import io.tedd.cmp.hig.components.presentation.rememberHigSheetState
import io.tedd.cmp.hig.tokens.type.HigTextStyle

/** P6 HigSheet 카탈로그 페이지. 등록: `"P6" to { CatalogPageLayout(demo = { SheetPage() }) }`(속성 패널은 [SheetProperties] 로 같은 상태를 공유하지 않으므로 데모 안에 둠). */
@Composable
fun SheetPage() {
    var shown by remember { mutableStateOf(false) }
    var dismissible by remember { mutableStateOf(true) }
    var largeOnly by remember { mutableStateOf(false) }
    var form by remember { mutableStateOf(false) }
    var attempts by remember { mutableStateOf(0) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HigButton("Show sheet", { shown = true })
        HigText("Dismissible: $dismissible", Modifier.clickable { dismissible = !dismissible }, color = HigTheme.colors.accent)
        HigText("Large only: $largeOnly", Modifier.clickable { largeOnly = !largeOnly }, color = HigTheme.colors.accent)
        HigText("Text field content: $form", Modifier.clickable { form = !form }, color = HigTheme.colors.accent)
        HigText("Dismiss attempts blocked: $attempts", color = HigTheme.colors.secondaryLabel)
    }
    if (shown) {
        val state = rememberHigSheetState(
            if (largeOnly) SheetDetent.Large else SheetDetent.Medium,
            if (largeOnly) listOf(SheetDetent.Large) else listOf(SheetDetent.Medium, SheetDetent.Large),
        )
        HigSheet(
            state, onDismissRequest = { shown = false }, dismissible = dismissible, onDismissAttempt = { attempts++ },
            header = {
                HigButton("Cancel", { shown = false }, Modifier.leading(), style = HigButtonStyle.Plain)
                HigText("New Item", Modifier.title(), style = HigTextStyle.Headline, emphasized = true)
                HigButton("Done", { shown = false }, Modifier.trailing(), style = HigButtonStyle.ProminentGlass)
            },
        ) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (form) HigTextField(remember { TextFieldState() }, Modifier.fillMaxWidth(), placeholder = "Name")
                repeat(30) { HigText("Row ${it + 1}", Modifier.fillMaxWidth().padding(vertical = 8.dp)) }
            }
        }
    }
}
