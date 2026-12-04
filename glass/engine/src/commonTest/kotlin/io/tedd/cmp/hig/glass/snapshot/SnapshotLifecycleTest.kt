package io.tedd.cmp.hig.glass.snapshot

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntRect
import io.tedd.cmp.hig.glass.model.Adjust
import io.tedd.cmp.hig.glass.model.GlassSources
import io.tedd.cmp.hig.glass.model.LayerKey
import io.tedd.cmp.hig.glass.model.SnapshotKey
import io.tedd.cmp.hig.glass.model.SnapshotVariant
import io.tedd.cmp.hig.glass.model.SourceLayer
import io.tedd.cmp.hig.glass.source.GlassMember
import io.tedd.cmp.hig.glass.source.GlassSource
import io.tedd.cmp.hig.glass.source.HideableLayer
import io.tedd.cmp.hig.glass.testing.FRAME_NANOS
import io.tedd.cmp.hig.glass.testing.FakeSnapshotter
import io.tedd.cmp.hig.glass.testing.ManualFrameClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

private class Layer(override var alpha: Float = 1f) : HideableLayer

private class Member(count: Int) : GlassMember {
    override val hiddenLayers: List<HideableLayer> = List(count) { Layer() }
}

private class Env(minIntervalMs: Long = 66) {
    val frames = ManualFrameClock()
    val snapshotter = FakeSnapshotter(frames)
    val scope = CoroutineScope(Dispatchers.Unconfined + frames)
    var nowMs = 1_000_000L
    val timers = ArrayList<Pair<Long, () -> Unit>>()
    val window = GlassWindowState(snapshotter, scope, minIntervalMs, { nowMs }, { delay, block -> timers += delay to block })
    val counters get() = window.queue.counters

    fun frame(n: Int = 1) = repeat(n) { frames.tick() }

    fun windowDraw() {
        nowMs += 16
        window.queue.onWindowDraw()
    }

    fun runTimers() {
        val due = ArrayList(timers)
        timers.clear()
        for ((delay, block) in due) {
            nowMs += delay
            block()
        }
    }

    fun lc(
        src: GlassSource,
        variants: List<SnapshotVariant> = listOf(rest(src)),
        hide: GlassSource? = null,
        rect: IntRect = IntRect(0, 0, 100, 50),
        sigma: Float = 0f,
        press: ((Float) -> Unit)? = null,
    ): SnapshotLifecycle {
        val l = SnapshotLifecycle(window)
        l.bind(SnapshotTarget(variants, GlassSources(listOf(SourceLayer(src, null)), Color.Unspecified), hide, sigma, press), rect)
        return l
    }
}

private fun key(blur: Float, src: GlassSource) =
    SnapshotKey(Adjust(0f, 1f, 1f), blur, listOf(LayerKey(src, 1f, 1f, 0f, 0f, 0f, 1f)))

private fun rest(src: GlassSource) = SnapshotVariant(0f, key(0f, src))
private fun press(src: GlassSource) = SnapshotVariant(1f, key(1f, src))
private fun both(src: GlassSource) = listOf(rest(src), press(src))

class SnapshotLifecycleTest {
    @Test
    fun w_눌림_진행_중_소스가_바뀌면_홀드와_최소_간격을_넘어_프레임마다_다시_굽는다() {
        val src = GlassSource()
        fun jobsAfterEpochs(animating: Boolean): Int {
            val e = Env()
            val l = e.lc(src)
            e.frame(6)
            val hold = GlassWindowHold(e.window)
            hold.press()
            l.animating = animating
            val before = e.snapshotter.jobs.size
            for (epoch in 1..4) {
                l.onEpoch(epoch)
                e.frame(3)
            }
            return e.snapshotter.jobs.size - before
        }
        assertTrue(jobsAfterEpochs(true) > jobsAfterEpochs(false), "animating 이 굽기를 늘리지 못함")
    }

    @Test
    fun w_고정_토큰_동안은_에포크가_올라도_다시_굽지_않고_풀리면_한_번_굽는다() {
        val e = Env()
        val l = e.lc(GlassSource())
        e.frame(6)
        val before = e.snapshotter.jobs.size
        val token = GlassWindowHold(e.window).freeze()
        for (epoch in 1..10) {
            l.onEpoch(epoch)
            e.frame(10)
        }
        assertEquals(before, e.snapshotter.jobs.size)
        token.release()
        e.frame(30)
        assertEquals(before + 1, e.snapshotter.jobs.size)
    }

