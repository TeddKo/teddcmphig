package io.tedd.cmp.hig.components.glass

import kotlin.test.Test
import kotlin.test.assertEquals

class SliderLensFieldTest {
    @Test
    fun lensShiftIsMinusAmountAtRimAndZeroBeyondDepth() {
        assertEquals(-7f, SliderLensField.lensShift(0f, 5f, 7f), 1e-5f)
        assertEquals(0f, SliderLensField.lensShift(5f, 5f, 7f), 1e-5f)
        assertEquals(0f, SliderLensField.lensShift(9f, 5f, 7f), 1e-5f)
    }

    @Test
    fun squeezeCompressesAndScales() {
        val t = FloatArray(49) { it.toFloat() }
        val s = SliderLensField.squeeze(t, 0.5f, 2f)
        assertEquals(0f, s[0], 1e-6f)
        assertEquals(1f, s[1], 1e-6f)
        assertEquals(12f, s[12], 1e-5f)
        assertEquals(0f, s[25], 1e-6f)
    }

    @Test
    fun buildHas49KnotsWithLensShift() {
        val f = SliderLensField.build(5f, 7f, 0.5f, 2f)
        assertEquals(49, f.shift.size)
        assertEquals(-7f, f.shift[0], 1e-5f)
        assertEquals(0f, f.blur[3], 0f)
    }
}
