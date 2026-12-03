package io.tedd.cmp.hig.components.foundation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

class GlassHoldTest {
    private class FakeToken(private val live: MutableSet<FakeToken>) {
        init { live += this }
        fun release() { live -= this }
    }

    private val live = mutableSetOf<FakeToken>()
    private val box = TokenBox<FakeToken>()

    private fun press() = FakeToken(live).also { box.put(it)?.release() }

    @Test
    fun settleReleasesOnlyItsOwnTokenWhenRepressedDuringSettle() {
        val first = press()
        val settling = box.take()
        assertSame(first, settling)
        val second = press()
        settling?.release()
        assertEquals(setOf(second), live)
        assertSame(second, box.take())
        second.release()
        assertEquals(0, live.size)
    }

    @Test
    fun pressWithUnreleasedTokenReleasesThePreviousAfterTakingTheNew() {
        val first = press()
        val second = press()
        assertEquals(setOf(second), live)
        assertSame(second, box.take())
        assertEquals(false, first in live)
    }

    @Test
    fun releaseIsIdempotentAndTakeEmptiesTheBox() {
        val token = press()
        val taken = box.take()
        assertNull(box.take())
        taken?.release()
        taken?.release()
        assertEquals(0, live.size)
        assertSame(token, taken)
    }

    @Test
    fun disposeTakesWhatIsLeft() {
        press()
        box.take()?.release()
        assertEquals(0, live.size)
    }
}
