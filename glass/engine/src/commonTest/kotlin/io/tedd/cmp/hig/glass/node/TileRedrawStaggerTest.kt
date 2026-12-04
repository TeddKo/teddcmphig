package io.tedd.cmp.hig.glass.node

import kotlin.test.Test
import kotlin.test.assertEquals

class TileRedrawStaggerTest {
    private var now = 1_000L
    private val stagger = TileRedrawStagger(perFrame = 3, frameMs = 16L, quietMs = 100L, nowMs = { now })

    @Test fun firstBatchRedrawsOnNextFrame() {
        repeat(3) { assertEquals(16L, stagger.nextDelay()) }
    }

    @Test fun overflowSpillsToLaterFrames() {
        repeat(3) { stagger.nextDelay() }
        repeat(3) { assertEquals(32L, stagger.nextDelay()) }
        assertEquals(48L, stagger.nextDelay())
    }

    @Test fun quietGapStartsNewBatch() {
        repeat(5) { stagger.nextDelay() }
        now += 150
        assertEquals(16L, stagger.nextDelay())
    }

    @Test fun continuousRequestsKeepSpilling() {
        repeat(3) { stagger.nextDelay() }
        now += 50
        assertEquals(32L, stagger.nextDelay())
    }
}
