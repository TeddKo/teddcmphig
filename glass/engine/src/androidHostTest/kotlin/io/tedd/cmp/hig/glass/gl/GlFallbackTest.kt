package io.tedd.cmp.hig.glass.gl

import java.util.concurrent.CountDownLatch
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GlFallbackTest {
    @AfterTest
    fun 정리() = GlFallback.reset()

    @Test
    fun 처음에는_꺼져_있고_한번_켜지면_유지된다() {
        assertFalse(GlFallback.tripped)
        GlFallback.trip()
        assertTrue(GlFallback.tripped)
        GlFallback.trip()
        assertTrue(GlFallback.tripped)
    }

    @Test
    fun 렌더가_시간_안에_끝나면_예외_없이_돌아온다() {
        awaitGlDone(CountDownLatch(0), 50L)
    }

    @Test
    fun 렌더가_시간을_넘기면_예외를_던져_안전장치로_이어진다() {
        assertFailsWith<IllegalStateException> { awaitGlDone(CountDownLatch(1), 20L) }
    }

    @Test
    fun 렌더_시간_초과는_전용_예외로_구분된다() {
        assertFailsWith<GlTimeoutException> { awaitGlDone(CountDownLatch(1), 20L) }
    }

    @Test
    fun 안전장치가_켜지면_API_29_이상도_제출을_멈춘다() {
        assertTrue(glSubmitAllowed(tripped = false))
        assertFalse(glSubmitAllowed(tripped = true))
    }

    @Test
    fun 정지는_API_29_미만은_즉시_그_이상은_연속_두_번째에_스냅샷_전환으로_이어진다() {
        assertTrue(stallTripsFallback(legacyOutput = true, streak = 1))
        assertFalse(stallTripsFallback(legacyOutput = false, streak = 1))
        assertTrue(stallTripsFallback(legacyOutput = false, streak = StallLimit))
    }
}
