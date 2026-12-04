package io.tedd.cmp.hig.glass.node

import androidx.compose.runtime.MutableState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.ObserverModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.observeReads
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.body.selectBodyRenderer
import io.tedd.cmp.hig.glass.model.GlassSources
import io.tedd.cmp.hig.glass.model.GlassSpec
import io.tedd.cmp.hig.glass.snapshot.GlassWindowHold
import io.tedd.cmp.hig.glass.snapshot.GlassWindowState
import io.tedd.cmp.hig.glass.snapshot.createWindowSnapshotter
import io.tedd.cmp.hig.glass.source.GlassSource
import io.tedd.cmp.hig.glass.source.SourceMembership
import io.tedd.cmp.hig.glass.source.ancestorGlassSources
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val TileRetryMs = 16L

/**
 * 글래스 노드. 조립 로직은 [GlassPipeline] 이 맡고 이 클래스는 생명주기·위치·무효화 연결만 한다.
 * 상태 읽기는 그리기 단계(람다)와 [observeReads] 블록(구조 갱신)·에포크 전용 관찰 노드에서만 일어나 프레임당 재구성이 없다.
 */
@ExperimentalGlassApi
internal class GlassNode(
    var params: GlassParams,
    var hold: GlassWindowHold?,
) : DelegatingNode(),
    DrawModifierNode,
    GlobalPositionAwareModifierNode,
    LayoutAwareModifierNode,
    ObserverModifierNode,
    CompositionLocalConsumerModifierNode {
    private var pipeline: GlassPipeline? = null
    private var window: GlassWindowState? = null
    private val epochObserver = delegate(EpochObserverNode { pipeline?.syncEpoch() })
    private var registeredHold: GlassWindowHold? = null
    private var membership: SourceMembership? = null
    private var pressLayer: NodeLayer? = null
    private var tileRetry = false
    private var size = Size.Zero
    private var placedRoot: Offset? = null
    private var coordinates: LayoutCoordinates? = null
    private var placedSize = Size.Zero
    private var drawScope: ContentDrawScope? = null
    private val contentBlock: DrawScope.() -> Unit = { drawScope?.drawContent() }

    override fun onAttach() {
        val context = requireGraphicsContext()
        val window = hold?.windowState ?: currentValueOf(LocalGlassWindowState)
            ?: GlassWindowState(createWindowSnapshotter(context), coroutineScope)
        this.window = window
        val renderer = selectBodyRenderer(context, window.masks)
        renderer.attachHost(this)
        val built = GlassPipeline(renderer, NodeLayers.create(context), window, window.masks, window.decorations, window.rims)
        renderer.attachFallback {
            if (pipeline === built) {
                onDetach()
                onAttach()
                invalidateDraw()
            }
        }
        built.onSnapshotReady = { invalidateDraw() }
        built.onInvalidate = { invalidateDraw() }
        built.onTilesPending = {
            if (!tileRetry) {
                tileRetry = true
                coroutineScope.launch {
                    delay(TileRetryMs)
                    tileRetry = false
                    invalidateDraw()
                }
            }
        }
        built.params = params
        built.currentRoot = { coordinates?.takeIf { it.isAttached }?.positionInRoot() }
        built.onRebindSources = { membership?.bind(ancestorGlassSources()) }
        built.memberSources = { membership?.sources ?: emptyList() }
        bindExport(built, context)
        pipeline = built
        membership = SourceMembership(built).also { it.bind(ancestorGlassSources()) }
        registerHold(built)
        observe()
        placedRoot?.let { built.onPositioned(it, placedSize, requireDensity().density) }
    }

    override fun onDetach() {
        val built = pipeline ?: return
        membership?.clear()
        membership = null
        registeredHold?.unregister(built)
        registeredHold = null
        params.export?.attachPressLayer(null)
        pressLayer?.release()
        pressLayer = null
        built.release()
        pipeline = null
    }

    fun update(newParams: GlassParams, newHold: GlassWindowHold?) {
        if (pipeline != null && needsRebuild(newParams, newHold)) {
            onDetach()
            params = newParams
            hold = newHold
            onAttach()
            invalidateDraw()
            return
        }
        val built = pipeline
        val holdChanged = newHold !== hold
        params = newParams
        hold = newHold
        if (built != null) {
            built.params = newParams
            if (holdChanged) {
                registeredHold?.unregister(built)
                registeredHold = null
                registerHold(built)
            }
            observe()
            invalidateDraw()
        }
    }

    private fun needsRebuild(newParams: GlassParams, newHold: GlassWindowHold?): Boolean {
        val expected = newHold?.windowState ?: currentValueOf(LocalGlassWindowState)
        val windowChanged = expected != null && expected !== window
        val exportChanged = newParams.export !== params.export || (newParams.exportDraw != null) != (params.exportDraw != null)
        return windowChanged || exportChanged
    }

    private fun bindExport(built: GlassPipeline, context: GraphicsContext) {
        val export = params.export ?: return
        built.exportLayer = GraphicsNodeLayer(export.layer, null)
        if (params.exportDraw != null) {
            val raw = context.createGraphicsLayer()
            val layer = GraphicsNodeLayer(raw, context)
            pressLayer = layer
            built.exportPressLayer = layer
            export.attachPressLayer(raw)
        }
    }

    private fun registerHold(built: GlassPipeline) {
        val target = hold ?: return
        target.register(built, membership?.sources ?: emptyList(), params.export)
        registeredHold = target
    }

    private fun observe() {
        observeReads { pipeline?.refresh(size, requireDensity().density) }
        epochObserver.resync()
    }

    override fun onObservedReadsChanged() {
        observe()
    }

    override fun onRemeasured(size: IntSize) {
        this.size = size.toSize()
        observe()
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        this.coordinates = coordinates
        val root = coordinates.positionInRoot()
        val placed = coordinates.size.toSize()
        placedRoot = root
        placedSize = placed
        val changed = pipeline?.onPositioned(root, placed, requireDensity().density)
        if (changed == true) invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        val built = pipeline
        if (built == null) {
            drawContent()
            return
        }
        drawScope = this
        try {
            built.draw(this, contentBlock)
        } finally {
            drawScope = null
        }
    }
}