    @Test
    fun w_에포크_없이_프레임만_지나면_다시_굽지_않는다() {
        val e = Env()
        e.lc(GlassSource())
        e.frame(6)
        val before = e.snapshotter.jobs.size
        e.frame(120)
        assertEquals(before, e.snapshotter.jobs.size)
    }

    @Test
    fun w_창_그리기_신호는_에포크_없이도_낮은_빈도로_재스냅샷한다() {
        val e = Env()
        e.lc(GlassSource())
        e.frame(6)
        e.windowDraw()
        val before = e.snapshotter.jobs.size
        e.nowMs += 200
        e.windowDraw()
        e.frame(6)
        assertEquals(before + 1, e.snapshotter.jobs.size)
        e.nowMs += 200
        e.windowDraw()
        e.frame(6)
        assertEquals(before + 1, e.snapshotter.jobs.size)
        e.nowMs += 200
        e.windowDraw()
        e.frame(6)
        assertEquals(before + 2, e.snapshotter.jobs.size)
    }

    @Test
    fun w_창_그리기가_멈춘_뒤에도_예약된_마지막_보정_한_번이_굽는다() {
        val e = Env()
        e.lc(GlassSource())
        e.frame(6)
        e.windowDraw()
        e.nowMs += 200
        e.windowDraw()
        e.frame(6)
        e.windowDraw()
        val before = e.snapshotter.jobs.size
        repeat(3) { e.windowDraw() }
        e.frame(6)
        assertEquals(before, e.snapshotter.jobs.size)
        assertEquals(1, e.timers.size)
        e.runTimers()
        e.frame(6)
        assertEquals(before + 1, e.snapshotter.jobs.size)
        e.frame(60)
        assertEquals(before + 1, e.snapshotter.jobs.size)
    }

    @Test
    fun w_큐_자신의_제출과_도착이_일으킨_그리기는_무시해_정지_시_순환_없음() {
        val e = Env()
        e.lc(GlassSource())
        e.frame(6)
        e.nowMs += 200
        e.windowDraw()
        e.frame(6)
        val jobs = e.snapshotter.jobs.size
        repeat(20) {
            e.nowMs += 200
            e.windowDraw()
            e.frame(6)
        }
        assertTrue(e.snapshotter.jobs.size - jobs <= 10, "${e.snapshotter.jobs.size - jobs}")
        e.nowMs += 200
        e.windowDraw()
        e.frame(10)
        val settled = e.snapshotter.jobs.size
        e.frame(60)
        assertEquals(settled, e.snapshotter.jobs.size)
    }

    @Test
    fun w_고정_토큰_동안은_창_그리기_신호로_다시_굽지_않는다() {
        val e = Env()
        e.lc(GlassSource())
        e.frame(6)
        val before = e.snapshotter.jobs.size
        val token = GlassWindowHold(e.window).freeze()
        repeat(10) {
            e.nowMs += 200
            e.windowDraw()
            e.frame(10)
        }
        e.runTimers()
        e.frame(10)
        assertEquals(before, e.snapshotter.jobs.size)
        token.release()
        e.frame(30)
        assertEquals(before, e.snapshotter.jobs.size)
    }

    @Test
    fun w_이미_낡은_풀은_창_그리기_신호로_다시_낡음_처리하지_않는다() {
        val e = Env()
        val l = e.lc(GlassSource())
        e.frame(6)
        l.onEpoch(1)
        val before = e.snapshotter.jobs.size
        e.nowMs += 200
        e.windowDraw()
        e.frame(6)
        assertEquals(before + 1, e.snapshotter.jobs.size)
    }

    @Test
    fun w_쓰이지_않는_변형도_에포크가_오르면_쓰이는_변형을_먼저_굽고_한가해지면_다시_굽는다() {
        val e = Env()
        val src = GlassSource()
        val l = e.lc(src, both(src))
        e.frame(60)
        assertEquals(listOf(0f, 1f), e.snapshotter.jobs.map { it.variant.pi })
        l.onEpoch(1)
        e.frame(5)
        assertEquals(listOf(0f, 1f, 0f), e.snapshotter.jobs.map { it.variant.pi })
        e.frame(60)
        assertEquals(listOf(0f, 1f, 0f, 1f), e.snapshotter.jobs.map { it.variant.pi })
    }

