package io.tedd.cmp.hig.glass.gl

import io.tedd.cmp.hig.glass.body.LensUniforms
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GlMarginTest {
    private fun uniforms(depth: Float, amount: Float, bias: Float = 0f, half: Float = 32f): LensUniforms = LensUniforms().also {
        it.halfSize[0] = 100f
        it.halfSize[1] = half
        it.lens[0] = depth
        it.lens[1] = amount
        it.lens[2] = bias
    }

    @Test
    fun 양의_세기_렌즈는_안쪽_전용이다() {
        assertTrue(insetOnlyLens(uniforms(24f, 24f)))
        assertTrue(insetOnlyLens(uniforms(24f, 0f)))
    }

    @Test
    fun 음수_세기_음수_편향_분산_굴절장은_안쪽_전용이_아니다() {
        assertFalse(insetOnlyLens(uniforms(24f, -3f)))
        assertFalse(insetOnlyLens(uniforms(24f, 24f, bias = -0.5f)))
        assertFalse(insetOnlyLens(uniforms(24f, 24f).also { it.dispersion = 1f }))
        assertFalse(insetOnlyLens(uniforms(24f, 24f).also { it.fieldGain = 0.5f }))
    }

    @Test
    fun 세기가_반크기를_넘으면_안쪽_전용이_아니다() {
        assertFalse(insetOnlyLens(uniforms(24f, 24f, half = 20f)))
    }

    @Test
    fun 줄어든_여백은_원래_여백과_짝홀이_같다() {
        for (full in 20..200) for (blur in listOf(0f, 2.5f, 4.54f, 12.6f)) {
            val m = insetMargin(full, blur)
            assertEquals(0, (full - m) % 2)
            assertTrue(m >= kotlin.math.ceil(3f * blur + 2f).toInt())
        }
    }
}
