package io.tedd.cmp.hig.glass.shape

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ContinuousOutlineTest {
    private fun assertPoint(p: DoubleArray, index: Int, x: Double, y: Double) {
        assertEquals(x, p[index * 2], 1e-8, "P$index.x")
        assertEquals(y, p[index * 2 + 1], 1e-8, "P$index.y")
    }

    @Test
    fun kappa_matchesSpecValues() {
        assertEquals(0.998519238, transitionCurvature(0.0), 1e-9)
        assertEquals(1.061026186, transitionCurvature(1.0 / 3.0), 1e-9)
        assertEquals(1.104750334, transitionCurvature(2.0 / 3.0), 1e-9)
    }

    @Test
    fun controlPoints_bothSidesExtended() {
        val p = cornerControlPoints(1.0, 1.0)
        assertPoint(p, 0, -0.666666667, 0.0)
        assertPoint(p, 1, -0.096298356, 0.0)
        assertPoint(p, 2, 0.180051874, 0.0)
        assertPoint(p, 3, 0.413444640, 0.096674449)
        assertPoint(p, 4, 0.635154564, 0.188509707)
        assertPoint(p, 5, 0.811490293, 0.364845436)
        assertPoint(p, 6, 0.903325551, 0.586555360)
        assertPoint(p, 7, 1.0, 0.819948126)
        assertPoint(p, 8, 1.0, 1.096298356)
        assertPoint(p, 9, 1.0, 1.666666667)
    }

    @Test
    fun controlPoints_noExtension() {
        val p = cornerControlPoints(0.0, 0.0)
        assertPoint(p, 0, 0.0, 0.0)
        assertPoint(p, 3, 0.382202326, 0.075799003)
        assertPoint(p, 4, 0.627499666, 0.177404488)
        assertPoint(p, 9, 1.0, 1.0)
    }

    @Test
    fun controlPoints_asymmetricExtension() {
        val p = cornerControlPoints(1.0, 0.0)
        assertPoint(p, 4, 0.663991352, 0.200454295)
        assertPoint(p, 5, 0.835376866, 0.403357251)
    }

    @Test
    fun controlPoints_capsuleAbsoluteExample() {
        val r = 14.0
        val p = cornerControlPoints(1.0, 0.0)
        val w = 64.0
        assertEquals(40.6667, w - r + p[0] * r, 1e-4)
        assertEquals(48.6518, w - r + p[2] * r, 1e-4)
        assertEquals(55.7882, w - r + p[6] * r, 1e-4)
        assertEquals(1.3534, p[7] * r, 1e-4)
        assertEquals(62.9388, w - r + p[12] * r, 1e-4)
        assertEquals(14.0, p[19] * r, 1e-9)
    }

    @Test
    fun footprint_isRadiusTimesOnePlusTwoThirdsT() {
        assertEquals(310f, cornerFootprint(186f, 1f), 0.01f)
        assertEquals(186f, cornerFootprint(186f, 0f), 0.001f)
        assertEquals(0f, cornerFootprint(0f, 1f))
    }

    @Test
    fun extension_clampsToUnitRange() {
        assertEquals(1f, cornerExtension(10f, 200f))
        assertEquals(0f, cornerExtension(10f, 10f))
        assertEquals(0f, cornerExtension(10f, 5f))
        assertEquals(0.5f, cornerExtension(10f, 15f), 1e-6f)
        assertEquals(0f, cornerExtension(0f, 100f))
    }

    @Test
    fun maxDeviationFromCircularArc_isConfirmed() {
        assertEquals(0.016324938, maxArcDeviation(1.0, 1.0), 1e-6)
        assertEquals(0.016324938, maxArcDeviation(1.0, 0.0), 1e-6)
        assertEquals(0.000320778, maxArcDeviation(0.0, 0.0), 1e-6)
        assertTrue(maxArcDeviation(0.5, 0.5) < maxArcDeviation(1.0, 1.0))
    }

    @Test
    fun outlineSegments_specExampleAndClosed() {
        val segs = continuousOutlineSegments(300f, 200f, 24f, 24f, 24f, 24f)
        assertEquals(260f, segs[0], 1e-3f)
        assertEquals(0f, segs[1], 1e-3f)
        val n = segs.size
        assertEquals(segs[0], segs[n - 2], 1e-3f)
        assertEquals(segs[1], segs[n - 1], 1e-3f)
        assertEquals(2 + 6 * 16, n)
    }

    @Test
    fun outlineSegments_passesThroughSpecCapsulePoints() {
        val segs = continuousOutlineSegments(64f, 28f, 14f, 14f, 14f, 14f)
        assertEquals(40.6667f, segs[0], 1e-3f)
        assertEquals(0f, segs[1], 1e-3f)
        assertEquals(48.6518f, segs[2], 1e-3f)
        assertEquals(64f, segs[2 + 6 * 2 + 4], 1e-3f)
        assertEquals(14f, segs[2 + 6 * 2 + 5], 1e-3f)
        assertTrue(segs.none { it.isNaN() })
    }

    @Test
    fun outlineKind_special() {
        assertEquals(OutlineKind.Rect, outlineKind(300f, 200f, 0f, 0f, 0f, 0f))
        assertEquals(OutlineKind.Circle, outlineKind(100f, 100f, 50f, 50f, 50f, 50f))
        assertEquals(OutlineKind.Circle, outlineKind(100f, 100f, 80f, 80f, 80f, 80f))
        assertEquals(OutlineKind.Path, outlineKind(100f, 80f, 40f, 40f, 40f, 40f))
        assertEquals(OutlineKind.Path, outlineKind(100f, 100f, 50f, 50f, 50f, 40f))
        assertEquals(OutlineKind.Empty, outlineKind(0f, 10f, 1f, 1f, 1f, 1f))
        assertEquals(OutlineKind.Empty, outlineKind(-5f, 10f, 1f, 1f, 1f, 1f))
        assertEquals(OutlineKind.Empty, outlineKind(Float.NaN, 10f, 1f, 1f, 1f, 1f))
    }

    @Test
    fun outlineSegments_zeroRadiusCornerCollapsesToVertex() {
        val segs = continuousOutlineSegments(100f, 100f, 0f, 20f, 20f, 20f)
        assertTrue(segs.none { it.isNaN() })
        val n = segs.size
        assertEquals(98, n)
        assertEquals(segs[0], segs[n - 2], 1e-3f)
        assertEquals(segs[1], segs[n - 1], 1e-3f)
        val tlCurve = 2 + 6 * 12
        for (i in 0 until 3) {
            assertEquals(0f, segs[tlCurve + 6 * i + 4], 1e-4f)
            assertEquals(0f, segs[tlCurve + 6 * i + 5], 1e-4f)
        }
    }
}
