package io.tedd.cmp.hig.components.foundation

import androidx.compose.ui.geometry.Rect
import io.tedd.cmp.hig.components.selection.SliderMetrics
import io.tedd.cmp.hig.components.selection.ToggleMetrics
import io.tedd.cmp.hig.components.selection.sliderThumbReach
import io.tedd.cmp.hig.components.selection.toggleThumbReach
import kotlin.test.Test
import kotlin.test.assertEquals

class GlassReachTest {
    private val track = Rect(100f, 300f, 100f + 63f * 3f, 300f + 28f * 3f)

    @Test
    fun thumbReachExpandsTrackByHalfPressedThumb() {
        val r = thumbReach(track, 40f, 20f)
        assertEquals(Rect(80f, 290f, track.right + 20f, track.bottom + 10f), r)
    }

    @Test
    fun toggleReachUsesPressedLensSizeScaledByDensity() {
        val d = 3f
        val r = toggleThumbReach(track, d)
        assertEquals(track.left - ToggleMetrics.LensWidthDp * d / 2f, r.left, 1e-3f)
        assertEquals(track.top - ToggleMetrics.LensHeightDp * d / 2f, r.top, 1e-3f)
        assertEquals(track.right + ToggleMetrics.LensWidthDp * d / 2f, r.right, 1e-3f)
        assertEquals(track.bottom + ToggleMetrics.LensHeightDp * d / 2f, r.bottom, 1e-3f)
    }

    @Test
    fun sliderReachUsesPressedLensSizeScaledByDensity() {
        val d = 2.5f
        val bar = Rect(0f, 50f, 800f, 135f)
        val r = sliderThumbReach(bar, d)
        assertEquals(-SliderMetrics.LensWidthDp * d / 2f, r.left, 1e-3f)
        assertEquals(50f - SliderMetrics.LensHeightDp * d / 2f, r.top, 1e-3f)
        assertEquals(800f + SliderMetrics.LensWidthDp * d / 2f, r.right, 1e-3f)
        assertEquals(135f + SliderMetrics.LensHeightDp * d / 2f, r.bottom, 1e-3f)
    }

    @Test
    fun chipReachIsBarBounds() {
        val bar = Rect(10f, 20f, 300f, 90f)
        assertEquals(bar, chipReach(bar))
    }

    @Test
    fun sheetReachIsContainerBottomUpToTallestDetent() {
        val container = Rect(0f, 100f, 1080f, 2300f)
        assertEquals(Rect(0f, 1100f, 1080f, 2300f), sheetReach(container, 1200f))
    }
}
