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
    fun 세그먼트_인덱스와_앱_값이_서로_대응한다() {
        assertEquals(listOf(null, false, true), (0..2).map { overrideOfIndex(it) })
        assertEquals(listOf(0, 1, 2), listOf(null, false, true).map { indexOfOverride(it) })
    }

    @Test
    fun 라이트_다크_선택은_저장되고_시스템_변화에도_유지된다() {
        val saved = mutableListOf<Boolean?>()
        val settings = CatalogSettings(darkOverride = null) { saved += it }
        settings.systemDark = false
        assertFalse(settings.dark)
        settings.systemDark = true
        assertTrue(settings.dark)
        settings.themeMode = 1
        settings.systemDark = true
        assertFalse(settings.dark)
        settings.themeMode = 2
        settings.systemDark = false
        assertTrue(settings.dark)
        assertEquals(listOf<Boolean?>(false, true), saved)
    }

    @Test
    fun 시스템_선택은_저장값을_지우고_시스템을_실시간으로_따른다() {
        val saved = mutableListOf<Boolean?>()
        val settings = CatalogSettings(darkOverride = true) { saved += it }
        assertEquals(2, settings.themeMode)
        settings.themeMode = 0
        assertEquals(listOf<Boolean?>(null), saved)
        settings.systemDark = false
        assertFalse(settings.dark)
        settings.systemDark = true
        assertTrue(settings.dark)
    }
}
