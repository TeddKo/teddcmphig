package io.tedd.cmp.hig.tokens.material

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import io.tedd.cmp.hig.tokens.color.HigPalette
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sign

/**
 * HIG 머티리얼. 앞 5종은 콘텐츠 계층용 블러 머티리얼(UIBlurEffect), 다음 3종은 Liquid Glass 컨트롤용,
 * 뒤 3종은 패널용 글래스(메뉴·알림=GlassPanel, 확인 대화상자=GlassDialog, 팝오버=GlassPopover), 마지막은 검색 필드 글래스(GlassSearch).
 */
enum class HigMaterial { UltraThin, Thin, Regular, Thick, Chrome, GlassRegular, GlassClear, GlassTinted, GlassPanel, GlassDialog, GlassPopover, GlassSearch }

/** 머티리얼 해석 결과: 글래스(색 면은 [HigMaterials.surface]) 또는 투명도 줄이기용 단색. */
sealed interface HigMaterialFill {
    @Immutable data class Glass(val surface: Color) : HigMaterialFill
    @Immutable data class Solid(val color: Color) : HigMaterialFill
}

/** 블러 머티리얼의 색 단계 상수(iOS 26.5 시뮬레이터 UIBlurEffect 실측 적합값). */
internal class BlurMaterial(val blurDp: Float, val saturation: Float, val gamma: Float, val veilAlpha: Float, val veil: Color)

/**
 * 머티리얼의 색 값. 글래스 형상·굴절·그림자 값은 `GlassPresets`(hig:components)가 맡고 여기에는 색만 둔다.
 * 블러 머티리얼 상수는 iOS 26.5 시뮬레이터 UIBlurEffect 실측 적합값(goldens/ios/materials_fit.json, tools/fit_material.py).
 */
object HigMaterials {
    private fun rgb(r: Int, g: Int, b: Int) = Color(r / 255f, g / 255f, b / 255f)
    private fun blur(blurDp: Float, saturation: Float, gamma: Float, veilAlpha: Float, veil: Color) =
        BlurMaterial(blurDp, saturation, gamma, veilAlpha, veil)

    private val UltraThinLight = blur(22.5f, 0.894f, 0.974f, 0.382f, rgb(231, 231, 231))
    private val UltraThinDark = blur(22.5f, 0.958f, 1.023f, 0.427f, rgb(70, 70, 70))
    private val ThinLight = blur(30.1f, 1.240f, 0.961f, 0.596f, rgb(237, 240, 235))
    private val ThinDark = blur(30.1f, 1.414f, 1.000f, 0.624f, rgb(48, 47, 49))
    private val RegularLight = blur(31.9f, 1.536f, 0.874f, 0.793f, rgb(243, 245, 240))
    private val RegularDark = blur(31.9f, 1.623f, 0.979f, 0.765f, rgb(38, 38, 40))
    private val ThickLight = blur(31.9f, 2.588f, 0.587f, 0.944f, rgb(244, 246, 244))
    private val ThickDark = blur(31.9f, 1.959f, 0.842f, 0.933f, rgb(29, 30, 31))
    private val ChromeLight = blur(21.5f, 0.854f, 0.645f, 0.709f, rgb(251, 249, 251))
    private val ChromeDark = blur(21.5f, 1.523f, 1.093f, 0.700f, rgb(34, 33, 37))

    private val PanelLight = rgb(255, 255, 255).copy(alpha = 0.5f)
    private val DialogLight = rgb(250, 250, 250).copy(alpha = 0.6f)
    private val BarLight = Color(red = 0.896f, green = 0.896f, blue = 0.896f, alpha = 0.736f)
    /** 검색 필드 라이트 면색: iOS 26.5 UISearchTextField 를 단색 배경 158 → 223, 255 → 253 로 실측한 값에 맞춘 흰색 알파. */
    private val SearchLight = rgb(255, 255, 255).copy(alpha = 0.62f)
    private val SheetLight = rgb(255, 255, 255).copy(alpha = 0.68f)
    private val SheetDark = rgb(39, 39, 39).copy(alpha = 0.76f)
    private val DarkSurface = rgb(18, 18, 18).copy(alpha = 0.4f)

