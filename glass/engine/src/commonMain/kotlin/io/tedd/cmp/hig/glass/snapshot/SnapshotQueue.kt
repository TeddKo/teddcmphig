package io.tedd.cmp.hig.glass.snapshot

import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.unit.IntRect
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.debug.GlassDebug
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 같은 ShareKey 를 읽는 멤버(구독) 하나. rect 는 소스 층 좌표의 창(reach + 표본 마진). */
internal class SnapshotSub(val owner: SnapshotLifecycle, val index: Int, var rect: IntRect) {
    lateinit var pool: SnapshotPool
    var snapshot: Snapshot? = null
    var active = true

    /** 지금 그려지는 변형이면 true. Press 변형은 처음 눌릴 때까지 false. 제출 순서와 한가할 때만 굽는 대상을 가려내는 데 쓴다. */
    var wanted = index == 0

    /** 눌림 시작 때 낡았던 사본을 렌즈가 쓰지 못하게 막는 중이면 true. 같은 풀을 읽는 다른 멤버는 가리지 않도록 멤버별로 둔다. */
    var pressWaiting = false

    /** [pressWaiting] 이 시작된 시점의 [SnapshotPool.submitGen]. 이 값보다 늦게 제출된 구움이 도착하면 소스가 계속 변해도 풀린다. */
    var pressWaitGen = 0
}

internal class SnapshotGroup(val subs: List<SnapshotSub>, val bounds: IntRect)

/** 같은 ShareKey 의 구독 묶음. 큐 항목 단위. */
internal class SnapshotPool(val key: ShareKey) {
    val subs = ArrayList<SnapshotSub>()
    val pending = ArrayDeque<SnapshotGroup>()
    var epoch = Int.MIN_VALUE
    var stale = false
    var queued = false
    var inFlight = 0
    var hasSubmitted = false
    var lastSubmitNanos = 0L
    var notBeforeFrame = 0L
    var failures = 0
    var exhausted = false
    var changedAt = Long.MIN_VALUE
    var pressForced = false
    var submitGen = 0
    var moveBurst = 0
    var lastMoveFrame = Long.MIN_VALUE / 2
    var animatedFrame = Long.MIN_VALUE / 2
    var syncGen = 0

    fun cold(): Boolean {
        for (i in 0 until subs.size) if (subs[i].snapshot == null) return true
        return false
    }

    val hasWork: Boolean get() = stale || pending.isNotEmpty()

    fun anyWanted(): Boolean {
        for (i in 0 until subs.size) if (subs[i].wanted) return true
        return false
    }
}

/**
 * 창 단위 스냅샷 제출 큐. 프레임당 제출 ≤1, 키별 중복 제거, 콜드 키 우선 뒤 FIFO.
 * 홀드 중에는 콜드 키와, 마지막 변경 뒤 [HOLD_SETTLE_NANOS] 동안 더 변하지 않은(안정된) 키, 홀드 시작·마지막 제출 뒤 [HOLD_REFRESH_NANOS] 가 지난 낡은 키만 제출. 큐가 비었거나 홀드·대기로 막히면 프레임 요청 0.
 * 안정·갱신 제출은 눌림 애니메이션이 끝난 뒤의 소스(예: 확대된 탭 사본)를 Press 변형이 담도록 한다. 끌기처럼 계속 변해 안정되지 않아도 갱신 간격마다 1건으로 상한이 있다.
 * 재시도 계수는 실제 제출 실패만 센다.
 */
