package picker

import androidx.compose.ui.graphics.Color
import io.tedd.cmp.hig.components.picker.ColorGrid
import io.tedd.cmp.hig.components.picker.GridColumns
import io.tedd.cmp.hig.components.picker.GridRows
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** iOS 26.5 UIColorPickerViewController 격자(프로브 캡처 12열 x 10행)와 같은 순서: 0행 회색조, 색 행은 청록에서 시작해 초록으로 끝난다. */
class ColorGridOrderTest {
    private fun rgb(c: Color) = intArrayOf((c.red * 255 + .5f).toInt(), (c.green * 255 + .5f).toInt(), (c.blue * 255 + .5f).toInt())
    private fun assertNear(hex: Int, c: Color) {
        val e = intArrayOf(hex shr 16 and 0xFF, hex shr 8 and 0xFF, hex and 0xFF)
        val g = rgb(c)
        for (i in 0..2) assertTrue(abs(e[i] - g[i]) <= 2, "expected ${e.toList()} got ${g.toList()}")
    }

    @Test fun shapeIs12By10() {
        assertEquals(12, GridColumns); assertEquals(10, GridRows)
        assertEquals(10, ColorGrid.size); assertTrue(ColorGrid.all { it.size == 12 })
    }

    @Test fun grayRowAndHueOrderMatchNative() {
        assertNear(0xFFFFFF, ColorGrid[0][0]); assertNear(0x000000, ColorGrid[0][11])
        assertNear(0x01C7FC, ColorGrid[6][0])
        assertNear(0x0061FE, ColorGrid[5][1])
        assertNear(0xFF4015, ColorGrid[5][5])
        assertNear(0xFEFB41, ColorGrid[5][9])
        assertNear(0x76BB40, ColorGrid[5][11])
        assertNear(0xCBF0FF, ColorGrid[9][0])
    }
}
