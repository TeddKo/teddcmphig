package io.tedd.cmp.hig.components.foundation

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.glass.source.GlassSource
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import io.tedd.cmp.hig.tokens.color.DynamicColor
import io.tedd.cmp.hig.tokens.color.HigColors
import io.tedd.cmp.hig.tokens.color.HigPalette
import io.tedd.cmp.hig.tokens.color.higColors
import io.tedd.cmp.hig.tokens.haptics.HigHaptics
import io.tedd.cmp.hig.tokens.haptics.HigHapticsNone
import io.tedd.cmp.hig.tokens.motion.HigMotion
import io.tedd.cmp.hig.tokens.shape.HigShapes
import io.tedd.cmp.hig.tokens.type.HigTypography
import io.tedd.cmp.hig.tokens.a11y.HigContentSize
import androidx.compose.ui.text.font.FontFamily

/** [HigTheme] 밖에서 읽으면 즉시 실패하는 대신 라이트 기본값을 낸다(미리보기·단위 시험 편의). */
val LocalHigColors = staticCompositionLocalOf { higColors(dark = false, highContrast = false) }
val LocalHigTypography = staticCompositionLocalOf { HigTypography(FontFamily.Default, HigContentSize.Large) }
val LocalHigShapes = staticCompositionLocalOf { HigShapes }
val LocalHigMotion = staticCompositionLocalOf { HigMotion(reduceMotion = false) }
val LocalHigHaptics = staticCompositionLocalOf<HigHaptics> { HigHapticsNone }
val LocalHigAccessibility = staticCompositionLocalOf { HigAccessibility() }

/**
 * 현재 서브트리에서 글래스가 읽는 틴트 강도.
 * 정적 로컬이라 제공값이 바뀌면 같은 단계 안의 변화도 하위 트리 전체를 다시 구성한다. 정규화는 [HigOverlay]·루트 레이어 경로만 하므로, 연속 값은 0.05 단위로 양자화해 전달하는 것을 권장한다.
 */
val LocalHigGlassTint = staticCompositionLocalOf<HigGlassTint> { HigGlassTint.Default }

val LocalHigContentColor = staticCompositionLocalOf { Color.Black }
val LocalHigTextStyle = staticCompositionLocalOf { TextStyle.Default }
val LocalHigBackground = staticCompositionLocalOf { Color.White }
val LocalHigElevated = staticCompositionLocalOf { false }
val LocalContainerCorner = staticCompositionLocalOf { 0.dp }

/** 현재 서브트리에서 글래스가 읽는 페이지 소스. 소스 안 글래스(멤버)도 같은 소스를 읽고, null 이면 불투명 폴백. */
val LocalGlassSource = compositionLocalOf<GlassSource?> { null }

/** 페이지 위에 겹쳐 읽는 내보내기 소스(시트·패널 면). 시트 안 글래스가 [LocalGlassSource] 와 함께 읽는다. */
val LocalGlassExport = compositionLocalOf<GlassSource?> { null }

/**
 * 스캐폴드가 하단 바 슬롯에만 주는 스크롤 에지 가림막 소스. 에지 글래스는 페이지 소스 밖이라 소스를 읽는 렌즈에는 보이지 않으므로,
 * 쓰는 쪽(탭 바)이 [users] 를 올려 등록하면 스캐폴드가 그때만 가림막을 기록한다. 등록이 없으면 아무것도 기록하지 않는다.
 */
internal class EdgeVeil(val source: GlassSource) {
    var users by mutableIntStateOf(0)
}

internal val LocalGlassEdgeVeil = compositionLocalOf<EdgeVeil?> { null }

/** 오버레이 호스트가 해석할 때 쓰는 액센트(엘리베이티드 색 재계산용). */
internal val LocalHigAccent = staticCompositionLocalOf<DynamicColor> { HigPalette.TintColor }
