package io.tedd.cmp.hig.tokens.color

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals

class DynamicColorTest {
    private val c = DynamicColor(
        light = Color(0xFF000001), dark = Color(0xFF000002),
        lightHighContrast = Color(0xFF000003), darkHighContrast = Color(0xFF000004),
        darkElevated = Color(0xFF000005), darkElevatedHighContrast = Color(0xFF000006),
    )

    @Test
    fun resolvesAllEightCombos() {
        assertEquals(c.light, c.resolve(dark = false, highContrast = false))
        assertEquals(c.light, c.resolve(dark = false, highContrast = false, elevated = true))
        assertEquals(c.lightHighContrast, c.resolve(dark = false, highContrast = true, elevated = true))
        assertEquals(c.dark, c.resolve(dark = true, highContrast = false))
        assertEquals(c.darkHighContrast, c.resolve(dark = true, highContrast = true))
        assertEquals(c.darkElevated, c.resolve(dark = true, highContrast = false, elevated = true))
        assertEquals(c.darkElevatedHighContrast, c.resolve(dark = true, highContrast = true, elevated = true))
    }

    @Test
    fun higColorsFollowsMode() {
        val l = higColors(dark = false, highContrast = false)
        val d = higColors(dark = true, highContrast = false, elevated = true)
        assertEquals(HigPalette.SystemBackground.light, l.systemBackground)
        assertEquals(HigPalette.SystemBackground.darkElevated, d.systemBackground)
        assertEquals(HigPalette.TintColor.light, l.accent)
        assertEquals(HigAccents.Pink.dark, higColors(true, false, accent = HigAccents.Pink).accent)
    }

    @Test
    fun spotChecksAgainstKnownValues() {
        assertEquals(Color(0xFFF2F2F7), HigPalette.SystemGroupedBackground.light)
        assertEquals(Color(0xFF000000), HigPalette.SystemGroupedBackground.dark)
        assertEquals(Color(0xFFFFFFFF), HigPalette.SecondarySystemGroupedBackground.light)
        assertEquals(Color(0xFF1C1C1E), HigPalette.SecondarySystemGroupedBackground.dark)
    }
}
