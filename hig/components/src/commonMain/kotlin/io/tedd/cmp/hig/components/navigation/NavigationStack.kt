package io.tedd.cmp.hig.components.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.higEscapeBack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * [HigNavigationStack] 의 스택 상태. [top] 이 현재 페이지이고 [push]/[pop] 은 iOS 모션(애니메이션)으로 움직인다.
 * 가장자리 스와이프·시스템 뒤로·Esc 로 pop 되며 [canPop] 이 false(루트)면 입력은 시스템에 넘어간다.
 */
@Stable
class HigNavigationState<K : Any> internal constructor(private val scope: CoroutineScope, initial: List<K>) {
    private class Entry<K>(val id: Int, val key: K)

    private var nextId = 0
    private val stack = mutableStateListOf<Entry<K>>().apply { initial.forEach { add(Entry(nextId++, it)) } }
    internal val motion = StackMotion(scope)
    internal var onRemoved: (Int) -> Unit = {}

    private var prefetched by mutableStateOf<Entry<K>?>(null)
    private var prefetchTimeout: Job? = null

    val top: K get() = stack.last().key
    val size: Int get() = stack.size
    val canPop: Boolean get() = stack.size > 1

    /**
     * 다음 [push] 할 [key] 페이지를 화면 밖에서 미리 조성·측정·그린다. 터치 다운 때 불러 두면 [push] 시점에는 첫 프레임 비용이 없다.
     * 같은 [key] 를 다시 부르면 그대로 두고, [PrefetchTimeoutMs] 안에 [push] 되지 않으면 스스로 취소한다.
     * 페이지 조성이 [push] 전에 일어나고 취소될 수 있으므로 페이지의 조성 부수 효과는 멱등이어야 하며, [LocalHigPrefetching] 이 true 인 동안은 미뤄야 한다.
     */
    fun prefetch(key: K) {
        if (prefetched?.key != key) {
            cancelPrefetch()
            prefetched = Entry(nextId++, key)
        }
        prefetchTimeout?.cancel()
        prefetchTimeout = scope.launch {
            delay(PrefetchTimeoutMs)
            cancelPrefetch()
        }
    }

    /** 미리 조성한 페이지를 버린다. 없으면 아무 일도 하지 않는다. */
    fun cancelPrefetch() {
        prefetchTimeout?.cancel()
        prefetchTimeout = null
        val entry = prefetched ?: return
        prefetched = null
        onRemoved(entry.id)
    }

    fun push(key: K) {
        prefetchTimeout?.cancel()
        prefetchTimeout = null
        val ready = prefetched?.takeIf { it.key == key }
        if (ready == null) cancelPrefetch()
        motion.push {
            if (ready != null) {
                prefetched = null
                stack.add(ready)
            } else {
                stack.add(Entry(nextId++, key))
            }
        }
    }

    fun pop() {
        if (canPop) motion.pop(::commitPop)
    }

    internal val ids: List<Int> get() = stack.map { it.id }
    internal val prefetchId: Int? get() = prefetched?.id
    internal val topId: Int get() = stack.last().id
    internal val underId: Int? get() = if (canPop) stack[stack.lastIndex - 1].id else null
    internal fun keyOf(id: Int): K = (stack.firstOrNull { it.id == id } ?: prefetched?.takeIf { it.id == id } ?: stack.first { it.id == id }).key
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
        prefetchId = state.prefetchId,
        canPop = state.canPop,
        onCommit = state::commitPop,
        modifier = modifier.fillMaxSize().higEscapeBack(state.canPop) { state.pop() },
    ) { id ->
        holder.SaveableStateProvider(id) { content(state.keyOf(id)) }
    }
}

/** [HigNavigationState.prefetch] 한 페이지가 [HigNavigationState.push] 되지 않을 때 스스로 버려지기까지의 시간(ms). */
internal const val PrefetchTimeoutMs = 800L

/**
 * 터치가 [PrefetchPressDelayMs] 넘게 눌려 있고 터치 슬롭 안에 머물 때 [onPress] 를 부른다(스크롤 시작에 미리 조성이 끼어들지 않게 잠깐 기다림).
 * 그 전에 뗀 짧은 탭은 떼는 순간 부르고, 눌린 채 터치 슬롭을 넘어 움직이면(스크롤 의도) 이미 불렀다면 [onCancel] 을 부른다. 이벤트는 소비하지 않는다.
 * 목록 행에 붙여 [HigNavigationState.prefetch] 로 다음 페이지를 클릭 전에 조성해 둘 때 쓴다. 손을 뗀 뒤의 정리는 [HigNavigationState] 의 타임아웃이 맡는다.
 * 미리 조성된 페이지는 [HigNavigationState.push] 보다 먼저 조성되고 취소·타임아웃으로 push 없이 버려질 수 있으므로, 페이지 조성 단계의 부수 효과(데이터 요청·로그·애니메이션 시작)는 멱등이어야 하고 [LocalHigPrefetching] 이 true 인 동안 미뤄야 한다.
 * 미리 조성된 페이지는 포커스와 IME 를 받지 않는다. 콜백은 최신 값을 읽으므로 호출 쪽이 다시 조성되어도 진행 중인 제스처가 끊기지 않는다.
 */
fun Modifier.higPrefetchOnPress(onPress: () -> Unit, onCancel: () -> Unit = {}): Modifier = composed {
    val currentOnPress by rememberUpdatedState(onPress)
    val currentOnCancel by rememberUpdatedState(onCancel)
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var fired = false
            var done = false
            val early = withTimeoutOrNull(PrefetchPressDelayMs) {
                while (!done) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                    if (change == null || !change.pressed) {
                        currentOnPress()
                        fired = true
                        done = true
                    } else if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                        done = true
                    }
                }
            }
            if (early != null || done) return@awaitEachGesture
            currentOnPress()
            fired = true
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                    if (fired) currentOnCancel()
                    break
                }
            }
        }
    }
}

/** [higPrefetchOnPress] 로 [key] 페이지를 [state] 에 미리 조성한다. */
fun <K : Any> Modifier.higPrefetchOnPress(state: HigNavigationState<K>, key: K): Modifier =
    higPrefetchOnPress({ state.prefetch(key) }, { state.cancelPrefetch() })

/** [higPrefetchOnPress] 가 미리 조성을 시작하기 전에 기다리는 눌림 시간(ms). 스크롤 제스처는 보통 이 안에 슬롭을 넘는다. */
internal const val PrefetchPressDelayMs = 40L

/** 현재 페이지가 [HigNavigationState.prefetch] 로 화면 밖에서 미리 조성되는 중이면 true. [HigNavigationState.push] 로 올라오면 false 가 된다. */
val LocalHigPrefetching = compositionLocalOf { false }
