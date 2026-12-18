package io.tedd.cmp.hig.components.glass

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GlassTintTablesTest {
    private val baseline = mapOf(
        GlassTintPreset.Button to (2f to 2f),
        GlassTintPreset.TabBar to (2f to 2f),
        GlassTintPreset.Search to (2f to 2f),
        GlassTintPreset.Panel to (4f to 4f),
        GlassTintPreset.Sheet to (9.5f to 9.5f),
        GlassTintPreset.Popover to (40f to 40f),
        GlassTintPreset.Dialog to (16f to 8f),
    )

    @Test
    fun tablesHaveTwentyOneEntries() {
        listOf(GlassTintTables.tintAlpha, GlassTintTables.clearSigma).forEach { assertEquals(21, it.size) }
    }

    @Test
    fun tablesMonotonic() {
        for (i in 1..20) {
            assertTrue(GlassTintTables.clearSigma[i] > GlassTintTables.clearSigma[i - 1], "clear $i")
            assertTrue(GlassTintTables.tintAlpha[i] > GlassTintTables.tintAlpha[i - 1], "tint $i")
        }
    }

    @Test
    fun defaultStepIsBaseline() {
        assertEquals(0.75f, GlassTintTables.tintAlpha[10])
        GlassTintPreset.entries.forEach { p ->
            val (light, dark) = baseline.getValue(p)
            assertEquals(light, GlassTintTables.blur(p, 10, false), "$p light")
            assertEquals(dark, GlassTintTables.blur(p, 10, true), "$p dark")
            for (d in booleanArrayOf(false, true)) {
                assertEquals(1f, GlassTintTables.slope(p, 10, d), "$p slope")
                assertEquals(0f, GlassTintTables.intercept(p, 10, d), "$p intercept")
            }
        }
    }

    @Test
    fun affineSlopePositive() {
        GlassTintPreset.entries.forEach { p ->
            for (dark in booleanArrayOf(false, true)) for (s in 0..20) {
                assertTrue(GlassTintTables.slope(p, s, dark) > 0f, "$p $s $dark")
            }
        }
    }

    @Test
    fun affineAnchorsReproduceFit() {
        val fit = listOf(
            Triple(GlassTintPreset.Button, false, 0) to (1.181f to -0.181f),
            Triple(GlassTintPreset.Button, false, 20) to (0.653f to 0.347f),
            Triple(GlassTintPreset.Panel, true, 20) to (0.541f to 0f),
            Triple(GlassTintPreset.Dialog, false, 15) to (0.669f to 0.331f),
            Triple(GlassTintPreset.Search, true, 5) to (1.0f to 0f),
            Triple(GlassTintPreset.Sheet, true, 20) to (0.05f to 0f),
        )
        fit.forEach { (key, kb) ->
            val (p, dark, s) = key
            assertEquals(kb.first, GlassTintTables.slope(p, s, dark), 1e-3f, "$p $dark $s slope")
            assertEquals(kb.second, GlassTintTables.intercept(p, s, dark), 1e-3f, "$p $dark $s intercept")
        }
    }

    @Test
    fun lightAffineKeepsWhiteFixedPoint() {
        GlassTintPreset.entries.forEach { p ->
            for (s in 0..20) {
                val white = GlassTintTables.slope(p, s, false) + GlassTintTables.intercept(p, s, false)
                assertEquals(1f, white, 1e-4f, "$p $s")
            }
        }
    }

    @Test
    fun darkAffineKeepsBlackFixedPoint() {
        GlassTintPreset.entries.forEach { p ->
            for (s in 0..20) assertEquals(0f, GlassTintTables.intercept(p, s, true), 1e-6f, "$p $s")
        }
    }

    @Test
    fun affineInterpolatesLinearlyBetweenAnchors() {
        val p = GlassTintPreset.Dialog
        for (dark in booleanArrayOf(false, true)) {
            val k15 = GlassTintTables.slope(p, 15, dark)
            val b15 = GlassTintTables.intercept(p, 15, dark)
            assertEquals(1f + (k15 - 1f) * 0.4f, GlassTintTables.slope(p, 12, dark), 1e-4f)
            assertEquals(b15 * 0.4f, GlassTintTables.intercept(p, 12, dark), 1e-4f)
        }
    }

    @Test
    fun nonAnchorStepsInterpolateLinearlyBetweenAnchors() {
        val anchors = listOf(0, 5, 10, 15, 20)
        fun check(name: String, tol: Float, at: (Int) -> Float) {
            for ((a, b) in anchors.zipWithNext()) for (s in a + 1 until b) {
                val expected = at(a) + (at(b) - at(a)) * (s - a) / (b - a)
                assertEquals(expected, at(s), tol, "$name $s")
            }
        }
        check("tintAlpha", 1e-4f) { GlassTintTables.tintAlpha[it] }
        GlassTintPreset.entries.forEach { p ->
            for (dark in booleanArrayOf(false, true)) {
                check("$p $dark blur", 2e-3f) { GlassTintTables.blur(p, it, dark) }
                check("$p $dark slope", 1e-4f) { GlassTintTables.slope(p, it, dark) }
                check("$p $dark intercept", 1e-4f) { GlassTintTables.intercept(p, it, dark) }
            }
        }
    }

    @Test
    fun blurNonDecreasingInStep() {
        GlassTintPreset.entries.forEach { p ->
            for (dark in listOf(false, true)) for (s in 1..20) {
                assertTrue(GlassTintTables.blur(p, s, dark) >= GlassTintTables.blur(p, s - 1, dark), "$p $s $dark")
            }
        }
    }

    @Test
    fun blurBelowDefaultNeverExceedsBaseline() {
        GlassTintPreset.entries.forEach { p ->
            for (dark in listOf(false, true)) for (s in 0..10) {
                assertTrue(GlassTintTables.blur(p, s, dark) <= GlassTintTables.blur(p, 10, dark), "$p $s $dark")
            }
        }
    }

    @Test
    fun searchBlurFollowsRatioApproximation() {
        assertEquals(2.2f, GlassTintTables.blur(GlassTintPreset.Search, 15, false), 0.01f)
        assertEquals(2.42f, GlassTintTables.blur(GlassTintPreset.Search, 20, false), 0.01f)
        assertEquals(2.74f, GlassTintTables.blur(GlassTintPreset.Search, 15, true), 0.01f)
        assertEquals(4.66f, GlassTintTables.blur(GlassTintPreset.Search, 20, true), 0.01f)
    }

    @Test
    fun blurWithinEngineCap() {
        GlassTintPreset.entries.forEach { p ->
            for (s in 0..20) for (dark in listOf(false, true)) {
                assertTrue(GlassTintTables.blur(p, s, dark) <= 48f, "$p $s $dark")
            }
        }
    }

    @Test
    fun onlyPopoverHighStepsHitEngineCap() {
        GlassTintPreset.entries.forEach { p ->
            for (s in 0..20) {
                val capped = GlassTintTables.blur(p, s, false) == 48f || GlassTintTables.blur(p, s, true) == 48f
                assertEquals(p == GlassTintPreset.Popover && s >= 15, capped, "$p $s")
            }
        }
    }
}
