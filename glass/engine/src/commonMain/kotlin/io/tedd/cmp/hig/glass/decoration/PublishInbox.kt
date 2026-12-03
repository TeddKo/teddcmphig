package io.tedd.cmp.hig.glass.decoration

import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi

/**
 * 워커 래스터 결과의 스레드 안전 우편함. 워커는 [post] 만 하고 캐시 맵은 그리기 스레드가 [drain] 으로 가져가 직접 갱신한다.
 * 코루틴 디스패처가 Unconfined 계열이라 워커 스레드에서 재개되어도 맵은 그리기 스레드 밖에서 바뀌지 않는다.
 * 값이 null 이면 실패·취소로 대기 키만 비운다.
 */
@OptIn(ExperimentalAtomicApi::class)
internal class PublishInbox<K, V : Any> {
    private class Item<K, V : Any>(val key: K, val value: V?)

    private val items = AtomicReference<List<Item<K, V>>>(emptyList())

    fun post(key: K, value: V?) {
        val item = Item(key, value)
        while (true) {
            val current = items.load()
            if (items.compareAndSet(current, current + item)) return
        }
    }

    fun drain(apply: (K, V?) -> Unit) {
        for (item in items.exchange(emptyList())) apply(item.key, item.value)
    }
}
