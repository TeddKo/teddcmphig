package io.tedd.cmp.hig.sample.catalog

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.tedd.cmp.hig.tokens.a11y.HigAccessibilityOverrides
import io.tedd.cmp.hig.tokens.a11y.HigContentSize
import io.tedd.cmp.hig.tokens.color.DynamicColor
import io.tedd.cmp.hig.tokens.color.HigAccents

/** 전역 설정 패널 상태. [contentSize] null = 시스템 값 유지. */
@Stable
class CatalogSettings(dark: Boolean) {
    var dark by mutableStateOf(dark)
    var rtl by mutableStateOf(false)
    var contentSize by mutableStateOf<HigContentSize?>(null)
    var accentIndex by mutableStateOf(0)
    var forceReduceTransparency by mutableStateOf(false)
    var forceReduceMotion by mutableStateOf(false)
    var forceIncreaseContrast by mutableStateOf(false)
    var simulateHinge by mutableStateOf(false)

    val accent: DynamicColor get() = Accents[accentIndex].second

    val overrides: HigAccessibilityOverrides
        get() = HigAccessibilityOverrides(
            reduceTransparency = true.takeIf { forceReduceTransparency },
            reduceMotion = true.takeIf { forceReduceMotion },
            increaseContrast = true.takeIf { forceIncreaseContrast },
            contentSize = contentSize,
        )

    companion object {
        val Accents: List<Pair<String, DynamicColor>> = listOf(
            "Blue" to HigAccents.Blue, "Green" to HigAccents.Green, "Orange" to HigAccents.Orange,
            "Pink" to HigAccents.Pink, "Purple" to HigAccents.Purple,
        )
    }
}
