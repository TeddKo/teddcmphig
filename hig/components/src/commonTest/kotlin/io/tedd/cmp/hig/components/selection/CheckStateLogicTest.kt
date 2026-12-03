package io.tedd.cmp.hig.components.selection

import androidx.compose.ui.state.ToggleableState
import kotlin.test.Test
import kotlin.test.assertEquals

class CheckStateLogicTest {
    @Test fun offTurnsOn() = assertEquals(ToggleableState.On, ToggleableState.Off.nextCheckState())
    @Test fun onTurnsOff() = assertEquals(ToggleableState.Off, ToggleableState.On.nextCheckState())
    @Test fun indeterminateTurnsOn() = assertEquals(ToggleableState.On, ToggleableState.Indeterminate.nextCheckState())
    @Test fun booleanMapping() {
        assertEquals(ToggleableState.On, true.toToggleableState())
        assertEquals(ToggleableState.Off, false.toToggleableState())
    }
}
