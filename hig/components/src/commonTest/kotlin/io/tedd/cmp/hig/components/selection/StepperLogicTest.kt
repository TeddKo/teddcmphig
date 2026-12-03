package io.tedd.cmp.hig.components.selection

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StepperLogicTest {
    @Test fun stepsAndClampsToRange() {
        assertEquals(6, stepperNext(5, 0..10, 1, +1))
        assertEquals(4, stepperNext(5, 0..10, 1, -1))
        assertEquals(10, stepperNext(9, 0..10, 5, +1))
        assertEquals(0, stepperNext(2, 0..10, 5, -1))
        assertEquals(10, stepperNext(10, 0..10, 1, +1))
    }

    @Test fun endsAreDisabled() {
        assertFalse(stepperCanStep(0, 0..10, -1))
        assertTrue(stepperCanStep(0, 0..10, +1))
        assertFalse(stepperCanStep(10, 0..10, +1))
        assertTrue(stepperCanStep(10, 0..10, -1))
    }

    @Test fun snapsToNearestStepFromRangeStart() {
        assertEquals(4, stepperSnap(3.6f, 1..9, 3))
        assertEquals(7, stepperSnap(6f, 1..9, 3))
        assertEquals(9, stepperSnap(100f, 1..9, 3).coerceAtMost(9))
        assertEquals(1, stepperSnap(-5f, 1..9, 3))
    }

    @Test fun autoRepeatAcceleratesAfterInitialDelay() {
        assertEquals(500L, STEPPER_REPEAT_DELAY_MS)
        assertEquals(200L, stepperRepeatIntervalMs(0))
        assertEquals(100L, stepperRepeatIntervalMs(5))
        assertEquals(50L, stepperRepeatIntervalMs(15))
        assertEquals(50L, stepperRepeatIntervalMs(500))
    }
}
