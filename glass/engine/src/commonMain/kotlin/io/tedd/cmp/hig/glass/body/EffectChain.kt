package io.tedd.cmp.hig.glass.body

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.math.adjustMatrix
import io.tedd.cmp.hig.glass.math.blurSigma
import io.tedd.cmp.hig.glass.math.clampRadii
import io.tedd.cmp.hig.glass.model.GlassSpec
import io.tedd.cmp.hig.glass.model.RadialField
import io.tedd.cmp.hig.glass.model.SpecKey
import io.tedd.cmp.hig.glass.model.quantizedKey
import kotlin.math.roundToInt

/** 효과 체인 단계. 순서는 색 → 블러 → 렌즈·마스크 고정이고 마지막 단계는 항상 [LensMask]. */
internal enum class ChainStage { Color, Blur, LensMask }

/** 코너 마스크 4장의 셰이더 입력. 인덱스는 좌상·우상·우하·좌하, [exactBits] 는 키 정확 일치 마스크의 비트. */
internal class CornerMaskSlots {
    val bitmap = arrayOfNulls<ImageBitmap>(4)
    val fx = IntArray(4)
    val fy = IntArray(4)
    var exactBits = 0
}

/** 글래스 크기·4반경(px)으로 코너 마스크 슬롯을 채우는 함수. */
internal typealias CornerMaskResolver = (Size, CornerRadii, CornerMaskSlots) -> Unit

/** 시작/끝 기준 반경 dp 를 px 로 바꾸고 RTL 이면 좌우를 교환한 반경. 자르기는 쓰는 쪽에서 한다. */
@OptIn(ExperimentalGlassApi::class)
internal fun GlassSpec.radiiPx(density: Float, rtl: Boolean): CornerRadii {
    val r = shape
    return if (rtl) {
        CornerRadii(r.tr * density, r.tl * density, r.bl * density, r.br * density)
    } else {
        CornerRadii(r.tl * density, r.tr * density, r.br * density, r.bl * density)
    }
}

/** 렌즈 셰이더 유니폼 값. 렌즈가 없거나 비활성이면 깊이·세기 0 = 항등. */
internal class LensUniforms {
    val halfSize = FloatArray(2)
    val radii = FloatArray(4)
    val lens = FloatArray(3)
    var dispersion = 0f
    var edgeClamp = 0f
    var fieldGain = 0f
    var fieldStep = 0f
    val fieldScale = FloatArray(2)
    val fieldTable = FloatArray(RadialField.Knots * 4)
    val footprints = FloatArray(8)
    val pad = FloatArray(2)

    @OptIn(ExperimentalGlassApi::class)
    private fun fillField(field: RadialField?, gain: Float, density: Float) {
        if (field == null || !(gain > 0f)) {
            fieldGain = 0f
            return
        }
        fieldGain = gain
        fieldStep = field.step * density
        fieldScale[0] = field.scaleX - 1f
        fieldScale[1] = field.scaleY - 1f
        for (i in 0 until RadialField.Knots) {
            fieldTable[i * 4] = field.shift[i] * density
            fieldTable[i * 4 + 1] = field.splitX[i] * density
            fieldTable[i * 4 + 2] = field.splitY[i] * density
            fieldTable[i * 4 + 3] = field.blur[i] * density
        }
    }

    @OptIn(ExperimentalGlassApi::class)
    fun fill(spec: GlassSpec, w: Int, h: Int, density: Float, rtl: Boolean, slots: CornerMaskSlots, layerPad: Float) {
        pad[0] = layerPad
        pad[1] = layerPad
        halfSize[0] = w / 2f
        halfSize[1] = h / 2f
        val r = clampRadii(spec.radiiPx(density, rtl), w.toFloat(), h.toFloat())
        radii[0] = r.tl
        radii[1] = r.tr
        radii[2] = r.br
        radii[3] = r.bl
        val l = spec.body.lens?.takeIf { it.isActive }
        lens[0] = if (l != null) l.depth * density else 0f
        lens[1] = if (l != null) l.amount * density else 0f
        lens[2] = l?.centerBias ?: 0f
        dispersion = if (l?.dispersion == true) l.dispersionGain else 0f
        edgeClamp = if (l?.edgeClamp == true) 1f else 0f
        fillField(l?.field, l?.fieldGain ?: 0f, density)
        for (i in 0 until 4) {
            val has = slots.bitmap[i] != null
            footprints[i * 2] = if (has) slots.fx[i].toFloat() else 0f
            footprints[i * 2 + 1] = if (has) slots.fy[i].toFloat() else 0f
        }
    }
}

