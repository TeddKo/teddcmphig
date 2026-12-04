package io.tedd.cmp.hig.components.selection

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SliderLogicTest {
    @Test fun valueFractionRoundTrip() {
        assertEquals(0.25f, sliderFraction(25f, 0f, 100f), 1e-6f)
        assertEquals(75f, sliderValue(0.75f, 0f, 100f), 1e-4f)
        assertEquals(-1f, sliderValue(0f, -1f, 3f), 1e-6f)
        assertEquals(0.5f, sliderFraction(1f, -1f, 3f), 1e-6f)
    }

    @Test fun fractionClampsAndHandlesDegenerateRange() {
        assertEquals(1f, sliderFraction(500f, 0f, 100f))
        assertEquals(0f, sliderFraction(-5f, 0f, 100f))
        assertEquals(0f, sliderFraction(3f, 3f, 3f))
    }

    @Test fun continuousDoesNotSnap() {
        assertEquals(0.37f, snapFraction(0.37f, 0), 1e-6f)
    }

    @Test fun steppedSnapsToNearestStop() {
        // steps=3 -> 정지점 0, .25, .5, .75, 1
        assertEquals(0.25f, snapFraction(0.30f, 3), 1e-6f)
        assertEquals(0.5f, snapFraction(0.40f, 3), 1e-6f)
        assertEquals(1f, snapFraction(0.95f, 3), 1e-6f)
        assertEquals(0f, snapFraction(-1f, 3), 1e-6f)
    }

    @Test fun thumbStaysInsideTrackAtBothEnds() {
        assertEquals(18.5f, sliderThumbCenterX(0f, 362f, 37f, false), 1e-4f)
        assertEquals(362f - 18.5f, sliderThumbCenterX(1f, 362f, 37f, false), 1e-4f)
    }

    @Test fun fillEndIsThumbCenterAwayFromEnds() {
        for (rtl in listOf(false, true)) {
            for (i in 1..9) {
                val c = sliderThumbCenterX(i / 10f, 362f, 37f, rtl)
                assertEquals(c, sliderFillEndX(c, 362f, 37f, rtl), 1e-3f)
            }
        }
    }

    @Test fun fillEndIsEmptyAtMinAndFullAtMax() {
        assertEquals(0f, sliderFillEndX(sliderThumbCenterX(0f, 362f, 37f, false), 362f, 37f, false), 1e-4f)
        assertEquals(362f, sliderFillEndX(sliderThumbCenterX(1f, 362f, 37f, false), 362f, 37f, false), 1e-4f)
        assertEquals(362f, sliderFillEndX(sliderThumbCenterX(0f, 362f, 37f, true), 362f, 37f, true), 1e-4f)
        assertEquals(0f, sliderFillEndX(sliderThumbCenterX(1f, 362f, 37f, true), 362f, 37f, true), 1e-4f)
        assertEquals(0f, sliderFillEndX(10f, 362f, 37f, false), 1e-4f)
        assertEquals(362f, sliderFillEndX(352f, 362f, 37f, false), 1e-4f)
    }

    @Test fun fillEndIsContinuousAndMonotonic() {
        var prev = -1f
        for (i in 0..3620) {
            val x = sliderFillEndX(i / 10f, 362f, 37f, false)
            assertTrue(x >= prev)
            assertTrue(prev < 0f || x - prev < 1f)
            prev = x
        }
    }

    /** iOS 26.5 시뮬레이터 실측(3x, 트랙 시작 기준 px): 썸 중심이 정지 최소 위치에서 o px 일 때 보이는 채움 끝. */
    @Test fun fillRampMatchesIosNearMin() {
        val w = 1086f
        val tw = 111f
        listOf(4.5f to 19f, 7.5f to 30f, 11f to 44f, 13.5f to 54f, 17.5f to 67f).forEach { (o, ios) ->
            assertEquals(ios, sliderFillEndX(tw / 2 + o, w, tw, false), 5f)
        }
    }

    @Test fun overdragIsZeroInsideAndSaturatesOutside() {
        assertEquals(0f, sliderOverdrag(200f, 362f, 37f, 1f))
        assertEquals(0f, sliderOverdrag(18.5f, 362f, 37f, 1f))
        val far = sliderOverdrag(1000f, 362f, 37f, 1f)
        assertTrue(far > 0f && far <= 37f / 6f + 1e-4f)
        assertEquals(-far, sliderOverdrag(362f - 1000f, 362f, 37f, 1f), 1e-4f)
        var prev = 0f
        for (o in 1..30) {
            val v = sliderOverdrag(343.5f + o, 362f, 37f, 1f)
            assertTrue(v > prev)
            prev = v
        }
    }

    /** iOS 26.5 실측(3x px): 이동 범위를 넘은 거리 대비 렌즈 추가 이동. */
    @Test fun overdragMatchesIos() {
        val w = 1086f
        val tw = 111f
        listOf(9.5f to 5f, 18f to 9f, 26.5f to 12.5f, 94f to 18.5f).forEach { (o, ios) ->
            assertEquals(ios, sliderOverdrag(w - tw / 2 + o, w, tw, 3f), 2f)
        }
    }

    @Test fun rtlMirrorsThumbAndPointer() {
        assertEquals(362f - 18.5f, sliderThumbCenterX(0f, 362f, 37f, true), 1e-4f)
        assertEquals(0f, sliderPointerFraction(362f - 18.5f, 0f, 362f, 37f, true), 1e-5f)
        assertEquals(1f, sliderPointerFraction(18.5f, 0f, 362f, 37f, true), 1e-5f)
    }

    @Test fun pointerIsInverseOfThumbCenter() {
        for (f in listOf(0f, 0.1f, 0.3f, 0.77f, 1f)) for (rtl in listOf(false, true)) {
            val x = sliderThumbCenterX(f, 362f, 37f, rtl)
            assertEquals(f, sliderPointerFraction(x, 0f, 362f, 37f, rtl), 1e-5f)
        }
    }

    @Test fun grabOffsetKeepsThumbFromJumping() {
        val center = sliderThumbCenterX(0.3f, 362f, 37f, false)
        assertEquals(0.3f, sliderPointerFraction(center + 9f, 9f, 362f, 37f, false), 1e-5f)
    }

    @Test fun pointerClampsOutsideTrack() {
        assertEquals(0f, sliderPointerFraction(-100f, 0f, 362f, 37f, false))
        assertEquals(1f, sliderPointerFraction(1000f, 0f, 362f, 37f, false))
    }

    @Test fun nearestThumbPicksCloserOne() {
        assertEquals(0, nearestThumb(0.2f, listOf(0.1f, 0.8f)))
        assertEquals(1, nearestThumb(0.7f, listOf(0.1f, 0.8f)))
    }

    @Test fun overlappingThumbsResolveByPointerSide() {
        assertEquals(1, nearestThumb(0.9f, listOf(0.5f, 0.5f)))
        assertEquals(0, nearestThumb(0.1f, listOf(0.5f, 0.5f)))
    }

    @Test fun rangeThumbsCannotCross() {
        val f = listOf(0.3f, 0.6f)
        assertEquals(0.6f, constrainThumb(0, 0.9f, f))
        assertEquals(0.3f, constrainThumb(1, 0.1f, f))
        assertEquals(0.45f, constrainThumb(0, 0.45f, f), 1e-6f)
        assertEquals(0f, constrainThumb(0, -1f, f))
        assertEquals(1f, constrainThumb(1, 2f, f))
    }

    @Test fun singleThumbOnlyClamps() {
        assertEquals(1f, constrainThumb(0, 5f, listOf(0.2f)))
    }

    @Test fun keyStepUsesOnePercentOrOneStep() {
        assertEquals(0.01f, sliderKeyStep(0, false), 1e-6f)
        assertEquals(0.1f, sliderKeyStep(0, true), 1e-6f)
        assertEquals(0.25f, sliderKeyStep(3, false), 1e-6f)
    }

    @Test fun hapticOnlyAtEndsWhenContinuous() {
        assertFalse(sliderHaptic(0.3f, 0.31f, 0))
        assertTrue(sliderHaptic(0.99f, 1f, 0))
        assertTrue(sliderHaptic(0.01f, 0f, 0))
        assertFalse(sliderHaptic(1f, 1f, 0))
    }

    @Test fun hapticOnEveryStopWhenStepped() {
        assertTrue(sliderHaptic(0.25f, 0.5f, 3))
        assertFalse(sliderHaptic(0.5f, 0.5f, 3))
    }

    @Test fun dragTargetFollowsFingerAtTravelOverWidthRatio() {
        val w = 306f
        val tw = 37f
        assertEquals(126.5f, sliderDragTargetX(126.5f, 136f, 136f, w, tw), 1e-4f)
        assertEquals(126.5f + 0.8791f * 100f, sliderDragTargetX(126.5f, 136f, 236f, w, tw), 1e-2f)
        assertEquals(126.5f - 0.8791f * 100f, sliderDragTargetX(126.5f, 136f, 36f, w, tw), 1e-2f)
    }

    @Test fun opaqueTrackCoversStaleFillUnderLens() {
        val track = sliderOpaqueTrack(Color.Black.copy(alpha = 0.10f), Color.White)
        assertEquals(1f, track.alpha, 1e-6f)
        assertEquals(0.9f, track.red, 5e-3f)
        val dark = sliderOpaqueTrack(Color.White.copy(alpha = 0.10f), Color.Black)
        assertEquals(1f, dark.alpha, 1e-6f)
        assertEquals(0.1f, dark.red, 5e-3f)
    }
}
