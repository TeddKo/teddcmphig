package io.tedd.cmp.hig.tokens.motion

import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class HigMotionTest {
    private fun near(a: Float, b: Float, tol: Float = 0.01f) = abs(a - b) <= tol

    @Test
    fun swiftUiSpringConversion() {
        val s = MotionSpring.swiftUi(response = 0.55f, dampingFraction = 0.825f)
        assertEquals(0.825f, s.dampingRatio)
        assertTrue(near(s.stiffness, 130.5f, 0.1f), "stiffness=${s.stiffness}")
        assertEquals(MotionSpring.swiftUi(0.55f, 0.825f), MotionToken.SwiftUiDefault.spring)
    }

    @Test
    fun caLogConversionMatchesProbe() {
        val s = MotionSpring.fromCa(mass = 1f, stiffness = 85.3772f, damping = 18.47996f)
        assertTrue(near(s.dampingRatio, 1f, 0.001f)); assertTrue(near(s.stiffness, 85.377f, 0.01f))
    }

    private fun assertSpring(t: MotionToken, zeta: Float, k: Float, tol: Float = 0.01f) {
        assertTrue(near(t.spring.dampingRatio, zeta, tol), "$t zeta=${t.spring.dampingRatio}")
        assertTrue(near(t.spring.stiffness, k, k * 0.001f), "$t k=${t.spring.stiffness}")
    }

    @Test
    fun measuredTokensMatchProbeLog() {
        assertSpring(MotionToken.ToggleOn, 1f, 85.38f)
        assertSpring(MotionToken.ToggleOff, 1f, 246.74f)
        assertSpring(MotionToken.SheetDetent, 1f, 333.3f)
        assertSpring(MotionToken.AlertAppear, 1f, 522.4f)
        assertSpring(MotionToken.PopoverOpen, 0.80f, 331.9f)
        assertSpring(MotionToken.PopoverClose, 0.85f, 284f)
        assertSpring(MotionToken.SwipeActions, 1f, 532.8f)
        assertSpring(MotionToken.Keyboard, 1f, 555f)
        assertSpring(MotionToken.TabContentFast, 1f, 987f)
        assertSpring(MotionToken.TabContentSlow, 1f, 246.7f)
        assertEquals(1.87f, MotionToken.Bounce.spring.dampingRatio); assertEquals(740f, MotionToken.Bounce.spring.stiffness)
    }

    @Test
    fun sheetPresentIsEffectiveVisibleTrajectory() {
        assertSpring(MotionToken.SheetPresent, 1.2f, 625f)
    }

    @Test
    fun fittedTokensUseOmegaZeta() {
        assertSpring(MotionToken.Selection, 0.9f, 225f)
        assertSpring(MotionToken.SliderThumbPress, 0.55f, 784f)
        assertSpring(MotionToken.GlassPress, 0.625f, 600.25f)
        assertSpring(MotionToken.GlassRelease, 0.35f, 256f)
        assertSpring(MotionToken.PageSnap, 0.875f, 256f)
        assertEquals(1.2f, HigDurations.AlertScaleFrom)
        assertEquals(50, HigDurations.ActivityIndicatorRevolution / HigDurations.ActivityIndicatorFrames)
    }

    @Test
    fun normalMotionUsesSpring() {
        for (t in MotionToken.entries) assertIs<SpringSpec<Float>>(HigMotion(false).spec<Float>(t))
    }

    @Test
    fun reduceMotionSubstitutes() {
        val m = HigMotion(true)
        assertIs<SnapSpec<Float>>(m.spec<Float>(MotionToken.ToggleOn))
        assertIs<SnapSpec<Float>>(m.spec<Float>(MotionToken.Bounce))
        for (t in listOf(MotionToken.SheetPresent, MotionToken.SheetDismiss, MotionToken.AlertAppear, MotionToken.PopoverOpen, MotionToken.MenuOpen)) {
            val spec = m.spec<Float>(t)
            assertIs<TweenSpec<Float>>(spec); assertEquals(HigDurations.ReduceMotionFade, spec.durationMillis)
        }
        assertIs<TweenSpec<Float>>(m.enterExit<Float>())
        assertIs<TweenSpec<Float>>(HigMotion(false).enterExit<Float>())
    }
}
