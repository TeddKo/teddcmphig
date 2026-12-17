package io.tedd.cmp.hig.sample.catalog

import kotlin.test.Test
import kotlin.test.assertEquals

class GlassTintSliderTest {
    @Test
    fun 라벨은_적용되는_0_05_단계의_백분율이다() {
        assertEquals(listOf(0, 5, 30, 50, 95, 100), listOf(0f, 0.04f, 0.29f, 0.5f, 0.951f, 1f).map { glassTintPercent(it) })
    }
}
