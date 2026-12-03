package io.tedd.cmp.hig.components.input

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics

/**
 * 한 줄 텍스트 필드(SwiftUI `TextField`).
 *
 * @param leading 입력 앞 장식(예: 돋보기 아이콘). @param trailing 입력 뒤 장식(지우기 버튼 앞).
 * @param errorMessage 접근성에 전달할 오류 설명. [isError] 면 테두리·글자가 systemRed.
 * @param clearButtonDescription 지우기 버튼 접근성 라벨(지역화는 호출부).
 */
@Composable
fun HigTextField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    style: HigTextFieldStyle = HigTextFieldStyle.RoundedBorder,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    isError: Boolean = false,
    errorMessage: String? = null,
    clearButton: ClearButtonMode = ClearButtonMode.WhileEditing,
    clearButtonDescription: String = "Clear text",
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onSubmit: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val hasText = state.text.isNotEmpty()
    val showClear = enabled && !readOnly && clearButtonVisible(clearButton, hasText, focused)
    CompositionLocalProvider(LocalTextSelectionColors provides fieldSelectionColors()) {
        BasicTextField(
            state = state,
            modifier = modifier.semantics { if (isError && errorMessage != null) error(errorMessage) },
            enabled = enabled,
            readOnly = readOnly,
            textStyle = fieldTextStyle(enabled, isError),
            keyboardOptions = keyboardOptions,
            onKeyboardAction = onSubmit?.let { cb -> KeyboardActionHandler { cb() } },
            lineLimits = TextFieldLineLimits.SingleLine,
            interactionSource = interaction,
            cursorBrush = fieldCursorBrush(),
            decorator = { inner ->
                FieldSurface(style, isError, focused = focused) {
                    leading?.invoke()
                    FieldBody(!hasText, placeholder) { inner() }
                    trailing?.invoke()
                    if (showClear) ClearButton(clearButtonDescription) { state.clearText() }
                }
            },
        )
    }
}
