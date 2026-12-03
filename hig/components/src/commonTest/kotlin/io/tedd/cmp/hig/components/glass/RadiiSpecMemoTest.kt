package io.tedd.cmp.hig.components.glass

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame

class RadiiSpecMemoTest {
    private val memo = RadiiSpecMemo { GlassPresets.panel(it) }

    @Test
    fun sameQuantizedRadiiReuseInstance() {
        val a = memo.at(48f, 48f, 0.667f)
        assertSame(a, memo.at(48.1f, 47.9f, 0.667f))
    }

    @Test
    fun changedRadiiBuildNewSpecWithQuantizedShape() {
        val a = memo.at(48f, 48f, 0.5f)
        val b = memo.at(38f, 62f, 0.5f)
        assertNotSame(a, b)
        assertEquals(38f, b.shape.tl)
        assertEquals(38f, b.shape.tr)
        assertEquals(62f, b.shape.br)
        assertEquals(62f, b.shape.bl)
    }
}
