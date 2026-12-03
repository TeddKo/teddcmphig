package io.tedd.cmp.hig.glass.gl

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BlurTapsTest {
    private fun bilinear(src: FloatArray, x: Double): Double {
        val c = { i: Int -> src[i.coerceIn(0, src.size - 1)].toDouble() }
        val f = floor(x).toInt()
        val t = x - f
        return c(f) * (1 - t) + c(f + 1) * t
    }

    @Test
    fun 가중_합이_1이다() {
        val taps = BlurTaps()
        for (sigma in listOf(0.5f, 1.7f, 2.27f, 6.31f, 16f, 40f)) {
            taps.fill(sigma, 48f)
            var sum = taps.center.toDouble()
            for (k in 0 until taps.count) sum += 2.0 * taps.table[k * 2 + 1]
            assertEquals(1.0, sum, 1e-5)
        }
    }

    @Test
    fun 선형_표집은_정수_표본_가우시안과_같다() {
        val taps = BlurTaps()
        val rnd = Random(7)
        val src = FloatArray(200) { rnd.nextFloat() * 255f }
        for (sigma in listOf(0.5f, 1.7f, 2.27f, 6.31f, 16f)) {
            taps.fill(sigma, 48f)
            val radius = minOf(ceil(3f * sigma), 48f).toInt()
            val inv = 1.0 / (2.0 * sigma * sigma)
            var worst = 0.0
            for (x in 0 until src.size) {
                var acc = src[x].toDouble()
                var sum = 1.0
                for (i in 1..radius) {
                    val w = exp(-i.toDouble() * i * inv)
                    acc += w * (src[(x + i).coerceIn(0, src.size - 1)] + src[(x - i).coerceIn(0, src.size - 1)])
                    sum += 2 * w
                }
                var got = src[x] * taps.center.toDouble()
                for (k in 0 until taps.count) {
                    val o = taps.table[k * 2].toDouble()
                    got += taps.table[k * 2 + 1] * (bilinear(src, x + o) + bilinear(src, x - o))
                }
                worst = maxOf(worst, abs(acc / sum - got))
            }
            assertTrue(worst < 1e-3, "sigma=$sigma 최대 오차 $worst")
        }
    }

    @Test
    fun 읽기_수는_정수_표본의_절반이다() {
        val taps = BlurTaps()
        taps.fill(2.27f, 48f)
        assertEquals(4, taps.count)
        taps.fill(6.31f, 48f)
        assertEquals(10, taps.count)
        taps.fill(100f, 48f)
        assertEquals(24, taps.count)
    }
}