    @Test
    fun w_쓰이지_않는_변형은_쓰이는_변형을_먼저_굽고_한가할_때만_굽는다() {
        val e = Env()
        val src = GlassSource()
        val l = e.lc(src, both(src))
        e.frame(5)
        assertTrue(e.snapshotter.jobs.all { it.variant.pi == 0f })
        assertEquals(Blend.Rest, l.blend(0.5f))
        e.frame(40)
        assertEquals(listOf(0f, 1f), e.snapshotter.jobs.map { it.variant.pi })
        assertEquals(Blend.Both, l.blend(0.5f))
        val requests = e.frames.frameRequests
        e.frame(30)
        assertEquals(requests, e.frames.frameRequests)
    }

    @Test
    fun s_같은_소스_창_층_변환이면_블러_키가_달라도_구움_한_번을_함께_받는다() {
        val e = Env()
        val src = GlassSource()
        val a = e.lc(src, listOf(SnapshotVariant(0f, key(2f, src))))
        val b = e.lc(src, listOf(SnapshotVariant(0f, key(8f, src))))
        val far = e.lc(src, listOf(SnapshotVariant(0f, key(9f, src))), rect = IntRect(0, 0, 300, 50))
        e.frame(6)
        assertEquals(2, e.snapshotter.jobs.size)
        assertSame(a.current(a.variantAt(0)), b.current(b.variantAt(0)))
        assertNotSame(a.current(a.variantAt(0)), far.current(far.variantAt(0)))
        a.onEpoch(1)
        e.frame(6)
        assertEquals(2 + 1, e.snapshotter.jobs.size)
        assertNotSame(a.current(a.variantAt(0)), b.current(b.variantAt(0)))
        b.onEpoch(1)
        a.onEpoch(2)
        e.frame(6)
        assertEquals(3 + 1, e.snapshotter.jobs.size)
        assertSame(a.current(a.variantAt(0)), b.current(b.variantAt(0)))
    }

    @Test
    fun v_창이_연속_프레임에서_움직이는_동안은_마지막_결과를_두고_멎으면_한_번_굽는다() {
        val e = Env()
        val src = GlassSource()
        val l = e.lc(src)
        e.frame(6)
        val warm = e.snapshotter.jobs.size
        val first = l.current(l.variantAt(0))
        for (x in 1..20) {
            l.onSize(IntRect(x, 0, 100 + x, 50))
            e.frame()
        }
        assertTrue(e.snapshotter.jobs.size - warm <= 8, "${e.snapshotter.jobs.size - warm}")
        e.frame(4)
        val settled = e.snapshotter.jobs.size
        assertNotSame(first, l.current(l.variantAt(0)))
        assertEquals(IntRect(20, 0, 120, 50), e.snapshotter.jobs.last().window)
        e.frame(30)
        assertEquals(settled, e.snapshotter.jobs.size)
    }

    @Test
    fun v_소스_내용만_바뀌는_갱신은_움직임_규칙을_받지_않는다() {
        val e = Env()
        val l = e.lc(GlassSource())
        e.frame(6)
        val warm = e.snapshotter.jobs.size
        for (i in 1..20) {
            l.onEpoch(i)
            e.frame()
        }
        assertTrue(e.snapshotter.jobs.size - warm >= 4, "${e.snapshotter.jobs.size - warm}")
    }

    @Test
    fun a_정지_30프레임_요청_0() {
        val e = Env()
        e.frame(30)
        assertEquals(0, e.frames.frameRequests)
        val l = e.lc(GlassSource())
        e.frame(5)
        assertEquals(SnapshotLifecycle.State.Ready, l.state)
        val requests = e.frames.frameRequests
        e.frame(30)
        assertEquals(requests, e.frames.frameRequests)
        assertEquals(0, e.frames.waiting)
        assertEquals(1, e.snapshotter.jobs.size)
    }

    @Test
    fun b_에포크_Preparing_Ready_이전_결과_교체_전_유지() {
        val e = Env()
        e.snapshotter.auto = false
        val v = rest(GlassSource())
        val l = e.lc(GlassSource(), listOf(v))
        assertEquals(SnapshotLifecycle.State.Stale, l.state)
        e.frame()
        assertEquals(SnapshotLifecycle.State.Preparing, l.state)
        assertNull(l.current(v))
        e.snapshotter.complete()
        assertEquals(SnapshotLifecycle.State.Ready, l.state)
        val first = assertNotNull(l.current(v))
        l.onEpoch(1)
        e.frame(6)
        assertEquals(2, e.snapshotter.jobs.size)
        assertEquals(SnapshotLifecycle.State.Preparing, l.state)
        assertSame(first, l.current(v))
        e.snapshotter.complete()
        assertNotSame(first, l.current(v))
    }