/** 효과 체인 생성 입력. [colorMatrix] 오프셋은 0~1 정규화, [blurSigma] 0 은 블러 없음. */
internal class EffectChainPlan(
    val stages: List<ChainStage>,
    val colorMatrix: FloatArray?,
    val blurSigma: Float,
    val uniforms: LensUniforms,
    val masks: CornerMaskSlots,
)

/** 플랫폼 효과 체인 생성기. 호출은 키가 바뀔 때만이며 [plan] 은 호출 안에서만 읽는다. */
internal fun interface EffectChainFactory<E : Any> {
    fun create(plan: EffectChainPlan): E
}

/** F7 패딩: 색 효과 뒤 블러면 블러 반경, 굴절이 실행되면 그 깊이만큼 줄임. 효과 생성 시점 값 기준. */
@OptIn(ExperimentalGlassApi::class)
internal fun layerPad(spec: GlassSpec, density: Float): Float {
    var pad = 0f
    val color = spec.body.adjust?.takeUnless { it.isNoOp }
    if (spec.body.blur > 0f && color != null) pad = spec.body.blur * density
    val lens = spec.body.lens?.takeIf { it.isActive }
    if (lens != null) pad = maxOf(pad - lens.depth * density, 0f)
    return pad
}

private data class EffectChainKey(val spec: SpecKey, val w: Int, val h: Int, val exactBits: Int)

/** 노드당 효과 체인 1개의 생성 시점 관리. 키 = 양자화 스펙 + 정수 크기 + 마스크 정확 일치 비트, 위치는 제외. */
@OptIn(ExperimentalGlassApi::class)
internal class EffectChainState<E : Any>(
    private val factory: EffectChainFactory<E>,
    private val resolveMasks: CornerMaskResolver,
) {
    private val slots = CornerMaskSlots()
    private var key: EffectChainKey? = null
    private var lastSpec: GlassSpec? = null
    private var lastW = 0f
    private var lastH = 0f
    private var lastDensity = Float.NaN
    private var lastRtl = false
    private var radii = CornerRadii(0f, 0f, 0f, 0f)

    var effect: E? = null
        private set
    var width = 0
        private set
    var height = 0
        private set

    /** F7 패딩(px, 실수). 효과 층은 정수 부분만큼 사방으로 커지고 소수 부분은 소스 이동에 남는다. */
    var pad = 0f
        private set

    var creations = 0
        private set

    fun update(spec: GlassSpec, size: Size, density: Float, rtl: Boolean): Boolean {
        val w = size.width
        val h = size.height
        if (!(w > 0f && h > 0f) || w.isInfinite() || h.isInfinite() || !(density > 0f) || density.isInfinite()) {
            release()
            return false
        }
        val sameInputs = spec == lastSpec && w == lastW && h == lastH && density == lastDensity && rtl == lastRtl
        if (!sameInputs) radii = spec.radiiPx(density, rtl)
        resolveMasks(size, radii, slots)
        if (sameInputs && key?.exactBits == slots.exactBits) {
            return false
        }
        lastSpec = spec
        lastW = w
        lastH = h
        lastDensity = density
        lastRtl = rtl
        val iw = w.roundToInt()
        val ih = h.roundToInt()
        val next = EffectChainKey(spec.quantizedKey(density, rtl), iw, ih, slots.exactBits)
        if (next == key) return false
        key = next
        width = iw
        height = ih
        pad = layerPad(spec, density)
        effect = factory.create(plan(spec, iw, ih, density, rtl, pad))
        creations++
        return true
    }

    fun release() {
        key = null
        lastSpec = null
        effect = null
    }

    private fun plan(spec: GlassSpec, w: Int, h: Int, density: Float, rtl: Boolean, layerPad: Float): EffectChainPlan {
        val adjust = spec.body.adjust?.takeUnless { it.isNoOp }
        val blur = if (spec.body.blur > 0f) blurSigma(spec.body.blur * density) else 0f
        val stages = ArrayList<ChainStage>(3)
        if (adjust != null) stages += ChainStage.Color
        if (blur > 0f) stages += ChainStage.Blur
        stages += ChainStage.LensMask
        val uniforms = LensUniforms().also { it.fill(spec, w, h, density, rtl, slots, layerPad) }
        return EffectChainPlan(
            stages = stages,
            colorMatrix = adjust?.let { adjustMatrix(it.brightness, it.contrast, it.saturation) },
            blurSigma = blur,
            uniforms = uniforms,
            masks = slots,
        )
    }
}
