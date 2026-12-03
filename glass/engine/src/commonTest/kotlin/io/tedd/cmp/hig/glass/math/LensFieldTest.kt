package io.tedd.cmp.hig.glass.math

import androidx.compose.ui.geometry.Offset
import io.tedd.cmp.hig.glass.model.RadialField
import kotlin.math.abs
import kotlin.math.max
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LensFieldTest {
    private val capsule = CornerRadii(20f, 20f, 20f, 20f)

    private fun near(expected: Float, actual: Float, eps: Float = 1e-4f) =
        assertTrue(abs(expected - actual) <= eps, "expected=$expected actual=$actual")

    @Test
    fun selectRadius_quadrants() {
        val r = CornerRadii(1f, 2f, 3f, 4f)
        assertEquals(1f, selectRadius(-1f, -1f, r))
        assertEquals(2f, selectRadius(1f, -1f, r))
        assertEquals(3f, selectRadius(1f, 1f, r))
        assertEquals(4f, selectRadius(-1f, 1f, r))
        assertEquals(2f, selectRadius(0f, 0f, r))
    }

    @Test
    fun clampRadii_limitsToHalfMinDim() {
        val c = clampRadii(CornerRadii(72f, 300f, -5f, 0f), 300f, 200f)
        assertEquals(CornerRadii(72f, 100f, 0f, 0f), c)
    }

    @Test
    fun signedDistance_specValues() {
        near(-20f, signedDistance(0f, 0f, 50f, 20f, 20f))
        near(0f, signedDistance(50f, 0f, 50f, 20f, 20f))
        near(-10f, signedDistance(40f, 0f, 50f, 20f, 20f))
    }

    @Test
    fun lensOffset_specValues() {
        val a = lensOffset(45f, 0f, 50f, 20f, capsule, 10f, 20f, 0f)
        near(-2.679492f, a.x, 1e-5f)
        near(0f, a.y)
        val b = lensOffset(50f, 0f, 50f, 20f, capsule, 10f, 20f, 0f)
        near(-20f, b.x)
        assertEquals(Offset.Zero, lensOffset(40f, 0f, 50f, 20f, capsule, 10f, 20f, 0f))
    }

    @Test
    fun lensOffset_negativeAmountSamplesOutward() {
        val a = lensOffset(45f, 0f, 50f, 20f, capsule, 10f, -20f, 0f)
        near(2.679492f, a.x, 1e-5f)
        near(20f, lensOffset(50f, 0f, 50f, 20f, capsule, 10f, -20f, 0f).x)
        assertEquals(Offset.Zero, lensOffset(45f, 0f, 50f, 20f, capsule, 10f, 0f, 0f))
    }

    @Test
    fun lensOffset_normalOnTopEdge() {
        val o = lensOffset(0f, -15f, 50f, 20f, capsule, 10f, 20f, 0f)
        near(0f, o.x)
        assertTrue(o.y > 0f)
    }

    @Test
    fun lensOffset_degenerateIsZero() {
        assertEquals(Offset.Zero, lensOffset(1f, 1f, 0f, 20f, capsule, 10f, 20f, 0f))
        assertEquals(Offset.Zero, lensOffset(1f, 1f, 50f, -1f, capsule, 10f, 20f, 0f))
        assertEquals(Offset.Zero, lensOffset(Float.NaN, 1f, 50f, 20f, capsule, 10f, 20f, 0f))
        assertEquals(Offset.Zero, lensOffset(45f, 0f, 50f, 20f, capsule, 0f, 20f, 0f))
        assertEquals(Offset.Zero, lensOffset(45f, 0f, 50f, 20f, capsule, 10f, 0f, 0f))
    }

    @Test
    fun lensOffset_centerBiasPointsOutward() {
        val o = lensOffset(45f, 10f, 50f, 20f, capsule, 10f, 20f, 1f)
        val noBias = lensOffset(45f, 10f, 50f, 20f, capsule, 10f, 20f, 0f)
        assertTrue(o.y != noBias.y)
    }

    @Test
    fun fold_specValues() {
        near(0.553f * 10f, foldDepth(10f, 20f), 1e-2f)
        near(0.764f * 10f, foldMinDepth(10f, 20f), 1e-2f)
        near(0.5528f, foldDepth(1f, 2f), 1e-3f)
        near(0.7639f, foldMinDepth(1f, 2f), 1e-3f)
    }

    @Test
    fun dispersionKappa_spec() {
        near(0.25f, dispersionKappa(25f, 10f, 50f, 20f))
    }

    @Test
    fun dispersionWeights_channelsSumToOne() {
        val w = dispersionWeights()
        assertEquals(4, w.size)
        val sums = floatArrayOf(1f, 1f, 1f, 1f)
        for (c in 0 until 4) {
            assertEquals(7, w[c].size)
            near(if (c == 3) 1f else sums[c], w[c].sum(), 1e-5f)
        }
        near(2f / 7f, w[0][0])
        near(1f / 3f, w[2][6])
    }

    @Test
    fun dispersionTaps_approximateSevenTapEdgeResponseWithinOneSixth() {
        val j = dispersionTapJ()
        val tap = dispersionTapWeights()
        val ref = dispersionWeights()
        val grid = floatArrayOf(-1f, -2f / 3f, -1f / 3f, 0f, 1f / 3f, 2f / 3f, 1f)
        var worst = 0f
        for (ch in 0 until 3) {
            near(1f, tap.sumOf { it[ch].toDouble() }.toFloat(), 1e-5f)
            for (x in grid) {
                var a = 0f
                for (k in j.indices) if (j[k] <= x + 1e-4f) a += tap[k][ch]
                var r = 0f
                for (k in grid.indices) if (grid[k] <= x + 1e-4f) r += ref[ch][grid.size - 1 - k]
                worst = max(worst, abs(a - r))
            }
        }
        assertTrue(worst <= 1f / 6f + 1e-4f, "worst=$worst")
    }

    @Test
    fun blurSigma_specValues() {
        near(14.3564f, blurSigma(24f), 1e-3f)
        near(42.0692f, blurSigma(72f), 1e-3f)
        assertEquals(0f, blurSigma(0f))
        assertEquals(0f, blurSigma(-3f))
    }

    private fun apply(m: FloatArray, r: Float, g: Float, b: Float): FloatArray {
        val out = FloatArray(3)
        for (i in 0 until 3) out[i] = m[i * 5] * r + m[i * 5 + 1] * g + m[i * 5 + 2] * b + m[i * 5 + 4]
        return out
    }

    @Test
    fun adjustMatrix_specValues() {
        val sat = adjustMatrix(0f, 1f, 1.5f)
        assertEquals(20, sat.size)
        val gray = apply(sat, 0.5f, 0.5f, 0.5f)
        for (v in gray) near(0.5f, v)
        val red = apply(sat, 1f, 0f, 0f)
        near(1.3935f, red[0])
        near(-0.1065f, red[1])
        near(-0.1065f, red[2])
        val bright = apply(adjustMatrix(0.2f, 1f, 1.5f), 0.5f, 0.5f, 0.5f)
        for (v in bright) near(0.7f, v)
        val contrast = apply(adjustMatrix(0f, 0.5f, 1f), 0f, 0f, 0f)
        for (v in contrast) near(0.25f, v)
        near(1f, sat[18])
        near(0f, sat[15])
    }

    @Test
    fun bandHalfWidth_capsule() {
        near(40f, bandHalfWidth(0f, 50f, 20f, 20f, 10f))
        near(36f, bandHalfWidth(8f, 50f, 20f, 20f, 10f))
        assertTrue(bandHalfWidth(-15f, 50f, 20f, 20f, 10f) < 0f)
    }

    @Test
    fun bandHalfWidth_depthBeyondRadius() {
        near(120f, bandHalfWidth(0f, 150f, 100f, 24f, 30f))
        near(120f, bandHalfWidth(70f, 150f, 100f, 24f, 30f))
        assertTrue(bandHalfWidth(-75f, 150f, 100f, 24f, 30f) < 0f)
    }

    private fun knots(vararg v: Float) = FloatArray(RadialField.Knots).also { v.copyInto(it) }

    private fun field(
        shift: FloatArray = knots(-4f, 0f, 4f, 2f),
        splitX: FloatArray = FloatArray(RadialField.Knots),
        splitY: FloatArray = FloatArray(RadialField.Knots),
        blur: FloatArray = FloatArray(RadialField.Knots),
        scaleX: Float = 1f,
        scaleY: Float = 1f,
    ) = RadialField(1f, shift, splitX, splitY, blur, scaleX, scaleY)

    @Test
    fun fieldLookup_interpolatesBetweenKnots() {
        val t = knots(-4f, 0f, 4f, 2f)
        near(-4f, fieldLookup(t, 1f, 0f))
        near(-2f, fieldLookup(t, 1f, 0.5f))
        near(4f, fieldLookup(t, 1f, 2f))
        near(3f, fieldLookup(t, 1f, 2.5f))
    }

    @Test
    fun fieldLookup_crossesZeroBetweenKnots() {
        val t = knots(-4f, 0f, 4f)
        near(0f, fieldLookup(t, 1f, 1f))
        assertTrue(fieldLookup(t, 1f, 0.9f) < 0f)
        assertTrue(fieldLookup(t, 1f, 1.1f) > 0f)
    }

    @Test
    fun fieldLookup_clampsNegativeAndFadesToZeroPastLastKnot() {
        val t = FloatArray(4) { 5f }
        near(5f, fieldLookup(t, 2f, -3f))
        near(2.5f, fieldLookup(t, 2f, 7f))
        near(0f, fieldLookup(t, 2f, 8f))
        near(0f, fieldLookup(t, 2f, 100f))
        near(0f, fieldLookup(t, 0f, 1f))
        near(0f, fieldLookup(t, 1f, Float.NaN))
    }

    @Test
    fun lensNormal_pointsOutwardOnStraightAndCurvedSections() {
        val flat = lensNormal(0f, -20f, 50f, 20f, 20f)
        near(0f, flat.x)
        near(-1f, flat.y)
        val end = lensNormal(-50f, 0f, 50f, 20f, 20f)
        near(-1f, end.x)
        near(0f, end.y)
        assertEquals(Offset.Zero, lensNormal(0f, 0f, 50f, 20f, 20f))
    }

    @Test
    fun radialTerms_negativeShiftAtRimSamplesInward() {
        val t = radialTerms(-50f, 0f, 50f, 20f, capsule, field(), 1f, 1f)
        near(4f, t.shift.x)
        near(0f, t.shift.y)
    }

    @Test
    fun radialTerms_positiveShiftPastCrossingSamplesOutward() {
        val t = radialTerms(-48f, 0f, 50f, 20f, capsule, field(), 1f, 1f)
        near(-4f, t.shift.x)
    }

    @Test
    fun radialTerms_centerScaleAddsLinearTermBeyondTable() {
        val f = field(shift = FloatArray(RadialField.Knots), scaleX = 1.02f, scaleY = 1.045f)
        val t = radialTerms(10f, 5f, 50f, 20f, capsule, f, 1f, 1f)
        near(0.2f, t.shift.x)
        near(0.225f, t.shift.y)
    }

    @Test
    fun radialTerms_gainScalesEverythingAndZeroDisables() {
        val f = field(scaleX = 1.02f, scaleY = 1.045f)
        val full = radialTerms(-50f, 0f, 50f, 20f, capsule, f, 1f, 1f)
        val half = radialTerms(-50f, 0f, 50f, 20f, capsule, f, 1f, 0.5f)
        near(full.shift.x / 2f, half.shift.x)
        assertEquals(Offset.Zero, radialTerms(-50f, 0f, 50f, 20f, capsule, f, 1f, 0f).shift)
    }

    @Test
    fun radialTerms_densityScalesTableAndStepTogether() {
        val t = radialTerms(-100f, 0f, 100f, 40f, CornerRadii(40f, 40f, 40f, 40f), field(), 2f, 1f)
        near(8f, t.shift.x)
        val mid = radialTerms(-97f, 0f, 100f, 40f, CornerRadii(40f, 40f, 40f, 40f), field(), 2f, 1f)
        near(-4f, mid.shift.x)
    }

    @Test
    fun radialTerms_splitIsSwappedAxesOfNormal() {
        val f = field(splitX = knots(6f, 6f), splitY = knots(3f, 3f))
        val top = radialTerms(0f, -20f, 50f, 20f, capsule, f, 1f, 1f)
        near(-6f, top.split.x)
        near(0f, top.split.y)
        val end = radialTerms(-50f, 0f, 50f, 20f, capsule, f, 1f, 1f)
        near(0f, end.split.x)
        near(-3f, end.split.y)
    }

    @Test
    fun radialTerms_sigmaIsBlurTableTimesGainAndDensity() {
        val f = field(blur = knots(1.5f, 1.5f))
        near(1.5f, radialTerms(-50f, 0f, 50f, 20f, capsule, f, 1f, 1f).sigma)
        near(3f, radialTerms(-100f, 0f, 100f, 40f, CornerRadii(40f, 40f, 40f, 40f), f, 2f, 1f).sigma)
        near(0.75f, radialTerms(-50f, 0f, 50f, 20f, capsule, f, 1f, 0.5f).sigma)
    }
}
