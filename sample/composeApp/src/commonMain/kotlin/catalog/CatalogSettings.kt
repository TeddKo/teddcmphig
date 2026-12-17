package io.tedd.cmp.hig.sample.catalog

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.tedd.cmp.hig.tokens.a11y.HigAccessibilityOverrides
import io.tedd.cmp.hig.tokens.a11y.HigContentSize
import io.tedd.cmp.hig.tokens.color.DynamicColor
import io.tedd.cmp.hig.tokens.color.HigAccents

/**
 * 전역 설정 패널 상태. [contentSize] null = 시스템 값 유지.
 * 다크는 [darkOverride](앱 안에서 고른 값, null 이면 시스템 따름)와 [systemDark] 로 [resolveDark] 가 정하고, 설정에서 바꾸면 [onDarkOverride] 로 저장을 알린다.
 */
@Stable
class CatalogSettings(darkOverride: Boolean?, private val onDarkOverride: (Boolean?) -> Unit = {}) {
    private var darkOverride by mutableStateOf(darkOverride)
    /** 시스템 다크 값. 조성 중 매번 덮어쓰는 값이라 상태로 두지 않고(역방향 상태 쓰기 방지) 같은 조성에서 [dark] 를 읽는 쪽이 최신 값을 본다. */
    var systemDark = false

    val dark: Boolean get() = resolveDark(systemDark, darkOverride)

    /** 외관 세그먼트 인덱스. 0 시스템 · 1 라이트 · 2 다크. */
    var themeMode: Int
        get() = indexOfOverride(darkOverride)
        set(value) {
            darkOverride = overrideOfIndex(value)
            onDarkOverride(darkOverride)
        }
    var rtl by mutableStateOf(false)
    var contentSize by mutableStateOf<HigContentSize?>(null)
    var accentIndex by mutableStateOf(0)
    var forceReduceTransparency by mutableStateOf(false)
    var forceReduceMotion by mutableStateOf(false)
    var forceIncreaseContrast by mutableStateOf(false)
    var simulateHinge by mutableStateOf(false)
    /** 앱 안에서 고른 틴트 강도. null 이면 바깥 테마 강도(기본 [io.tedd.cmp.hig.components.foundation.rememberSystemGlassTint])를 따른다. */
    var glassTintAmount by mutableStateOf<Float?>(null)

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