@OptIn(ExperimentalGlassApi::class)
internal class SnapshotQueue(
    private val window: GlassWindowState,
    private val snapshotter: Snapshotter,
    private val scope: CoroutineScope,
    minIntervalMs: Long,
    nowMs: () -> Long = MonotonicMillis(),
    schedule: (Long, () -> Unit) -> Unit = { delayMs, block -> scope.launch { delay(delayMs); block() } },
) {
    val counters = SnapshotCounters()

    private val minIntervalNanos = minIntervalMs * 1_000_000L
    private val pools = HashMap<ShareKey, SnapshotPool>()
    private val queue = ArrayList<SnapshotPool>()
    private val gate = WindowDrawGate(nowMs, schedule) { markIdleStale() }
    private var holdStartNanos = Long.MIN_VALUE
    private var running = false
    private var nowNanos = 0L
    private var lastWantedSubmitNanos = Long.MIN_VALUE
    private var frameIndex = 0L
    private val onFrame: (Long) -> Unit = {
        nowNanos = it
        frameIndex++
    }

    fun join(key: ShareKey, owner: SnapshotLifecycle, index: Int, rect: IntRect, epoch: Int): SnapshotSub {
        val pool = pools.getOrPut(key) { SnapshotPool(key) }
        val sub = SnapshotSub(owner, index, rect)
        sub.pool = pool
        pool.subs.add(sub)
        pool.epoch = epoch
        markStale(pool)
        return sub
    }

    fun leave(sub: SnapshotSub) {
        sub.active = false
        sub.snapshot = null
        val pool = sub.pool
        pool.subs.remove(sub)
        dropIfEmpty(pool)
    }

    fun onEpoch(pool: SnapshotPool, epoch: Int) {
        if (pool.epoch == epoch) return
        pool.epoch = epoch
        markStale(pool)
    }

    fun onResized(pool: SnapshotPool) = markStale(pool)

    /**
     * 눌림이 시작되어 [sub] 의 변형이 쓰이기 시작한 통지(Press 변형 또는 눌림 시작에 낡은 Rest 변형). 마지막 구움 뒤 소스가 바뀌어 풀이 이미 낡음(대기·제출 필요)일 때만 홀드 안정 대기 없이 바로 굽는다.
     * 새로 구운 사본이 도착할 때까지 [sub] 만 [SnapshotSub.pressWaiting] 으로 옛 사본을 쓰지 못하게 하며, 같은 풀을 읽는 다른 멤버는 그대로 둔다. 재시도를 소진한 풀은 무시한다.
     */
    fun onPressWanted(sub: SnapshotSub) {
        val pool = sub.pool
        if (pool.exhausted) return
        if (!(pool.stale || pool.pending.isNotEmpty() || pool.inFlight > 0)) return
        pool.pressForced = pool.stale || pool.pending.isNotEmpty()
        sub.pressWaiting = true
        sub.pressWaitGen = pool.submitGen
    }

    /** 눌림 대기 해제. 대기 시작 뒤에 제출된 구움이 [job] 도착하면 낡음 여부와 무관하게 풀고, 그 밖에는 풀이 완전히 최신일 때 풀린다. */
    private fun releasePressWait(pool: SnapshotPool, group: SnapshotGroup?, job: Int) {
        val fresh = !pool.stale && !pool.pressForced && pool.pending.isEmpty()
        for (s in pool.subs) {
            if (!s.pressWaiting) continue
            if (fresh || (group != null && s in group.subs && job > s.pressWaitGen)) s.pressWaiting = false
        }
    }

    /**
     * 누름 진행도가 변하는 동안 소스 내용이 바뀐 통지. 이 풀은 홀드·최소 간격·움직임 규칙 없이 직전 제출이 도착하는 대로 다시 굽는다.
     * 멤버를 숨길 필요가 없는 풀(렌즈가 소스 바깥 형제)은 같은 그리기 안에서 동기로 구워 소스와 같은 프레임의 내용을 쓴다.
     */
    fun onAnimated(pool: SnapshotPool, bake: Boolean = false) {
        pool.animatedFrame = frameIndex
        if (bake && !baking && pool.stale && !pool.key.hidden && !pool.cold()) bakeNow(pool)
    }

    private var baking = false

    private fun bakeNow(pool: SnapshotPool) {
        baking = true
        try {
            bakeNowLocked(pool)
        } finally {
            baking = false
        }
    }

    private fun bakeNowLocked(pool: SnapshotPool) {
        if (pool.pending.isEmpty()) plan(pool)
        while (pool.pending.isNotEmpty()) {
            val group = pool.pending.first()
            val snap = try {
                snapshotter.bakeNow(jobOf(pool, group))
            } catch (e: Exception) {
                null
            } ?: break
            pool.pending.removeFirst()
            for (s in group.subs) if (s.active) s.snapshot = snap
            releasePressWait(pool, group, ++pool.submitGen)
        }
        if (pool.pending.isNotEmpty()) {
            pool.stale = true
            return
        }
        pool.syncGen++
        pool.hasSubmitted = true
        pool.lastSubmitNanos = nowNanos
        pool.failures = 0
        pool.queued = false
        queue.remove(pool)
    }

    /** 창 위치·크기 이동 통지. 연속 프레임에서 계속 오면 글래스가 소스 위를 움직이는 중이라 [moving] 으로 센다. */
    fun onMoved(pool: SnapshotPool) {
        if (pool.lastMoveFrame != frameIndex) {
            pool.moveBurst = if (frameIndex - pool.lastMoveFrame <= 1L) pool.moveBurst + 1 else 1
            pool.lastMoveFrame = frameIndex
        }
        markStale(pool)
    }

    fun onUnfrozen() = kick()

    /**
     * 호스트 창이 그려졌다는 신호. 소스 아래 자식 층만 다시 그려지는 변화(프로그램적 스크롤·소스 안 애니메이션)는 소스 에포크를 올리지 않으므로 낮은 빈도로 낡음 처리한다([WindowDrawGate]).
     * 큐 자신의 제출·도착이 일으킨 그리기는 게이트가 무시한다.
     */
    fun onWindowDraw() {
        if (!window.frozen) gate.onWindowDraw()
    }

    private fun markIdleStale() {
        if (window.frozen) return
        for (pool in pools.values) if (!pool.exhausted && !pool.cold() && pool.anyWanted() && !pool.hasWork) markStale(pool)
    }

    private fun dropIfEmpty(pool: SnapshotPool) {
        if (pool.subs.isNotEmpty() || pool.inFlight > 0) return
        pools.remove(pool.key)
        queue.remove(pool)
        pool.queued = false
    }

    private fun markStale(pool: SnapshotPool) {
        pool.pending.clear()
        pool.stale = true
        pool.changedAt = Long.MIN_VALUE
        pool.failures = 0
        pool.exhausted = false
        if (!pool.queued) {
            pool.queued = true
            queue.add(pool)
        }
        kick()
    }

    private fun settled(pool: SnapshotPool): Boolean = pool.changedAt != Long.MIN_VALUE && nowNanos - pool.changedAt >= HOLD_SETTLE_NANOS

    private fun refreshDue(pool: SnapshotPool): Boolean =
        holdStartNanos != Long.MIN_VALUE && nowNanos - maxOf(holdStartNanos, pool.lastSubmitNanos) >= HOLD_REFRESH_NANOS

    private fun animated(pool: SnapshotPool): Boolean = frameIndex - pool.animatedFrame <= ANIMATED_FRAMES

    private fun heldOut(pool: SnapshotPool): Boolean =
        window.holders > 0 && !pool.cold() && !animated(pool) && (window.frozen || (!settled(pool) && !refreshDue(pool) && !pool.pressForced))

    private fun idle(pool: SnapshotPool): Boolean = pool.inFlight > 0 || pool.exhausted || !pool.hasWork

    /** 쓰이지 않는 변형은 쓰이는 키 제출이 [IDLE_BAKE_NANOS] 동안 없을 때만(한가할 때) 굽는다. */
    private fun deferred(pool: SnapshotPool): Boolean {
        if (pool.anyWanted()) return false
        if (lastWantedSubmitNanos != Long.MIN_VALUE && nowNanos - lastWantedSubmitNanos < IDLE_BAKE_NANOS) return true
        for (i in 0 until queue.size) if (queue[i].anyWanted() && !queue[i].exhausted && queue[i].hasWork) return true
        return false
    }

    /**
     * 창이 연속 프레임에서 계속 움직이는 동안 이미 구운 풀은 마지막 결과를 보여 주고 [MOTION_REFRESH_NANOS] 마다만 다시 굽는다.
     * 움직임이 멎으면(한 프레임 이상 통지 없음) 곧바로 풀려 정착 상태를 한 번 굽는다. 소스 내용만 바뀌는 갱신(스크롤)은 이 규칙을 받지 않는다.
     */
    private fun moving(pool: SnapshotPool): Boolean =
        !animated(pool) && pool.moveBurst >= MOVE_BURST_FRAMES && frameIndex - pool.lastMoveFrame <= 1L && !pool.cold() &&
            nowNanos - pool.lastSubmitNanos < MOTION_REFRESH_NANOS

    private fun blocked(pool: SnapshotPool): Boolean = idle(pool) || heldOut(pool) || deferred(pool) || moving(pool)

    private fun needsFrames(): Boolean {
        for (i in 0 until queue.size) if (!idle(queue[i])) return true
        return false
    }

    private fun kick() {
        if (running || !needsFrames()) return
        running = true
        scope.launch {
            try {
                while (needsFrames()) {
                    withFrameNanos(onFrame)
                    GlassDebug.counters.onFrameCallback()
                    processFrame()
                }
            } finally {
                running = false
            }
        }
    }

    private fun due(pool: SnapshotPool): Boolean {
        if (frameIndex < pool.notBeforeFrame) return false
        if (pool.cold() || animated(pool)) return true
        return !pool.hasSubmitted || nowNanos - pool.lastSubmitNanos >= minIntervalNanos
    }

    private fun processFrame() {
        if (window.holders == 0) holdStartNanos = Long.MIN_VALUE else if (holdStartNanos == Long.MIN_VALUE) holdStartNanos = nowNanos
        var warm: SnapshotPool? = null
        for (i in 0 until queue.size) {
            val pool = queue[i]
            if (pool.changedAt == Long.MIN_VALUE) pool.changedAt = nowNanos
            if (blocked(pool) || !due(pool)) continue
            if (pool.cold()) {
                submit(pool)
                return
            }
            if (warm == null) warm = pool
        }
        if (warm != null) submit(warm)
    }

    private fun plan(pool: SnapshotPool) {
        pool.stale = false
        pool.pressForced = false
        val live = ArrayList<SnapshotSub>(pool.subs.size)
        for (i in 0 until pool.subs.size) if (!pool.subs[i].rect.isEmpty) live.add(pool.subs[i])
        if (live.isEmpty()) return
        for (g in splitByUnion(live) { it.rect }) {
            var l = Int.MAX_VALUE
            var t = Int.MAX_VALUE
            var r = Int.MIN_VALUE
            var b = Int.MIN_VALUE
            for (s in g) {
                l = minOf(l, s.rect.left)
                t = minOf(t, s.rect.top)
                r = maxOf(r, s.rect.right)
                b = maxOf(b, s.rect.bottom)
            }
            pool.pending.addLast(SnapshotGroup(g, IntRect(l, t, r, b)))
        }
    }

    private fun jobOf(pool: SnapshotPool, group: SnapshotGroup): SnapshotJob {
        val lead = group.subs[0]
        val owner = lead.owner
        return SnapshotJob(
            key = pool.key,
            variant = owner.variantAt(lead.index),
            sources = owner.sources,
            hideSource = if (pool.key.hidden) owner.hideSource else null,
            window = group.bounds,
            scale = snapshotScale(owner.sigmaPx),
            sigmaPx = owner.sigmaPx,
        )
    }

    /** 구운 결과가 화소 단위로 같은 두 제출인지: 창·배율·층 변환·base 색·숨김 대상·Press 층 선택이 같으면 블러·색 조정 키가 달라도 같다. */
    private fun sameBake(a: SnapshotJob, b: SnapshotJob): Boolean =
        a.window == b.window && a.scale == b.scale && a.key.hidden == b.key.hidden && a.hideSource === b.hideSource &&
            (a.variant.pi >= 1f) == (b.variant.pi >= 1f) && a.sources.base == b.sources.base &&
            a.variant.key.layers == b.variant.key.layers

    /**
     * 같은 프레임에 같은 구움을 필요로 하는 다른 풀을 [pool] 의 제출에 함께 태운다. 소스·창이 같은 글래스가 여러 풀로 갈라져 있어도 구움은 한 번이다.
     * 붙은 풀의 대기 묶음은 소비되고, 비트맵은 불변이라 모든 풀이 공유한다.
     */
    private fun joinSameBake(pool: SnapshotPool, job: SnapshotJob, riders: MutableList<Pair<SnapshotPool, SnapshotGroup>>) {
        var i = 0
        while (i < queue.size) {
            val other = queue[i]
            i++
            if (other === pool || blocked(other) || frameIndex < other.notBeforeFrame) continue
            if (other.pending.isEmpty()) plan(other)
            val head = other.pending.firstOrNull() ?: continue
            if (!sameBake(job, jobOf(other, head))) continue
            other.pending.removeFirst()
            if (other.pending.isEmpty() && !other.stale) {
                other.queued = false
                i--
                queue.remove(other)
            }
            riders.add(other to head)
        }
    }

    private fun submit(pool: SnapshotPool) {
        val cold = pool.cold()
        if (pool.pending.isEmpty()) plan(pool)
        val group = pool.pending.removeFirstOrNull()
        pool.pressForced = false
        if (pool.pending.isEmpty() && !pool.stale) {
            pool.queued = false
            queue.remove(pool)
        }
        if (group == null) return
        for (s in group.subs) s.owner.beforeJob(s.index)
        val job = jobOf(pool, group)
        val members = ArrayList<Pair<SnapshotPool, SnapshotGroup>>(2)
        members.add(pool to group)
        gate.noteOwnEvent()
        joinSameBake(pool, job, members)
        for (k in 1 until members.size) for (s in members[k].second.subs) s.owner.beforeJob(s.index)
        val gens = IntArray(members.size) { members[it].first.syncGen }
        for ((p, _) in members) {
            p.submitGen++
            p.hasSubmitted = true
            p.lastSubmitNanos = nowNanos
            if (p.anyWanted()) lastWantedSubmitNanos = nowNanos
            p.inFlight++
        }
        counters.submits++
        if (cold) counters.coldSubmits++
        GlassDebug.counters.onSnapshotSubmit(cold)
        val submitGens = IntArray(members.size) { members[it].first.submitGen }
        val pending = try {
            val hide = job.hideSource
            if (hide != null) hide.hideMembers { snapshotter.submit(job) } else snapshotter.submit(job)
        } catch (e: CancellationException) {
            for ((p, _) in members) p.inFlight--
            throw e
        } catch (e: Exception) {
            for ((p, _) in members) {
                p.inFlight--
                fail(p)
            }
            return
        }
        scope.launch {
            try {
                val snap = pending.await()
                for (k in 0 until members.size) {
                    val (p, g) = members[k]
                    if (p.syncGen == gens[k]) deliver(p, g, snap, submitGens[k]) else counters.discarded++
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                for ((p, _) in members) fail(p)
            } finally {
                for ((p, _) in members) {
                    p.inFlight--
                    dropIfEmpty(p)
                }
                kick()
            }
        }
    }

    private fun deliver(pool: SnapshotPool, group: SnapshotGroup, snap: Snapshot, job: Int) {
        var any = false
        for (s in group.subs) {
            if (!s.active) continue
            any = true
            s.snapshot = snap
        }
        if (!any) {
            counters.discarded++
            return
        }
        pool.failures = 0
        releasePressWait(pool, group, job)
        gate.noteOwnEvent()
        for (s in group.subs) if (s.active) s.owner.onDelivered()
    }

    private fun fail(pool: SnapshotPool) {
        counters.failures++
        pool.failures++
        pool.pending.clear()
        if (pool.failures >= RETRY_LIMIT) {
            pool.exhausted = true
            for (s in pool.subs) s.pressWaiting = false
            counters.giveUps++
        } else {
            pool.notBeforeFrame = frameIndex + RETRY_FRAMES
        }
        pool.stale = true
        if (!pool.queued && pool.subs.isNotEmpty()) {
            pool.queued = true
            queue.add(pool)
        }
    }

    private companion object {
        const val HOLD_SETTLE_NANOS = 100_000_000L
        const val HOLD_REFRESH_NANOS = 150_000_000L
        const val IDLE_BAKE_NANOS = 250_000_000L
        const val MOTION_REFRESH_NANOS = 34_000_000L
        const val MOVE_BURST_FRAMES = 2
        const val ANIMATED_FRAMES = 2L
        const val RETRY_LIMIT = 5
        const val RETRY_FRAMES = 2
    }
}
