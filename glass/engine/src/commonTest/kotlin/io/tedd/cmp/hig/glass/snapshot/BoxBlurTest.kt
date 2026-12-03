package io.tedd.cmp.hig.glass.snapshot

import io.tedd.cmp.hig.glass.model.Adjust
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertTrue

class BoxBlurTest {
    private fun argb(a: Int, r: Int, g: Int, b: Int) = (a shl 24) or (r shl 16) or (g shl 8) or b

    @Test
    fun flatImage_isInvariant() {
        val w = 20
        val h = 12
        val src = IntArray(w * h) { argb(255, 40, 130, 200) }
        val out = boxBlur3(src, w, h, 3.2f)
        assertContentEquals(src, out)
    }

    @Test
    fun inPlaceVersion_matchesCopyingVersion() {
        val w = 23
        val h = 17
        val src = IntArray(w * h) { argb(255, (it * 7) % 256, (it * 13) % 256, (it * 31) % 256) }
        val expected = boxBlur3(src, w, h, 2.7f)
        val before = src.copyOf()
        assertContentEquals(expected, boxBlur3InPlace(src.copyOf(), w, h, 2.7f))
        assertContentEquals(before, src)
        assertContentEquals(bakeCpu(src, w, h, null, 2.7f), bakeCpuInPlace(src.copyOf(), w, h, null, 2.7f))
    }

    @Test
    fun zeroSigma_copiesWithoutAliasing() {
        val src = IntArray(16) { it * 1000 }
        val out = boxBlur3(src, 4, 4, 0f)
        assertContentEquals(src, out)
        assertNotSame(src, out)
    }

    @Test
    fun verticalLineImpulse_varianceMatchesSigmaSquared() {
        val w = 129
        val h = 9
        val sigma = 4f
        val src = IntArray(w * h)
        for (y in 0 until h) src[y * w + 64] = argb(255, 0, 0, 255)
        val out = boxBlur3(src, w, h, sigma)
        var sum = 0.0
        var m2 = 0.0
        for (x in 0 until w) {
            val v = (out[4 * w + x] and 0xFF).toDouble()
            sum += v
            m2 += v * (x - 64) * (x - 64)
        }
        val variance = m2 / sum
        assertTrue(abs(variance - sigma * sigma) <= 0.1 * sigma * sigma, "variance=$variance")
    }

    @Test
    fun blur_doesNotChangeAlpha() {
        val w = 16
        val h = 16
        val src = IntArray(w * h) { argb(255, if (it % 2 == 0) 255 else 0, 0, 0) }
        val out = boxBlur3(src, w, h, 2f)
        for (p in out) assertEquals(255, p ushr 24)
    }

    @Test
    fun colorMatrix_identityKeepsPixels_andOffsetBrightens() {
        val px = intArrayOf(argb(255, 100, 100, 100))
        val identity = FloatArray(20).also { it[0] = 1f; it[6] = 1f; it[12] = 1f; it[18] = 1f }
        applyColorMatrix(px, identity)
        assertEquals(argb(255, 100, 100, 100), px[0])
        val bright = identity.copyOf().also { it[4] = 0.2f; it[9] = 0.2f; it[14] = 0.2f }
        applyColorMatrix(px, bright)
        assertEquals(argb(255, 151, 151, 151), px[0])
    }

    @Test
    fun bakeCpu_noopAdjustAndZeroSigma_returnsEqualCopy() {
        val src = IntArray(9) { argb(255, it * 20, 5, 9) }
        assertContentEquals(src, bakeCpu(src, 3, 3, Adjust(0f, 1f, 1f), 0f))
        assertContentEquals(src, bakeCpu(src, 3, 3, null, 0f))
    }
}
