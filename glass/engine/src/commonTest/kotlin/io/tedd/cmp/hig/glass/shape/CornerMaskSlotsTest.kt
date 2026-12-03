package io.tedd.cmp.hig.glass.shape

import androidx.compose.ui.geometry.Size
import io.tedd.cmp.hig.glass.body.CornerMaskSlots
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.testing.FakePaint
import io.tedd.cmp.hig.glass.testing.FakeRasterizer
import io.tedd.cmp.hig.glass.testing.ManualDispatcher
import io.tedd.cmp.hig.glass.testing.drainAll
import kotlinx.coroutines.CoroutineScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CornerMaskSlotsTest {
    private val main = ManualDispatcher()
    private val worker = ManualDispatcher()
    private val rasterizer = FakeRasterizer(worker)
    private val cache = CornerMaskCache(rasterizer, CoroutineScope(main), worker, ::FakePaint)
    private val slots = CornerMaskSlots()
    private val size = Size(300f, 200f)
    private val radii = CornerRadii(48f, 48f, 62f, 62f)

    @Test
    fun beforeRaster_noBitmapNoExactBits_thenExactAfterWorker() {
        cache.resolveSlots(size, radii, slots)
        assertEquals(0, slots.exactBits)
        for (i in 0 until 4) assertNull(slots.bitmap[i])
        drainAll(main, worker)
        cache.resolveSlots(size, radii, slots)
        assertEquals(15, slots.exactBits)
        for (i in 0 until 4) {
            assertNotNull(slots.bitmap[i])
            assertTrue(slots.fx[i] > 0 && slots.fy[i] > 0)
        }
    }

    @Test
    fun zeroRadius_cornerInactive() {
        cache.resolveSlots(size, CornerRadii(0f, 48f, 0f, 48f), slots)
        drainAll(main, worker)
        cache.resolveSlots(size, CornerRadii(0f, 48f, 0f, 48f), slots)
        assertNull(slots.bitmap[0])
        assertNull(slots.bitmap[2])
        assertEquals(0b1010, slots.exactBits)
    }

    @Test
    fun degenerateSize_clearsSlots() {
        cache.resolveSlots(size, radii, slots)
        drainAll(main, worker)
        cache.resolveSlots(Size(0f, 10f), radii, slots)
        assertEquals(0, slots.exactBits)
        for (i in 0 until 4) assertNull(slots.bitmap[i])
    }

    @Test
    fun steadyResolve_requestsNothingNew() {
        cache.resolveSlots(size, radii, slots)
        drainAll(main, worker)
        val calls = rasterizer.calls
        for (i in 0 until 60) cache.resolveSlots(size, radii, slots)
        assertEquals(calls, rasterizer.calls)
        assertEquals(0, worker.pending)
    }
}