    @Test
    fun c_홀더_1_이상이면_에포크_변경은_안정된_뒤_1회만_제출() {
        val e = Env()
        val l = e.lc(GlassSource())
        e.frame(6)
        val token = GlassWindowHold(e.window).press()
        l.onEpoch(5, 3)
        e.frame(5)
        assertEquals(1, e.snapshotter.jobs.size)
        assertEquals(SnapshotLifecycle.State.Frozen, l.state)
        e.frame(10)
        assertEquals(2, e.snapshotter.jobs.size)
        e.frame(10)
        assertEquals(2, e.snapshotter.jobs.size)
        token.release()
        e.frame(6)
        assertEquals(2, e.snapshotter.jobs.size)
    }

    @Test
    fun c2_홀드_중_프레임마다_소스_에포크가_올라도_갱신_간격당_1건으로_제한() {
        val e = Env()
        val src = GlassSource()
        val l = e.lc(src)
        e.frame(6)
        val jobs = e.snapshotter.jobs.size
        val token = GlassWindowHold(e.window).press()
        repeat(30) {
            src.bumpEpoch()
            l.onEpoch(src.epoch)
            e.frame()
        }
        val during = e.snapshotter.jobs.size - jobs
        assertTrue(during in 1..4, "$during")
        token.release()
        e.frame(6)
        assertTrue(e.snapshotter.jobs.size - jobs - during <= 1)
    }

    @Test
    fun d_누름_시작에_Stale_이어도_Ready_키는_제출_0_콜드_키만_예외() {
        val e = Env()
        val warm = e.lc(GlassSource())
        e.frame(6)
        warm.onEpoch(1)
        val before = e.snapshotter.jobs.size
        val token = GlassWindowHold(e.window).press()
        e.frame(5)
        assertEquals(before, e.snapshotter.jobs.size)
        val cold = e.lc(GlassSource())
        e.frame(1)
        assertEquals(before + 1, e.snapshotter.jobs.size)
        assertNotNull(cold.current(cold.variantAt(0)))
        token.release()
    }

    @Test
    fun e_최소_간격_66ms_와_trailing_1회() {
        val e = Env()
        val l = e.lc(GlassSource())
        e.frame(6)
        for (i in 1..60) {
            l.onEpoch(i)
            e.frame()
        }
        val gaps = e.snapshotter.submitTimes.zipWithNext { a, b -> b - a }
        assertTrue(gaps.all { it >= 66_000_000L })
        val during = e.snapshotter.jobs.size
        assertTrue(during in 10..20)
        e.frame(10)
        assertEquals(during + 1, e.snapshotter.jobs.size)
        assertEquals(SnapshotLifecycle.State.Ready, l.state)
        e.frame(10)
        assertEquals(during + 1, e.snapshotter.jobs.size)
    }

    @Test
    fun f_같은_프레임_N회_onEpoch_는_1회() {
        val e = Env()
        val l = e.lc(GlassSource())
        e.frame(6)
        val before = e.snapshotter.jobs.size
        for (i in 1..10) l.onEpoch(i)
        e.frame(10)
        assertEquals(before + 1, e.snapshotter.jobs.size)
    }

    @Test
    fun g_준비_중_release_뒤_결과_도착은_폐기_예외_0() {
        val e = Env()
        e.snapshotter.auto = false
        val src = GlassSource()
        val v = rest(src)
        val l = e.lc(src, listOf(v))
        e.frame()
        assertEquals(1, e.snapshotter.openCount)
        l.release()
        e.snapshotter.complete()
        assertNull(l.current(v))
        assertEquals(1, e.counters.discarded)
        e.frame(10)
        assertEquals(0, e.frames.waiting)
        assertEquals(1, e.snapshotter.jobs.size)
    }

