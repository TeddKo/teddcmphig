package io.tedd.cmp.hig.glass.snapshot

/** 생성 시점을 0 으로 하는 단조 밀리초 시계. */
internal fun MonotonicMillis(): () -> Long {
    val origin = kotlin.time.TimeSource.Monotonic.markNow()
    return { origin.elapsedNow().inWholeMilliseconds }
}

/**
 * API 33 미만 경로(GL 23~32·스냅샷)가 호스트 창 그리기 신호를 낮은 빈도의 소스 낡음 처리로 바꾸는 관문.
 * 소스 에포크를 올리지 않는 변화(프로그램적 스크롤·소스 안 애니메이션)는 창이 그려지는 것으로만 드러나므로 [intervalMs] 간격으로 [onStale] 을 부른다.
 * 간격 안에 든 그리기는 마지막 것만 [schedule] 로 예약해 창 그리기가 멈춘 뒤에도 마지막 1회를 보장한다.
 * 글래스 자신의 제출·도착·다시 그리기 요청이 일으킨 그리기는 [noteOwnEvent] 로 센 만큼 한 번 무시해 그리기 -> 낡음 -> 그리기 순환을 막는다.
 * 프로그램적 스크롤처럼 에포크 없이 변하는 소스는 [intervalMs] 간격의 계단으로만 갱신된다.
 * 글래스마다 구독하므로 [SameDrawMs] 안의 호출은 같은 그리기로 센다.
 */
internal class WindowDrawGate(
    private val nowMs: () -> Long,
    private val schedule: (delayMs: Long, block: () -> Unit) -> Unit,
    private val intervalMs: Long = StaleIntervalMs,
    private val onStale: () -> Unit,
) {
    private var lastDrawMs = Long.MIN_VALUE / 2
    private var lastFireMs = Long.MIN_VALUE / 2
    private var ownEvents = 0
    private var explainedEvents = 0
    private var pending = false
    private var token = 0

    fun noteOwnEvent() {
        ownEvents++
    }

    /** 방금 발화한 것으로 치고 간격 뒤 1회를 바로 예약한다. 위치만 움직인 전환 직후 낡음 처리가 한 프레임에 몰리지 않으며, 이후 창 그리기가 없어도 따라잡기 1회가 보장된다. */
    fun settle() {
        lastFireMs = nowMs()
        arm(intervalMs)
    }

    fun onWindowDraw() {
        val now = nowMs()
        if (now - lastDrawMs < SameDrawMs) return
        lastDrawMs = now
        if (ownEvents != explainedEvents) {
            explainedEvents = ownEvents
            return
        }
        if (now - lastFireMs >= intervalMs) fire(now) else arm(lastFireMs + intervalMs - now)
    }

    /** 예약은 한 번에 하나. 간격을 넘긴 그리기가 직접 [fire] 하면 남은 예약은 무효화돼 이중 발화하지 않는다. */
    private fun arm(delayMs: Long) {
        if (pending) return
        pending = true
        val mine = ++token
        schedule(delayMs) {
            if (mine != token) return@schedule
            fire(nowMs())
        }
    }

    private fun fire(now: Long) {
        token++
        pending = false
        lastFireMs = now
        onStale()
    }

    companion object {
        /** 낡음 처리 간격. 약 4Hz 라 스피너 같은 소스 안 애니메이션이 끊겨 보이되 움직이며, S10 탭 바 끌기 실측에서 150ms 대비 소스 기록이 약 25% 적고 밀림은 같았다. */
        const val StaleIntervalMs = 250L
        const val SameDrawMs = 5L
    }
}
