package io.tedd.cmp.hig.components.glass

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.model.Adjust
import io.tedd.cmp.hig.glass.model.BodyEffects
import io.tedd.cmp.hig.glass.model.GlassSpec
import io.tedd.cmp.hig.glass.model.Lens
import io.tedd.cmp.hig.glass.model.RadialField
import io.tedd.cmp.hig.glass.model.Rim
import io.tedd.cmp.hig.glass.model.RimStyle
import io.tedd.cmp.hig.glass.model.Shadow
import io.tedd.cmp.hig.components.foundation.GlassTintDefaultStep
import io.tedd.cmp.hig.components.foundation.GlassTintSteps
import kotlin.math.roundToInt

/** 누름 진행도 π 를 [Steps] 단계로 양자화해 [GlassSpec] 을 단계마다 한 번만 만든다. 0 과 1 은 정확한 값이다. */
@OptIn(ExperimentalGlassApi::class)
internal class PiSpecs(private val build: (Float) -> GlassSpec) {
    private val cache = arrayOfNulls<GlassSpec>(Steps + 1)

    fun at(pi: Float): GlassSpec {
        val i = (pi.coerceIn(0f, 1f) * Steps).roundToInt()
        return cache[i] ?: build(i / Steps.toFloat()).also { cache[i] = it }
    }

    companion object {
        const val Steps = 64
    }
}

/**
 * 글래스 한 면의 시각 값(SPEC F17 프리셋 표). 값은 dp, π 는 누름 진행도.
 * 면색(surface)·눌림 광은 컴포넌트가 그리며 여기에는 [GlassSpec] 과 π 별 알파만 둔다.
 * 같은 입력에는 같은 인스턴스를 돌려줘 그리기 단계의 람다가 프레임마다 할당하지 않는다.
 */
@OptIn(ExperimentalGlassApi::class)
object GlassPresets {
    /** 캡슐·원: 엔진이 노드 크기의 절반으로 잘라 쓰는 충분히 큰 반경. */
    const val CapsuleRadius = 1024f

    private val Capsule = CornerRadii(CapsuleRadius, CapsuleRadius, CapsuleRadius, CapsuleRadius)
    private val Square = CornerRadii(0f, 0f, 0f, 0f)
    private val ShadowBlack = Color(red = 0f, green = 0f, blue = 0f)
    private val Saturate = Adjust(0f, 1f, 1.5f)
    private val DialogLightAdjust = Adjust(0.2f, 1f, 1.5f)

    private const val AmbientRimWidth = 0.5f / 1.5f
    private const val AmbientRimSoftness = 0.25f / 1.5f
    private const val PlatterShadowRadius = 13f
    private const val PlatterShadowOffsetY = 10f
    private const val PlatterShadowAlpha = 0.105f
    /** 탭 바 플래터 눌림 광 사각형 알파: iOS 26.5 회색 158 배경에서 플래터 211 → 222. 사본 플래터도 같은 값으로 밝아져 렌즈 안쪽이 읽는다. */
    const val TabPlatterPressGlowAlpha = 0.25f
    private const val TabChipLensDepth = 6.1f
    private const val TabChipLensAmount = -3.1f
    /** 탭 바 플래터·사본 블러 반경: iOS 26.5 격자선 진폭 약 0.12 → σ 약 1.3pt 실측값(스크롤 에지 가림막을 읽은 뒤에는 같은 색 행 글자 비침도 iOS 와 같은 정도). */
    private const val TabPlatterBlur = 2f
    private const val ChipShadowRadius = 6f
    private const val ChipShadowOffsetY = 7f
    private const val ChipShadowAlpha = 0.1f
    /** 슬라이더 렌즈 안쪽 위 그림자 알파: iOS 26.5 실측 위쪽 218 / 평탄부 247 (토글 썸 0.15 보다 진함). */
    private const val SliderInnerShadowAlpha = 0.2f
    private const val SliderPressedShadowRadius = 6f
    private const val SliderPressedShadowOffsetY = 6f
    private val SliderPressedShadowColor = Color(red = 0.12f, green = 0.28f, blue = 0.50f, alpha = 0.11f)

