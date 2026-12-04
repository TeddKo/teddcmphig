package io.tedd.cmp.hig.glass.model

import androidx.compose.ui.graphics.Color
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.source.GlassSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class GlassSpecTest {
    private fun spec(
        shape: CornerRadii = CornerRadii(24f, 24f, 24f, 24f),
        adjust: Adjust? = Adjust(0f, 1f, 1.5f),
        blur: Float = 8f,
        lens: Lens? = Lens(10f, 20f, 0f, false),
        shadow: Shadow? = null,
    ) = GlassSpec(shape, BodyEffects(adjust, blur, lens), null, shadow, null)

    @Test
    fun key_sameWithinQuantization() {
        val base = spec(blur = 8f).quantizedKey(2f, false)
        assertEquals(base, spec(blur = 8.1f).quantizedKey(2f, false))
        assertNotEquals(base, spec(blur = 8.3f).quantizedKey(2f, false))
    }

    @Test
    fun key_radiusQuantizedTo2px() {
        val base = spec(shape = CornerRadii(24f, 24f, 24f, 24f)).quantizedKey(2f, false)
        assertEquals(base, spec(shape = CornerRadii(24.4f, 24f, 24f, 24f)).quantizedKey(2f, false))
        assertNotEquals(base, spec(shape = CornerRadii(25.5f, 24f, 24f, 24f)).quantizedKey(2f, false))
    }

    @Test
    fun key_densityAndRtlChangeKey() {
        val s = spec(shape = CornerRadii(10f, 20f, 30f, 40f))
        assertNotEquals(s.quantizedKey(2f, false), s.quantizedKey(3f, false))
        assertNotEquals(s.quantizedKey(2f, false), s.quantizedKey(2f, true))
    }

    @Test
    fun key_rtlSwapsRadii() {
        val ltr = spec(shape = CornerRadii(10f, 20f, 30f, 40f)).quantizedKey(1f, false)
        val rtl = spec(shape = CornerRadii(20f, 10f, 40f, 30f)).quantizedKey(1f, true)
        assertEquals(ltr.radii, rtl.radii)
        assertEquals(CornerKey(5, 10, 15, 20), ltr.radii)
    }

    @Test
    fun key_noOpEffectsCountZero() {
        val none = spec(adjust = Adjust(0f, 1f, 1f), blur = 0f, lens = null).quantizedKey(2f, false)
        assertEquals(0, none.effectCount)
        assertEquals(none, spec(adjust = null, blur = 0f, lens = null).quantizedKey(2f, false))
        assertEquals(3, spec().quantizedKey(2f, false).effectCount)
        assertEquals(0, spec(adjust = null, blur = 0f, lens = Lens(0f, 20f, 0f, false)).quantizedKey(2f, false).effectCount)
    }

    @Test
    fun key_shadowColorAndAlphaQuantized() {
        val a = spec(shadow = Shadow(24f, 0f, 4f, Color.Transparent, 1f)).quantizedKey(2f, false)
        val b = spec(shadow = Shadow(24f, 0f, 4f, Color.Transparent, 1.004f)).quantizedKey(2f, false)
        val c = spec(shadow = Shadow(24f, 0f, 4f, Color.Transparent, 0.5f)).quantizedKey(2f, false)
        assertEquals(a, b)
        assertNotEquals(a, c)
    }

    private val page = GlassSource()
    private val track = GlassSource()

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

    private val toggleSources = GlassSources(
        listOf(
            SourceLayer(page, null),
            SourceLayer(track) { pi ->
                scaleX = lerp(2f / 3f, 0.75f, pi)
                scaleY = lerp(0f, 0.75f, pi)
            },
        ),
        Color.Transparent,
    )

    @Test
    fun variants_piIndependentSpecGivesOne() {
        val panel: (Float) -> GlassSpec? = { spec(blur = 4f, lens = Lens(16f, 32f, 0f, false)) }
        val v = snapshotVariants(panel, GlassSources(listOf(SourceLayer(page, null)), Color.Transparent))
        assertEquals(1, v.size)
        assertEquals(0f, v[0].pi)
    }

    @Test
    fun variants_toggleGivesTwoAndReflectsTrackScale() {
        val toggle: (Float) -> GlassSpec? = { pi -> spec(blur = 8f * (1f - pi), lens = Lens(5f * pi, 10f * pi, 0f, true)) }
        val v = snapshotVariants(toggle, toggleSources)
        assertEquals(2, v.size)
        assertEquals(0f, v[0].pi)
        assertEquals(1f, v[1].pi)
        assertEquals(0.75f, v[1].key.layers[1].scaleY)
        assertEquals(0f, v[0].key.layers[1].scaleY)
        assertEquals(8f, v[0].key.blur)
        assertEquals(0f, v[1].key.blur)
    }

    @Test
    fun variants_transformOnlyDifferenceGivesTwo() {
        val v = snapshotVariants({ spec(blur = 4f) }, toggleSources)
        assertEquals(2, v.size)
    }

    @Test
    fun variants_lensOnlyDifferenceGivesOne() {
        val v = snapshotVariants({ pi -> spec(lens = Lens(10f * pi, 20f * pi, 0f, false)) },
            GlassSources(listOf(SourceLayer(page, null)), Color.Transparent))
        assertEquals(1, v.size)
    }

    @Test
    fun variants_nullSpecGivesEmpty() {
        assertTrue(snapshotVariants({ null }, toggleSources).isEmpty())
    }

    @Test
    fun key_dispersionGainChangesKeyOnlyWhenDispersionOn() {
        val on1 = spec(lens = Lens(10f, 20f, 0f, true)).quantizedKey(2f, false)
        val on3 = spec(lens = Lens(10f, 20f, 0f, true, dispersionGain = 3f)).quantizedKey(2f, false)
        assertNotEquals(on1, on3)
        val off1 = spec(lens = Lens(10f, 20f, 0f, false)).quantizedKey(2f, false)
        val off3 = spec(lens = Lens(10f, 20f, 0f, false, dispersionGain = 3f)).quantizedKey(2f, false)
        assertEquals(off1, off3)
    }
}
