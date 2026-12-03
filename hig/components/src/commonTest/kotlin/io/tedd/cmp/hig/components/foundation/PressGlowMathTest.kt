package io.tedd.cmp.hig.components.foundation

import kotlin.test.Test
import kotlin.test.assertEquals

class PressGlowMathTest {
    private val tol = 1e-5f

    @Test
    fun intensityFollowsSpecSamples() {
        val rho = 200f
        assertEquals(1f, pressGlowIntensity(0f, rho), tol)
        assertEquals(1f, pressGlowIntensity(0.5f * rho, rho), tol)
        assertEquals(0.5f, pressGlowIntensity(0.75f * rho, rho), tol)
        assertEquals(0f, pressGlowIntensity(rho, rho), tol)
        assertEquals(0f, pressGlowIntensity(2f * rho, rho), tol)
    }

    @Test
    fun smoothStepEndpointsAndMidpoint() {
        assertEquals(0f, smoothStep(-1f), tol)
        assertEquals(0.5f, smoothStep(0.5f), tol)
        assertEquals(1f, smoothStep(3f), tol)
    }

    @Test
    fun lensScaleGrowsLinearlyWithProgress() {
        assertEquals(1f, lensScale(0f, 37f, 57.4f), tol)
        assertEquals(57.4f / 37f, lensScale(1f, 37f, 57.4f), tol)
        assertEquals(1f + (57.4f / 37f - 1f) / 2f, lensScale(0.5f, 37f, 57.4f), tol)
    }

    @Test
    fun glassPressScaleGrowsWidthByFixedAmountAtAnySize() {
        assertEquals(1f, glassPressScale(0f, 360f, 50f), tol)
        assertEquals(408f / 360f, glassPressScale(1f, 360f, 48f), tol)
        assertEquals(192f / 144f, glassPressScale(1f, 144f, 48f), tol)
        assertEquals(1f - 0.15f * 48f / 360f, glassPressScale(-0.15f, 360f, 48f), tol)
        assertEquals(1f, glassPressScale(1f, 0f, 48f), tol)
    }
}
