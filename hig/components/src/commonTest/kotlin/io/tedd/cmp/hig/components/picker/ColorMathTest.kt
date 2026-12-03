package io.tedd.cmp.hig.components.picker

import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ColorMathTest {
    private fun near(a: Float, b: Float, eps: Float = 4e-3f) = assertTrue(abs(a - b) <= eps, "$a != $b")

    @Test fun primariesToHsb() {
        val red = Color(1f, 0f, 0f).toHsb()
        near(red.h, 0f); near(red.s, 1f); near(red.b, 1f)
        near(Color(0f, 1f, 0f).toHsb().h, 1f / 3)
        near(Color(0f, 0f, 1f).toHsb().h, 2f / 3)
        val gray = Color(0.5f, 0.5f, 0.5f).toHsb()
        near(gray.s, 0f); near(gray.b, 0.5f)
        near(Color.Black.toHsb().b, 0f)
    }

    @Test fun roundTripIsStable() {
        for (r in 0..255 step 17) for (g in 0..255 step 51) for (b in 0..255 step 15) {
            val c = Color(r / 255f, g / 255f, b / 255f)
            val back = c.toHsb().toColor()
            near(back.red, c.red); near(back.green, c.green); near(back.blue, c.blue)
        }
    }

    @Test fun hueWrapsAndAlphaIsKept() {
        val c = hsbColor(1.25f, 1f, 1f, 0.4f)
        near(c.red, 0.0f + hsbColor(0.25f, 1f, 1f).red); near(c.alpha, 0.4f)
        near(Color(1f, 0f, 0f, 0.3f).toHsb().a, 0.3f)
    }

    @Test fun hexFormat() {
        assertEquals("#34C759", Color(0x34 / 255f, 0xC7 / 255f, 0x59 / 255f).toHex())
        assertEquals("#34C75980", Color(0x34 / 255f, 0xC7 / 255f, 0x59 / 255f, 0x80 / 255f).toHex(withAlpha = true))
        assertEquals("#000000", Color.Black.toHex())
    }

    @Test fun hexParse() {
        val c = assertNotNull(parseHexColor("#34c759"))
        near(c.red, 0x34 / 255f); near(c.green, 0xC7 / 255f); near(c.blue, 0x59 / 255f); near(c.alpha, 1f)
        near(assertNotNull(parseHexColor("fff")).green, 1f)
        near(assertNotNull(parseHexColor("#00000080")).alpha, 0x80 / 255f)
        assertNull(parseHexColor("#12"))
        assertNull(parseHexColor("zzzzzz"))
        assertNull(parseHexColor(""))
    }

    @Test fun gridShape() {
        val g = ColorGrid
        assertEquals(10, g.size)
        assertTrue(g.all { it.size == 12 })
        near(g[0][0].red, 1f); near(g[0][11].red, 0f)
        for (c in 1 until 12) assertTrue(g[0][c].red < g[0][c - 1].red)
        g[0].forEach { near(it.red, it.green); near(it.green, it.blue) }
        for (r in 2 until 10) assertTrue(g[r][0].red + g[r][0].green + g[r][0].blue > g[r - 1][0].red + g[r - 1][0].green + g[r - 1][0].blue)
    }

    @Test fun gridHitTest() {
        assertEquals(0 to 0, gridCellAt(1f, 1f, 120f, 100f))
        assertEquals(9 to 11, gridCellAt(119f, 99f, 120f, 100f))
        assertEquals(9 to 11, gridCellAt(500f, 500f, 120f, 100f))
        assertEquals(0 to 0, gridCellAt(-5f, -5f, 120f, 100f))
        assertEquals(1 to 2, gridCellAt(25f, 10.5f, 120f, 100f))
    }

    @Test fun gridSelectionMatchesOnlyExactCells() {
        val c = ColorGrid[4][3]
        assertEquals(4 to 3, gridSelection(c))
        assertEquals(4 to 3, gridSelection(c.copy(alpha = 0.5f)))
        assertNull(gridSelection(Color(0.123f, 0.456f, 0.789f)))
    }

    @Test fun spectrumMapping() {
        val (h, s) = spectrumAt(0f, 0f, 100f, 50f)
        near(h, 0f); near(s, 1f)
        val (h2, s2) = spectrumAt(100f, 50f, 100f, 50f)
        near(h2, 1f); near(s2, 0f)
        val (h3, s3) = spectrumAt(-10f, 80f, 100f, 50f)
        near(h3, 0f); near(s3, 0f)
        val p = spectrumPosition(0.25f, 0.75f)
        near(p.first, 0.25f); near(p.second, 0.25f)
    }

    @Test fun channelValues() {
        val c = Color(0.2f, 0.4f, 0.6f)
        assertEquals(51, c.channel(RgbChannel.R)); assertEquals(102, c.channel(RgbChannel.G)); assertEquals(153, c.channel(RgbChannel.B))
        val d = c.withChannel(RgbChannel.G, 1f)
        near(d.green, 1f); near(d.red, c.red); near(d.blue, c.blue)
        near(c.withAlpha(2f).alpha, 1f)
    }
}
