package io.tedd.cmp.hig.components.foundation

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/**
 * 먼저 눌린 포인터 하나만 통과시키는 순수 추적기. 그 뒤에 눌린 포인터는 스스로 떼어질 때까지 차단 상태를 유지한다.
 * 첫 포인터가 먼저 떼어져도 남은 손가락이 새 활성 포인터로 승격되지 않는다.
 */
internal class SingleTouchTracker {
    private var active = NONE
    private val blocked = mutableSetOf<Long>()

    /** 포인터 [id] 의 변화를 하위로 전달해도 되면 true, 소비해야 하면 false. */
    fun accept(id: Long, pressed: Boolean): Boolean {
        if (!pressed) {
            if (id == active) active = NONE
            return !blocked.remove(id)
        }
        if (id in blocked) return false
        if (active == NONE || id == active) {
            active = id
            return true
        }
        blocked += id
        return false
    }

    fun reset() {
        active = NONE
        blocked.clear()
    }

    private companion object {
        const val NONE = Long.MIN_VALUE
    }
}

/**
 * 멀티터치 차단. Initial 패스에서 첫 포인터만 통과시키고 나머지는 소비해 하위 제스처가 두 번째 손가락을 보지 못하게 한다.
 * 같은 창 안의 모든 컴포넌트가 한 루트를 거치므로 서로 다른 컴포넌트의 동시 조작도 함께 막힌다.
 */
fun Modifier.blockMultiTouch(): Modifier = pointerInput(Unit) {
    val tracker = SingleTouchTracker()
    awaitPointerEventScope {
        while (true) {
            val changes = awaitPointerEvent(PointerEventPass.Initial).changes
            if (changes.none { it.pressed }) tracker.reset()
            for (c in changes) if (!tracker.accept(c.id.value, c.pressed)) c.consume()
        }
    }
}