    /** 슬라이더 렌즈 분산 간격 배율: iOS 림의 얇은 분홍·청록 띠. */
    private const val SliderDispersionGain = 2.5f

    /** 슬라이더 분산 곡선 크기·폭 압축 배율([SliderLensField]). */
    private const val SliderSplitScale = 0.5f
    private const val SliderSplitStretch = 2f

    /** 슬라이더 렌즈 림 알파 배율: iOS 실측 위쪽 림이 덜 어두움. */
    private const val SliderRimScale = 1.4f

    /** 슬라이더 림 색: iOS 실측 위쪽 림은 청록 한 줄(72/153/170), 밝은 쪽은 옅은 라벤더. */
    private val SliderRimShade = Color(red = 0f, green = 0.45f, blue = 0.6f)
    private val SliderRimLit = Color(red = 0.8f, green = 0.84f, blue = 1f)

    /** 다크 슬라이더 림 색: iOS 실측 위쪽 림 5/19/50(짙은 파랑), 아래쪽 밝은 림 73/85/84. */
    private val SliderRimShadeDark = Color(red = 0.05f, green = 0.2f, blue = 0.52f)
    private val SliderRimLitDark = Color(red = 0.75f, green = 0.88f, blue = 0.87f)
    private const val SliderRestShadowRadius = 11f
    private const val SliderRestShadowOffsetY = 1f
    private const val SliderRestShadowColor = 0.12f
    private const val RimWidth = 0.5f
    /**
     * 탭 칩 림 하이라이트: iOS 26.5 림 안쪽 0~3pt 프로파일(정점 1pt·반치폭 약 1.5pt·3pt 에서 소멸)에 맞춘 두께와 가장자리 번짐.
     * 밝기는 플래터 위에서 흰색 알파 약 0.37(바탕 B 207 → 225)이라 가산이 아닌 알파 합성([RimStyle.LitOver])으로 그린다.
     */
    private const val TabChipRimWidth = 1.25f
    private const val TabChipRimSoftness = 0.25f
    private const val RimSoftness = 0.25f
    private const val PopoverBlur = 40f

    /** clear 표 σ(pt) 를 엔진 블러로 환산하는 계수: 실측 2f ≈ σ 1.3pt. */
    private const val ClearBlurPerSigma = 2f / 1.3f

    private fun flatRim() = Rim(RimStyle.Flat, RimWidth, RimSoftness, 1f)
    private fun litRim(alpha: Float) = Rim(RimStyle.Lit, RimWidth, RimSoftness, alpha)
    private fun outerShadow(radius: Float, y: Float, color: Float, alpha: Float) =
        Shadow(radius, 0f, y, ShadowBlack.copy(alpha = color), alpha)

    private val button = GlassSpec(
        Capsule, BodyEffects(Saturate, 2f, Lens(12f, 24f, 0f, false)), litRim(1f), outerShadow(24f, 4f, 0.1f, 1f), null,
    )

    private val SliderField = SliderLensField.build(5f, 7f, SliderSplitScale, SliderSplitStretch)

    private val slider = PiSpecs { pi ->
        thumbBuild(pi, 5f, 7f, sliderShadow(pi), field = SliderField, dispersionGain = SliderDispersionGain, rimScale = SliderRimScale, rimShade = SliderRimShade, rimLit = SliderRimLit, innerAlpha = SliderInnerShadowAlpha)
    }

    private val sliderDark = PiSpecs { pi ->
        thumbBuild(pi, 5f, 7f, sliderShadow(pi), field = SliderField, dispersionGain = SliderDispersionGain, rimScale = SliderRimScale, rimShade = SliderRimShadeDark, rimLit = SliderRimLitDark, innerAlpha = SliderInnerShadowAlpha)
    }

    /** 슬라이더 썸 바깥 그림자: 정지(반경 11·y 1·검정 α0.12)에서 눌림(반경 6·y 6·청회색)으로 π 따라 바뀐다. 눌림은 iOS 실측 렌즈 위쪽 번짐 없음, 아래 최대 약 -10%(청색 채널 덜 어두움). */
    private fun sliderShadow(pi: Float): Shadow = Shadow(
        SliderRestShadowRadius + (SliderPressedShadowRadius - SliderRestShadowRadius) * pi,
        0f,
        SliderRestShadowOffsetY + (SliderPressedShadowOffsetY - SliderRestShadowOffsetY) * pi,
        lerp(ShadowBlack.copy(alpha = SliderRestShadowColor), SliderPressedShadowColor, pi),
        1f,
    )

