package io.tedd.cmp.hig.tokens.color

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** 시스템 액센트 5종. 임의 색은 [DynamicColor] 를 직접 넘긴다. */
object HigAccents {
    val Blue = HigPalette.SystemBlue
    val Green = HigPalette.SystemGreen
    val Orange = HigPalette.SystemOrange
    val Pink = HigPalette.SystemPink
    val Purple = HigPalette.SystemPurple
}

/** 현재 모드로 해석된 시맨틱 색 묶음. `LocalHigColors` 는 HigTheme 이 제공한다. */
@Immutable
class HigColors(
    val accent: Color,
    val label: Color,
    val secondaryLabel: Color,
    val tertiaryLabel: Color,
    val quaternaryLabel: Color,
    val placeholderText: Color,
    val link: Color,
    val separator: Color,
    val opaqueSeparator: Color,
    val fill: Color,
    val secondaryFill: Color,
    val tertiaryFill: Color,
    val quaternaryFill: Color,
    val systemBackground: Color,
    val secondarySystemBackground: Color,
    val tertiarySystemBackground: Color,
    val systemGroupedBackground: Color,
    val secondarySystemGroupedBackground: Color,
    val tertiarySystemGroupedBackground: Color,
    val systemRed: Color,
    val systemOrange: Color,
    val systemYellow: Color,
    val systemGreen: Color,
    val systemMint: Color,
    val systemTeal: Color,
    val systemCyan: Color,
    val systemBlue: Color,
    val systemIndigo: Color,
    val systemPurple: Color,
    val systemPink: Color,
    val systemBrown: Color,
    val systemGray: Color,
    val systemGray2: Color,
    val systemGray3: Color,
    val systemGray4: Color,
    val systemGray5: Color,
    val systemGray6: Color,
    val isDark: Boolean,
)

fun higColors(
    dark: Boolean,
    highContrast: Boolean,
    elevated: Boolean = false,
    accent: DynamicColor = HigPalette.TintColor,
): HigColors {
    fun DynamicColor.r() = resolve(dark, highContrast, elevated)
    return HigColors(
        accent = accent.r(),
        label = HigPalette.Label.r(),
        secondaryLabel = HigPalette.SecondaryLabel.r(),
        tertiaryLabel = HigPalette.TertiaryLabel.r(),
        quaternaryLabel = HigPalette.QuaternaryLabel.r(),
        placeholderText = HigPalette.PlaceholderText.r(),
        link = HigPalette.Link.r(),
        separator = HigPalette.Separator.r(),
        opaqueSeparator = HigPalette.OpaqueSeparator.r(),
        fill = HigPalette.SystemFill.r(),
        secondaryFill = HigPalette.SecondarySystemFill.r(),
        tertiaryFill = HigPalette.TertiarySystemFill.r(),
        quaternaryFill = HigPalette.QuaternarySystemFill.r(),
        systemBackground = HigPalette.SystemBackground.r(),
        secondarySystemBackground = HigPalette.SecondarySystemBackground.r(),
        tertiarySystemBackground = HigPalette.TertiarySystemBackground.r(),
        systemGroupedBackground = HigPalette.SystemGroupedBackground.r(),
        secondarySystemGroupedBackground = HigPalette.SecondarySystemGroupedBackground.r(),
        tertiarySystemGroupedBackground = HigPalette.TertiarySystemGroupedBackground.r(),
        systemRed = HigPalette.SystemRed.r(),
        systemOrange = HigPalette.SystemOrange.r(),
        systemYellow = HigPalette.SystemYellow.r(),
        systemGreen = HigPalette.SystemGreen.r(),
        systemMint = HigPalette.SystemMint.r(),
        systemTeal = HigPalette.SystemTeal.r(),
        systemCyan = HigPalette.SystemCyan.r(),
        systemBlue = HigPalette.SystemBlue.r(),
        systemIndigo = HigPalette.SystemIndigo.r(),
        systemPurple = HigPalette.SystemPurple.r(),
        systemPink = HigPalette.SystemPink.r(),
        systemBrown = HigPalette.SystemBrown.r(),
        systemGray = HigPalette.SystemGray.r(),
        systemGray2 = HigPalette.SystemGray2.r(),
        systemGray3 = HigPalette.SystemGray3.r(),
        systemGray4 = HigPalette.SystemGray4.r(),
        systemGray5 = HigPalette.SystemGray5.r(),
        systemGray6 = HigPalette.SystemGray6.r(),
        isDark = dark,
    )
}
