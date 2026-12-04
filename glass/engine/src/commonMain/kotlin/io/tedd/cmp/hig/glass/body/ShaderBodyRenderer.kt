package io.tedd.cmp.hig.glass.body

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.debug.GlassDebug
import io.tedd.cmp.hig.glass.model.GlassSpec
import io.tedd.cmp.hig.glass.source.HideableLayer
import io.tedd.cmp.hig.glass.snapshot.drawSourceLayer
import io.tedd.cmp.hig.glass.source.asHideable
import kotlin.math.floor

/** 효과가 걸리는 형제 층 하나의 기록·재생 시임. */
internal interface ImageLayerHost<E : Any> {
    val hideable: HideableLayer
    var effect: E?
    fun record(scope: DrawScope, size: IntSize, block: DrawScope.() -> Unit)
    fun draw(scope: DrawScope)

    /** 효과가 걸린 층을 한 겹 더 오프스크린 층에 구워 두고 그 결과만 그린다. 층 내용이 그대로인 동안(페이지 전환처럼 위치만 움직이는 구간) 프레임마다 효과(블러·렌즈 셰이더)를 다시 실행하지 않는다. 지원하지 않는 구현은 [draw] 와 같다. */
    fun drawCached(scope: DrawScope, size: IntSize) = draw(scope)
    fun release()
}

/** [GraphicsLayer] 기반 [ImageLayerHost]. [release] 는 [context] 에 층을 반납한다. */
internal class GraphicsImageLayerHost(
    private val layer: GraphicsLayer,
    private val context: GraphicsContext,
) : ImageLayerHost<RenderEffect> {
    private var held: RenderEffect? = null

    override val hideable: HideableLayer = object : HideableLayer {
        private val base = layer.asHideable()

        override var alpha: Float
            get() = base.alpha
            set(value) {
                base.alpha = value
            }

        override var effectSuppressed = false
            set(value) {
                if (value == field) return
                field = value
                if (value) {
                    held = layer.renderEffect
                    layer.renderEffect = null
                } else {
                    layer.renderEffect = held
                    held = null
                }
            }
    }

    override var effect: RenderEffect?
        get() = if (hideable.effectSuppressed) held else layer.renderEffect
        set(value) {
            if (hideable.effectSuppressed) held = value else layer.renderEffect = value
        }

    override fun record(scope: DrawScope, size: IntSize, block: DrawScope.() -> Unit) {
        GlassDebug.counters.onLayerRecord()
        layer.record(scope, scope.layoutDirection, size, block)
    }

    private var cache: GraphicsLayer? = null

    override fun draw(scope: DrawScope) {
        cache?.let { context.releaseGraphicsLayer(it) }
        cache = null
        scope.drawLayer(layer)
    }

    override fun drawCached(scope: DrawScope, size: IntSize) {
        val held = cache ?: context.createGraphicsLayer().also {
            it.compositingStrategy = CompositingStrategy.Offscreen
            cache = it
        }
        held.record(scope, scope.layoutDirection, size) { drawLayer(layer) }
        scope.drawLayer(held)
    }

    override fun release() {
        cache?.let { context.releaseGraphicsLayer(it) }
        cache = null
        context.releaseGraphicsLayer(layer)
    }
}

/**
 * R-Shader 본체 렌더러(Android 33+, iOS 및 Skia 타깃).
 * 효과 체인(색 → 블러 → 렌즈·코너 마스크)은 형제 층 [host] 에만 걸리고 층은 노드당 1개다.
 * 입력 종류(Live·Snapshot)와 위치는 체인 키에 들지 않아 입력만 교체된다.
 */
@OptIn(ExperimentalGlassApi::class)
internal class ShaderBodyRenderer<E : Any>(
    private val host: ImageLayerHost<E>,
    resolveMasks: CornerMaskResolver,
    factory: EffectChainFactory<E>,
    private val newPaint: () -> Paint = ::Paint,
) : GlassBodyRenderer {
    private val chain = EffectChainState(factory, resolveMasks)
    private val snapshotPaint by lazy(LazyThreadSafetyMode.NONE) { newPaint() }
    private var applied: E? = null
    private var frameInputs: List<SourceInput> = emptyList()
    private var frameTransform = Transform14()
    private var frameBehind: (DrawScope.() -> Unit)? = null
    private val recordBlock: DrawScope.() -> Unit = {
        val pad = chain.pad
        translate(pad, pad) {
            frameBehind?.invoke(this)
            val list = frameInputs
            for (i in 0 until list.size) drawInput(list[i], frameTransform, snapshotPaint)
        }
    }

    private var frozen: () -> Boolean = { false }

    override fun attachFrozen(frozen: () -> Boolean) {
        this.frozen = frozen
    }

    override val liveLayerReference: Boolean = true

    override val rebuildCount: Int get() = chain.creations

    override val hiddenLayers: List<HideableLayer> = listOf(host.hideable)

    override fun update(spec: GlassSpec, size: Size, density: Float, rtl: Boolean): Boolean =
        chain.update(spec, size, density, rtl)

    override fun draw(scope: DrawScope, inputs: List<SourceInput>, transform: Transform14, progress: Float, behind: (DrawScope.() -> Unit)?) {
        val effect = chain.effect ?: return
        if (effect !== applied) {
            host.effect = effect
            applied = effect
        }
        frameInputs = inputs
        frameTransform = transform
        frameBehind = behind
        val floor = floor(chain.pad).toInt()
        host.record(scope, IntSize(chain.width + 2 * floor, chain.height + 2 * floor), recordBlock)
        val size = IntSize(chain.width + 2 * floor, chain.height + 2 * floor)
        scope.translate(-floor.toFloat(), -floor.toFloat()) { if (frozen()) host.drawCached(this, size) else host.draw(this) }
        frameInputs = emptyList()
        frameBehind = null
    }

    override fun release() {
        chain.release()
        host.effect = null
        applied = null
        host.release()
    }
}

private fun DrawScope.drawInput(input: SourceInput, t: Transform14, paint: Paint) {
    val sx = t.scaleX
    val sy = t.scaleY
    if (!(sx > 0f) || !(sy > 0f) || sx.isInfinite() || sy.isInfinite()) return
    scale(1f / sx, 1f / sy, t.pivot) {
        val g = input.g
        when (input) {
            is SourceInput.Live -> translate(-g.x, -g.y) {
                drawSourceLayer(input.source.layer, input.translationX, input.translationY, input.rotationZ, input.scaleX, input.scaleY, input.alpha)
            }
            is SourceInput.Snapshot -> {
                if (input.scale > 0f) {
                    val inverse = 1f / input.scale
                    paint.alpha = input.alpha
                    val canvas = drawContext.canvas
                    val size = IntSize(input.bitmap.width, input.bitmap.height)
                    canvas.save()
                    canvas.translate(input.origin.x - g.x, input.origin.y - g.y)
                    canvas.scale(inverse, inverse)
                    canvas.drawImageRect(input.bitmap, IntOffset.Zero, size, IntOffset.Zero, size, paint)
                    canvas.restore()
                }
            }
        }
    }
}