    /**
     * 토글 썸 렌즈 굴절 세기: iOS 26.5 UISwitch 눌림 영상 실측에서 렌즈 안쪽 트랙 초록 높이 약 29pt(트랙 28pt)로 거의 확대 없음.
     * 세기 10 은 안쪽이 약 1.3 배로 부풀어 트랙이 렌즈 가장자리까지 차올라 흰 테두리가 사라졌다.
     */
    private const val ToggleLensAmount = 4f

    private val toggle = PiSpecs { pi -> thumbBuild(pi, 5f, ToggleLensAmount) }
    private val chip = PiSpecs { pi -> tabChipBuild(pi) }
    private val segment = PiSpecs { pi -> segmentBuild(pi) }

    private fun thumbBuild(pi: Float, depth: Float, amount: Float, rest: Shadow = outerShadow(4f, 4f / 6f, 0.05f, 1f), field: RadialField? = null, dispersionGain: Float = 1f, rimScale: Float = 1f, rimShade: Color = ShadowBlack, rimLit: Color = Color(1f, 1f, 1f), innerAlpha: Float = 0.15f) = GlassSpec(
        Capsule,
        BodyEffects(null, 8f * (1f - pi), Lens(depth * pi, amount * pi, 0f, true, field = field, fieldGain = pi, dispersionGain = dispersionGain)),
        Rim(RimStyle.Ambient, AmbientRimWidth, AmbientRimSoftness, pi * rimScale, 0f, rimShade, rimLit),
        rest,
        Shadow(4f * pi, 0f, 4f * pi, ShadowBlack.copy(alpha = innerAlpha), pi),
    )

    private fun chipBuild(pi: Float, amount: Float = 14f, depth: Float = 10f) = GlassSpec(
        Capsule,
        BodyEffects(null, 0f, Lens(depth * pi, amount * pi, 0f, true)),
        litRim(pi),
        outerShadow(ChipShadowRadius, ChipShadowOffsetY, ChipShadowAlpha, pi),
        null,
    )

    private fun tabChipBuild(pi: Float) = chipBuild(pi, TabChipLensAmount, TabChipLensDepth).let { base ->
        base.copy(
            body = base.body.copy(lens = base.body.lens?.copy(field = TabChipField.field, fieldGain = pi)),
            rim = Rim(RimStyle.LitOver, TabChipRimWidth, TabChipRimSoftness, pi),
        )
    }

    private fun segmentBuild(pi: Float) = chipBuild(pi).let { base ->
        base.copy(
            body = base.body.copy(lens = base.body.lens?.copy(edgeClamp = true)),
            shadow = outerShadow(6f, 5f, 0.1f, pi),
            innerShadow = Shadow(3f * pi, 0f, 6f * pi, ShadowBlack.copy(alpha = 0.07f), pi),
        )
    }

    private fun platterShadow() = outerShadow(PlatterShadowRadius, PlatterShadowOffsetY, PlatterShadowAlpha, 1f)

    private val tabBar = GlassSpec(
        Capsule, BodyEffects(Saturate, TabPlatterBlur, Lens(24f, 24f, 0f, false)), litRim(1f), platterShadow(), null,
    )
    private val tabCopy = PiSpecs { pi ->
        GlassSpec(
            Capsule, BodyEffects(Saturate, TabPlatterBlur, Lens(24f * pi, 24f * pi, 0f, false)), null, platterShadow(), null,
        )
    }

    private val edgeSoft = GlassSpec(Square, BodyEffects(null, 6f, null), null, null, null)
    private val edgeHard = GlassSpec(Square, BodyEffects(null, 12f, null), null, null, null)

