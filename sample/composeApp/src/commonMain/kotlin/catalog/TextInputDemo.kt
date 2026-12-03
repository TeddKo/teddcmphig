package io.tedd.cmp.hig.sample.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigIcon
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.input.ClearButtonMode
import io.tedd.cmp.hig.components.input.HigSecureField
import io.tedd.cmp.hig.components.input.HigTextEditor
import io.tedd.cmp.hig.components.input.HigTextField
import io.tedd.cmp.hig.components.input.HigTextFieldStyle
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.tokens.type.HigTextStyle

/** S9 TextField / S10 SecureField / S12 TextEditor 데모. IME·키보드 종류는 실기기에서 수동 확인. */
@Composable
fun TextInputDemo() {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val w = Modifier.fillMaxWidth()
        HigText("TextField", style = HigTextStyle.Headline)
        HigTextField(remember { TextFieldState() }, w, placeholder = "Placeholder")
        HigTextField(remember { TextFieldState("Hello") }, w, clearButton = ClearButtonMode.Always)
        HigTextField(remember { TextFieldState("Invalid") }, w, isError = true, errorMessage = "Invalid value")
        HigTextField(remember { TextFieldState("Disabled") }, w, enabled = false)
        HigTextField(
            remember { TextFieldState() }, w, placeholder = "Email",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            leading = { HigIcon(HigIcons.Mail, null, size = 18.dp) },
        )
        HigTextField(remember { TextFieldState() }, w, placeholder = "Plain", style = HigTextFieldStyle.Plain)
        HigTextField(remember { TextFieldState("Grouped row") }, w, style = HigTextFieldStyle.Grouped)
        HigText("SecureField", style = HigTextStyle.Headline)
        HigSecureField(remember { TextFieldState() }, w, placeholder = "Password")
        HigSecureField(remember { TextFieldState("secret") }, w, placeholder = "Password", revealToggle = true)
        HigText("TextEditor", style = HigTextStyle.Headline)
        HigTextEditor(
            remember { TextFieldState() }, w, placeholder = "Notes", minLines = 3, maxLines = 6,
            style = HigTextFieldStyle.RoundedBorder,
        )
    }
}
