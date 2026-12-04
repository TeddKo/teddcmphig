package io.tedd.cmp.hig.glass.node

import androidx.compose.runtime.snapshots.Snapshot as ComposeSnapshot
import androidx.compose.runtime.snapshots.SnapshotStateObserver
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.MutableState
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.body.GlassBodyRenderer
import io.tedd.cmp.hig.glass.body.SourceInput
import io.tedd.cmp.hig.glass.body.Transform14
import io.tedd.cmp.hig.glass.debug.GlassDebug
import io.tedd.cmp.hig.glass.decoration.DecorationCache
import io.tedd.cmp.hig.glass.decoration.DecorationKey
import io.tedd.cmp.hig.glass.decoration.RimCache
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.math.blurSigma
import io.tedd.cmp.hig.glass.model.GlassSources
import io.tedd.cmp.hig.glass.model.GlassSpec
import io.tedd.cmp.hig.glass.model.RecordingLayerScope
import io.tedd.cmp.hig.glass.model.SourceLayer
import io.tedd.cmp.hig.glass.model.snapshotVariants
import io.tedd.cmp.hig.glass.shape.CornerMaskCache
import io.tedd.cmp.hig.glass.shape.continuousOutlinePath
import io.tedd.cmp.hig.glass.snapshot.GlassWindowState
import io.tedd.cmp.hig.glass.snapshot.Snapshot
import io.tedd.cmp.hig.glass.snapshot.SnapshotLifecycle
import io.tedd.cmp.hig.glass.snapshot.SnapshotTarget
import io.tedd.cmp.hig.glass.source.GlassMember
import io.tedd.cmp.hig.glass.source.GlassSource
import io.tedd.cmp.hig.glass.source.HideableLayer
import io.tedd.cmp.hig.glass.source.InputKind
import io.tedd.cmp.hig.glass.source.PlatformCaps
import io.tedd.cmp.hig.glass.source.SourceReader
import io.tedd.cmp.hig.glass.source.inputKind
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min

/** 노드가 [GlassPipeline] 에 넘기는 값. 람다 안 상태 읽기는 그리기 단계에서만 일어난다. */
@ExperimentalGlassApi
internal class GlassParams(
    val sources: GlassSources,
    val progress: () -> Float,
    val spec: (Float) -> GlassSpec?,
    val layerBlock: (GraphicsLayerScope.() -> Unit)?,
    val reach: (() -> Rect?)?,
    val export: GlassSource?,
    val exportDraw: (DrawScope.(Float) -> Unit)?,
    val behind: (DrawScope.() -> Unit)?,
    val surface: (DrawScope.() -> Unit)?,
    val front: (DrawScope.() -> Unit)?,
    val staticShadow: Boolean = false,
    val sourceOnly: Boolean = false,
    val outputReady: MutableState<Boolean>? = null,
    val hideOwnContent: Boolean = false,
)

private val EmptyParams = GlassParams(
    GlassSources(emptyList(), Color.Unspecified), { 0f }, { null }, null, null, null, null, null, null, null,
)

private const val DispersionReach = 5f / 3f
private const val SampleMargin = 2f

/** 상대 위치 변화 판정 허용 오차(px). 같은 이동을 더한 두 좌표 뺄셈의 부동소수 오차를 흡수. */
private const val RelativeEpsilon = 0.01f

/**
 * 글래스 한 노드의 조립 로직(플랫폼 중립, Compose 노드와 분리되어 호스트에서 대역으로 시험).
 * 합성 순서는 SPEC F13: `shadowLayer`(마스크 밖) → 마스크 본체 `bodyLayer`[under → content → over] → `decorLayer`(림 → 안쪽 그림자).
 * R-Shader 는 `shadowLayer` 와 본체 사이에 형제 효과 층을 단독 재생한다. 숨김 대상은 노드 소유 층 − content − body 와 렌더러 소유 층.
 * 읽는 글래스 단위로 소스 입력을 정하고 스냅샷이 필요한 소스는 합쳐 하나의 [SnapshotLifecycle] 로 묶는다.
 * 프레임마다 읽는 상태는 [GlassParams] 의 람다 안 것뿐이고 에포크·창은 [refresh] 가 관찰 블록 안에서 읽는다.
 */
