package io.tedd.cmp.hig.components.input

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

internal val EditorInsetH = 5.dp
internal val EditorInsetV = 7.dp

/**
 * 여러 줄 입력(SwiftUI `TextEditor`). 높이는 [minLines] 에서 [maxLines] 까지 자라고 넘치면 내부 스크롤.
 * 포커스 중 키보드 높이가 바뀔 때마다(다음 프레임 배치 뒤) 커서 줄이 아닌 에디터 전체를 보이게 스크롤한다.
 * 기본 [style] 은 크롬 없음(목록 행·카드 안에서 사용).
 */
@Composable
fun HigTextEditor(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    minLines: Int = 3,
    maxLines: Int = Int.MAX_VALUE,
    style: HigTextFieldStyle = HigTextFieldStyle.Plain,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    isError: Boolean = false,
    errorMessage: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    require(minLines in 1..maxLines) { "minLines($minLines) 는 1..maxLines($maxLines) 여야 한다" }
    val requester = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val ime = WindowInsets.ime
    LaunchedEffect(focused) {
        if (focused) snapshotFlow { ime.getBottom(density) }.collect { withFrameNanos {}; requester.bringIntoView() }
    }
    CompositionLocalProvider(LocalTextSelectionColors provides fieldSelectionColors()) {
        BasicTextField(
            state = state,
            modifier = modifier.onFocusChanged { focused = it.isFocused }.bringIntoViewRequester(requester).semantics { if (isError && errorMessage != null) error(errorMessage) },
            enabled = enabled,
            readOnly = readOnly,
            textStyle = fieldTextStyle(enabled, isError),
            keyboardOptions = keyboardOptions,
            lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = minLines, maxHeightInLines = maxLines),
            cursorBrush = fieldCursorBrush(),
            decorator = { inner ->
                FieldSurface(style, isError, multiline = true) {
                    FieldBody(state.text.isEmpty(), placeholder, multiline = true) {
                        androidx.compose.foundation.layout.Box(Modifier.padding(horizontal = EditorInsetH, vertical = EditorInsetV)) {
                            inner()
                        }
                    }
                }
            },
        )
    }
}
