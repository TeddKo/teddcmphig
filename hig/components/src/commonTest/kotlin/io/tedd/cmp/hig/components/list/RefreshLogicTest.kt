package io.tedd.cmp.hig.components.list

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RefreshLogicTest {
    private val dim = refreshDimension(874f)

    private fun near(expected: Float, actual: Float, tol: Float) =
        assertTrue(abs(expected - actual) <= tol, "expected $expected±$tol but was $actual")

    @Test fun dimensionAndTriggerMatchMeasuredIphone() {
        near(866f, dim, 0.01f)
        near(173.2f, refreshTrigger(dim), 0.01f)
    }

    @Test fun triggerNeverShorterThanHoldOnTinyViewport() {
        assertEquals(REFRESH_HOLD, refreshTrigger(refreshDimension(100f)))
    }

    @Test fun fingerMapsOneToOneUpToControlHeightThenRubberBands() {
        assertEquals(0f, refreshPullFromFinger(-5f, dim))
        assertEquals(37f, refreshPullFromFinger(37f, dim))
        assertEquals(60f, refreshPullFromFinger(60f, dim))
        near(173.3f, refreshPullFromFinger(297f, dim), 0.5f)
        near(220.4f, refreshPullFromFinger(418f, dim), 1f)
    }

    @Test fun pullIsMonotonicAndBoundedByDimension() {
        var prev = 0f
        for (f in 0..5000 step 25) {
            val p = refreshPullFromFinger(f.toFloat(), dim)
            assertTrue(p >= prev)
            assertTrue(p < REFRESH_FREE_PULL + dim)
            prev = p
        }
    }

    @Test fun fingerFromPullIsInverse() {
        for (f in listOf(0f, 20f, 60f, 100f, 297f, 800f)) {
            near(f, refreshFingerFromPull(refreshPullFromFinger(f, dim), dim), 0.5f)
        }
    }

    @Test fun progressStartsAtSixAndReachesOneAtTriggerSpan() {
        assertEquals(0f, refreshProgress(0f, dim))
        assertEquals(0f, refreshProgress(REFRESH_REVEAL_START, dim))
        near(0.5f, refreshProgress(REFRESH_REVEAL_START + refreshTrigger(dim) / 2f, dim), 0.001f)
        assertEquals(1f, refreshProgress(REFRESH_REVEAL_START + refreshTrigger(dim), dim))
        assertEquals(1f, refreshProgress(500f, dim))
    }

    @Test fun triggerFiresOnlyWhenCrossingUpward() {
        val t = refreshTrigger(dim)
        assertTrue(refreshCrossedTrigger(t - 1f, t + 1f, t))
        assertTrue(refreshCrossedTrigger(t - 1f, t, t))
        assertTrue(!refreshCrossedTrigger(t + 1f, t + 5f, t))
        assertTrue(!refreshCrossedTrigger(t + 1f, t - 1f, t))
        assertTrue(!refreshCrossedTrigger(0f, t - 0.1f, t))
    }

    @Test fun settleTargetHoldsOnlyWhileRefreshing() {
        assertEquals(REFRESH_HOLD, refreshSettleTarget(true))
        assertEquals(0f, refreshSettleTarget(false))
    }

    private fun visible(progress: Float) = (0 until 8).count { refreshPullSpokeAlpha(it, progress) > 0.02f }

    @Test fun spokesRevealOneByOneProportionalToPull() {
        assertEquals(0, visible(0f))
        assertEquals(1, visible(0.15f))
        assertEquals(2, visible(0.4f))
        assertEquals(3, visible(0.6f))
        assertEquals(8, visible(1f))
        var prev = 0
        for (i in 0..100) {
            val v = visible(i / 100f)
            assertTrue(v >= prev, "visible count must not shrink at $i%")
            prev = v
        }
    }

    @Test fun firstSpokeAlwaysStrongestAndFadesClockwise() {
        for (i in 1..100) {
            val p = i / 100f
            val a = (0 until 8).map { refreshPullSpokeAlpha(it, p) }
            for (k in 1 until 8) assertTrue(a[k - 1] >= a[k], "alpha must not rise with index at $p")
        }
        near(1f, refreshPullSpokeAlpha(7, 1f), 0.0001f)
    }

    @Test fun measuredSpokeAlphasAtPull120() {
        val p = refreshProgress(120f, dim)
        val a = (0 until 5).map { refreshPullSpokeAlpha(it, p) }
        near(0.75f, a[0], 0.05f)
        near(0.57f, a[1], 0.05f)
        near(0.38f, a[2], 0.05f)
        near(0.20f, a[3], 0.05f)
        near(0.02f, a[4], 0.05f)
    }

    @Test fun spinStepsAreDiscreteEighthsEvery125ms() {
        assertEquals(0, refreshSpinStep(0))
        assertEquals(0, refreshSpinStep(124))
        assertEquals(1, refreshSpinStep(125))
        assertEquals(7, refreshSpinStep(999))
        assertEquals(0, refreshSpinStep(1000))
        assertEquals(3, refreshSpinStep(1375))
    }

    @Test fun spinStartsUniformAndGrowsTailToMeasuredSteadyState() {
        for (i in 0 until 8) near(1f, refreshSpinSpokeAlpha(i, 0, 0), 0.0001f)
        near(0.56f, refreshSpinSpokeAlpha(7, 0, 10_000), 0.01f)
        near(0.0f, refreshSpinSpokeAlpha(0, 0, 10_000), 0.01f)
        for (j in 1 until 8) {
            near(0.08f, refreshSpinSpokeAlpha(j, 0, 10_000) - refreshSpinSpokeAlpha(j - 1, 0, 10_000).coerceAtLeast(0f), 0.011f)
        }
    }

    @Test fun spinHeadAdvancesClockwiseWithStep() {
        val head0 = (0 until 8).maxBy { refreshSpinSpokeAlpha(it, 0, 10_000) }
        val head3 = (0 until 8).maxBy { refreshSpinSpokeAlpha(it, 3, 10_000) }
        assertEquals(7, head0)
        assertEquals(2, head3)
    }

    @Test fun tailSlopeFollowsMeasuredCriticalDamping() {
        fun slope(ms: Int) = (refreshSpinSpokeAlpha(7, 0, ms) - refreshSpinSpokeAlpha(6, 0, ms))
        near(0.016f, slope(350), 0.004f)
        near(0.039f, slope(670), 0.006f)
        near(0.060f, slope(1080), 0.004f)
        near(0.073f, slope(1600), 0.004f)
    }

    @Test fun releaseSpringSlowPoleMatchesMeasuredTimeConstant() {
        val k = RefreshReleaseSpring.stiffness
        val zeta = RefreshReleaseSpring.dampingRatio
        val w = kotlin.math.sqrt(k)
        val slowPole = w * (zeta - kotlin.math.sqrt(zeta * zeta - 1f))
        near(1f / 0.1026f, slowPole, 0.5f)
    }
}
