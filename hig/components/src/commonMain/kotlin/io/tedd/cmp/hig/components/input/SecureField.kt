package io.tedd.cmp.hig.components.input

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigIcon
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.components.foundation.higDimClickable

/**
 * 보안 입력 필드(SwiftUI `SecureField`). 입력 글자는 점으로 가리고 [revealLastTyped] 면 마지막 입력 글자를 잠깐 보여준다.
 * [revealToggle] 면 끝에 눈 아이콘 토글(보기/숨김)이 붙는다(iOS 기본에는 없음, 선택 기능).
 * 보안 필드는 복사·잘라내기가 막히고 키보드 종류는 Password 로 고정된다.
 */
@Composable
fun HigSecureField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    style: HigTextFieldStyle = HigTextFieldStyle.RoundedBorder,
    enabled: Boolean = true,
    isError: Boolean = false,
    errorMessage: String? = null,
    revealLastTyped: Boolean = true,
    revealToggle: Boolean = false,
    showDescription: String = "Show password",
    hideDescription: String = "Hide password",
    clearButton: ClearButtonMode = ClearButtonMode.Never,
    clearButtonDescription: String = "Clear text",
    onSubmit: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    var revealed by remember { mutableStateOf(false) }
    val hasText = state.text.isNotEmpty()
    val showClear = enabled && clearButtonVisible(clearButton, hasText, focused)
    val mode = when {
        revealed -> TextObfuscationMode.Visible
        revealLastTyped -> TextObfuscationMode.RevealLastTyped
        else -> TextObfuscationMode.Hidden
    }
    CompositionLocalProvider(LocalTextSelectionColors provides fieldSelectionColors()) {
        BasicSecureTextField(
            state = state,
            modifier = modifier.semantics { if (isError && errorMessage != null) error(errorMessage) },
            enabled = enabled,
            textStyle = fieldTextStyle(enabled, isError),
            keyboardOptions = KeyboardOptions.Default,
            onKeyboardAction = onSubmit?.let { cb -> KeyboardActionHandler { cb() } },
            interactionSource = interaction,
            cursorBrush = fieldCursorBrush(),
            textObfuscationMode = mode,
            decorator = { inner ->
                FieldSurface(style, isError, focused = focused) {
                    leading?.invoke()
                    FieldBody(!hasText, placeholder) { inner() }
                    if (showClear) ClearButton(clearButtonDescription) { state.clearText() }
                    if (revealToggle) {
                        Box(
                            Modifier
                                .size(36.dp, RoundedFieldHeight)
                                .higDimClickable { revealed = !revealed }
                                .semantics { contentDescription = if (revealed) hideDescription else showDescription },
                            contentAlignment = Alignment.Center,
                        ) {
                            HigIcon(
                                if (revealed) HigIcons.EyeOff else HigIcons.Eye, null,
                                size = 20.dp, tint = HigTheme.colors.secondaryLabel,
                            )
                        }
                    }
                }
            },
        )
    }
}
