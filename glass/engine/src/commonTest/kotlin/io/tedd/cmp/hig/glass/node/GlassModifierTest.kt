package io.tedd.cmp.hig.glass.node

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import io.tedd.cmp.hig.glass.model.GlassSources
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GlassModifierTest {
    private fun elements(modifier: Modifier): List<Modifier.Element> =
        modifier.foldIn(ArrayList<Modifier.Element>()) { acc, e -> acc.also { it.add(e) } }

    private fun glassModifier(layerBlock: (androidx.compose.ui.graphics.GraphicsLayerScope.() -> Unit)?) =
        Modifier.glass(GlassSources(emptyList(), Color.Unspecified), { 0f }, { null }, layerBlock)

    @Test
    fun layerBlock_없어도_격리용_층_한정자가_글래스_앞에_붙는다() {
        val list = elements(glassModifier(null))
        assertEquals(2, list.size)
        assertTrue(list[0] !is GlassElement)
        assertTrue(list[1] is GlassElement)
    }

    @Test
    fun layerBlock_있어도_층_한정자는_하나() {
        val list = elements(glassModifier { translationX = 1f })
        assertEquals(2, list.size)
        assertTrue(list[1] is GlassElement)
    }

    @Test
    fun layerBlock_null_두_번_만들어도_격리_블록_동일_인스턴스() {
        val a = elements(glassModifier(null))[0]
        val b = elements(glassModifier(null))[0]
        assertEquals(a, b)
    }
}
