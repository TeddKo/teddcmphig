package io.tedd.cmp.hig.tokens.motion

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Immutable
import kotlin.math.PI
import kotlin.math.sqrt

/** Compose 스프링 파라미터. 질량 1 기준. */
@Immutable
data class MotionSpring(val dampingRatio: Float, val stiffness: Float) {
    companion object {
        /** SwiftUI `.spring(response:dampingFraction:)`: stiffness = (2pi/response)^2 */
        fun swiftUi(response: Float, dampingFraction: Float) =
            MotionSpring(dampingFraction, ((2 * PI / response) * (2 * PI / response)).toFloat())

        /** 각진동수 [omega] 와 감쇠비 [zeta] 로 구성(질량 1): stiffness = omega^2 */
        fun fromOmega(omega: Float, zeta: Float) = MotionSpring(zeta, omega * omega)

        /** CASpringAnimation(mass, stiffness, damping) -> dampingRatio = c/(2 sqrt(k m)), stiffness = k/m (tools/fit_motion.py) */
        fun fromCa(mass: Float, stiffness: Float, damping: Float) =
            MotionSpring(damping / (2 * sqrt(stiffness * mass)), stiffness / mass)
    }
}

/**
 * 용도별 모션 토큰. 출처: 실측 = iOS 26.5 시뮬레이터 `CASpringAnimation` 로그(exact) 또는 60Hz 샘플 적합(fit),
 * 공개 기본값 = SwiftUI 문서화된 값(미측정 컨트롤의 임시값).
 * [fades] 가 true 인 토큰은 등장/퇴장 성격이라 Reduce Motion 에서 크로스페이드로, 나머지는 즉시 전환으로 대체된다.
 */
enum class MotionToken(val spring: MotionSpring, val fades: Boolean = false) {
    /** 실측(exact): UISwitch on, 응답 0.68s 임계감쇠 */
    ToggleOn(MotionSpring.fromCa(1f, 85.3772f, 18.47996f)),
    /** 실측(exact): UISwitch off, 응답 0.4s 임계감쇠 */
    ToggleOff(MotionSpring.fromCa(1f, 246.74011f, 31.415926f)),
    /** 실측(fit): 세그먼트 선택 렌즈 이동 ω15 ζ0.9 (탭바 선택도 같은 범위) */
    Selection(MotionSpring.fromOmega(15f, 0.9f)),
    /** 실측(exact): 시트 detent 전환 / 드래그 릴리스 / 해제 취소, ζ≈1 */
    SheetDetent(MotionSpring.fromCa(1f, 333.3f, 36.51f)),
    /**
     * 실측(fit): 시트 등장 ω25 ζ1.2. 네이티브 CA 는 (m3 k1000 c500) 이지만 이를 단위 질량으로 환산하면 ζ4.56 과감쇠(95% 도달 1.5s)라
     * 프레젠테이션 레이어 표본의 보이는 궤적(98% 도달 0.30s)에 맞춘 유효 거동을 쓴다.
     */
    SheetPresent(MotionSpring.fromOmega(25f, 1.2f), fades = true),
    /** 실측(fit): 프로그램 시트 해제 ω27.5 ζ1.3 */
    SheetDismiss(MotionSpring.fromOmega(27.5f, 1.3f), fades = true),
    /** 실측(exact): 알림 등장, 스케일은 [HigDurations.AlertScaleFrom] -> 1 */
    AlertAppear(MotionSpring.fromCa(1f, 522.4f, 45.71f), fades = true),
    /** 실측(exact): 팝오버 열림 ζ0.80 */
    PopoverOpen(MotionSpring.fromCa(1f, 331.9f, 29.15f), fades = true),
    /** 실측(exact): 팝오버 닫힘 ζ0.85 */
    PopoverClose(MotionSpring.fromCa(1f, 284f, 28.65f), fades = true),
    /** 실측(fit, 폭 rmse 5pt): iOS 26.5 풀다운 메뉴 열림 폭 ω18 ζ0.70(오버슈트 약 5%). 버튼 크기에서 패널로 자라는 모프 전용 */
    MenuMorphOpenWidth(MotionSpring.fromOmega(18f, 0.7f), fades = true),
    /** 근사(fit, 높이 rmse 14pt): 높이는 폭보다 빠르게 오르고 약 8% 넘친 뒤 늦게 안착해 단일 스프링으로 정확히 맞지 않는다. ω36 ζ0.65 */
    MenuMorphOpenHeight(MotionSpring.fromOmega(36f, 0.65f), fades = true),
    /** 실측(fit): 풀다운 메뉴 닫힘 폭 ω24 ζ0.78 */
    MenuMorphCloseWidth(MotionSpring.fromOmega(24f, 0.78f), fades = true),
    /** 실측(fit): 풀다운 메뉴 닫힘 높이 ω17.5 ζ0.975 */
    MenuMorphCloseHeight(MotionSpring.fromOmega(17.5f, 0.975f), fades = true),
    /** 실측(fit): iOS 26.5 컨텍스트 메뉴 열림. 딤·미리보기 확대·패널 성장 공통 ω33 ζ0.8(오버슈트 약 1.5%) */
    MenuOpen(MotionSpring.fromOmega(33f, 0.8f), fades = true),
    /** 실측(fit): 컨텍스트 메뉴 닫힘 딤·미리보기 복귀 ω30 ζ1 */
    MenuClose(MotionSpring.fromOmega(30f, 1f), fades = true),
    /** 실측(fit): 컨텍스트 메뉴 닫힘 패널 축소·소멸은 딤보다 빠른 약 80ms, ω60 ζ1 */
    MenuPanelClose(MotionSpring.fromOmega(60f, 1f), fades = true),
    /** 실측(exact): 스와이프 액션 열림/닫힘 */
    SwipeActions(MotionSpring.fromCa(1f, 532.8f, 46.17f)),
    /** 실측(exact): 키보드 슬라이드 인 */
    Keyboard(MotionSpring.fromCa(1f, 555f, 47.12f)),
    /** 실측(exact): 탭 콘텐츠 전환 빠른 스프링 */
    TabContentFast(MotionSpring.fromCa(1f, 987f, 62.83f)),
    /** 실측(exact): 탭 콘텐츠 전환 느린 스프링(+0.067s 지연) */
    TabContentSlow(MotionSpring.fromCa(1f, 246.7f, 31.42f)),
    /** 실측(fit): 슬라이더 썸 누름 확대 ω28 ζ0.55 */
    SliderThumbPress(MotionSpring.fromOmega(28f, 0.55f)),
    /** 실측(fit): 슬라이더 썸 릴리스 축소 ω16.5 ζ0.70 */
    SliderThumbRelease(MotionSpring.fromOmega(16.5f, 0.7f)),
    /** 실측(60fps 녹화): iOS 26.5 글래스 버튼 누름은 1프레임 안에 최종 크기에 도달하는 거의 즉시 전환이라 ω120 ζ1 임계감쇠(33ms 에 90%) */
    GlassPress(MotionSpring.fromOmega(120f, 1f)),
    /** 실측(60fps 녹화 폭 궤적 fit): 글래스 버튼 릴리스 ω18.4 ζ0.52(0 통과 8프레임·최저 12프레임, 언더슈트 눌림량의 약 15%) */
    GlassRelease(MotionSpring.fromOmega(18.4f, 0.52f)),
    /** 실측(fit): 페이지 스냅 ω16 ζ0.875(초기 속도는 호출 측) */
    PageSnap(MotionSpring.fromOmega(16f, 0.875f)),
    /** 실측 적합: iOS 바운스 릴리스(glass 설계 H §3) */
    Bounce(MotionSpring(1.87f, 740f)),
    /** SwiftUI `.spring()` 기본: response 0.55, dampingFraction 0.825 */
    SwiftUiDefault(MotionSpring.swiftUi(0.55f, 0.825f)),
}

