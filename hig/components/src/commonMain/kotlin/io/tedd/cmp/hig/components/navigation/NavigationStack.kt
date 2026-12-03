package io.tedd.cmp.hig.components.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.higEscapeBack
import kotlinx.coroutines.CoroutineScope

/**
 * [HigNavigationStack] 의 스택 상태. [top] 이 현재 페이지이고 [push]/[pop] 은 iOS 모션(애니메이션)으로 움직인다.
 * 가장자리 스와이프·시스템 뒤로·Esc 로 pop 되며 [canPop] 이 false(루트)면 입력은 시스템에 넘어간다.
 */
@Stable
class HigNavigationState<K : Any> internal constructor(scope: CoroutineScope, initial: List<K>) {
    private class Entry<K>(val id: Int, val key: K)

    private var nextId = 0
    private val stack = mutableStateListOf<Entry<K>>().apply { initial.forEach { add(Entry(nextId++, it)) } }
    internal val motion = StackMotion(scope)
    internal var onRemoved: (Int) -> Unit = {}

    val top: K get() = stack.last().key
    val size: Int get() = stack.size
    val canPop: Boolean get() = stack.size > 1

    fun push(key: K) = motion.push { stack.add(Entry(nextId++, key)) }

    fun pop() {
        if (canPop) motion.pop(::commitPop)
    }

    internal val ids: List<Int> get() = stack.map { it.id }
    internal val topId: Int get() = stack.last().id
    internal val underId: Int? get() = if (canPop) stack[stack.lastIndex - 1].id else null
    internal fun keyOf(id: Int): K = stack.first { it.id == id }.key
    internal fun commitPop() {
        if (canPop) onRemoved(stack.removeAt(stack.lastIndex).id)
    }
}

/** 루트 [initial] 위에 [then] 을 (애니메이션 없이) 미리 쌓은 상태를 만든다. */
@Composable
fun <K : Any> rememberHigNavigationState(initial: K, vararg then: K): HigNavigationState<K> {
    val scope = rememberCoroutineScope()
    return remember { HigNavigationState(scope, listOf(initial) + then) }
}

/**
 * iOS `NavigationStack` 의 push/pop 전환. push 는 새 페이지가 끝 가장자리에서 들어오고(아래 페이지는 -0.3W 시차 + 딤), pop 은 그 역.
 * 왼쪽(RTL 오른쪽) 가장자리 스와이프는 손가락을 따라가고 투영 위치/속도([io.tedd.cmp.hig.components.adaptive.shouldCommitBack])로 확정하며,
 * 예측형 뒤로가기(Android 13+, iOS 가장자리)·Esc 도 같은 모션을 쓴다. 두 페이지 모두 조성·상태가 유지된다([rememberSaveableStateHolder]).
 */
@Composable
fun <K : Any> HigNavigationStack(
    state: HigNavigationState<K>,
    modifier: Modifier = Modifier,
    content: @Composable (K) -> Unit,
) {
    state.motion.reduceMotion = HigTheme.motion.reduceMotion
    val holder = rememberSaveableStateHolder()
    state.onRemoved = { holder.removeState(it) }
    StackPages(
        motion = state.motion,
        ids = state.ids,
        topId = state.topId,
        underId = state.underId,
        canPop = state.canPop,
        onCommit = state::commitPop,
        modifier = modifier.fillMaxSize().higEscapeBack(state.canPop) { state.pop() },
    ) { id ->
        holder.SaveableStateProvider(id) { content(state.keyOf(id)) }
    }
}