    @Test
    fun h_재시도_상한_5회_실제_실패만_계수_다음_변경에_재개() {
        val e = Env()
        e.snapshotter.fails = { true }
        val l = e.lc(GlassSource())
        e.frame(60)
        assertEquals(5, e.snapshotter.jobs.size)
        assertEquals(1, e.counters.giveUps)
        assertEquals(0, e.frames.waiting)
        val gaps = e.snapshotter.submitTimes.zipWithNext { a, b -> b - a }
        assertTrue(gaps.all { it >= 2 * FRAME_NANOS })
        assertEquals(SnapshotLifecycle.State.Stale, l.state)
        e.snapshotter.fails = { false }
        l.onEpoch(1)
        e.frame(3)
        assertEquals(SnapshotLifecycle.State.Ready, l.state)
    }

    @Test
    fun i_스냅샷_배율() {
        assertEquals(1f, snapshotScale(0f))
        assertEquals(1f, snapshotScale(3.99f))
        assertEquals(0.5f, snapshotScale(7.4f))
        assertEquals(0.25f, snapshotScale(14f))
        assertEquals(0.25f, snapshotScale(80f))
    }

    @Test
    fun j_놓은_뒤_Stale_글래스는_프레임당_제출_1건() {
        val e = Env()
        val lcs = List(6) { e.lc(GlassSource(), both(GlassSource())) }
        e.frame(30)
        val before = e.snapshotter.jobs.size
        val token = GlassWindowHold(e.window).press()
        lcs.forEach { it.onEpoch(1) }
        e.frame(5)
        assertEquals(before, e.snapshotter.jobs.size)
        token.release()
        e.frame(30)
        val added = e.snapshotter.submitTimes.drop(before)
        assertEquals(12, added.size)
        assertEquals(added.size, added.toSet().size)
    }

    @Test
    fun k_release_는_멤버_소스와_export_에포크_plus_1_재스냅샷_정확히_1회() {
        val e = Env()
        val page = GlassSource()
        val export = GlassSource()
        val l = e.lc(page)
        e.frame(6)
        val hold = GlassWindowHold(e.window)
        hold.register(Member(4), page, export)
        val token = hold.press()
        e.frame(2)
        val before = e.snapshotter.jobs.size
        token.release()
        assertEquals(1, page.epoch)
        assertEquals(1, export.epoch)
        l.onEpoch(page.epoch, export.epoch)
        e.frame(10)
        assertEquals(before + 1, e.snapshotter.jobs.size)
    }

    @Test
    fun l_submit_동안만_멤버_숨김_await_시작_전_복원() {
        val e = Env()
        val src = GlassSource()
        val member = Member(4)
        src.register(member)
        val atSubmit = ArrayList<List<Float>>()
        val atAwait = ArrayList<List<Float>>()
        e.snapshotter.onSubmit = { atSubmit += member.hiddenLayers.map { it.alpha } }
        e.snapshotter.onAwait = { atAwait += member.hiddenLayers.map { it.alpha } }
        e.lc(src, hide = src)
        e.frame(2)
        assertEquals(listOf(List(4) { 0f }), atSubmit)
        assertEquals(listOf(List(4) { 1f }), atAwait)
    }

    @Test
    fun l_예외_제출에도_멤버_복원() {
        val e = Env()
        val src = GlassSource()
        val member = Member(5)
        src.register(member)
        e.snapshotter.fails = { true }
        e.lc(src, hide = src)
        e.frame(2)
        assertTrue(member.hiddenLayers.all { it.alpha == 1f })
    }

    @Test
    fun m_Press_export_는_pi_1_로_1회_홀드_중_재기록_0() {
        val e = Env()
        val calls = ArrayList<Float>()
        val src = GlassSource()
        val l = e.lc(src, both(src), press = { calls += it })
        l.setWanted(displayed = true, pressing = true)
        e.frame(8)
        assertEquals(listOf(1f), calls)
        val token = GlassWindowHold(e.window).press()
        for (i in 1..10) {
            l.onEpoch(0, i)
            e.frame()
        }
        assertEquals(listOf(1f), calls)
        token.release()
        e.frame(10)
        assertEquals(listOf(1f, 1f), calls)
        l.onEpoch(1, 10)
        e.frame(10)
        assertEquals(listOf(1f, 1f), calls)
    }

