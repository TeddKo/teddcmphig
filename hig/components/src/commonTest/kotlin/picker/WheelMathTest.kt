package picker

import io.tedd.cmp.hig.components.picker.WheelMath
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WheelMathTest {
    @Test fun zeroVelocitySnapsToNearestRow() {
        assertEquals(3, WheelMath.snapTarget(3.4f, 0f, 10, false))
        assertEquals(4, WheelMath.snapTarget(3.6f, 0f, 10, false))
    }

    @Test fun flingProjectsDecayDistanceThenRounds() {
        val rows = 5f
        val v = rows * WheelMath.DecayRate
        assertEquals(10, WheelMath.snapTarget(5f, v, 100, false))
        assertEquals(0, WheelMath.snapTarget(5f, -v, 100, false))
    }

    @Test fun nonCyclicClampsToRange() {
        assertEquals(9, WheelMath.snapTarget(8f, 1000f, 10, false))
        assertEquals(0, WheelMath.snapTarget(1f, -1000f, 10, false))
        assertEquals(0f, WheelMath.clampPosition(-0.7f, 10, false))
        assertEquals(9f, WheelMath.clampPosition(12f, 10, false))
    }

    @Test fun cyclicKeepsUnboundedTargetAndWrapsIndex() {
        assertEquals(-3, WheelMath.snapTarget(0f, -3f * WheelMath.DecayRate, 10, true))
        assertEquals(7, WheelMath.indexAt(-3f, 10, true))
        assertEquals(2, WheelMath.indexAt(12.4f, 10, true))
        assertEquals(9, WheelMath.indexAt(40f, 10, false))
    }

    @Test fun shortestCyclicDelta() {
        assertEquals(-2, WheelMath.cyclicDelta(from = 1, to = 9, n = 10))
        assertEquals(3, WheelMath.cyclicDelta(from = 9, to = 2, n = 10))
    }

    @Test fun projectionMatchesNativeMeasurements() {
        val p0 = WheelMath.project(0f)
        assertEquals(0f, p0.offsetDp, 1e-4f)
        assertEquals(1f, p0.scaleY, 1e-4f)
        // iOS 26.5 UIPickerView: 이웃 행 중심 Δ 31.3 / 58.3 / 77.6 / 87.3 pt, 세로 비율 .945 / .734 / .454 / .142
        listOf(1f to 31.3f, 2f to 58.3f, 3f to 77.6f, 4f to 87.3f).forEach { (d, y) ->
            assertTrue(abs(WheelMath.project(d).offsetDp - y) < 1.2f, "d=$d")
            assertEquals(WheelMath.project(d).offsetDp, -WheelMath.project(-d).offsetDp, 1e-4f)
        }
        assertTrue(abs(WheelMath.project(2f).scaleY - 0.734f) < 0.03f)
        assertTrue(abs(WheelMath.project(4f).scaleY - 0.142f) < 0.03f)
        assertEquals(false, WheelMath.project(6f).visible)
    }
}