    private val dialogCache = HashMap<Pair<Boolean, CornerRadii>, GlassSpec>()
    private val panelCache = HashMap<CornerRadii, GlassSpec>()
    private val sheetCache = HashMap<CornerRadii, GlassSpec>()
    private val SheetSaturate = Adjust(0f, 1f, 1.87f)

    /** 버튼·내비게이션 바 그룹·툴바·검색 필드(부록 B). */
    fun button(): GlassSpec = button

    fun toggleThumb(pi: Float): GlassSpec = toggle.at(pi)

    /** 0.1.0 바이너리 호환용 단일 인자 오버로드. 라이트 스펙과 같다. */
    fun sliderThumb(pi: Float): GlassSpec = sliderThumb(pi, false)

    fun sliderThumb(pi: Float, dark: Boolean): GlassSpec = if (dark) sliderDark.at(pi) else slider.at(pi)

    /** 탭 칩: iOS 26.5 UV 맵 실측 반경 굴절장([TabChipField])을 π 배로 쓰고(깊이·세기는 스냅샷 경로 대체값), iOS 실측(아래 약 -10%·15pt 번짐, 옆 약 7pt, 위 거의 0)에 맞춘 아래쪽 그림자만 두고 안쪽 그림자는 없어 렌즈 안이 맑다. */
    fun tabChip(pi: Float): GlassSpec = chip.at(pi)

    /** 탭 칩과 림이 같고 렌즈는 깊이 10·세기 14(가장자리 기울기 상한 켬), 그림자는 iOS 실측(바깥 6·5·0.10, 안쪽 3·6·0.07)인 분할 컨트롤 필. */
    fun segmentChip(pi: Float): GlassSpec = segment.at(pi)

    /** 탭 바 플래터·사본: iOS 26.5 실측(아래 약 9.5% 어두움·위 약 1%·번짐 약 20pt)에 맞춘 아래로 치우친 그림자(반경 13, 오프셋 y 10, 알파 0.105). */
    fun tabBar(): GlassSpec = tabBar

    fun tabCopy(pi: Float): GlassSpec = tabCopy.at(pi)

    /** 라이트 adjust(0.2, 1, 1.5)·블러 16dp, 다크 adjust(0, 1, 1.5)·블러 8dp. [shape] 는 HIG 반경. */
    fun dialog(dark: Boolean, shape: CornerRadii): GlassSpec = dialogCache.getOrPut(dark to shape) {
        GlassSpec(
            shape,
            BodyEffects(if (dark) Saturate else DialogLightAdjust, if (dark) 8f else 16f, Lens(24f, 48f, 1f, false)),
            flatRim(), outerShadow(24f, 4f, 0.1f, 1f), null,
        )
    }

    /** 패널·메뉴·팝오버·시트·사이드바. 라이트·다크가 같고 면색만 다르다(부록 D). */
    fun panel(shape: CornerRadii): GlassSpec = panelCache.getOrPut(shape) {
        GlassSpec(
            shape, BodyEffects(Saturate, 4f, Lens(16f, 32f, 0f, false)), flatRim(), outerShadow(24f, 4f, 0.1f, 1f), null,
        )
    }

    /** 시트 떠 있는 detent: iOS 26.5 `UISheetPresentationController` medium 을 줄무늬 배경 위에서 실측(면 가장자리 번짐 σ 약 6.3pt = 블러 9.5, 채도 1.87)한 패널. */
    fun sheetPanel(shape: CornerRadii): GlassSpec = sheetCache.getOrPut(shape) {
        GlassSpec(
            shape, BodyEffects(SheetSaturate, 9.5f, Lens(16f, 32f, 0f, false)), flatRim(), outerShadow(24f, 4f, 0.1f, 1f), null,
        )
    }

    private val popoverCache = HashMap<CornerRadii, GlassSpec>()

    /** 팝오버: 패널과 같은 림·그림자에 굴절 없이 블러만 키워 뒤 글자가 가장자리에 비치지 않게 한 면. */
    fun popover(shape: CornerRadii): GlassSpec = popoverCache.getOrPut(shape) {
        GlassSpec(shape, BodyEffects(Saturate, PopoverBlur, null), flatRim(), outerShadow(24f, 4f, 0.1f, 1f), null)
    }

