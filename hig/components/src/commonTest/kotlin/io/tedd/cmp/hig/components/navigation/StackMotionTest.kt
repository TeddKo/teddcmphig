package io.tedd.cmp.hig.components.navigation

import androidx.compose.runtime.MonotonicFrameClock
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StackMotionTest {
    /** 호출자가 [tick] 으로 한 프레임씩 진행시키는 시계. */
    private class StepClock : MonotonicFrameClock {
        private val waiting = ArrayList<CancellableContinuation<Long>>()
        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R =
            onFrame(suspendCancellableCoroutine { waiting += it })

        fun tick(nanos: Long) {
            val now = waiting.toList()
            waiting.clear()
            now.forEach { it.resume(nanos) }
        }
    }

    @Test fun pushHoldsStartUntilFirstFrameIsDrawn() {
        val clock = StepClock()
        val motion = StackMotion(CoroutineScope(Dispatchers.Unconfined + clock))
        motion.push {}
        clock.tick(0L)
        clock.tick(90_000_000L)
        assertEquals(1f, motion.progress)
        clock.tick(106_666_667L)
        assertTrue(motion.progress < 1f && motion.progress > 0.5f)
    }

    @Test fun backDuringPopSettleCommitsThatPopFirst() {
        val clock = StepClock()
        val motion = StackMotion(CoroutineScope(Dispatchers.Unconfined + clock))
        var commits = 0
        motion.pop { commits++ }
        clock.tick(0L)
        clock.tick(50_000_000L)
        assertTrue(motion.progress > 0f && motion.progress < 1f)
        motion.dragTo(0f)
        assertEquals(1, commits)
        motion.dragEnd(true) { commits++ }
        clock.tick(100_000_000L)
        clock.tick(2_000_000_000L)
        assertEquals(2, commits)
        assertEquals(0f, motion.progress)
    }

    @Test fun popDuringPopSettleKeepsBothCommits() {
        val clock = StepClock()
        val motion = StackMotion(CoroutineScope(Dispatchers.Unconfined + clock))
        var commits = 0
        motion.pop { commits++ }
        clock.tick(0L)
        clock.tick(50_000_000L)
        motion.pop { commits++ }
        assertEquals(1, commits)
        clock.tick(100_000_000L)
        clock.tick(2_000_000_000L)
        assertEquals(2, commits)
    }
}
