package io.tedd.cmp.hig.glass.snapshot

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WindowDrawGateTest {
    private class Env(intervalMs: Long = 150L) {
        var now = 1_000_000L
        var fires = 0
        val timers = ArrayList<Pair<Long, () -> Unit>>()
        val gate = WindowDrawGate({ now }, { delay, block -> timers += delay to block }, intervalMs) { fires++ }

        fun draw(advance: Long = 16) {
            now += advance
            gate.onWindowDraw()
        }

        fun runTimers() {
            val due = ArrayList(timers)
            timers.clear()
            for ((delay, block) in due) {
                now += delay
                block()
            }
        }
    }

    @Test
    fun 정착_뒤_첫_그리기는_곧바로_부르지_않고_간격_뒤_한_번_예약한다() {
        val e = Env()
        e.gate.settle()
        e.draw()
        assertEquals(0, e.fires)
        e.runTimers()
        assertEquals(1, e.fires)
    }

    @Test
    fun 정착_뒤_그리기가_없어도_간격_뒤_한_번_낡음_처리한다() {
        val e = Env()
        e.gate.settle()
        e.runTimers()
        assertEquals(1, e.fires)
    }

    @Test
    fun 정착_뒤_간격이_지난_그리기는_평소처럼_부른다() {
        val e = Env()
        e.gate.settle()
        e.now += 200
        e.draw()
        assertEquals(1, e.fires)
    }

    @Test
    fun 첫_그리기는_곧바로_낡음_처리한다() {
        val e = Env()
        e.draw()
        assertEquals(1, e.fires)
    }

    @Test
    fun 간격_안의_그리기는_다시_부르지_않고_간격이_지나면_부른다() {
        val e = Env()
        repeat(10) { e.draw() }
        assertEquals(1, e.fires)
        e.draw()
        assertEquals(2, e.fires)
    }

    @Test
    fun 연속_그리기_동안_호출_빈도는_간격으로_제한된다() {
        val e = Env()
        repeat(60) { e.draw() }
        assertTrue(e.fires in 5..8, "${e.fires}")
    }

    @Test
    fun 같은_그리기에_글래스_수만큼_통지가_와도_한_번으로_센다() {
        val e = Env()
        e.draw()
        e.now += 200
        repeat(8) { e.gate.onWindowDraw() }
        assertEquals(2, e.fires)
    }

    @Test
    fun 그리기가_멈추면_예약된_마지막_한_번이_간격_뒤에_불린다() {
        val e = Env()
        e.draw()
        e.draw()
        assertEquals(1, e.fires)
        assertEquals(1, e.timers.size)
        e.runTimers()
        assertEquals(2, e.fires)
        assertTrue(e.timers.isEmpty())
    }

    @Test
    fun 예약은_한_번에_하나만_걸린다() {
        val e = Env()
        e.draw()
        repeat(5) { e.draw() }
        assertEquals(1, e.timers.size)
    }

    @Test
    fun 자기_사건이_일으킨_그리기는_한_번_무시하고_순환하지_않는다() {
        val e = Env()
        e.draw()
        e.now += 200
        e.gate.noteOwnEvent()
        e.draw()
        assertEquals(1, e.fires)
        assertTrue(e.timers.isEmpty())
        e.draw(200)
        assertEquals(2, e.fires)
    }

    @Test
    fun 자기_사건이_여러_번이어도_한_그리기가_모두_설명한다() {
        val e = Env()
        e.gate.noteOwnEvent()
        e.gate.noteOwnEvent()
        e.gate.noteOwnEvent()
        e.draw()
        assertEquals(0, e.fires)
        e.draw()
        assertEquals(1, e.fires)
    }

    @Test
    fun 예약_뒤_간격을_넘긴_그리기가_직접_발화하면_예약은_무효라_이중_발화하지_않는다() {
        val e = Env()
        e.draw()
        e.draw()
        assertEquals(1, e.timers.size)
        e.draw(300)
        assertEquals(2, e.fires)
        e.runTimers()
        assertEquals(2, e.fires)
    }

    @Test
    fun 마지막_예약이_불린_뒤에는_새_그리기가_없는_한_더_발화하지_않는다() {
        val e = Env()
        e.draw()
        e.draw()
        e.runTimers()
        val fires = e.fires
        repeat(5) {
            e.now += 1_000
            e.runTimers()
        }
        assertEquals(fires, e.fires)
        assertTrue(e.timers.isEmpty())
    }
}
