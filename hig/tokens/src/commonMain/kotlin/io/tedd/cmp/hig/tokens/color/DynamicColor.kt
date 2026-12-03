package io.tedd.cmp.hig.tokens.color

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** iOS 동적 색 1개의 8조합({라이트,다크}x{보통,고대비}x{기본,승격}) 값. 라이트는 승격 변형이 기본과 같다. */
@Immutable
data class DynamicColor(
    val light: Color,
    val dark: Color,
    val lightHighContrast: Color = light,
    val darkHighContrast: Color = dark,
    val darkElevated: Color = dark,
    val darkElevatedHighContrast: Color = darkHighContrast,
) {
    fun resolve(dark: Boolean, highContrast: Boolean, elevated: Boolean = false): Color = when {
        !dark -> if (highContrast) lightHighContrast else light
        elevated -> if (highContrast) darkElevatedHighContrast else darkElevated
        else -> if (highContrast) darkHighContrast else this.dark
    }
}
