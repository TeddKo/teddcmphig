package io.tedd.cmp.hig.glass.gl

import io.tedd.cmp.hig.glass.body.CornerMaskSlots
import io.tedd.cmp.hig.glass.body.EffectChainPlan
import io.tedd.cmp.hig.glass.body.LensUniforms
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GlReviewFixTest {
    private fun kick(): GlKick = GlKick(0, EffectChainPlan(emptyList(), null, 0f, LensUniforms(), CornerMaskSlots()), FloatArray(0), 0)

    @Test
    fun 그릴_출력은_기록과_이번_프레임_그리기가_있고_실패와_대체_요청이_없을_때만_있다() {
        assertFalse(outputDrawable(recorded = false, drew = false, failed = false, fallbackRequested = false))
        assertFalse(outputDrawable(recorded = false, drew = true, failed = false, fallbackRequested = false))
        assertTrue(outputDrawable(recorded = true, drew = true, failed = false, fallbackRequested = false))
        assertFalse(outputDrawable(recorded = true, drew = false, failed = false, fallbackRequested = false))
        assertFalse(outputDrawable(recorded = true, drew = true, failed = true, fallbackRequested = false))
        assertFalse(outputDrawable(recorded = true, drew = true, failed = false, fallbackRequested = true))
    }

    @Test
    fun 선제_렌더_대기는_진행_중일_때만_정지_의심이나_안전장치로_포기한다() {
        val pending = kick()
        assertTrue(drainSkips(pending, suspected = true, tripped = false))
        assertTrue(drainSkips(pending, suspected = false, tripped = true))
        assertFalse(drainSkips(pending, suspected = false, tripped = false))
        val finished = kick().also { it.done.countDown() }
        assertFalse(drainSkips(finished, suspected = true, tripped = true))
    }

    @Test
    fun 해제_대기가_시간_초과면_정지_의심을_올려_뒤따르는_해제가_기다리지_않는다() {
        GlKickRegistry.suspectUntil = 0L
        assertTrue(awaitOrSuspect(null))
        assertTrue(awaitOrSuspect(kick().also { it.done.countDown() }))
        assertEquals(0L, GlKickRegistry.suspectUntil)
        assertFalse(awaitOrSuspect(kick(), timeoutMs = 1L, nowMs = { 1000L }))
        assertEquals(1000L + GlTimeoutMs, GlKickRegistry.suspectUntil)
        GlKickRegistry.suspectUntil = 0L
    }

    @Test
    fun 대기_예산은_세대_안에서_누적되고_세대가_바뀌면_초기화된다() {
        val budget = FrameWaitBudget(60L)
        assertEquals(60L, budget.remaining(1))
        budget.spend(1, 25L)
        assertEquals(35L, budget.remaining(1))
        budget.spend(1, 100L)
        assertEquals(0L, budget.remaining(1))
        assertEquals(60L, budget.remaining(2))
    }

    @Test
    fun 낡음_처리_건너뜀은_남은_시간_뒤_재시도로_이어진다() {
        assertEquals(75L, staleRetryDelay(nowMs = 1050L, recordedAtMs = 1000L, minAgeMs = 125L))
        assertEquals(0L, staleRetryDelay(nowMs = 1200L, recordedAtMs = 1000L, minAgeMs = 125L))
    }

    @Test
    fun 재시도는_최근_기록도_건너뛰지_않는다() {
        assertEquals(0L, staleRetryDelay(nowMs = 1050L, recordedAtMs = 1000L, minAgeMs = 125L, isRetry = true))
    }

    @Test
    fun 재시도는_원래_호출_이후_기록된_소스를_다시_기록하지_않는다() {
        assertEquals(true, retryCatchUpTarget(recordedAtMs = 1000L, originMs = 1000L))
        assertEquals(true, retryCatchUpTarget(recordedAtMs = 900L, originMs = 1000L))
        assertEquals(false, retryCatchUpTarget(recordedAtMs = 1001L, originMs = 1000L))
    }

    @Test
    fun 첫_렌더_대기는_안전장치_정지_확정_정지_의심_중에는_하지_않는다() {
        assertTrue(firstKickAwaits(tripped = false, stalled = false, suspected = false))
        assertFalse(firstKickAwaits(tripped = true, stalled = false, suspected = false))
        assertFalse(firstKickAwaits(tripped = false, stalled = true, suspected = false))
        assertFalse(firstKickAwaits(tripped = false, stalled = false, suspected = true))
    }

    @Test
    fun 정지_의심_중에는_채택_표시가_서지_않아_출력이_없다() {
        val suspectedFinished = firstKickAwaits(tripped = false, stalled = false, suspected = true)
        val adoptable = firstKickAdoptable(suspectedFinished, present = true, failed = false)
        assertFalse(adoptable)
        assertFalse(outputDrawable(recorded = adoptable, drew = adoptable, failed = false, fallbackRequested = false))
        assertTrue(firstKickAdoptable(finished = true, present = true, failed = false))
        assertFalse(firstKickAdoptable(finished = true, present = false, failed = false))
        assertFalse(firstKickAdoptable(finished = true, present = true, failed = true))
    }
}