    private val search = GlassSpec(
        Capsule, BodyEffects(Saturate, TabPlatterBlur, null), Rim(RimStyle.Flat, 1f, 0.5f, 1f), outerShadow(27f, 7f, 0.07f, 1f), null,
    )

    /** 검색 필드: iOS 26.5 UISearchTextField 실측(굴절 없음, 가장자리 약 1pt 림, 그림자 번짐 σ 약 16pt·아래 7pt·알파 약 0.07)에 맞춘 캡슐. */
    fun searchField(): GlassSpec = search

    private fun stepIndex(step: Int, dark: Boolean) = step * 2 + if (dark) 1 else 0

    private fun GlassSpec.tinted(preset: GlassTintPreset, step: Int, dark: Boolean): GlassSpec = copy(
        body = body.copy(adjust = body.adjust.tinted(preset, step, dark), blur = GlassTintTables.blur(preset, step, dark)),
    )

    private inline fun cachedStep(cache: Array<GlassSpec?>, step: Int, dark: Boolean, build: () -> GlassSpec): GlassSpec {
        val i = stepIndex(step, dark)
        return cache[i] ?: build().also { cache[i] = it }
    }

    private inline fun cachedRadius(cache: HashMap<CornerRadii, Array<GlassSpec?>>, shape: CornerRadii, step: Int, dark: Boolean, build: () -> GlassSpec): GlassSpec =
        cachedStep(cache.getOrPut(shape) { arrayOfNulls((GlassTintSteps + 1) * 2) }, step, dark, build)

    private val buttonSteps = arrayOfNulls<GlassSpec>((GlassTintSteps + 1) * 2)
    private val buttonClearSteps = arrayOfNulls<GlassSpec>((GlassTintSteps + 1) * 2)
    private val tabBarSteps = arrayOfNulls<GlassSpec>((GlassTintSteps + 1) * 2)
    private val searchSteps = arrayOfNulls<GlassSpec>((GlassTintSteps + 1) * 2)
    private val chipSteps = arrayOfNulls<PiSpecs>(GlassTintSteps + 1)
    private val tabCopySteps = arrayOfNulls<PiSpecs>((GlassTintSteps + 1) * 2)
    private val panelStepCache = HashMap<CornerRadii, Array<GlassSpec?>>()
    private val sheetStepCache = HashMap<CornerRadii, Array<GlassSpec?>>()
    private val popoverStepCache = HashMap<CornerRadii, Array<GlassSpec?>>()
    private val dialogStepCache = HashMap<CornerRadii, Array<GlassSpec?>>()

    /** 틴트 단계 [step] 버튼: 단계 10 은 [button] 인스턴스, 그 외는 블러·Adjust 만 표대로 바꾼 지연 캐시 스펙. */
    internal fun button(step: Int, dark: Boolean): GlassSpec =
        if (step == GlassTintDefaultStep) button else cachedStep(buttonSteps, step, dark) { button.tinted(GlassTintPreset.Button, step, dark) }

    /** Clear 글래스 버튼: 면색·Adjust 는 [button] 과 같고 블러만 clear 표의 단계 10 대비 비율로 바꾼다. 단계 10 은 [button] 인스턴스. */
    internal fun buttonClear(step: Int): GlassSpec =
        if (step == GlassTintDefaultStep) button else cachedStep(buttonClearSteps, step, false) {
            button.copy(body = button.body.copy(blur = button.body.blur * GlassTintTables.clearSigma[step] / GlassTintTables.clearSigma[GlassTintDefaultStep]))
        }

    /** 틴트 단계 [step] 탭 바 플래터. */
    internal fun tabBar(step: Int, dark: Boolean): GlassSpec =
        if (step == GlassTintDefaultStep) tabBar else cachedStep(tabBarSteps, step, dark) { tabBar.tinted(GlassTintPreset.TabBar, step, dark) }

    /** 틴트 단계 [step] 탭 바 사본: 플래터와 같은 블러·Adjust. */
    internal fun tabCopy(pi: Float, step: Int, dark: Boolean): GlassSpec {
        if (step == GlassTintDefaultStep) return tabCopy.at(pi)
        val i = stepIndex(step, dark)
        val specs = tabCopySteps[i] ?: PiSpecs { p -> tabCopy.at(p).tinted(GlassTintPreset.TabBar, step, dark) }.also { tabCopySteps[i] = it }
        return specs.at(pi)
    }

