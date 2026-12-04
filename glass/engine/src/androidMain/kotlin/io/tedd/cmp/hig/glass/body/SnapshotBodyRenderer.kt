package io.tedd.cmp.hig.glass.body

import android.os.Build
import android.view.View
import android.view.ViewTreeObserver
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.requireView
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.model.GlassSpec
import io.tedd.cmp.hig.glass.snapshot.SnapPerf
import io.tedd.cmp.hig.glass.source.HideableLayer
import kotlin.math.roundToInt

private fun quantize(v: Float, step: Float): Float = (v / step).roundToInt() * step

private const val FieldGainStep = 1f / 64f

/** API 에 맞는 R-Snapshot 본체 렌더러: 29+ 는 `drawVertices` 고리, 그 미만은 `drawBitmapMesh` 팔. */
@OptIn(ExperimentalGlassApi::class)
internal fun createSnapshotBodyRenderer(): SnapshotBodyRenderer {
    val band = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) VerticesBandRenderer() else CpuLensBandRenderer()
    return SnapshotBodyRenderer(band, AndroidCanvasPort())
}

/**
 * R-Snapshot 본체 렌더러(Android 23~32). 입력은 스냅샷뿐이고 블러·색 조정은 스냅샷에 구워져 있으므로 여기서는
 * 안쪽 항등과 렌즈 고리만 그린다. 코너 마스크·장식·표면색은 노드가 같은 본체 층 안에서 합성한다.
 * 숨김 대상 층은 노드 소유 층이라 렌더러는 갖지 않는다.
 * [progress] 는 누름 진행도 π, [transformScale]·[transformPivot] 은 F14 배율·피벗(노드가 갱신).
 */
@OptIn(ExperimentalGlassApi::class)
internal class SnapshotBodyRenderer(
    val band: BandRenderer,
    private val port: NativeCanvasPort,
) : GlassBodyRenderer {
    var progress: Float = 1f
    var transformScale: Float = 1f
    var transformScaleY: Float = 1f
    var transformPivot: Offset = Offset.Zero

    override val liveLayerReference: Boolean = false

    override var hasOutput: Boolean = false
        private set

    override val rebuildCount: Int get() = band.counters.meshRebuilds

    override val hiddenLayers: List<HideableLayer> = emptyList()

    private var onWindowDraw: (() -> Unit)? = null
    private var hostView: View? = null
    private val drawListener = ViewTreeObserver.OnDrawListener { onWindowDraw?.invoke() }

    override fun attachWindowDraw(onDraw: () -> Unit) {
        onWindowDraw = onDraw
    }

    override fun attachHost(node: DelegatableNode) {
        val view = node.requireView()
        hostView?.viewTreeObserver?.takeIf { it.isAlive }?.removeOnDrawListener(drawListener)
        hostView = view
        view.viewTreeObserver.addOnDrawListener(drawListener)
    }

    private var lastSpec: GlassSpec? = null
    private var lastSize = Size.Unspecified
    private var lastDensity = 0f
    private var lastRtl = false

    override fun update(spec: GlassSpec, size: Size, density: Float, rtl: Boolean): Boolean {
        if (spec == lastSpec && size == lastSize && density == lastDensity && rtl == lastRtl) return false
        lastSpec = spec
        lastSize = size
        lastDensity = density
        lastRtl = rtl
        val lens = spec.body.lens?.takeIf { it.isActive && (it.amount > 0f || band is CpuLensBandRenderer) }
        val r = spec.radiiPx(density, rtl)
        band.update(
            BandParams(
                size = size,
                radii = CornerRadii(quantize(r.tl, 2f), quantize(r.tr, 2f), quantize(r.br, 2f), quantize(r.bl, 2f)),
                depth = if (lens != null) quantize(lens.depth * density, 0.5f) else 0f,
                amount = if (lens != null) quantize(lens.amount * density, 0.5f) else 0f,
                bias = lens?.centerBias ?: 0f,
                dispersion = lens?.dispersion == true && lens.dispersionGain > 0f,
                dispersionGain = lens?.dispersionGain ?: 1f,
                field = lens?.field,
                fieldGain = if (lens?.field != null) quantize(lens.fieldGain, FieldGainStep) else 0f,
                density = density,
            ),
        )
        return true
    }

    /**
     * 입력 중 Press 표시된 스냅샷은 Press 변형, 나머지는 Rest 변형으로 쓴다. 변형이 하나뿐이면 둘에 같은 입력이 쓰인다.
     * F14 가로·세로 배율은 CPU 렌즈만 따로 쓰고 메시·정점 렌더러는 (sx + sy) / 2 로 근사한다.
     */
    override fun draw(scope: DrawScope, inputs: List<SourceInput>, transform: Transform14, progress: Float, behind: (DrawScope.() -> Unit)?) {
        var press: SourceInput.Snapshot? = null
        var rest: SourceInput.Snapshot? = null
        for (i in 0 until inputs.size) {
            val input = inputs[i] as? SourceInput.Snapshot ?: continue
            if (input.press) press = input else rest = input
        }
        this.progress = progress
        transformScale = transform.scaleX
        transformScaleY = transform.scaleY
        transformPivot = transform.pivot
        val base = press ?: rest
        hasOutput = base != null
        if (press == null || rest == null) {
            val only = base
            drawBlend(scope, only, only, only?.g ?: Offset.Zero, behind)
        } else {
            drawBlend(scope, press, rest, press.g, behind)
        }
    }

    /**
     * Press 변형 [press] 와 Rest 변형 [rest] 로 π 에 따라 그림: π=1 은 Press 만, π=0 은 Rest 항등만,
     * 사이는 Press 에 π 진폭 고리를 그린 뒤 Rest 항등을 알파 (1 - π) 로 덧그림. 둘 다 null(Idle)이면 아무것도 그리지 않음.
     */
    fun drawBlend(scope: DrawScope, press: SourceInput.Snapshot?, rest: SourceInput.Snapshot?, g: Offset, behind: (DrawScope.() -> Unit)?) {
        behind?.invoke(scope)
        if (press == null && rest == null) return
        val pi = progress
        val s = transformScale
        val sy = transformScaleY
        val c = transformPivot
        port.begin(scope)
        val t = SnapPerf.begin("glass.blend")
        try {
            if (pi >= 1f) {
                if (press != null) band.draw(port, press, g, s, c, 1f, 1f, sy)
            } else if (pi <= 0f) {
                if (rest != null) band.draw(port, rest, g, s, c, 0f, 1f, sy)
            } else {
                if (press != null) band.draw(port, press, g, s, c, pi, 1f, sy)
                if (rest != null) band.draw(port, rest, g, s, c, 0f, 1f - pi, sy)
            }
        } finally {
            SnapPerf.end("glass.blend", t, "g${System.identityHashCode(this) and 0xfff}")
            port.end()
        }
    }

    override fun release() {
        hostView?.viewTreeObserver?.takeIf { it.isAlive }?.removeOnDrawListener(drawListener)
        hostView = null
        onWindowDraw = null
        lastSpec = null
    }
}
