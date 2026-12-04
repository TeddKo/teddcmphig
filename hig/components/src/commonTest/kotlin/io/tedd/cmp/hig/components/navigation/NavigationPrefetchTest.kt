package io.tedd.cmp.hig.components.navigation

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NavigationPrefetchTest {
    private fun state(): HigNavigationState<String> =
        HigNavigationState(CoroutineScope(Dispatchers.Unconfined), listOf("home")).also { it.motion.reduceMotion = true }

    @Test fun prefetch_exposesIdWithoutChangingStack() {
        val s = state()
        s.prefetch("detail")
        assertNotNull(s.prefetchId)
        assertEquals(1, s.size)
        assertEquals("home", s.top)
        assertEquals("detail", s.keyOf(checkNotNull(s.prefetchId)))
    }

    @Test fun prefetch_sameKeyKeepsId() {
        val s = state()
        s.prefetch("detail")
        val first = s.prefetchId
        s.prefetch("detail")
        assertEquals(first, s.prefetchId)
    }

    @Test fun push_promotesPrefetchedPageWithSameId() {
        val s = state()
        s.prefetch("detail")
        val id = s.prefetchId
        s.push("detail")
        assertNull(s.prefetchId)
        assertEquals(id, s.topId)
        assertEquals("detail", s.top)
    }

    @Test fun push_otherKeyDropsPrefetchAndReportsRemoval() {
        val s = state()
        val removed = ArrayList<Int>()
        s.onRemoved = { removed += it }
        s.prefetch("detail")
        val id = checkNotNull(s.prefetchId)
        s.push("other")
        assertNull(s.prefetchId)
        assertEquals("other", s.top)
        assertTrue(id in removed)
    }

    @Test fun cancelPrefetch_dropsAndReportsRemoval() {
        val s = state()
        val removed = ArrayList<Int>()
        s.onRemoved = { removed += it }
        s.prefetch("detail")
        val id = checkNotNull(s.prefetchId)
        s.cancelPrefetch()
        assertNull(s.prefetchId)
        assertEquals(listOf(id), removed)
    }

    @Test fun cancelPrefetch_withoutPrefetchIsNoop() {
        val s = state()
        val removed = ArrayList<Int>()
        s.onRemoved = { removed += it }
        s.cancelPrefetch()
        assertTrue(removed.isEmpty())
    }
}
