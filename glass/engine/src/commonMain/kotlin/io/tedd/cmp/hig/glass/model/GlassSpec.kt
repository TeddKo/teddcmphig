package io.tedd.cmp.hig.glass.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.math.CornerRadii
import kotlin.math.roundToInt

/** 색 조정(F6)의 밝기·대비·채도. (0, 1, 1) 은 무연산. */
@ExperimentalGlassApi
@Immutable
data class Adjust(val brightness: Float, val contrast: Float, val saturation: Float) {
    val isNoOp: Boolean get() = brightness == 0f && contrast == 1f && saturation == 1f
}

/**
 * 반경 굴절장 표(옵트인). 림에서 안쪽 거리 u 를 [step] dp 간격 [Knots] 개 매듭으로 나눈 표이고 마지막 매듭 뒤는 0 으로 이어진다. 값은 dp.
 * [shift] 는 G 채널 표본 변위 g(u)(법선 바깥 방향이 양수, 부호 교차 허용), [splitX]·[splitY] 는 R−B 변위 차의 x·y 성분 진폭(각각 법선 y·x 에 곱함),
 * [blur] 는 띠에서 추가되는 블러 σ. [scaleX]·[scaleY] 는 렌즈 중심 기준 배율 J 로 변위에 (J − 1)·p 로 더해진다.
 * 같은 인스턴스를 공유하는 것을 전제로 동일성으로만 비교한다.
 */
@ExperimentalGlassApi
@Immutable
class RadialField(
    val step: Float,
    val shift: FloatArray,
    val splitX: FloatArray,
    val splitY: FloatArray,
    val blur: FloatArray,
    val scaleX: Float,
    val scaleY: Float,
) {
    init {
        require(step > 0f) { "step=$step" }
        require(shift.size == Knots && splitX.size == Knots && splitY.size == Knots && blur.size == Knots) { "knots must be $Knots" }
    }

    companion object {
        const val Knots = 49
    }
}

/**
 * 굴절(F4·F5). 깊이·세기는 dp, centerBias 는 0 또는 1, dispersion 은 분산 켬. 세기가 음수면 가장자리가 바깥 내용을 끌어들이는 축소 굴절이다(스냅샷 경로 제외).
 * [dispersionGain] 은 분산 표본 간격 배율(기본 1, 림 근처 굴절 변위에 비례해 가장자리 띠만 넓어지거나 좁아짐). GL 경로는 0.5 초과일 때만 분산을 켜 7표본 간격에 그대로 곱하고, 메시·CPU·스냅샷 경로는 0 초과일 때 켜며 0 이하이면 분산 없이 한 번만 그린다. 1 을 넘으면 분산 도달 거리도 같은 배율로 넓어진다.
 * [edgeClamp] 는 GL 경로 전용으로, 변위 곡선의 가장자리 기울기를 상한으로 잘라 림 바깥 라벨 조각을 없앤다. 기본은 끔.
 * [field] 가 있으면 GL·AGSL·SkSL 경로는 깊이·세기 곡선 대신 [RadialField] 표를 [fieldGain] 배로 쓰고(분산 7표본 항상 켬), 스냅샷 경로는 깊이·세기 곡선으로 대체한다. 기본 null 은 끔.
 */
@ExperimentalGlassApi
@Immutable
data class Lens(
    val depth: Float,
    val amount: Float,
    val centerBias: Float,
    val dispersion: Boolean,
    val edgeClamp: Boolean = false,
    val field: RadialField? = null,
    val fieldGain: Float = 1f,
    val dispersionGain: Float = 1f,
) {
    val isActive: Boolean get() = depth > 0f && amount != 0f
}

/** 몸체 효과. blur 는 반경 dp, 0 이하면 블러 없음. */
@ExperimentalGlassApi
@Immutable
data class BodyEffects(val adjust: Adjust?, val blur: Float, val lens: Lens?)

/** 림 스타일(F10). [LitOver] 는 [Lit] 과 같은 세기를 가산이 아닌 흰색 알파 합성으로 얹는다(밝은 바탕에서 과다 밝아지지 않는 탭 칩용 옵트인). */
@ExperimentalGlassApi
enum class RimStyle { Lit, LitOver, Ambient, Flat }

/** 림. 폭·소프트니스 dp. [shadeColor]·[litColor] 는 [RimStyle.Ambient] 의 어두운 쪽·밝은 쪽 색(알파는 무시, 기본 검정·흰색). [inset] 은 림을 가장자리에서 안쪽으로 옮기는 dp(기본 0, 모서리 반경도 같은 만큼 줄어 윤곽이 평행). */
@ExperimentalGlassApi
@Immutable
data class Rim(
    val style: RimStyle,
    val width: Float,
    val softness: Float,
    val alpha: Float,
    val inset: Float = 0f,
    val shadeColor: Color = Color(0f, 0f, 0f),
    val litColor: Color = Color(1f, 1f, 1f),
)

