package io.tedd.cmp.hig.components.foundation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned

/**
 * 메뉴·팝오버·확인 대화상자·컴팩트 날짜 선택기가 공유하는 트리거 앵커. 트리거의 창 좌표 경계와 메뉴의 눌러 끌기 선택 상태를 담는다.
 * [rememberHigAnchor] 로 만들고 트리거에 [higAnchor] 를 붙인다. 오버레이는 자신의 창 좌표 원점을 빼서 쓴다.
 */
@Stable
class HigAnchor {
    var bounds by mutableStateOf(Rect.Zero)
        internal set
    internal var drag by mutableStateOf<Offset?>(null)
    internal var dragEnd by mutableStateOf<Offset?>(null)

    /** 트리거가 아직 배치되지 않았으면 null. */
    val placedBounds: Rect? get() = bounds.takeIf { it != Rect.Zero }

    /** 트리거의 창 좌표 경계를 기록한다. */
    val modifier: Modifier = Modifier.onGloballyPositioned { bounds = it.boundsInWindow() }
}

@Composable
fun rememberHigAnchor(): HigAnchor = remember { HigAnchor() }

fun Modifier.higAnchor(anchor: HigAnchor): Modifier = then(anchor.modifier)
