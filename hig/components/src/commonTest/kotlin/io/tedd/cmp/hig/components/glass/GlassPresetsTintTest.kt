package io.tedd.cmp.hig.components.glass

import io.tedd.cmp.hig.components.foundation.GlassTintDefaultStep
import io.tedd.cmp.hig.components.foundation.GlassTintSteps
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.model.Adjust
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class GlassPresetsTintTest {
    private val r = CornerRadii(16f, 16f, 16f, 16f)
    private val tol = 1e-4f

    private fun Adjust.eval(x: Float) = contrast * (x - 0.5f) + 0.5f + brightness

    @Test
    fun defaultStepReturnsSameInstances() {
        assertSame(GlassPresets.button(), GlassPresets.button(10, false))
        assertSame(GlassPresets.button(), GlassPresets.button(10, true))
        assertSame(GlassPresets.tabBar(), GlassPresets.tabBar(10, false))
        assertSame(GlassPresets.searchField(), GlassPresets.searchField(10, true))
        assertSame(GlassPresets.panel(r), GlassPresets.panel(r, 10, false))
        assertSame(GlassPresets.sheetPanel(r), GlassPresets.sheetPanel(r, 10, true))
        assertSame(GlassPresets.popover(r), GlassPresets.popover(r, 10, false))
        assertSame(GlassPresets.dialog(true, r), GlassPresets.dialog(true, r, 10))
        assertSame(GlassPresets.tabChip(0.5f), GlassPresets.tabChip(0.5f, 10))
        assertSame(GlassPresets.tabCopy(0.5f), GlassPresets.tabCopy(0.5f, 10, false))
    }

    @Test
    fun stepSpecsAreCached() {
        assertSame(GlassPresets.button(3, false), GlassPresets.button(3, false))
        assertNotEquals(GlassPresets.button(3, false), GlassPresets.button(3, true))
        assertSame(GlassPresets.panel(r, 3, false), GlassPresets.panel(r, 3, false))
        assertSame(GlassPresets.tabChip(0.5f, 3), GlassPresets.tabChip(0.5f, 3))
        assertSame(GlassPresets.buttonClear(3), GlassPresets.buttonClear(3))
    }

    @Test
    fun rimShadowLensUnchanged() {
        val base = GlassPresets.button()
        for (s in intArrayOf(0, 20)) {
            val t = GlassPresets.button(s, false)
            assertEquals(base.rim, t.rim)
            assertEquals(base.shadow, t.shadow)
            assertEquals(base.body.lens, t.body.lens)
        }
    }

    @Test
    fun tintedStepTenIsIdentity() {
        val base = Adjust(0.2f, 1f, 1.5f)
        GlassTintPreset.entries.forEach { preset ->
            for (dark in booleanArrayOf(false, true)) {
                assertSame(base, base.tinted(preset, GlassTintDefaultStep, dark))
                assertEquals(1f, GlassTintTables.slope(preset, GlassTintDefaultStep, dark))
                assertEquals(0f, GlassTintTables.intercept(preset, GlassTintDefaultStep, dark))
            }
        }
    }

    @Test
    fun tintedReproducesTableAffine() {
        GlassTintPreset.entries.forEach { preset ->
            for (dark in booleanArrayOf(false, true)) for (s in intArrayOf(0, 5, 15, 20)) {
                val a = null.tinted(preset, s, dark)
                val k = GlassTintTables.slope(preset, s, dark)
                val beta = GlassTintTables.intercept(preset, s, dark)
                assertTrue(k > 0f, "$preset $s $dark")
                for (y in floatArrayOf(0f, 0.3f, 1f)) assertEquals(k * y + beta, a.eval(y), tol)
            }
        }
    }

    @Test
    fun tintedComposesOntoExistingAdjust() {
        val base = Adjust(0.2f, 1f, 1.5f)
        val a = base.tinted(GlassTintPreset.Dialog, 4, false)
        assertEquals(1.5f, a.saturation)
        val k = GlassTintTables.slope(GlassTintPreset.Dialog, 4, false)
        val beta = GlassTintTables.intercept(GlassTintPreset.Dialog, 4, false)
        for (x in floatArrayOf(0f, 0.3f, 1f)) assertEquals(k * base.eval(x) + beta, a.eval(x), tol)
    }

    @Test
    fun clearBlurFollowsTable() {
        val ratio = GlassTintTables.clearSigma[20] / GlassTintTables.clearSigma[10]
        assertEquals(GlassPresets.button().body.blur * ratio, GlassPresets.buttonClear(20).body.blur, 1e-4f)
        assertEquals(GlassPresets.button().body.blur * GlassTintTables.clearSigma[0] / GlassTintTables.clearSigma[10], GlassPresets.buttonClear(0).body.blur, 1e-4f)
        val extra = (GlassTintTables.clearSigma[20] - GlassTintTables.clearSigma[10]) * (2f / 1.3f)
        assertEquals(GlassPresets.tabChip(0.5f).body.blur + extra, GlassPresets.tabChip(0.5f, 20).body.blur, 1e-4f)
    }

    @Test
    fun clearDefaultStepKeepsLookAndChipContinuous() {
        assertSame(GlassPresets.button(), GlassPresets.buttonClear(10))
        assertEquals(GlassPresets.button().body.adjust, GlassPresets.buttonClear(20).body.adjust)
        assertSame(GlassPresets.tabChip(0.5f), GlassPresets.tabChip(0.5f, 3))
        assertEquals(GlassPresets.tabChip(0.5f).body.blur, GlassPresets.tabChip(0.5f, 11).body.blur, 0.5f)
        assertEquals(0f, GlassPresets.tabChip(0.5f, 9).body.blur, tol)
    }

    @Test
    fun defaultStepBlurMatchesPresets() {
        assertEquals(GlassPresets.button().body.blur, GlassTintTables.blur(GlassTintPreset.Button, 10, false), tol)
        assertEquals(GlassPresets.tabBar().body.blur, GlassTintTables.blur(GlassTintPreset.TabBar, 10, false), tol)
        assertEquals(GlassPresets.searchField().body.blur, GlassTintTables.blur(GlassTintPreset.Search, 10, false), tol)
        assertEquals(GlassPresets.panel(r).body.blur, GlassTintTables.blur(GlassTintPreset.Panel, 10, false), tol)
        assertEquals(GlassPresets.sheetPanel(r).body.blur, GlassTintTables.blur(GlassTintPreset.Sheet, 10, false), tol)
        assertEquals(GlassPresets.popover(r).body.blur, GlassTintTables.blur(GlassTintPreset.Popover, 10, false), tol)
        for (d in booleanArrayOf(false, true)) {
            assertEquals(GlassPresets.dialog(d, r).body.blur, GlassTintTables.blur(GlassTintPreset.Dialog, 10, d), tol)
        }
    }

    @Test
    fun stepBlurFollowsTable() {
        for (s in 0..GlassTintSteps) {
            assertEquals(GlassTintTables.blur(GlassTintPreset.Panel, s, true), GlassPresets.panel(r, s, true).body.blur, tol)
            assertEquals(GlassTintTables.blur(GlassTintPreset.Popover, s, false), GlassPresets.popover(r, s, false).body.blur, tol)
        }
        assertNotNull(GlassPresets.panel(r, 0, false).body.adjust)
        assertNull(GlassPresets.popover(r, 10, false).body.lens)
    }

    @Test
    fun radiusStepSpecsDistinct() {
        val c = CornerRadii(16f, 16f, 16f, 16f)
        val specs = listOf(
            GlassPresets.panel(c, 3, false), GlassPresets.panel(c, 4, false), GlassPresets.panel(c, 3, true),
            GlassPresets.panel(CornerRadii(17f, 16f, 16f, 16f), 3, false), GlassPresets.panel(CornerRadii(16f, 17f, 16f, 16f), 3, false),
            GlassPresets.panel(CornerRadii(16f, 16f, 17f, 16f), 3, false), GlassPresets.panel(CornerRadii(16f, 16f, 16f, 17f), 3, false),
            GlassPresets.panel(GlassPresets.capsuleShape(), 3, false),
        )
        for (a in specs.indices) for (b in a + 1 until specs.size) assertNotSame(specs[a], specs[b])
        assertSame(specs[0], GlassPresets.panel(c, 3, false))
    }

    @Test
    fun subIntegerRadiiDoNotCollide() {
        val a = CornerRadii(12.5f, 12.5f, 12.5f, 12.5f)
        val b = CornerRadii(13f, 13f, 13f, 13f)
        assertNotSame(GlassPresets.panel(a, 5, false), GlassPresets.panel(b, 5, false))
        val sa = CornerRadii(10.667f, 10.667f, 10.667f, 10.667f)
        val sb = CornerRadii(11.333f, 11.333f, 11.333f, 11.333f)
        assertNotSame(GlassPresets.sheetPanel(sa, 5, false), GlassPresets.sheetPanel(sb, 5, false))
        assertEquals(10.667f, GlassPresets.sheetPanel(sa, 5, false).shape.tl)
        assertEquals(11.333f, GlassPresets.sheetPanel(sb, 5, false).shape.tl)
    }
}
