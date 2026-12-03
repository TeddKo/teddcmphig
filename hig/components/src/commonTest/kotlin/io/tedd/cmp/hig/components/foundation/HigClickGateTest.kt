package io.tedd.cmp.hig.components.foundation

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource

class HigClickGateTest {
    private val clock = TestTimeSource()
    private val gate = HigClickGate(clock)

    @Test
    fun firstClickAccepted() = assertTrue(gate.accept())

    @Test
    fun rejectsWithin300ms() {
        assertTrue(gate.accept())
        clock += 299.milliseconds
        assertFalse(gate.accept())
    }

    @Test
    fun acceptsAfterInterval() {
        assertTrue(gate.accept())
        clock += 300.milliseconds
        assertTrue(gate.accept())
    }

    @Test
    fun rejectedClickDoesNotExtendWindow() {
        assertTrue(gate.accept())
        clock += 200.milliseconds
        assertFalse(gate.accept())
        clock += 100.milliseconds
        assertTrue(gate.accept())
    }

    @Test
    fun sharedAcrossElements() {
        val a: () -> Boolean = { gate.accept() }
        val b: () -> Boolean = { gate.accept() }
        assertTrue(a())
        clock += 100.milliseconds
        assertFalse(b())
    }
}
