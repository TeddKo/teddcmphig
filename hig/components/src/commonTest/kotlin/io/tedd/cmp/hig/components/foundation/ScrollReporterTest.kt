package io.tedd.cmp.hig.components.foundation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class ScrollReporterTest {
    @Test fun generationBumpsWhenSourceBecomesMeasured() {
        var measured = false
        val reporter = HigScrollReporter()
        reporter.register(ScrollSource({ 0 }, { false }, { measured }))
        val before = reporter.sourceGeneration
        measured = true
        assertNotEquals(before, reporter.sourceGeneration)
    }

    @Test fun unmeasuredAndMeasuredGenerationsNeverCollideAcrossSources() {
        val reporter = HigScrollReporter()
        val seen = mutableSetOf<Int>()
        val u1 = reporter.register(ScrollSource({ 0 }, { false }))
        seen += reporter.sourceGeneration
        u1()
        seen += reporter.sourceGeneration
        reporter.register(ScrollSource({ 0 }, { false }))
        seen += reporter.sourceGeneration
        assertEquals(3, seen.size)
    }
}
