package io.tedd.cmp.hig.components.picker

import kotlin.test.Test
import kotlin.test.assertEquals

class HigWheelStateTest {
    @Test
    fun selectedIndexFollowsItemCountChange() {
        val state = HigWheelState(41)
        state.cyclic = true
        state.itemCount = 60
        assertEquals(41, state.selectedIndex)
        state.itemCount = 12
        assertEquals(5, state.selectedIndex)
    }
}
