package io.tedd.cmp.hig.components.navigation

import androidx.compose.runtime.MonotonicFrameClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NavigationStackLogicTest {
    private fun state(vararg keys: String) =
        HigNavigationState(CoroutineScope(Dispatchers.Unconfined), keys.toList()).also { it.motion.reduceMotion = true }

    @Test fun pushAddsTopAndSettlesAtRest() {
        val s = state("home")
        assertFalse(s.canPop)
        assertNull(s.underId)
        s.push("page")
        assertEquals("page", s.top)
        assertTrue(s.canPop)
        assertEquals(0f, s.motion.progress)
        assertEquals(s.ids[0], s.underId)
    }

    @Test fun popRemovesTopAndNotifiesRemovedId() {
        val s = state("home", "page")
        val removed = mutableListOf<Int>()
        s.onRemoved = { removed += it }
        val topId = s.topId
        s.pop()
        assertEquals("home", s.top)
        assertEquals(listOf(topId), removed)
        assertEquals(0f, s.motion.progress)
    }

    @Test fun popAtRootIsNoop() {
        val s = state("home")
        s.pop()
        assertEquals("home", s.top)
    }

    @Test fun dragFollowsFingerThenCommitPops() {
        val s = state("home", "page")
        s.motion.dragTo(0.4f)
        assertEquals(0.4f, s.motion.progress)
        s.motion.dragEnd(true, s::commitPop)
        assertEquals("home", s.top)
        assertEquals(0f, s.motion.progress)
    }

    @Test fun dragCancelKeepsStack() {
        val s = state("home", "page")
        s.motion.dragTo(0.3f)
        s.motion.dragEnd(false, s::commitPop)
        assertEquals("page", s.top)
        assertEquals(0f, s.motion.progress)
    }

    /** 프레임이 오지 않아 정착 애니메이션이 끝나지 않는 시계. */
    private fun stuckState(vararg keys: String) = HigNavigationState(
        CoroutineScope(Dispatchers.Unconfined + object : MonotonicFrameClock {
            override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R = awaitCancellation()
        }),
        keys.toList(),
    )

    @Test fun pushDuringPopAnimationCommitsPendingPopFirst() {
        val s = stuckState("home", "f1")
        s.pop()
        s.push("f2")
        assertEquals(listOf("home", "f2"), s.ids.map(s::keyOf))
    }

    @Test fun dragDuringPopAnimationCommitsPendingPopFirst() {
        val s = stuckState("home", "f1")
        s.pop()
        s.motion.dragTo(0.5f)
        s.motion.dragEnd(false, s::commitPop)
        s.push("f2")
        assertEquals(listOf("home", "f2"), s.ids.map(s::keyOf))
    }

    @Test fun reusedKeysGetDistinctIds() {
        val s = state("home")
        s.push("a"); s.pop(); s.push("a")
        assertEquals(2, s.ids.size)
        assertEquals(setOf(s.ids[0], s.ids[1]).size, 2)
        assertTrue(s.topId > 1)
    }
}
