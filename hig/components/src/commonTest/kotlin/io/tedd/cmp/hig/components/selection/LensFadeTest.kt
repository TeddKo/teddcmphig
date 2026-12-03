package io.tedd.cmp.hig.components.selection

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LensFadeTest {
    @Test fun lensIsTransparentAtZeroAndOpaqueFromSpan() {
        assertEquals(0f, lensFadeAlpha(0f), 1e-6f)
        assertEquals(1f, lensFadeAlpha(0.6f), 1e-6f)
        assertEquals(1f, lensFadeAlpha(1f), 1e-6f)
    }

    @Test fun lensNeverCoversPillCompletelyWhileFading() {
        var l = 0.01f
        while (l < 0.6f) {
            assertTrue(lensFadeAlpha(l) < 1f)
            l += 0.01f
        }
    }

    @Test fun pillStaysOpaqueWithoutLensOutput() {
        assertEquals(1f, segmentPillAlpha(false, 0.5f, true), 1e-6f)
        assertEquals(1f, segmentPillAlpha(true, 0f, true), 1e-6f)
        assertEquals(1f, segmentPillAlpha(true, 0.5f, true), 1e-6f)
        assertEquals(1f, segmentPillAlpha(true, 1f, true), 1e-6f)
    }

    @Test fun nonCrossoverKeepsPlainPillFade() {
        assertEquals(0.5f, segmentPillAlpha(true, 0.5f, false), 1e-6f)
        assertEquals(0f, segmentPillAlpha(true, 1f, false), 1e-6f)
    }
}
