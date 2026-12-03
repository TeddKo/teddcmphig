package io.tedd.cmp.hig.glass.gl

import io.tedd.cmp.hig.glass.source.GlassSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GlRecordTest {
    @Test
    fun 처음_에포크는_기록한다() {
        assertTrue(needsRecord(Int.MIN_VALUE, 0, catchUp = false))
    }

    @Test
    fun 에포크가_같고_따라잡기가_없으면_기록하지_않는다() {
        assertFalse(needsRecord(3, 3, catchUp = false))
    }

    @Test
    fun 에포크가_같아도_따라잡기_표시가_있으면_기록한다() {
        assertTrue(needsRecord(3, 3, catchUp = true))
    }

    @Test
    fun 같은_소스를_공유하는_두_글래스는_에포크당_기록을_한_번만_한다() {
        val handle = GlSourceHandle(GlassSource())
        fun draw(epoch: Int) {
            if (needsRecord(handle.recordedEpoch, epoch, handle.catchUp)) {
                handle.records++
                handle.recordedEpoch = epoch
                handle.catchUp = false
            }
        }
        draw(1)
        draw(1)
        assertEquals(1, handle.records)
        draw(2)
        draw(2)
        assertEquals(2, handle.records)
    }

    @Test
    fun 낮은_빈도_낡음_표시는_공유_핸들의_두_글래스_중_먼저_그리는_쪽이_한_번만_기록한다() {
        val handle = GlSourceHandle(GlassSource())
        handle.recordedEpoch = 5
        handle.catchUp = true
        var records = 0
        repeat(2) {
            if (needsRecord(handle.recordedEpoch, 5, handle.catchUp)) {
                records++
                handle.catchUp = false
            }
        }
        assertEquals(1, records)
    }
}
