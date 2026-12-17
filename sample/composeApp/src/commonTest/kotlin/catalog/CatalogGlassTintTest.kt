package io.tedd.cmp.hig.sample.catalog

import io.tedd.cmp.hig.components.foundation.HigGlassTint
import kotlin.test.Test
import kotlin.test.assertEquals

class CatalogGlassTintTest {
    @Test
    fun 설정의_틴트_강도가_테마_틴트로_전달된다() {
        val settings = CatalogSettings(darkOverride = null)
        settings.glassTintAmount = 0.8f
        assertEquals(HigGlassTint.Amount(0.8f), catalogGlassTint(settings, HigGlassTint.Tinted))
        settings.glassTintAmount = 0f
        assertEquals(HigGlassTint.Clear, catalogGlassTint(settings, HigGlassTint.Tinted))
    }

    @Test
    fun 고른_강도가_없으면_바깥_테마_강도를_따른다() {
        assertEquals(HigGlassTint.Tinted, catalogGlassTint(CatalogSettings(darkOverride = null), HigGlassTint.Tinted))
    }
}