/** 이징 tween. 실측: CABasicAnimation 기본(0.2s, 0.25/0.1/0.25/1), UIView curveEaseInOut(0.3s, 0.42/0/0.58/1). */
object HigDurations {
    const val Default = 200
    const val EaseInOut = 300
    const val ReduceMotionFade = 200
    val DefaultEasing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)
    val EaseInOutEasing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

    /**
     * 글래스 버튼 눌림 확대량 dp: iOS 26.5 실측 결과 버튼 크기와 무관하게 폭이 이만큼 늘고 높이는 같은 배율로 따라 늘어난다
     * (폭 90·120·160·300pt 에서 +17.3·+16·+16·+17.3, 지름 48pt 원 +16). 배율 = 1 + 이 값 / 폭.
     */
    const val GlassPressGrow = 16.5f

    /** 알림 등장 시작 스케일(1.2 -> 1, [MotionToken.AlertAppear] 스프링). */
    const val AlertScaleFrom = 1.2f

    /** 활동 표시기: 16 프레임 이산 키프레임이 0.8s 에 1회전(프레임당 50ms), 무한 반복. */
    const val ActivityIndicatorRevolution = 800
    const val ActivityIndicatorFrames = 16
}

/** [reduceMotion] 에 따라 토큰을 스프링 또는 대체 스펙(크로스페이드 tween / snap)으로 해석한다. 스프링 강화(tighten)는 하지 않는다. */
@Immutable
class HigMotion(val reduceMotion: Boolean) {
    fun <T> spec(token: MotionToken): AnimationSpec<T> = when {
        !reduceMotion -> spring(token.spring.dampingRatio, token.spring.stiffness)
        token.fades -> enterExit()
        else -> snap()
    }

    /** 등장/퇴장 크로스페이드(0.2s). */
    fun <T> enterExit(): AnimationSpec<T> = tween(HigDurations.ReduceMotionFade, easing = HigDurations.DefaultEasing)
}
