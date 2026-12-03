package io.tedd.cmp.hig.glass.body

import androidx.compose.ui.graphics.Matrix
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame

class CanvasPortMathTest {
    @Test
    fun 아핀을_선형부와_이동부로_나눈다() {
        val m = Matrix()
        m.values[0] = 2f
        m.values[4] = 3f
        m.values[1] = 5f
        m.values[5] = 7f
        m.values[12] = 11f
        m.values[13] = 13f
        val out = FloatArray(6)
        splitAffine(m, out)
        assertEquals(listOf(2f, 3f, 5f, 7f, 11f, 13f), out.toList())
    }

    @Test
    fun 표본좌표_이동은_제자리_복사본에만_적용되고_원본과_버퍼는_그대로() {
        val src = floatArrayOf(10f, 20f, 30f, 40f, 99f, 99f)
        val dst = FloatArray(6)
        val before = dst
        offsetPairs(src, dst, 4, -1f, -2f)
        assertSame(before, dst)
        assertEquals(listOf(9f, 18f, 29f, 38f, 0f, 0f), dst.toList())
        assertEquals(listOf(10f, 20f, 30f, 40f, 99f, 99f), src.toList())
    }

    @Test
    fun 같은_비트맵은_셰이더를_한_번만_만들고_교대해도_다시_만들지_않는다() {
        val rest = Any()
        val press = Any()
        val cache = BitmapShaderCache<Any, Any>(4) { Any() }
        val a = cache.get(rest)
        val b = cache.get(press)
        repeat(20) {
            assertSame(a, cache.get(rest))
            assertSame(b, cache.get(press))
        }
        assertEquals(2, cache.creations)
        assertNotSame(a, b)
    }

    @Test
    fun 용량을_넘으면_오래된_칸을_덮어쓴다() {
        val cache = BitmapShaderCache<Any, Any>(2) { Any() }
        val x = Any()
        val first = cache.get(x)
        cache.get(Any())
        cache.get(Any())
        assertNotSame(first, cache.get(x))
        assertEquals(4, cache.creations)
    }
}