    @Test
    fun n_홀드_수명() {
        val e = Env()
        val hold = GlassWindowHold(e.window)
        val t1 = hold.press()
        assertEquals(1, e.window.holders)
        t1.release()
        t1.release()
        assertEquals(0, e.window.holders)

        val a = hold.press()
        val b = hold.press()
        assertEquals(1, e.window.holders)
        a.release()
        assertEquals(1, e.window.holders)
        b.release()
        assertEquals(0, e.window.holders)

        val other = GlassWindowHold(e.window)
        val x = hold.press()
        val y = other.press()
        assertEquals(2, e.window.holders)
        x.release()
        y.release()
        assertEquals(0, e.window.holders)
    }

    @Test
    fun n_정착_중_재누름_뒤_옛_정착_finally_는_holders_1_유지() {
        val e = Env()
        val hold = GlassWindowHold(e.window)
        val old = hold.press()
        val settle = e.scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                awaitCancellation()
            } finally {
                old.release()
            }
        }
        val fresh = hold.press()
        runBlocking { settle.cancelAndJoin() }
        assertEquals(1, e.window.holders)
        fresh.release()
        assertEquals(0, e.window.holders)
    }

    @Test
    fun n_코루틴_취소_정착_finally_로_holders_0() {
        val e = Env()
        val token = GlassWindowHold(e.window).press()
        val job = e.scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                awaitCancellation()
            } finally {
                token.release()
            }
        }
        assertEquals(1, e.window.holders)
        runBlocking { job.cancelAndJoin() }
        assertEquals(0, e.window.holders)
    }

    @Test
    fun o_노드_등록_해제_마지막_노드_detach_에서만_자동_release() {
        val e = Env()
        val page = GlassSource()
        val hold = GlassWindowHold(e.window)
        val a = Member(4)
        val b = Member(4)
        hold.register(a, page, null)
        hold.register(b, page, null)
        hold.press()
        hold.unregister(a)
        assertEquals(1, e.window.holders)
        val a2 = Member(4)
        hold.register(a2, page, null)
        hold.unregister(b)
        assertEquals(1, e.window.holders)
        hold.unregister(a2)
        assertEquals(0, e.window.holders)
        assertEquals(1, page.epoch)
    }

    @Test
    fun p_멤버_50개_같은_키_합집합_1장_공유() {
        val e = Env()
        val src = GlassSource()
        val lcs = List(50) { i -> e.lc(src, rect = IntRect((i % 10) * 20, (i / 10) * 20, (i % 10) * 20 + 20, (i / 10) * 20 + 20)) }
        e.frame(10)
        assertEquals(1, e.snapshotter.jobs.size)
        val v = lcs[0].variantAt(0)
        val shared = assertNotNull(lcs[0].current(v))
        assertTrue(lcs.all { it.current(it.variantAt(0)) === shared })
        lcs.forEach { it.onEpoch(1) }
        e.frame(10)
        assertEquals(2, e.snapshotter.jobs.size)
        assertEquals(0, e.frames.waiting)
    }

    @Test
    fun p_멤버_50개_소스_각각_프레임당_제출_1건() {
        val e = Env()
        List(50) { e.lc(GlassSource()) }
        e.frame(80)
        assertEquals(50, e.snapshotter.jobs.size)
        assertEquals(50, e.snapshotter.submitTimes.toSet().size)
        assertEquals(0, e.frames.waiting)
    }

    @Test
    fun p_같은_소스_숨김_숨김없음_2종_x_변형_2_제출_4건() {
        val e = Env()
        val src = GlassSource()
        repeat(25) { e.lc(src, both(src), hide = src) }
        repeat(25) { e.lc(src, both(src)) }
        e.frame(20)
        assertEquals(4, e.snapshotter.jobs.size)
        assertEquals(2, e.snapshotter.jobs.count { it.hideSource != null })
    }

    @Test
    fun q_ImageReader_재사용_캐시_같은_크기_1회_키_변경만_재생성() {
        var created = 0
        var disposed = 0
        val cache = SizeKeyedCache<Any>(2, { _, _ -> created++; Any() }, { disposed++ })
        val first = cache.get(100, 50)
        repeat(5) { assertSame(first, cache.get(100, 50)) }
        assertEquals(1, created)
        cache.get(120, 50)
        assertEquals(2, created)
        assertSame(first, cache.get(100, 50))
        cache.get(10, 10)
        assertEquals(3, created)
        assertEquals(1, disposed)
    }

    @Test
    fun r_콜드_키_우선() {
        val e = Env()
        val warm = List(3) { e.lc(GlassSource()) }
        e.frame(30)
        warm.forEach { it.onEpoch(1) }
        val before = e.snapshotter.jobs.size
        val cold = e.lc(GlassSource())
        e.frame(6)
        assertSame(cold.variantAt(0).key, e.snapshotter.jobs[before].variant.key)
        assertEquals(before + 4, e.snapshotter.jobs.size)
    }

    @Test
    fun r_홀드_중_콜드_키만_프레임당_1건() {
        val e = Env()
        val warm = List(2) { e.lc(GlassSource()) }
        e.frame(30)
        val token = GlassWindowHold(e.window).press()
        warm.forEach { it.onEpoch(1) }
        val before = e.snapshotter.jobs.size
        val coldBefore = e.counters.coldSubmits
        repeat(3) { e.lc(GlassSource()) }
        e.frame(2)
        assertEquals(before + 2, e.snapshotter.jobs.size)
        e.frame(2)
        assertEquals(before + 3, e.snapshotter.jobs.size)
        assertEquals(coldBefore + 3, e.counters.coldSubmits)
        token.release()
        e.frame(10)
        assertEquals(before + 5, e.snapshotter.jobs.size)
    }

    @Test
    fun r_재시도는_실제_실패만_계수_큐_대기는_안_셈() {
        val e = Env()
        val sources = List(12) { GlassSource() }
        val target = sources.last()
        var targetFails = 3
        e.snapshotter.fails = { job ->
            val hit = job.sources.layers.single().source === target
            if (hit && targetFails > 0) {
                targetFails--
                true
            } else {
                false
            }
        }
        val lcs = sources.map { e.lc(it) }
        e.frame(60)
        assertEquals(0, e.counters.giveUps)
        assertEquals(3, e.counters.failures)
        assertTrue(lcs.all { it.state == SnapshotLifecycle.State.Ready })
    }

    @Test
    fun r_변형_하나만_Ready_이면_그_변형만_그림() {
        val e = Env()
        e.snapshotter.auto = false
        val src = GlassSource()
        val l = e.lc(src, both(src))
        l.setWanted(displayed = true, pressing = true)
        e.frame(3)
        assertEquals(Blend.None, l.blend(0.5f))
        e.snapshotter.complete { it.variant.pi == 1f }
        assertEquals(Blend.Press, l.blend(0.5f))
        assertEquals(Blend.None, l.blend(0f))
        assertEquals(Blend.Press, l.blend(1f))
        e.snapshotter.complete { it.variant.pi == 0f }
        assertEquals(Blend.Both, l.blend(0.5f))
        assertEquals(Blend.Rest, l.blend(0f))
    }

    @Test
    fun r_큐_지연은_키수_x_16_7ms_더하기_66ms_이내() {
        val e = Env()
        val keys = 10
        val lcs = List(keys) { e.lc(GlassSource()) }
        e.frame(keys + 2)
        val start = e.frames.nowNanos
        val before = e.snapshotter.jobs.size
        lcs.forEach { it.onEpoch(1) }
        e.frame(keys + 10)
        assertEquals(before + keys, e.snapshotter.jobs.size)
        val latency = e.snapshotter.submitTimes.last() - start
        assertTrue(latency <= keys * FRAME_NANOS + 66_000_000L, "latency=$latency")
        assertEquals(keys, e.snapshotter.submitTimes.drop(before).toSet().size)
    }

    @Test
    fun s_합집합_상한_초과_시_위치순_분할() {
        val near = List(6) { IntRect(it * 10, 0, it * 10 + 10, 10) }
        assertEquals(1, splitByUnion(near) { it }.size)
        val far = listOf(IntRect(0, 0, 10, 10), IntRect(1000, 1000, 1010, 1010), IntRect(5, 5, 15, 15))
        val groups = splitByUnion(far) { it }
        assertEquals(2, groups.size)
        assertEquals(3, groups.sumOf { it.size })
        val area = groups.sumOf { g ->
            val l = g.minOf { it.left }; val t = g.minOf { it.top }
            val r = g.maxOf { it.right }; val b = g.maxOf { it.bottom }
            (r - l).toLong() * (b - t)
        }
        assertTrue(area <= 2L * far.sumOf { it.width.toLong() * it.height })
    }

    @Test
    fun s_분할된_멤버는_각자_작은_스냅샷() {
        val e = Env()
        val src = GlassSource()
        val a = e.lc(src, rect = IntRect(0, 0, 10, 10))
        val b = e.lc(src, rect = IntRect(1000, 1000, 1010, 1010))
        e.frame(6)
        assertEquals(2, e.snapshotter.jobs.size)
        assertTrue(e.snapshotter.jobs.all { it.window.width <= 10 })
        assertNotSame(a.current(a.variantAt(0)), b.current(b.variantAt(0)))
    }

    @Test
    fun 숨김_구간_밖_예외_전파_없음_실패는_계수() {
        val e = Env()
        e.snapshotter.fails = { true }
        e.lc(GlassSource())
        e.frame(3)
        assertTrue(e.counters.failures >= 1)
    }

    @Test
    fun 윈도우_크기_0은_제출_안_함() {
        val e = Env()
        e.lc(GlassSource(), rect = IntRect.Zero)
        e.frame(5)
        assertEquals(0, e.snapshotter.jobs.size)
        assertEquals(0, e.frames.waiting)
    }

    @Test
    fun w_Press_변형이_쓰이기_시작할_때_소스가_바뀌지_않았다면_이전과_똑같이_옛_사본을_그대로_쓴다() {
        val e = Env()
        val src = GlassSource()
        val l = e.lc(src, both(src))
        e.frame(60)
        val before = e.snapshotter.jobs.size
        l.setWanted(displayed = true, pressing = true)
        GlassWindowHold(e.window).press()
        assertNotNull(l.current(l.variantAt(1)))
        e.frame(6)
        assertEquals(before, e.snapshotter.jobs.size)
    }

    @Test
    fun w_Press_변형이_쓰이기_시작할_때_소스가_이미_바뀌어_낡았다면_도착_전에는_옛_사본을_내지_않는다() {
        val e = Env()
        val src = GlassSource()
        val l = e.lc(src, both(src))
        e.frame(60)
        l.onEpoch(1)
        e.frame(1)
        val before = e.snapshotter.jobs.size
        l.setWanted(displayed = true, pressing = true)
        GlassWindowHold(e.window).press()
        assertNull(l.current(l.variantAt(1)))
        e.frame(8)
        assertTrue(e.snapshotter.jobs.drop(before).any { it.variant.pi == 1f })
        assertNotNull(l.current(l.variantAt(1)))
    }

    @Test
    fun w_소스가_눌림_내내_계속_바뀌어도_눌림_뒤_제출된_첫_구움이_도착하면_렌즈가_나온다() {
        val e = Env()
        val src = GlassSource()
        val l = e.lc(src, both(src))
        e.frame(60)
        l.onEpoch(1)
        e.frame(1)
        l.setWanted(displayed = true, pressing = true)
        GlassWindowHold(e.window).press()
        assertNull(l.current(l.variantAt(1)))
        e.snapshotter.auto = false
        val before = e.snapshotter.jobs.size
        var epoch = 2
        while (e.snapshotter.jobs.size == before && epoch < 40) {
            l.onEpoch(epoch++)
            e.frame(1)
        }
        assertTrue(e.snapshotter.jobs.size > before, "눌림 뒤 제출 없음")
        l.onEpoch(epoch)
        e.snapshotter.complete()
        assertNotNull(l.current(l.variantAt(1)))
    }

    @Test
    fun w_눌림_시작에_낡은_공유_Rest_풀은_눌린_멤버만_가리고_다른_멤버는_그대로_쓴다() {
        val e = Env()
        val src = GlassSource()
        val pressing = e.lc(src, both(src))
        val other = e.lc(src, listOf(rest(src)))
        e.frame(60)
        e.snapshotter.auto = false
        pressing.onEpoch(1)
        other.onEpoch(1)
        e.frame(1)
        pressing.setWanted(displayed = true, pressing = true)
        GlassWindowHold(e.window).press()
        assertNull(pressing.current(pressing.variantAt(0)))
        assertNotNull(other.current(other.variantAt(0)))
    }

    @Test
    fun w_재시도를_소진한_풀은_눌림이_시작돼도_옛_사본을_가리지_않는다() {
        val e = Env()
        val src = GlassSource()
        val l = e.lc(src, both(src))
        e.frame(60)
        e.snapshotter.fails = { true }
        l.onEpoch(1)
        e.frame(60)
        assertTrue(e.counters.giveUps > 0)
        l.setWanted(displayed = true, pressing = true)
        GlassWindowHold(e.window).press()
        assertNotNull(l.current(l.variantAt(1)))
    }
}
