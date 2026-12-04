package io.tedd.cmp.hig.glass.node

import io.tedd.cmp.hig.glass.snapshot.MonotonicMillis

/**
 * 타일(코너 마스크·그림자·림) 래스터가 끝난 글래스들의 다시 그리기를 프레임당 [perFrame] 개씩으로 나눈다.
 * 같은 배치에서 한꺼번에 다시 그리면 효과 층 재기록이 한 프레임에 몰려 끊기므로, 초과분은 다음 프레임으로 미룬다.
 * [quietMs] 동안 요청이 없으면 새 배치로 보고 처음부터 센다.
 */
internal class TileRedrawStagger(
    private val perFrame: Int = 3,
    private val frameMs: Long = 16L,
    private val quietMs: Long = 100L,
    private val nowMs: () -> Long = MonotonicMillis(),
) {
    private var count = 0
    private var lastMs = Long.MIN_VALUE

    /** 이번 요청이 다시 그리기까지 기다릴 시간(ms). */
    fun nextDelay(): Long {
        val now = nowMs()
        if (lastMs == Long.MIN_VALUE || now - lastMs >= quietMs) count = 0
        lastMs = now
        val frames = 1 + count / perFrame
        count++
        return frames * frameMs
    }
}
