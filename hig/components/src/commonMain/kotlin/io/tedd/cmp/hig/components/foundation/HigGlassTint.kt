package io.tedd.cmp.hig.components.foundation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import kotlin.math.roundToInt

/** 글래스 틴트 강도의 최대 단계 인덱스. 0..20 의 21단계(0.05 간격). */
internal const val GlassTintSteps = 20

/** 기본 강도(0.5)의 단계. */
internal const val GlassTintDefaultStep = 10

/** iOS 27 글래스 틴트 강도. [Amount.value] 는 0..1 이며 0..20 의 21단계(0.05 간격)로 양자화되어 스펙·캐시 키에 쓰인다. */
@Immutable
sealed interface HigGlassTint {
    /** 0..1 범위 강도. 범위 밖은 단계 계산 시 잘리고 NaN 은 기본 단계로 간주. 테마·컴포넌트는 값을 그대로 제공하므로 같은 단계 안의 변화도 하위 재구성을 일으키며, 연속 값은 0.05 단위로 양자화해 전달하는 것을 권장. */
    data class Amount(val value: Float) : HigGlassTint

    companion object {
        val Clear = Amount(0f)
        val Default = Amount(0.5f)
        val Tinted = Amount(1f)
    }
}

/**
 * 시스템 틴트 강도. iOS 는 설정 > 화면 모드 > Liquid Glass 의 틴트 강도 슬라이더 값을 UIKit 과 같은 저장소에서 읽고 앱이 포그라운드로 돌아올 때 다시 읽으며
 * (포그라운드 중의 변경은 다음 복귀 때 반영), 그 밖의 플랫폼은 [HigGlassTint.Default].
 */
@Composable
expect fun rememberSystemGlassTint(): HigGlassTint

/** 시스템 저장 값 [amount] 의 강도. 값이 없으면 [HigGlassTint.Default]. */
internal fun systemGlassTint(amount: Float?): HigGlassTint = if (amount == null) HigGlassTint.Default else HigGlassTint.Amount(amount)

/** 양자화 단계(0..[GlassTintSteps]). 값 → 단계 변환은 이 한 곳에서만 수행. */
internal val HigGlassTint.step: Int
    get() = when (this) {
        is HigGlassTint.Amount ->
            if (value.isNaN()) GlassTintDefaultStep else (value.coerceIn(0f, 1f) * GlassTintSteps).roundToInt()
    }