    internal fun blurStyle(material: HigMaterial, dark: Boolean): BlurMaterial? = when (material) {
        HigMaterial.UltraThin -> if (dark) UltraThinDark else UltraThinLight
        HigMaterial.Thin -> if (dark) ThinDark else ThinLight
        HigMaterial.Regular -> if (dark) RegularDark else RegularLight
        HigMaterial.Thick -> if (dark) ThickDark else ThickLight
        HigMaterial.Chrome -> if (dark) ChromeDark else ChromeLight
        else -> null
    }

    /** 패널(메뉴·팝오버·시트·사이드바) 면색(F17 패널 + 부록 D). */
    fun panelSurface(dark: Boolean): Color = if (dark) DarkSurface else PanelLight

    /** 시트 떠 있는 detent 면색: iOS 26.5 medium 을 검정·회색·채색 줄무늬 위에서 실측(라이트 검정 → 173, 회색 197 → 236 = 흰색 α0.68, 다크 검정 → 30, 회색 130 → 61 = (39,39,39) α0.76). */
    fun sheetSurface(dark: Boolean): Color = if (dark) SheetDark else SheetLight

    /** 확인 대화상자 면색(F17 대화상자). */
    fun dialogSurface(dark: Boolean): Color = if (dark) DarkSurface else DialogLight

    /** 탭 바·탭 사본 면색(F17 탭 바). 라이트는 iOS 26.5 눌림 없는 상태 단색 배경 64~160 실측 플래터 G = 168.2 + 0.264·배경 에 맞춘 면색(알파 0.736 = 1 − 배경 이득)이다. 눌림 밝아짐은 별도 Screen 광(α0.25)이 맡는다. */
    fun barSurface(dark: Boolean): Color = if (dark) DarkSurface else BarLight

    /** 머티리얼 글래스 면 위에 얹는 색. 컨트롤용 글래스(Regular·Clear)는 색 면이 없어 투명, Tinted 는 [tint]. */
    fun surface(material: HigMaterial, dark: Boolean, tint: Color = Color.Unspecified): Color = when (material) {
        HigMaterial.GlassPanel, HigMaterial.GlassPopover -> panelSurface(dark)
        HigMaterial.GlassDialog -> dialogSurface(dark)
        HigMaterial.GlassSearch -> if (dark) DarkSurface else SearchLight
        HigMaterial.GlassTinted -> tint
        else -> Color.Transparent
    }

    /**
     * 투명도 줄이기 폴백: 블러 머티리얼은 색 단계를 시스템 배경 토큰 백드롭에 적용한 출력(캡처 비용 0),
     * 글래스는 보조 시스템 배경 토큰 단색. [tint] 는 [HigMaterial.GlassTinted] 에서만 사용하며 그 단색 위에 덮는다.
     */
    fun opaque(material: HigMaterial, dark: Boolean, tint: Color = Color.Unspecified): Color {
        blurStyle(material, dark)?.let { return it.colorOver(HigPalette.SystemBackground.resolve(dark, highContrast = false)) }
        val base = HigPalette.SecondarySystemBackground.resolve(dark, highContrast = false)
        return if (material == HigMaterial.GlassTinted && tint != Color.Unspecified) tint.compositeOver(base) else base
    }

    fun resolve(material: HigMaterial, dark: Boolean, reduceTransparency: Boolean, tint: Color = Color.Unspecified): HigMaterialFill =
        if (reduceTransparency) HigMaterialFill.Solid(opaque(material, dark, tint)) else HigMaterialFill.Glass(surface(material, dark, tint))
}

/** 설계 H §1.5 색 단계(블러 이후 픽셀 1회): `(1-a) (S_s x)^g + a v`. 단색 백드롭 [bg] 위 출력. */
internal fun BlurMaterial.colorOver(bg: Color): Color {
    val l = 0.213f * bg.red + 0.715f * bg.green + 0.072f * bg.blue
    fun tone(x: Float): Float { val y = (l + saturation * (x - l)).coerceIn(-0.25f, 1.25f); return sign(y) * abs(y).pow(gamma) }
    fun ch(x: Float, v: Float) = ((1 - veilAlpha) * tone(x) + veilAlpha * v).coerceIn(0f, 1f)
    return Color(ch(bg.red, veil.red), ch(bg.green, veil.green), ch(bg.blue, veil.blue))
}