@ExperimentalGlassApi
internal class GlassPipeline(
    private val renderer: GlassBodyRenderer,
    private val layers: NodeLayers,
    private val window: GlassWindowState,
    private val masks: CornerMaskCache,
    private val decorations: DecorationCache,
    private val rims: RimCache,
    private val newOutline: (Float, Float, CornerRadii) -> Path = ::continuousOutlinePath,
) : GlassMember, SourceReader {
    var params: GlassParams = EmptyParams
        set(value) {
            field = value
            exportDirty = true
        }
    var exportLayer: NodeLayer? = null

    /** 이 글래스가 멤버로 속한 소스 목록. 노드가 attach 때 연결한다. */
    var memberSources: () -> List<GlassSource> = { emptyList() }
    var exportPressLayer: NodeLayer? = null

    /** 스냅샷이 새로 도착했을 때 노드가 다시 그리도록 하는 훅. */
    var onSnapshotReady: () -> Unit = {}

    /** 읽는 소스 원점이 움직였을 때 노드가 다시 그리도록 하는 훅. */
    var onInvalidate: () -> Unit = {}

    /** 타일 래스터 결과가 아직 반영되지 않았을 때 그리기 안에서 부르는 훅. 그리기 중의 무효화는 해당 프레임에 삼켜지므로 노드가 다음 프레임으로 미뤄 다시 그린다. */
    var onTilesPending: () -> Unit = {}

    private var readSources: List<GlassSource> = emptyList()
    private val exportObserver = SnapshotStateObserver { it() }
    private var exportObserving = false
    private var exportDirty = true
    private var lastExportPi = Float.NaN
    private var lastExportSize = IntSize.Zero
    private val onExportReadsChanged: (GlassPipeline) -> Unit = { exportDirty = true }

    init {
        renderer.attachRedraw { onInvalidate() }
        renderer.attachWindowDraw { window.queue.onWindowDraw() }
        renderer.attachFrozen { window.frozen }
    }

    override val consuming: Boolean
        get() {
            val raw = params.progress()
            return params.spec(if (raw < 0f) 0f else if (raw > 1f) 1f else raw) != null
        }

    /** [GlassParams.sourceOnly] 글래스의 출력을 읽는 활성 글래스가 있는지. 소스 소속이 없으면 소비자를 알 수 없어 true. */
    private fun outputConsumed(): Boolean {
        if (!params.sourceOnly) return true
        val sources = memberSources()
        if (sources.isEmpty()) return true
        for (i in 0 until sources.size) if (sources[i].hasActiveReader(this)) return true
        return false
    }

    /**
     * 노드가 연결하는 이 노드의 현재 루트 좌표 조회(배치 콜백 이전에도 최신). 소스 노드 위치 콜백이 멤버보다 먼저 불리므로
     * 소스 이동 통지 때 멤버의 낡은 좌표로 상대 위치를 재지 않고 현재 좌표로 판정하는 데 쓴다. 조회 불가면 null.
     */
    var currentRoot: () -> Offset? = { null }
    private var placedSize = Size.Zero

    /**
     * 소스 이동 통지. 멤버가 소스와 함께 움직이는 전환(페이지 슬라이드)에서는 멤버의 현재 좌표로 판정한 소스 기준 상대 위치가 그대로라 창 재계산도 다시 그리기도 하지 않는다.
     */
    override fun onSourceMoved(source: GlassSource) {
        val now = if (positioned) currentRoot() else null
        if (now != null) {
            if (sourceRelativeChanged(now, source)) {
                resizeWindow()
                onInvalidate()
            }
            return
        }
        resizeWindow()
        onInvalidate()
    }

    private val hiddenBase: List<HideableLayer> = layers.hidden + renderer.hiddenLayers
    private val hiddenWithContent: List<HideableLayer> = hiddenBase + layers.content.hideable

    /** 기본은 노드 소유 층 − content − body. [GlassParams.hideOwnContent] 면 content 도 숨겨 이 글래스의 자식(글리프 등)이 소스 사본에 남아 자기 렌즈에 읽히지 않게 한다. */
    override val hiddenLayers: List<HideableLayer> get() = if (params.hideOwnContent) hiddenWithContent else hiddenBase

    override fun readsSource(source: GlassSource): Boolean = params.sources.layers.any { it.source === source }

    /** 노드가 연결하는 조상 소스 재등록 동작. */
    var onRebindSources: () -> Unit = {}

    override fun rebindSources() = onRebindSources()

    private val live = renderer.liveLayerReference
    private val caps = PlatformCaps(live)
    private val nodeScope = RecordingLayerScope()
    private val stampScope = RecordingLayerScope()
    private val layerScope = RecordingLayerScope()
    private val transform = Transform14()
    private val inputs = ArrayList<SourceInput>(4)
    private var lives = arrayOfNulls<SourceInput.Live>(0)
    private var kinds = emptyArray<InputKind>()
    private var snapLayers: List<SourceLayer> = emptyList()
    private var snapVariantCount = 0
    private var lifecycle: SnapshotLifecycle? = null
    private var restWrap: SourceInput.Snapshot? = null
    private var pressWrap: SourceInput.Snapshot? = null

    private var myRoot = Offset.Zero
    private var stampTx = 0f
    private var stampTy = 0f
    private var stampPivotShiftX = 0f
    private var stampPivotShiftY = 0f
    private var maxScale = 1f
    private var windowArea: Rect? = null
    private var windowMargin = 0f
    private var windowReach: Rect? = null
    private var positioned = false
    private var shiftX = 0f
    private var shiftY = 0f
    private var lastDensity = 1f
    private var lastLayoutDirection = LayoutDirection.Ltr
    private var lastISize = IntSize.Zero
    private var lastRebuild = 0

    private var frameContent: DrawScope.() -> Unit = {}
    private var frameSize = Size.Zero
    private var framePi = 0f
    private var frameSpec: GlassSpec? = null
    private var frameRadii = CornerRadii(0f, 0f, 0f, 0f)
    private var shadowKey: DecorationKey? = null
    private var innerKey: DecorationKey? = null
    private var memoSpec: GlassSpec? = null
    private var memoSize = Size.Unspecified
    private var memoDensity = 0f
    private var memoRtl = false
    private var rimWidthPx = 0f
    private var rimSoftnessPx = 0f
    private var rimInsetPx = 0f

    private var clipPathCache: Path? = null
    private var clipPathSize = Size.Unspecified
    private var clipPathRadii: CornerRadii? = null

    /** 면색·눌림 광을 본체 모양으로 자르는 윤곽. 눌림 배율로 변이 소수 화소에 놓일 때 코너 마스크가 지우지 못하는 가장자리 화소가 사각형 머리카락 선으로 남는 것을 막는다. 층 배율이 1 이 아닐 때(눌림 중)와, 면색이 본체 코너 마스크 밖에서 그려지는 GL 경로에서만 적용한다. */
    private fun surfaceClip(): Path {
        val cached = clipPathCache
        if (cached != null && frameSize == clipPathSize && frameRadii == clipPathRadii) return cached
        clipPathSize = frameSize
        clipPathRadii = frameRadii
        return newOutline(frameSize.width, frameSize.height, frameRadii).also { clipPathCache = it }
    }

    private val recordContent: DrawScope.() -> Unit = { frameContent(this) }
    private val recordShadow: DrawScope.() -> Unit = {
        val s = frameSpec?.shadow
        val key = shadowKey
        if (s != null && key != null) decorations.draw(this, frameSize, key, s.alpha)
    }
    private val recordUnder: DrawScope.() -> Unit = {
        if (!live) renderer.draw(this, inputs, transform, framePi, params.behind)
        val surface = params.surface
        if (surface != null) {
            if (transform.scaleX != 1f || transform.scaleY != 1f || renderer.readsEverySourceLive) clipPath(surfaceClip(), block = surface) else surface()
        }
    }
    private val recordOver: DrawScope.() -> Unit = { params.front?.invoke(this) }
    private val recordBody: DrawScope.() -> Unit = {
        layers.under.draw(this)
        layers.content.draw(this)
        layers.over.draw(this)
    }
    private val drawBody: DrawScope.() -> Unit = { layers.body.draw(this) }
    private val recordDecor: DrawScope.() -> Unit = {
        val spec = frameSpec
        val rim = spec?.rim
        if (rim != null) rims.draw(this, frameSize, frameRadii, rimWidthPx, rimSoftnessPx, rim.style, rim.alpha, rimInsetPx, rim.shadeColor, rim.litColor)
        val inner = spec?.innerShadow
        val key = innerKey
        if (inner != null && key != null) decorations.draw(this, frameSize, key, inner.alpha)
    }
    private val recordExport: DrawScope.() -> Unit = {
        val p = params
        val draw = p.exportDraw
        if (draw != null) {
            draw.invoke(this, framePi)
        } else {
            p.behind?.invoke(this)
            p.surface?.invoke(this)
            p.front?.invoke(this)
        }
    }
    private val recordPress: DrawScope.() -> Unit = { params.exportDraw?.invoke(this, 1f) }
    private val pressInvoker: () -> Unit = {
        exportPressLayer?.record(Density(lastDensity), lastLayoutDirection, lastISize, recordPress)
    }

    /** 노드 위치 콜백: 이 노드의 루트 좌표 원점과, 그 시점의 층 이동 값(보정 기준)을 기록. */
    fun onPositioned(root: Offset, size: Size, density: Float): Boolean {
        val prevRoot = myRoot
        val prevTx = stampTx
        val prevTy = stampTy
        val prevPx = stampPivotShiftX
        val prevPy = stampPivotShiftY
        val first = !positioned
        myRoot = root
        positioned = true
        stampScope.reset()
        stampScope.size = size
        stampScope.density = density
        params.layerBlock?.invoke(stampScope)
        stampTx = stampScope.translationX
        stampTy = stampScope.translationY
        stampPivotShiftX = stampScope.transformOrigin.pivotFractionX * size.width * (1f - stampScope.scaleX)
        stampPivotShiftY = stampScope.transformOrigin.pivotFractionY * size.height * (1f - stampScope.scaleY)
        placedSize = size
        val relChanged = relativeChanged(root, prevRoot)
        val changed = relChanged || stampTx != prevTx || stampTy != prevTy ||
            stampPivotShiftX != prevPx || stampPivotShiftY != prevPy
        if (first || relChanged) resizeWindow()
        return changed
    }

    /**
     * [source] 하나의 원점 기준 상대 위치만 현재 좌표 [now] 로 판정한다. 읽는 소스가 여럿이면 소스 노드 콜백이 하나씩 차례로 오므로
     * 아직 통지 전인 다른 소스의 낡은 원점으로 어긋남을 판정하지 않는다. 소스가 읽는 목록에 없으면 변화로 본다.
     */
    private fun sourceRelativeChanged(now: Offset, source: GlassSource): Boolean {
        val i = readSources.indexOf(source)
        if (i < 0 || relative.size != 2 * readSources.size) return true
        val dx = now.x - source.rootOrigin.x
        val dy = now.y - source.rootOrigin.y
        if (abs(dx - relative[2 * i]) <= RelativeEpsilon && abs(dy - relative[2 * i + 1]) <= RelativeEpsilon) return false
        relative[2 * i] = dx
        relative[2 * i + 1] = dy
        return true
    }

    /** 읽는 소스 각각의 원점 기준 이 노드 위치(마지막으로 변화로 판정한 값). */
    private var relative = FloatArray(0)

    /** 소스 기준 상대 위치가 [RelativeEpsilon] 넘게 바뀌었는지. 읽는 소스가 없으면 루트 좌표 변화. 소스와 함께 층이 통째로 움직이는 전환에서는 변하지 않는다. */
    private fun relativeChanged(root: Offset, prevRoot: Offset): Boolean {
        val n = readSources.size
        if (n == 0) return root != prevRoot
        var changed = relative.size != 2 * n
        if (changed) relative = FloatArray(2 * n)
        for (i in 0 until n) {
            val origin = readSources[i].rootOrigin
            val dx = root.x - origin.x
            val dy = root.y - origin.y
            if (abs(dx - relative[2 * i]) > RelativeEpsilon || abs(dy - relative[2 * i + 1]) > RelativeEpsilon) {
                relative[2 * i] = dx
                relative[2 * i + 1] = dy
                changed = true
            }
        }
        return changed
    }

    /** 루트 좌표 reach 를 소스 층 좌표로 바꿔 첫 스냅샷 소스 기준 합집합으로 모은다. reach 가 있으면 현재 경계도 포함. reach 람다 자체가 없으면 소스 전체, 람다는 있으나 아직 경계를 모르면(첫 배치 전) 빈 창이라 전체 페이지 스냅샷이 만들어지지 않는다. */
    private fun unionArea(): Rect? {
        val layers = snapLayers
        if (layers.isEmpty()) return null
        val frame = layers[0].source
        val reach = windowReach
        if (reach == null && params.reach != null) return null
        var union: Rect? = null
        for (layer in layers) {
            val src = layer.source
            var r = if (reach == null) {
                Rect(0f, 0f, src.layerSize.width.toFloat(), src.layerSize.height.toFloat())
            } else {
                reach.translate(-src.rootOrigin.x, -src.rootOrigin.y)
            }
            if (reach != null && positioned) {
                val bx = myRoot.x - src.rootOrigin.x
                val by = myRoot.y - src.rootOrigin.y
                r = Rect(minOf(r.left, bx), minOf(r.top, by), maxOf(r.right, bx + lastISize.width), maxOf(r.bottom, by + lastISize.height))
            }
            val moved = r.translate(src.offsetFrom(frame))
            union = union?.let { u -> Rect(minOf(u.left, moved.left), minOf(u.top, moved.top), maxOf(u.right, moved.right), maxOf(u.bottom, moved.bottom)) } ?: moved
        }
        return union
    }

    private fun resizeWindow() {
        val lc = lifecycle ?: return
        windowReach = params.reach?.invoke()
        windowArea = unionArea()
        lc.onSize(windowRect())
    }

    /**
     * 소스 입력 종류·스냅샷 목표·창·에포크를 다시 맞춘다. 상태를 읽는 람다와 에포크를 여기서 읽으므로
     * 노드는 이 호출을 관찰 블록 안에서 부르고 읽은 값이 바뀌면 다시 부른다.
     */
    fun refresh(size: Size, density: Float) {
        lastDensity = density
        lastISize = IntSize(ceil(size.width).toInt(), ceil(size.height).toInt())
        val p = params
        syncExport(p)
        val all = p.sources.layers
        syncReaders(all)
        kinds = Array(all.size) { if (renderer.readsEverySourceLive) InputKind.Live else inputKind(this, all[it].source, caps) }
        lives = arrayOfNulls(all.size)
        val picked = ArrayList<SourceLayer>(all.size)
        for (i in 0 until all.size) if (kinds[i] != InputKind.Live) picked.add(all[i])
        val s0 = p.spec(0f)
        val s1 = p.spec(1f)
        if (picked.isEmpty() || (s0 == null && s1 == null)) {
            releaseLifecycle()
            return
        }
        snapLayers = picked
        val snapSources = GlassSources(picked, p.sources.base)
        val variants = snapshotVariants({ pi -> neutral(if (pi == 0f) s0 else s1) }, snapSources)
        if (variants.isEmpty()) {
            releaseLifecycle()
            return
        }
        snapVariantCount = variants.size
        var hide: GlassSource? = null
        for (i in 0 until all.size) if (kinds[i] == InputKind.SnapshotHidden) {
            val candidate = all[i].source
            if (hide == null || candidate.memberCount > hide.memberCount) hide = candidate
        }
        windowMargin = maxOf(margin(s0, density), margin(s1, density))
        windowReach = p.reach?.invoke()
        windowArea = unionArea()
        val rect = windowRect()
        val sigma = if (live) 0f else minOf(sigmaPx(s0, density), sigmaPx(s1, density))
        val lc = lifecycle ?: SnapshotLifecycle(window).also {
            it.onReady = { onSnapshotReady() }
            lifecycle = it
        }
        val exportAny = picked.any { it.source.isExport }
        lc.bind(SnapshotTarget(variants, snapSources, hide, sigma, if (exportAny) { _ -> pressRecordAll() } else null), rect)
        ComposeSnapshot.withoutReadObservation { syncEpoch() }
    }

    /**
     * 스냅샷 소스들의 에포크 합을 수명주기에 알린다. 에포크만 읽는 작은 블록이라 노드가 별도 관찰 블록으로 부르며,
     * 구조(소스·스펙) 갱신인 [refresh] 와 달리 할당이 없다. [bake] 는 그리기 안에서만 참이며, 관찰 콜백에서 동기로 구우면
     * 굽는 그리기가 소스를 다시 기록해 에포크를 올리므로 콜백이 다시 불리는 순환이 된다.
     */
    fun syncEpoch(bake: Boolean = false) {
        if (renderer.readsEverySourceLive) {
            for (layer in params.sources.layers) layer.source.epoch
            onInvalidate()
            return
        }
        val lc = lifecycle ?: return
        var plain = 0
        var exported = 0
        for (i in 0 until snapLayers.size) {
            val source = snapLayers[i].source
            if (source.isExport) exported += source.epoch else plain += source.epoch
        }
        lc.onEpoch(plain, exported, bake)
    }

    private fun syncReaders(layers: List<SourceLayer>) {
        val next = ArrayList<GlassSource>(layers.size)
        for (i in 0 until layers.size) next.add(layers[i].source)
        for (i in 0 until readSources.size) if (!next.contains(readSources[i])) readSources[i].removeReader(this)
        for (i in 0 until next.size) next[i].addReader(this)
        readSources = next
    }

    /** 스냅샷 창: 소스 층 좌표 reach(+현재 경계) 합집합 + 표본 마진 + F14 배율이 키운 만큼 (S−1)·크기/2. */
    private fun windowRect(): IntRect {
        val area = windowArea ?: return IntRect.Zero
        val grow = (maxScale - 1f).coerceAtLeast(0f) * maxOf(lastISize.width, lastISize.height) / 2f
        val margin = windowMargin + grow
        return IntRect(
            floor(area.left - margin).toInt(),
            floor(area.top - margin).toInt(),
            ceil(area.right + margin).toInt(),
            ceil(area.bottom + margin).toInt(),
        )
    }

    private fun pressRecordAll() {
        for (layer in snapLayers) if (layer.source.isExport) layer.source.pressRecorder?.invoke()
    }

    private fun neutral(spec: GlassSpec?): GlassSpec? =
        if (!live || spec == null) spec else spec.copy(body = spec.body.copy(adjust = null, blur = 0f))

    private fun margin(spec: GlassSpec?, density: Float): Float {
        val body = spec?.body ?: return 0f
        val lens = body.lens?.takeIf { it.isActive }
        val reach = if (lens != null) abs(lens.amount) * density * (if (lens.dispersion) DispersionReach * maxOf(1f, lens.dispersionGain) else 1f) else 0f
        val blur = if (live) 0f else body.blur * density
        return reach + blur + SampleMargin
    }

    private fun sigmaPx(spec: GlassSpec?, density: Float): Float =
        if (spec == null) Float.MAX_VALUE else blurSigma(spec.body.blur.coerceAtLeast(0f) * density)

    private fun syncExport(p: GlassParams) {
        val export = p.export ?: return
        export.isExport = true
        export.pressRecorder = if (p.exportDraw != null && exportPressLayer != null) pressInvoker else null
    }

    private fun releaseLifecycle() {
        lifecycle?.release()
        lifecycle = null
        snapLayers = emptyList()
        snapVariantCount = 0
    }

    fun draw(scope: DrawScope, content: DrawScope.() -> Unit) {
        val counters = GlassDebug.counters
        counters.onGlassDraw()
        val p = params
        val size = scope.size
        val density = scope.density
        lastDensity = density
        lastLayoutDirection = scope.layoutDirection
        lastISize = IntSize(ceil(size.width).toInt(), ceil(size.height).toInt())
        frameContent = content
        frameSize = size
        evaluateNode(size, density)
        val raw = p.progress()
        val pi = if (raw < 0f) 0f else if (raw > 1f) 1f else raw
        framePi = pi
        val spec = p.spec(pi)
        recordExport(scope)
        val valid = size.width > 0f && size.height > 0f && !size.width.isInfinite() && !size.height.isInfinite()
        lifecycle?.animating = pi > 0f && pi < 1f
        if (lifecycle?.animating == true && !renderer.readsEverySourceLive) ComposeSnapshot.withoutReadObservation { syncEpoch(bake = true) }
        lifecycle?.setWanted(spec != null && valid, pi > 0f)
        val fade = nodeScope.alpha
        if (fade >= 1f) {
            drawStack(scope, content, spec, valid, size, density)
            return
        }
        val canvas = scope.drawContext.canvas
        fadePaint.alpha = if (fade > 0f) fade else 0f
        canvas.saveLayer(fadeLayerBounds(size, spec?.shadow, density), fadePaint)
        try {
            drawStack(scope, content, spec, valid, size, density)
        } finally {
            canvas.restore()
        }
    }

    /** 노드 알파가 1 미만일 때만 쓰는 오프스크린 층 페인트. 알파를 컴포즈 층이 아니라 여기서 적용해 그림자 번짐이 노드 경계에 잘리지 않게 한다. */
    private val fadePaint = Paint()

    private fun drawStack(scope: DrawScope, content: DrawScope.() -> Unit, spec: GlassSpec?, valid: Boolean, size: Size, density: Float) {
        val p = params
        val counters = GlassDebug.counters
        val pi = framePi
        if (spec == null || !valid) {
            p.behind?.invoke(scope)
            p.surface?.invoke(scope)
            content(scope)
            p.front?.invoke(scope)
            return
        }
        frameSpec = spec
        val rtl = scope.layoutDirection == LayoutDirection.Rtl
        renderer.update(spec, size, density, rtl)
        syncKeys(spec, size, density, rtl)
        if (live) buildLiveInputs(pi) else buildSnapshotInputs()
        val isize = lastISize
        if (live && outputConsumed()) publishOutputReady(renderer.hasOutput)
        layers.content.record(scope, isize, recordContent)
        val shadow = spec.shadow
        val shadowOn = shadow != null && shadow.alpha > 0f
        if (shadowOn) layers.shadow.record(scope, isize, recordShadow)
        layers.under.record(scope, isize, recordUnder)
        layers.over.record(scope, isize, recordOver)
        layers.body.record(scope, isize, recordBody)
        val decorOn = spec.rim != null || spec.innerShadow != null
        if (decorOn) layers.decor.record(scope, isize, recordDecor)
        val shadowSkipped = shadowOn && !decorReady(p)
        if (shadowOn && !shadowSkipped) drawShadow(scope, p.staticShadow)
        if (live) {
            if (outputConsumed()) {
                renderer.draw(scope, inputs, transform, pi, params.behind)
                publishOutputReady(renderer.hasOutput)
            } else {
                params.behind?.invoke(scope)
            }
        }
        if (!live) publishOutputReady(renderer.hasOutput)
        masks.drawMasked(scope, size, frameRadii, drawBody)
        if (shadowSkipped && decorReady(p)) onInvalidate()
        if (masks.hasPending || decorations.hasPending || rims.hasPending) onTilesPending()
        if (decorOn && decorReady(p)) layers.decor.draw(scope)
        val rebuilt = renderer.rebuildCount
        if (rebuilt != lastRebuild) {
            counters.onBufferRealloc(rebuilt - lastRebuild)
            lastRebuild = rebuilt
        }
    }

    /** [GlassParams.outputReady] 를 쓰는 노드는 렌즈 출력이 준비되기 전 그림자·테두리를 그리지 않는다. 그리기 단계에서만 걸러 기록 캐시에는 영향이 없다. */
    private fun decorReady(p: GlassParams): Boolean = p.outputReady == null || renderer.hasOutput

    /**
     * [GlassParams.outputReady] 에 값을 알린다. 그리기 안에서 호출되므로 읽기 관찰을 끄고 바뀔 때만 쓴다.
     * true→false 전환은 상태 쓰기가 다음 프레임에 읽히므로 1프레임 지연된다.
     */
    private fun publishOutputReady(ready: Boolean) {
        val state = params.outputReady ?: return
        ComposeSnapshot.withoutReadObservation { if (state.value != ready) state.value = ready }
    }

    /** [static] 이면 노드 층 배율의 역배율을 피벗 기준으로 걸어 그림자의 최종 크기가 배율과 무관하게 정지 크기로 남게 한다. */
    private fun drawShadow(scope: DrawScope, static: Boolean) {
        val sx = transform.scaleX
        val sy = transform.scaleY
        if (!static || sx == 1f && sy == 1f || sx == 0f || sy == 0f) {
            layers.shadow.draw(scope)
            return
        }
        scope.withTransform({ scale(1f / sx, 1f / sy, transform.pivot) }) { layers.shadow.draw(this) }
    }

    private fun evaluateNode(size: Size, density: Float) {
        nodeScope.reset()
        nodeScope.size = size
        nodeScope.density = density
        params.layerBlock?.invoke(nodeScope)
        val dx = nodeScope.translationX - stampTx
        val dy = nodeScope.translationY - stampTy
        if (dx != 0f || dy != 0f) GlassDebug.counters.onTranslationMismatch()
        val sx = nodeScope.scaleX
        val sy = nodeScope.scaleY
        val px = nodeScope.transformOrigin.pivotFractionX * size.width
        val py = nodeScope.transformOrigin.pivotFractionY * size.height
        transform.scaleX = sx
        transform.scaleY = sy
        transform.pivot = Offset(px, py)
        shiftX = dx - stampPivotShiftX
        shiftY = dy - stampPivotShiftY
        val sc = maxOf(sx, sy)
        if (sc > maxScale) {
            maxScale = sc
            lifecycle?.onSize(windowRect())
        }
    }

    private fun gOf(source: GlassSource): Offset =
        Offset(myRoot.x - source.rootOrigin.x + shiftX, myRoot.y - source.rootOrigin.y + shiftY)

    private fun recordExport(scope: DrawScope) {
        val export = params.export ?: return
        val sink = exportLayer ?: return
        if (!exportObserving) {
            exportObserver.start()
            exportObserving = true
        }
        exportObserver.observeReads(this, onExportReadsChanged) {
            sink.record(scope, lastISize, recordExport)
        }
        if (exportDirty || framePi != lastExportPi || lastISize != lastExportSize) {
            export.onRecorded()
        }
        exportDirty = false
        lastExportPi = framePi
        lastExportSize = lastISize
    }

    private fun syncKeys(spec: GlassSpec, size: Size, density: Float, rtl: Boolean) {
        if (spec == memoSpec && size == memoSize && density == memoDensity && rtl == memoRtl) return
        memoSpec = spec
        memoSize = size
        memoDensity = density
        memoRtl = rtl
        val keys = SpecKeys.of(spec, size, density, rtl)
        frameRadii = keys.radii
        shadowKey = keys.shadow
        innerKey = keys.inner
        rimWidthPx = keys.rimWidthPx
        rimSoftnessPx = keys.rimSoftnessPx
        rimInsetPx = keys.rimInsetPx
    }

    private fun buildLiveInputs(pi: Float) {
        inputs.clear()
        val list = params.sources.layers
        var snapshotAdded = false
        for (i in 0 until list.size) {
            if (i < kinds.size && kinds[i] == InputKind.Live) {
                val src = list[i].source
                val input = lives[i] ?: SourceInput.Live(src).also { lives[i] = it }
                layerScope.reset()
                list[i].transform?.invoke(layerScope, pi)
                input.translationX = layerScope.translationX
                input.translationY = layerScope.translationY
                input.scaleX = layerScope.scaleX
                input.scaleY = layerScope.scaleY
                input.rotationZ = layerScope.rotationZ
                input.alpha = layerScope.alpha
                input.g = gOf(src)
                input.member = src.isMember(this)
                inputs.add(input)
            } else if (!snapshotAdded) {
                snapshotAdded = true
                addShaderSnapshot(pi)
            }
        }
    }

    private fun addShaderSnapshot(pi: Float) {
        val lc = lifecycle ?: return
        val rest = lc.current(lc.variantAt(0))
        val press = if (snapVariantCount > 1) lc.current(lc.variantAt(1)) else null
        if (rest != null && press != null) {
            if (pi >= 1f) {
                inputs.add(wrap(press, true, 1f))
            } else {
                inputs.add(wrap(rest, false, 1f))
                if (pi > 0f) inputs.add(wrap(press, true, pi))
            }
        } else if (rest != null) {
            inputs.add(wrap(rest, false, 1f))
        } else if (press != null) {
            inputs.add(wrap(press, true, 1f))
        }
    }

    private fun buildSnapshotInputs() {
        inputs.clear()
        val lc = lifecycle ?: return
        val rest = lc.current(lc.variantAt(0))
        if (rest != null) inputs.add(wrap(rest, false, 1f))
        if (snapVariantCount > 1) {
            val press = lc.current(lc.variantAt(1))
            if (press != null) inputs.add(wrap(press, true, 1f))
        }
    }

    private fun wrap(snap: Snapshot, press: Boolean, alpha: Float): SourceInput.Snapshot {
        val cached = if (press) pressWrap else restWrap
        val wrapped = if (cached != null && cached.bitmap === snap.bitmap && cached.origin == snap.origin && cached.scale == snap.scale) {
            cached
        } else {
            SourceInput.Snapshot(snap.bitmap, snap.origin, snap.scale, press).also { if (press) pressWrap = it else restWrap = it }
        }
        wrapped.g = gOf(snapLayers[0].source)
        wrapped.alpha = alpha
        return wrapped
    }

    /** detach: 스냅샷 구독·소유 층·렌더러 자원을 해제. 진행 중 결과는 큐가 폐기한다. */
    fun release() {
        if (exportObserving) {
            exportObserver.stop()
            exportObserver.clear()
            exportObserving = false
        }
        for (i in 0 until readSources.size) readSources[i].removeReader(this)
        readSources = emptyList()
        releaseLifecycle()
        params.export?.let {
            it.pressRecorder = null
            it.isExport = false
        }
        layers.release()
        renderer.release()
        publishOutputReady(false)
    }
}
