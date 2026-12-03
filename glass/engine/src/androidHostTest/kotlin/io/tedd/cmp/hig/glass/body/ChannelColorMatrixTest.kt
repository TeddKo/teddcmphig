package io.tedd.cmp.hig.glass.body

import io.tedd.cmp.hig.glass.math.dispersionTapWeights
import kotlin.test.Test
import kotlin.test.assertEquals

class ChannelColorMatrixTest {
    @Test
    fun tapMatrices_scaleChannelsByTapWeights_constantAlphaWith255Offset() {
        val w = dispersionTapWeights()
        for (tap in 0 until 4) {
            val m = channelColorMatrix(BandChannel.entries[tap + 1])
            assertEquals(w[tap][0], m[0])
            assertEquals(w[tap][1], m[6])
            assertEquals(w[tap][2], m[12])
            assertEquals(0f, m[18])
            assertEquals(255f, m[19])
        }
    }

    @Test
    fun whole_isIdentity() {
        val m = channelColorMatrix(BandChannel.Whole)
        assertEquals(1f, m[0])
        assertEquals(1f, m[6])
        assertEquals(1f, m[12])
        assertEquals(1f, m[18])
        assertEquals(0f, m[19])
    }

    @Test
    fun channelOrder_firstTapSrc_restAdd() {
        assertEquals(false, BandChannel.Whole.add)
        assertEquals(false, BandChannel.Tap0.add)
        assertEquals(true, BandChannel.Tap1.add)
        assertEquals(true, BandChannel.Tap2.add)
        assertEquals(true, BandChannel.Tap3.add)
    }

    @Test
    fun androidOffsets_scaledBy255() {
        val normalized = FloatArray(20).also { it[4] = 0.5f; it[9] = 0.25f; it[14] = 1f; it[18] = 1f; it[19] = 0.1f }
        val out = androidColorMatrix(normalized)
        assertEquals(127.5f, out[4])
        assertEquals(63.75f, out[9])
        assertEquals(255f, out[14])
        assertEquals(25.5f, out[19])
        assertEquals(1f, out[18])
        assertEquals(0.5f, normalized[4])
    }
}
