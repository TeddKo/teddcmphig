package io.tedd.cmp.hig.components.glass

import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.model.Adjust
import io.tedd.cmp.hig.glass.model.Rim
import io.tedd.cmp.hig.glass.model.RimStyle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class GlassPresetsTest {
    private val tol = 1e-5f
    private val colorTol = 0.005f

    private fun assertF(expected: Float, actual: Float, msg: String = "") = assertEquals(expected, actual, tol, msg)

    @Test
    fun toggleThumbAtRestAndPressed() {
        val rest = GlassPresets.toggleThumb(0f)
        assertF(8f, rest.body.blur)
        assertF(0f, checkNotNull(rest.body.lens).depth)
        assertF(0f, checkNotNull(rest.body.lens).amount)
        val press = GlassPresets.toggleThumb(1f)
        assertF(0f, press.body.blur)
        assertF(5f, checkNotNull(press.body.lens).depth)
        assertF(10f, checkNotNull(press.body.lens).amount)
        assertEquals(true, checkNotNull(press.body.lens).dispersion)
        assertEquals(RimStyle.Ambient, checkNotNull(press.rim).style)
        assertF(0.5f / 1.5f, checkNotNull(press.rim).width)
        assertF(0.25f / 1.5f, checkNotNull(press.rim).softness)
        assertF(1f, checkNotNull(press.rim).alpha)
        assertF(0f, checkNotNull(rest.rim).alpha)
        val shadow = checkNotNull(press.shadow)
        assertF(4f, shadow.radius)
        assertF(4f / 6f, shadow.offsetY)
        assertEquals(0.05f, shadow.color.alpha, colorTol)
        val inner = checkNotNull(press.innerShadow)
        assertF(4f, inner.radius)
        assertF(4f, inner.offsetY)
        assertEquals(0.15f, inner.color.alpha, colorTol)
        assertF(1f, inner.alpha)
        assertF(0f, checkNotNull(rest.innerShadow).alpha)
    }

    @Test
    fun toggleThumbBlurFollowsOneMinusPi() {
        assertF(4f, GlassPresets.toggleThumb(0.5f).body.blur)
        assertF(2f, GlassPresets.toggleThumb(0.75f).body.blur)
    }

    @Test
    fun sliderThumbLens() {
        val press = GlassPresets.sliderThumb(1f)
        assertF(7f, checkNotNull(press.body.lens).depth)
        assertF(10f, checkNotNull(press.body.lens).amount)
        assertF(0f, if (checkNotNull(press.body.lens).dispersion) 1f else 0f)
        assertF(8f, GlassPresets.sliderThumb(0f).body.blur)
    }

    @Test
    fun segmentChipKeepsOwnRimAndLensApartFromTabChip() {
        for (pi in listOf(0f, 0.5f, 1f)) {
            val tab = GlassPresets.tabChip(pi)
            val seg = GlassPresets.segmentChip(pi)
            assertF(10f * pi, checkNotNull(seg.body.lens).depth)
            assertF(14f * pi, checkNotNull(seg.body.lens).amount)
            assertEquals(tab.body.copy(lens = null), seg.body.copy(lens = null))
            assertEquals(pi, tab.body.lens?.fieldGain)
            assertEquals(true, tab.body.lens?.field === TabChipField.field)
            assertEquals(false, tab.body.lens?.edgeClamp)
            assertEquals(true, seg.body.lens?.edgeClamp)
            assertEquals(Rim(RimStyle.Lit, 0.5f, 0.25f, pi), seg.rim)
            assertEquals(Rim(RimStyle.LitOver, 1.25f, 0.25f, pi), tab.rim)
            assertEquals(tab.shape, seg.shape)
            assertEquals(null, seg.body.lens?.field)
        }
    }

    @Test
    fun segmentChipShadowsAreIosMeasured() {
        val press = GlassPresets.segmentChip(1f)
        val outer = checkNotNull(press.shadow)
        assertF(6f, outer.radius)
        assertF(5f, outer.offsetY)
        assertEquals(0.1f, outer.color.alpha, 0.005f)
        val inner = checkNotNull(press.innerShadow)
        assertF(3f, inner.radius)
        assertF(6f, inner.offsetY)
        assertEquals(0.07f, inner.color.alpha, 0.005f)
        assertF(0f, checkNotNull(GlassPresets.segmentChip(0f).shadow).alpha)
    }

    @Test
    fun tabChipShadowIsDownwardOnlyWithClearInterior() {
        val press = GlassPresets.tabChip(1f)
        val outer = checkNotNull(press.shadow)
        assertF(6f, outer.radius)
        assertF(7f, outer.offsetY)
        assertF(0f, outer.offsetX)
        assertEquals(0.1f, outer.color.alpha, 0.005f)
        assertNull(press.innerShadow)
        assertNull(GlassPresets.tabChip(0.5f).innerShadow)
        assertTrue(outer.offsetY > outer.radius)
    }

    @Test
    fun chipsHaveNoBlur() {
        for (pi in listOf(0f, 0.5f, 1f)) {
            assertF(0f, GlassPresets.tabChip(pi).body.blur)
            assertF(0f, GlassPresets.segmentChip(pi).body.blur)
        }
        val press = GlassPresets.tabChip(1f)
        assertF(6.1f, checkNotNull(press.body.lens).depth)
        assertF(-3.1f, checkNotNull(press.body.lens).amount)
        assertEquals(true, checkNotNull(press.body.lens).dispersion)
        assertEquals(RimStyle.LitOver, checkNotNull(press.rim).style)
        assertF(1f, checkNotNull(press.shadow).alpha)
        assertF(0f, checkNotNull(GlassPresets.tabChip(0f).shadow).alpha)
    }

    @Test
    fun tabBarAndCopy() {
        val bar = GlassPresets.tabBar()
        assertEquals(Adjust(0f, 1f, 1.5f), bar.body.adjust)
        assertF(2f, bar.body.blur)
        assertF(24f, checkNotNull(bar.body.lens).depth)
        assertF(24f, checkNotNull(bar.body.lens).amount)
        assertEquals(false, checkNotNull(bar.body.lens).dispersion)
        assertNull(bar.innerShadow)
        val barShadow = checkNotNull(bar.shadow)
        assertF(13f, barShadow.radius)
        assertF(10f, barShadow.offsetY)
        assertEquals(0.105f, barShadow.color.alpha, 0.001f)
        assertTrue(barShadow.offsetY > 0.5f * barShadow.radius)
        assertEquals(barShadow, checkNotNull(GlassPresets.tabCopy(1f).shadow).copy(alpha = barShadow.alpha))
        val copy = GlassPresets.tabCopy(1f)
        assertF(24f, checkNotNull(copy.body.lens).depth)
        assertF(0f, checkNotNull(GlassPresets.tabCopy(0f).body.lens).depth)
        assertF(1f, checkNotNull(copy.shadow).alpha)
        assertF(2f, copy.body.blur)
        assertNull(copy.rim)
    }

    @Test
    fun buttonValues() {
        val b = GlassPresets.button()
        assertEquals(Adjust(0f, 1f, 1.5f), b.body.adjust)
        assertF(2f, b.body.blur)
        assertF(12f, checkNotNull(b.body.lens).depth)
        assertF(24f, checkNotNull(b.body.lens).amount)
        assertEquals(RimStyle.Lit, checkNotNull(b.rim).style)
        assertF(24f, checkNotNull(b.shadow).radius)
        assertF(4f, checkNotNull(b.shadow).offsetY)
        assertNull(b.innerShadow)
    }

    @Test
    fun panelValuesMatchReviewM5() {
        val r = CornerRadii(32f, 32f, 32f, 32f)
        val p = GlassPresets.panel(r)
        assertF(4f, p.body.blur)
        assertF(16f, checkNotNull(p.body.lens).depth)
        assertF(32f, checkNotNull(p.body.lens).amount)
        assertF(0f, checkNotNull(p.body.lens).centerBias)
        assertEquals(RimStyle.Flat, checkNotNull(p.rim).style)
        assertEquals(r, p.shape)
    }

    @Test
    fun dialogLightAndDark() {
        val r = CornerRadii(48f, 48f, 48f, 48f)
        val light = GlassPresets.dialog(false, r)
        assertEquals(Adjust(0.2f, 1f, 1.5f), light.body.adjust)
        assertF(16f, light.body.blur)
        assertF(1f, checkNotNull(light.body.lens).centerBias)
        assertF(48f, checkNotNull(light.body.lens).amount)
        val dark = GlassPresets.dialog(true, r)
        assertEquals(Adjust(0f, 1f, 1.5f), dark.body.adjust)
        assertF(8f, dark.body.blur)
    }

    @Test
    fun scrollEdgeIsBlurOnly() {
        assertF(6f, GlassPresets.scrollEdge(false).body.blur)
        assertF(12f, GlassPresets.scrollEdge(true).body.blur)
        assertNull(GlassPresets.scrollEdge(true).body.lens)
    }

    @Test
    fun specsAreMemoizedPerQuantizedPi() {
        assertSame(GlassPresets.toggleThumb(0.3f), GlassPresets.toggleThumb(0.3f))
        assertSame(GlassPresets.toggleThumb(0.3f), GlassPresets.toggleThumb(0.3f + 0.001f))
        assertSame(GlassPresets.tabChip(1f), GlassPresets.tabChip(1.7f))
        assertSame(GlassPresets.tabChip(0f), GlassPresets.tabChip(-0.4f))
        val r = CornerRadii(16f, 16f, 16f, 16f)
        assertSame(GlassPresets.panel(r), GlassPresets.panel(r.copy()))
        assertSame(GlassPresets.dialog(true, r), GlassPresets.dialog(true, r.copy()))
        assertNotNull(GlassPresets.segmentChip(0.5f))
    }

    @Test
    fun surfaceAlphas() {
        assertF(1f, GlassPresets.thumbSurfaceAlpha(0f))
        assertF(0f, GlassPresets.thumbSurfaceAlpha(1f))
        assertF(0.114f, GlassPresets.chipSurfaceAlpha(0f))
        assertF(0f, GlassPresets.chipSurfaceAlpha(1f))
        assertF(0.03f, GlassPresets.chipPressedVeilAlpha(1f))
        assertF(0f, GlassPresets.chipPressedVeilAlpha(0f))
        assertF(0.018f, GlassPresets.tabChipPressedVeilAlpha(1f))
    }
}
