package io.tedd.cmp.hig.glass.decoration

import io.tedd.cmp.hig.glass.debug.GlassDebug
import kotlinx.coroutines.CancellationException

/**
 * 타일 래스터 작업의 예외 방어. 취소는 [cleanup] 뒤 그대로 던지고, 그 밖의 예외는 실패로 세어 [cleanup] 뒤 null 을 돌려준다.
 * [cleanup] 이 대기 키를 비우므로 다음 요청에서 재시도된다.
 */
internal suspend fun <T> guardedRaster(cleanup: () -> Unit, block: suspend () -> T): T? =
    try {
        block()
    } catch (e: CancellationException) {
        cleanup()
        throw e
    } catch (e: Exception) {
        cleanup()
        GlassDebug.counters.onTileFailure()
        null
    }
