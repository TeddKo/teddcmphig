package io.tedd.cmp.hig.glass.body

import androidx.compose.ui.geometry.Size
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.math.adjustMatrix
import io.tedd.cmp.hig.glass.math.blurSigma
import io.tedd.cmp.hig.glass.model.Adjust
import io.tedd.cmp.hig.glass.model.Lens
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EffectChainKeyTest {
    private val factory = FakeFactory()
    private val masks = FakeMasks()
    private val state = EffectChainState(factory, masks)
    private val size = Size(300f, 200f)

    @Test
    fun firstUpdate_buildsOnce() {
        assertTrue(state.update(spec(), size, 2f, false))
        assertEquals("effect#1", state.effect)
        assertEquals(1, factory.plans.size)
    }

    @Test
    fun sameQuantizedKey_returnsFalse() {
        state.update(spec(blur = 8f), size, 2f, false)
        assertFalse(state.update(spec(blur = 8.1f), size, 2f, false))
        assertEquals(1, factory.plans.size)
    }

    @Test
    fun differentQuantizedKey_rebuilds() {
        state.update(spec(blur = 8f), size, 2f, false)
        assertTrue(state.update(spec(blur = 9f), size, 2f, false))
        assertEquals("effect#2", state.effect)
    }

    @Test
    fun sizeDensityRtlChange_rebuild() {
        state.update(spec(), size, 2f, false)
        assertTrue(state.update(spec(), Size(300f, 210f), 2f, false))
        assertTrue(state.update(spec(), Size(300f, 210f), 3f, false))
        assertTrue(state.update(spec(), Size(300f, 210f), 3f, true))
        assertEquals(4, factory.plans.size)
    }

    @Test
    fun sustainedDrag_120frames_zeroRebuild() {
        val s = spec()
        state.update(s, size, 2f, false)
        for (i in 0 until 120) assertFalse(state.update(s, size, 2f, false))
        for (i in 0 until 120) assertFalse(state.update(spec(), size, 2f, false))
        assertEquals(1, factory.plans.size)
    }

    @Test
    fun maskBecomesExact_rebuildsOnce() {
        masks.exactBits = 0
        state.update(spec(), size, 2f, false)
        assertFalse(state.update(spec(), size, 2f, false))
        masks.exactBits = 15
        assertTrue(state.update(spec(), size, 2f, false))
        assertFalse(state.update(spec(), size, 2f, false))
        assertEquals(2, factory.plans.size)
    }

    @Test
    fun degenerateSize_noEffect() {
        for (bad in listOf(Size(0f, 10f), Size(10f, -1f), Size(Float.NaN, 10f), Size(Float.POSITIVE_INFINITY, 10f))) {
            assertFalse(state.update(spec(), bad, 2f, false))
            assertNull(state.effect)
        }
        assertEquals(0, factory.plans.size)
    }

    @Test
    fun release_dropsEffect() {
        state.update(spec(), size, 2f, false)
        state.release()
        assertNull(state.effect)
        assertTrue(state.update(spec(), size, 2f, false))
    }

    @Test
    fun plan_fullChainOrder_colorBlurLens() {
        state.update(spec(), size, 2f, false)
        val plan = factory.plans.single()
        assertEquals(listOf(ChainStage.Color, ChainStage.Blur, ChainStage.LensMask), plan.stages)
        assertEquals(blurSigma(16f), plan.blurSigma)
    }

    @Test
    fun plan_colorMatrix_normalizedOffsets() {
        state.update(spec(adjust = Adjust(0.2f, 0.5f, 1.5f)), size, 2f, false)
        assertContentEquals(adjustMatrix(0.2f, 0.5f, 1.5f), factory.plans.single().colorMatrix)
    }

    @Test
    fun plan_noopColorAndNoBlur_skipped() {
        state.update(spec(adjust = Adjust(0f, 1f, 1f), blur = 0f), size, 2f, false)
        val plan = factory.plans.single()
        assertEquals(listOf(ChainStage.LensMask), plan.stages)
        assertNull(plan.colorMatrix)
        assertEquals(0f, plan.blurSigma)
    }

    @Test
    fun plan_lensNull_stillEndsWithMaskIdentity() {
        state.update(spec(lens = null), size, 2f, false)
        val plan = factory.plans.single()
        assertEquals(ChainStage.LensMask, plan.stages.last())
        assertEquals(0f, plan.uniforms.lens[0])
        assertEquals(0f, plan.uniforms.lens[1])
    }

    @Test
    fun plan_inactiveLens_identity() {
        state.update(spec(lens = Lens(0f, 20f, 0f, true)), size, 2f, false)
        assertEquals(0f, factory.plans.single().uniforms.dispersion)
        assertEquals(ChainStage.LensMask, factory.plans.single().stages.last())
    }

    @Test
    fun plan_oneShaderPerNode() {
        val s = spec()
        state.update(s, size, 2f, false)
        state.update(s, size, 2f, false)
        assertEquals(1, factory.plans.count { it.stages.contains(ChainStage.LensMask) })
    }

    @Test
    fun uniforms_radiiPxClampedAndRtlSwapped() {
        val u = LensUniforms()
        u.fill(spec(shape = CornerRadii(10f, 20f, 30f, 400f)), 300, 200, 2f, false, CornerMaskSlots(), 0f)
        assertContentEquals(floatArrayOf(20f, 40f, 60f, 100f), u.radii)
        u.fill(spec(shape = CornerRadii(10f, 20f, 30f, 40f)), 300, 200, 2f, true, CornerMaskSlots(), 0f)
        assertContentEquals(floatArrayOf(40f, 20f, 80f, 60f), u.radii)
        assertContentEquals(floatArrayOf(150f, 100f), u.halfSize)
    }

    @Test
    fun uniforms_lensPxAndDispersion() {
        val u = LensUniforms()
        u.fill(spec(lens = Lens(10f, 20f, 1f, true)), 300, 200, 2f, false, CornerMaskSlots(), 0f)
        assertContentEquals(floatArrayOf(20f, 40f, 1f), u.lens)
        assertEquals(1f, u.dispersion)
    }

    @Test
    fun uniforms_footprintsFromSlots_missingBitmapIsZero() {
        val slots = CornerMaskSlots()
        masks.invoke(Size(300f, 200f), CornerRadii(0f, 0f, 0f, 0f), slots)
        slots.bitmap[1] = null
        val u = LensUniforms()
        u.fill(spec(), 300, 200, 2f, false, slots, 0f)
        assertContentEquals(floatArrayOf(16f, 16f, 0f, 0f, 16f, 16f, 16f, 16f), u.footprints)
    }
}