/** 에포크만 읽는 관찰 노드. 소스 내용이 바뀔 때 구조 갱신 없이 수명주기에 에포크 합만 전한다. */
private class EpochObserverNode(private val sync: () -> Unit) : Modifier.Node(), ObserverModifierNode {
    override fun onAttach() = resync()

    override fun onObservedReadsChanged() = resync()

    fun resync() = observeReads(sync)
}

@ExperimentalGlassApi
internal data class GlassElement(
    val sources: GlassSources,
    val progress: () -> Float,
    val spec: (Float) -> GlassSpec?,
    val layerBlock: (GraphicsLayerScope.() -> Unit)?,
    val reach: (() -> Rect?)?,
    val export: GlassSource?,
    val exportDraw: (DrawScope.(Float) -> Unit)?,
    val hold: GlassWindowHold?,
    val behind: (DrawScope.() -> Unit)?,
    val surface: (DrawScope.() -> Unit)?,
    val front: (DrawScope.() -> Unit)?,
    val staticShadow: Boolean = false,
    val sourceOnly: Boolean = false,
    val outputReady: MutableState<Boolean>? = null,
    val hideOwnContent: Boolean = false,
) : ModifierNodeElement<GlassNode>() {
    private fun toParams() = GlassParams(sources, progress, spec, layerBlock, reach, export, exportDraw, behind, surface, front, staticShadow, sourceOnly, outputReady, hideOwnContent)

    override fun create() = GlassNode(toParams(), hold)

    override fun update(node: GlassNode) {
        node.update(toParams(), hold)
    }
}
