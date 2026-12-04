package io.tedd.cmp.hig.sample.catalog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DarkOverrideTest {
    @Test
    fun 앱_값이_없으면_시스템을_따른다() {
        assertTrue(resolveDark(system = true, override = null))
        assertFalse(resolveDark(system = false, override = null))
    }

    @Test
    fun 앱_값이_있으면_시스템과_무관하게_고정된다() {
        assertFalse(resolveDark(system = true, override = false))
        assertTrue(resolveDark(system = false, override = true))
    }

    @Test
    fun 설정_토글은_앱_값을_저장하고_시스템_변화에도_유지된다() {
        val saved = mutableListOf<Boolean>()
        val settings = CatalogSettings(darkOverride = null) { saved += it }
        settings.systemDark = false
        assertFalse(settings.dark)
        settings.systemDark = true
        assertTrue(settings.dark)
        settings.dark = false
        settings.systemDark = true
        assertFalse(settings.dark)
        assertEquals(listOf(false), saved)
    }
}
