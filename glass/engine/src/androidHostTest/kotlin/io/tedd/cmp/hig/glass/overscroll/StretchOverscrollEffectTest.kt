package io.tedd.cmp.hig.glass.overscroll

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StretchOverscrollEffectTest {
    private fun effect() = StretchOverscrollEffect(0.015f).also { it.updateSize(Size(1000f, 1000f)) }

    @Test
    fun dragPastTop_showsStretchOnStartSide() {
        val e = effect()
        e.applyToScroll(Offset(0f, 200f), NestedScrollSource.UserInput) { Offset.Zero }
        assertTrue(e.isInProgress)
        assertEquals(1, e.vertical.side)
        assertEquals(0.2f, e.vertical.distance, 1e-5f)
    }

    @Test
    fun dragPastBottom_showsStretchOnEndSide() {
        val e = effect()
        e.applyToScroll(Offset(0f, -200f), NestedScrollSource.UserInput) { Offset.Zero }
        assertEquals(-1, e.vertical.side)
    }

    @Test
    fun scrollingContent_noStretch() {
        val e = effect()
        val consumed = e.applyToScroll(Offset(0f, 50f), NestedScrollSource.UserInput) { it }
        assertEquals(Offset(0f, 50f), consumed)
        assertFalse(e.isInProgress)
    }

    @Test
    fun oppositeDrag_relaxesBeforeScrolling() {
        val e = effect()
        e.applyToScroll(Offset(0f, 200f), NestedScrollSource.UserInput) { Offset.Zero }
        var passed = Offset.Unspecified
        val consumed = e.applyToScroll(Offset(0f, -300f), NestedScrollSource.UserInput) { passed = it; it }
        assertFalse(e.isInProgress)
        assertEquals(Offset(0f, -100f), passed)
        assertEquals(Offset(0f, -300f), consumed)
    }

    @Test
    fun flingSideEffect_doesNotPullButFlingAbsorbs() {
        val e = effect()
        e.applyToScroll(Offset(0f, 200f), NestedScrollSource.SideEffect) { Offset.Zero }
        assertFalse(e.isInProgress)
        runBlocking { e.applyToFling(Velocity(0f, 3000f)) { Velocity.Zero } }
        assertTrue(e.vertical.isActive)
        assertEquals(3000f * StretchMath.OnAbsorbVelocityAdjustment, e.vertical.velocity)
    }

    @Test
    fun flingTowardStretch_fastPassesThroughToRelaxInScroll() {
        val e = effect()
        e.applyToScroll(Offset(0f, 600f), NestedScrollSource.UserInput) { Offset.Zero }
        var flung = Velocity.Zero
        runBlocking { e.applyToFling(Velocity(0f, -30000f)) { flung = it; Velocity.Zero } }
        assertEquals(Velocity(0f, -30000f), flung)
    }

    @Test
    fun flingTowardStretch_slowIsAbsorbed() {
        val e = effect()
        e.applyToScroll(Offset(0f, 600f), NestedScrollSource.UserInput) { Offset.Zero }
        var flung = Velocity(1f, 1f)
        runBlocking { e.applyToFling(Velocity(0f, -50f)) { flung = it; Velocity.Zero } }
        assertEquals(Velocity.Zero, flung)
        assertEquals(-50f * StretchMath.OnAbsorbVelocityAdjustment, e.vertical.velocity)
    }

    @Test
    fun emptySize_passesThrough() {
        val e = StretchOverscrollEffect(0.015f)
        val consumed = e.applyToScroll(Offset(0f, 10f), NestedScrollSource.UserInput) { it }
        assertEquals(Offset(0f, 10f), consumed)
    }
}