/** 그림자(F11·F12 공통). 반경·오프셋 dp. */
@ExperimentalGlassApi
@Immutable
data class Shadow(val radius: Float, val offsetX: Float, val offsetY: Float, val color: Color, val alpha: Float)

/** 안쪽 그림자(F12). 필드 구성은 바깥 그림자와 같음. */
@ExperimentalGlassApi
typealias InnerShadow = Shadow

/** 글래스 한 면의 시각 값. 형상은 시작/끝 기준 반경 dp(RTL 은 키 계산에서 교환). */
@ExperimentalGlassApi
@Immutable
data class GlassSpec(
    val shape: CornerRadii,
    val body: BodyEffects,
    val rim: Rim?,
    val shadow: Shadow?,
    val innerShadow: InnerShadow?,
)

/** 양자화 4반경(px 2 단위). */
@ExperimentalGlassApi
data class CornerKey(val tl: Int, val tr: Int, val br: Int, val bl: Int)

/** 양자화 림. */
@ExperimentalGlassApi
data class RimKey(val style: RimStyle, val width: Int, val softness: Int, val alpha: Int, val shade: Int = 0, val lit: Int = 0)

/** 양자화 그림자. */
@ExperimentalGlassApi
data class ShadowKey(val radius: Int, val offsetX: Int, val offsetY: Int, val color: Int, val alpha: Int)

/** 스펙의 양자화 동일성 키. 같으면 마스크·메시·타일 재생성 불필요. */
@ExperimentalGlassApi
data class SpecKey(
    val radii: CornerKey,
    val adjust: Adjust,
    val blur: Int,
    val lensDepth: Int,
    val lensAmount: Int,
    val lensBias: Int,
    val lensDispersion: Boolean,
    val lensEdgeClamp: Boolean,
    val lensField: RadialField?,
    val lensFieldGain: Int,
    val rim: RimKey?,
    val shadow: ShadowKey?,
    val innerShadow: ShadowKey?,
    val effectCount: Int,
    val density: Int,
    val rtl: Boolean,
    val lensDispersionGain: Int = 0,
)

private val NoAdjust = Adjust(0f, 1f, 1f)

private fun q(v: Float, step: Float): Int = (v / step).roundToInt()

private fun Shadow.key(d: Float) =
    ShadowKey(q(radius * d, 0.5f), q(offsetX * d, 0.5f), q(offsetY * d, 0.5f), color.toArgb(), q(alpha, 0.01f))

/** 블러 0.5px·반경 2px·알파 0.01 양자화 키. 밀도·RTL 이 키에 포함되고 RTL 이면 TL↔TR·BL↔BR 교환. */
@ExperimentalGlassApi
fun GlassSpec.quantizedKey(density: Float, rtl: Boolean): SpecKey {
    val r = shape
    val tl = q((if (rtl) r.tr else r.tl) * density, 2f)
    val tr = q((if (rtl) r.tl else r.tr) * density, 2f)
    val br = q((if (rtl) r.bl else r.br) * density, 2f)
    val bl = q((if (rtl) r.br else r.bl) * density, 2f)
    val adjust = body.adjust?.takeUnless { it.isNoOp } ?: NoAdjust
    val lens = body.lens?.takeIf { it.isActive }
    val effects = (if (adjust.isNoOp) 0 else 1) + (if (body.blur > 0f) 1 else 0) + (if (lens != null) 1 else 0)
    return SpecKey(
        radii = CornerKey(tl, tr, br, bl),
        adjust = adjust,
        blur = if (body.blur > 0f) q(body.blur * density, 0.5f) else 0,
        lensDepth = if (lens != null) q(lens.depth * density, 0.5f) else 0,
        lensAmount = if (lens != null) q(lens.amount * density, 0.5f) else 0,
        lensBias = if (lens != null) q(lens.centerBias, 0.01f) else 0,
        lensDispersion = lens?.dispersion == true,
        lensDispersionGain = if (lens?.dispersion == true) q(lens.dispersionGain, 0.01f) else 0,
        lensEdgeClamp = lens?.edgeClamp == true,
        lensField = lens?.field,
        lensFieldGain = if (lens?.field != null) q(lens.fieldGain, 0.01f) else 0,
        rim = rim?.let { RimKey(it.style, q(it.width * density, 0.5f), q(it.softness * density, 0.5f), q(it.alpha, 0.01f), it.shadeColor.toArgb(), it.litColor.toArgb()) },
        shadow = shadow?.key(density),
        innerShadow = innerShadow?.key(density),
        effectCount = effects,
        density = q(density, 0.01f),
        rtl = rtl,
    )
}
