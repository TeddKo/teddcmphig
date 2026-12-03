package io.tedd.cmp.hig.components.foundation

import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.backhandler.BackHandler

/**
 * 뒤로가기(Android 시스템 뒤로, desktop/web Esc, iOS 가장자리 스와이프)를 받는 얇은 래퍼.
 * 컴포넌트는 `BackHandler` 를 직접 부르지 않고 이것만 쓴다(실험 API opt-in 격리, iOS 대체 구현 교체 지점). 스파이크 K5.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun HigBackHandler(enabled: Boolean = true, onBack: () -> Unit) {
    BackHandler(enabled = enabled, onBack = onBack)
}

/** desktop/web 은 `BackHandler` 만으로 Esc 가 동작하지 않으므로(스파이크 K2) Esc 키를 같은 콜백으로 잇는 보조 Modifier. 포커스가 하위에 있을 때만 받는다. */
fun Modifier.higEscapeBack(enabled: Boolean = true, onBack: () -> Unit): Modifier =
    if (!enabled) this else onPreviewKeyEvent {
        if (it.type == KeyEventType.KeyDown && it.key == Key.Escape) { onBack(); true } else false
    }