    /** 틴트 단계 [step] 탭 칩: 단계 10 이하는 [tabChip] 인스턴스, 초과는 [tabChip] 블러에 clear 표의 단계 10 초과분(엔진 블러 환산)을 더한다. */
    internal fun tabChip(pi: Float, step: Int): GlassSpec {
        if (step <= GlassTintDefaultStep) return chip.at(pi)
        val specs = chipSteps[step] ?: PiSpecs { p ->
            tabChipBuild(p).let {
                val extra = maxOf(0f, GlassTintTables.clearSigma[step] - GlassTintTables.clearSigma[GlassTintDefaultStep]) * ClearBlurPerSigma
                it.copy(body = it.body.copy(blur = it.body.blur + extra))
            }
        }.also { chipSteps[step] = it }
        return specs.at(pi)
    }

    /** 틴트 단계 [step] 검색 필드. */
    internal fun searchField(step: Int, dark: Boolean): GlassSpec =
        if (step == GlassTintDefaultStep) search else cachedStep(searchSteps, step, dark) { search.tinted(GlassTintPreset.Search, step, dark) }

    /** 틴트 단계 [step] 패널·메뉴·사이드바. */
    internal fun panel(shape: CornerRadii, step: Int, dark: Boolean): GlassSpec =
        if (step == GlassTintDefaultStep) panel(shape) else cachedRadius(panelStepCache, shape, step, dark) { panel(shape).tinted(GlassTintPreset.Panel, step, dark) }

    /** 틴트 단계 [step] 시트 패널. */
    internal fun sheetPanel(shape: CornerRadii, step: Int, dark: Boolean): GlassSpec =
        if (step == GlassTintDefaultStep) sheetPanel(shape) else cachedRadius(sheetStepCache, shape, step, dark) { sheetPanel(shape).tinted(GlassTintPreset.Sheet, step, dark) }

    /** 틴트 단계 [step] 팝오버(블러는 엔진 상한 48 로 잘림). */
    internal fun popover(shape: CornerRadii, step: Int, dark: Boolean): GlassSpec =
        if (step == GlassTintDefaultStep) popover(shape) else cachedRadius(popoverStepCache, shape, step, dark) { popover(shape).tinted(GlassTintPreset.Popover, step, dark) }

    /** 틴트 단계 [step] 대화상자·확인 시트. */
    internal fun dialog(dark: Boolean, shape: CornerRadii, step: Int): GlassSpec =
        if (step == GlassTintDefaultStep) dialog(dark, shape) else cachedRadius(dialogStepCache, shape, step, dark) { dialog(dark, shape).tinted(GlassTintPreset.Dialog, step, dark) }

    /** 스크롤 에지 띠: 굴절 없는 블러만. */
    fun scrollEdge(hard: Boolean): GlassSpec = if (hard) edgeHard else edgeSoft

    fun capsuleShape(): CornerRadii = Capsule

    /** 토글·슬라이더 썸 면의 흰색 알파 1 − π. */
    fun thumbSurfaceAlpha(pi: Float): Float = 1f - pi.coerceIn(0f, 1f)

    /** 칩 면의 어두운 알파: 라이트는 검정, 다크는 흰색 α0.1·(1 − π) 로 [chipSurfaceAlpha], 그 위 검정 α0.03·π 는 [chipPressedVeilAlpha]. */
    fun chipSurfaceAlpha(pi: Float): Float = 0.114f * (1f - pi.coerceIn(0f, 1f))

    fun chipPressedVeilAlpha(pi: Float): Float = 0.03f * pi.coerceIn(0f, 1f)

    /** 탭 칩 눌림 검정 막: iOS 26.5 회색 158 배경에서 눌린 렌즈 안쪽 218 / 플래터 222 = 0.982. */
    fun tabChipPressedVeilAlpha(pi: Float): Float = 0.018f * pi.coerceIn(0f, 1f)

}
