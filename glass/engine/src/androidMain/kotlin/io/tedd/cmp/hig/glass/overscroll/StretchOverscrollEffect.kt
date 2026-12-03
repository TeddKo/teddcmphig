package io.tedd.cmp.hig.glass.overscroll

import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.unit.Velocity
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal data class StretchOverscrollFactory(val scrollFriction: Float) : OverscrollFactory {
    override fun createOverscrollEffect(): OverscrollEffect = StretchOverscrollEffect(scrollFriction)
}

/**
 * API 23~30 용 스트레치 오버스크롤: 스크롤·플링 처리 흐름은 Compose AndroidEdgeEffectOverscrollEffect(1.12.0),
 * 수치는 EdgeEffect 스트레치 모드 이식. 한 번에 한 축만 그림(세로 우선), 두 축 동시 스트레치는 미지원.
 */
internal class StretchOverscrollEffect(private val scrollFriction: Float) : OverscrollEffect {
    internal val vertical = AxisStretch()
    internal val horizontal = AxisStretch()
    private var pixelDensity = 1f
    private var cycle = false
    private var job: Job? = null
    private val stretchNode = StretchNode()

    override val node: DelegatableNode get() = stretchNode

    override val isInProgress: Boolean get() = vertical.isStretched || horizontal.isStretched

    internal fun updateSize(size: Size) {
        val changed = vertical.extent != size.height || horizontal.extent != size.width
        vertical.extent = size.height
        horizontal.extent = size.width
        if (changed) {
            vertical.release()
            horizontal.release()
        }
    }

    override fun applyToScroll(delta: Offset, source: NestedScrollSource, performScroll: (Offset) -> Offset): Offset {
        if (vertical.extent <= 0f || horizontal.extent <= 0f) return performScroll(delta)
        if (!cycle) {
            vertical.catchStretch()
            horizontal.catchStretch()
            cycle = true
        }
        val m = if (source == NestedScrollSource.SideEffect) StretchMath.FlingDestretchFactor else 1f
        val consumed = Offset(relax(horizontal, delta.x, m), relax(vertical, delta.y, m))
        val forScroll = delta - consumed
        val byScroll = performScroll(forScroll)
        val left = forScroll - byScroll
        if ((forScroll.x != 0f || forScroll.y != 0f) && (byScroll.x != 0f || byScroll.y != 0f) &&
            (vertical.isStretched || horizontal.isStretched)
        ) {
            releaseAll()
        }
        if (source == NestedScrollSource.UserInput) {
            pullOverscroll(horizontal, left.x)
            pullOverscroll(vertical, left.y)
        }
        invalidate()
        return consumed + byScroll
    }

    override suspend fun applyToFling(velocity: Velocity, performFling: suspend (Velocity) -> Velocity) {
        if (vertical.extent <= 0f || horizontal.extent <= 0f) {
            performFling(velocity)
            return
        }
        val consumed = Velocity(absorbToRelax(horizontal, velocity.x), absorbToRelax(vertical, velocity.y))
        val remaining = velocity - consumed
        val left = remaining - performFling(remaining)
        cycle = false
        absorbLeft(horizontal, left.x)
        absorbLeft(vertical, left.y)
        releaseAll()
    }

    private fun relax(axis: AxisStretch, delta: Float, multiplier: Float): Float {
        if (delta == 0f) return 0f
        val scaled = delta * multiplier
        val consumed = axis.relax(scaled)
        if (!axis.isStretched) axis.finish()
        return if (consumed == scaled) delta else consumed / multiplier
    }

    private fun pullOverscroll(axis: AxisStretch, left: Float) {
        if (left > OverscrollThreshold) axis.pull(1, left) else if (left < -OverscrollThreshold) axis.pull(-1, -left)
    }

    private fun absorbToRelax(axis: AxisStretch, velocity: Float): Float {
        val magnitude = velocity * axis.side
        if (!axis.isStretched || magnitude >= 0f) return 0f
        return if (StretchMath.flingDistance(magnitude, pixelDensity, scrollFriction) <= axis.distance * axis.extent) {
            axis.absorb(axis.side, magnitude)
            velocity
        } else {
            0f
        }
    }

    private fun absorbLeft(axis: AxisStretch, left: Float) {
        if (left > 0f) axis.absorb(1, left.roundToInt().toFloat()) else if (left < 0f) axis.absorb(-1, (-left).roundToInt().toFloat())
    }

    private fun releaseAll() {
        vertical.release()
        horizontal.release()
        invalidate()
    }

    private fun invalidate() {
        if (!stretchNode.isAttached) return
        stretchNode.invalidateDraw()
        if (job?.isActive != true && (vertical.isActive || horizontal.isActive)) {
            job = stretchNode.coroutineScope.launch {
                var last = withFrameNanos { it }
                while (vertical.isActive || horizontal.isActive) {
                    val now = withFrameNanos { it }
                    val dt = (now - last) / NanosPerSecond
                    last = now
                    vertical.step(dt)
                    horizontal.step(dt)
                    stretchNode.invalidateDraw()
                }
            }
        }
    }

    private inner class StretchNode : Modifier.Node(), DrawModifierNode {
        private var layer: GraphicsLayer? = null

        override fun onDetach() {
            layer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
            layer = null
        }

        override fun ContentDrawScope.draw() {
            pixelDensity = this.density
            updateSize(size)
            val axis = if (vertical.isStretched) vertical else horizontal
            if (!axis.isStretched || size.width <= 0f || size.height <= 0f) {
                drawContent()
                return
            }
            val recorded = layer ?: requireGraphicsContext().createGraphicsLayer().also { layer = it }
            val outer = this
            recorded.record { outer.drawContent() }
            val isVertical = axis === vertical
            val overscroll = StretchMath.dampStretchVector(axis.distance)
            for (s in StretchMath.slices(axis.extent, overscroll, axis.side)) {
                val k = (s.out1 - s.out0) / (s.src1 - s.src0)
                if (isVertical) {
                    clipRect(0f, s.out0, size.width, s.out1) {
                        withTransform({
                            translate(0f, s.out0)
                            scale(1f, k, Offset.Zero)
                            translate(0f, -s.src0)
                        }) { drawLayer(recorded) }
                    }
                } else {
                    clipRect(s.out0, 0f, s.out1, size.height) {
                        withTransform({
                            translate(s.out0, 0f)
                            scale(k, 1f, Offset.Zero)
                            translate(-s.src0, 0f)
                        }) { drawLayer(recorded) }
                    }
                }
            }
        }
    }

    private companion object {
        const val OverscrollThreshold = 0.5f
        const val NanosPerSecond = 1_000_000_000f
    }
}
