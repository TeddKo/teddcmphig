package io.tedd.cmp.hig.tokens.a11y

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember

enum class HigContentSize(val bodyPt: Int) {
    XSmall(14), Small(15), Medium(16), Large(17), XLarge(19), XXLarge(21), XXXLarge(23),
    AX1(28), AX2(33), AX3(40), AX4(47), AX5(53);

    val scale: Float get() = bodyPt / 17f

    companion object {
        fun fromFontScale(fontScale: Float): HigContentSize =
            entries.minBy { kotlin.math.abs(it.scale - fontScale) }

        fun fromIosCategory(category: String?): HigContentSize {
            val c = category.orEmpty().removePrefix("UICTContentSizeCategory")
            return when (c) {
                "XS" -> XSmall
                "S" -> Small
                "M" -> Medium
                "XL" -> XLarge
                "XXL" -> XXLarge
                "XXXL" -> XXXLarge
                "AccessibilityM" -> AX1
                "AccessibilityL" -> AX2
                "AccessibilityXL" -> AX3
                "AccessibilityXXL" -> AX4
                "AccessibilityXXXL" -> AX5
                else -> Large
            }
        }
    }
}

@Immutable
data class HigAccessibility(
    val reduceMotion: Boolean = false,
    val reduceTransparency: Boolean = false,
    val increaseContrast: Boolean = false,
    val boldText: Boolean = false,
    val contentSize: HigContentSize = HigContentSize.Large,
    val onOffLabels: Boolean = false,
    val differentiateWithoutColor: Boolean = false,
    /** 시스템 다크 선호 신호가 있는 플랫폼(웹)만 채움. null = 신호 없음. */
    val prefersDark: Boolean? = null,
)

/** null 필드는 시스템 값을 유지. 카탈로그·시험용 강제값. */
@Immutable
data class HigAccessibilityOverrides(
    val reduceMotion: Boolean? = null,
    val reduceTransparency: Boolean? = null,
    val increaseContrast: Boolean? = null,
    val boldText: Boolean? = null,
    val contentSize: HigContentSize? = null,
    val onOffLabels: Boolean? = null,
    val differentiateWithoutColor: Boolean? = null,
) {
    companion object { val None = HigAccessibilityOverrides() }
}

fun HigAccessibility.withOverrides(o: HigAccessibilityOverrides): HigAccessibility = copy(
    reduceMotion = o.reduceMotion ?: reduceMotion,
    reduceTransparency = o.reduceTransparency ?: reduceTransparency,
    increaseContrast = o.increaseContrast ?: increaseContrast,
    boldText = o.boldText ?: boldText,
    contentSize = o.contentSize ?: contentSize,
    onOffLabels = o.onOffLabels ?: onOffLabels,
    differentiateWithoutColor = o.differentiateWithoutColor ?: differentiateWithoutColor,
)

/** 플랫폼 신호를 구독해 라이브 반영하는 값(덮어쓰기 없음). */
@Composable
expect fun rememberSystemAccessibility(): HigAccessibility

@Composable
fun rememberHigAccessibility(overrides: HigAccessibilityOverrides = HigAccessibilityOverrides.None): HigAccessibility {
    val system = rememberSystemAccessibility()
    return remember(system, overrides) { system.withOverrides(overrides) }
}

/** 웹 matchMedia 질의 문자열과 결과 -> HigAccessibility 변환(플랫폼 독립, 단위 시험 대상). */
object HigMediaQueries {
    const val ReduceMotion = "(prefers-reduced-motion: reduce)"
    const val ReduceTransparency = "(prefers-reduced-transparency: reduce)"
    const val MoreContrast = "(prefers-contrast: more)"
    const val Dark = "(prefers-color-scheme: dark)"
    val All = listOf(ReduceMotion, ReduceTransparency, MoreContrast, Dark)

    fun parse(matches: (String) -> Boolean, fontScale: Float): HigAccessibility = HigAccessibility(
        reduceMotion = matches(ReduceMotion),
        reduceTransparency = matches(ReduceTransparency),
        increaseContrast = matches(MoreContrast),
        contentSize = HigContentSize.fromFontScale(fontScale),
        prefersDark = matches(Dark),
    )
}
