package io.tedd.cmp.hig.tokens.type

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import io.tedd.cmp.hig.tokens.a11y.HigContentSize
import io.tedd.cmp.hig.tokens.a11y.rememberHigAccessibility

/**
 * [size] 카테고리의 표 값으로 스타일을 낸다. 표의 pt 는 [fontScale] 로 나눠 sp 로 내므로 화면에서 정확히 pt dp 로 그려진다.
 * [boldText] 면 모든 스타일이 강조 굵기·트래킹을 쓴다.
 */
@Immutable
class HigTypography(
    val fontFamily: FontFamily,
    val size: HigContentSize,
    val boldText: Boolean = false,
    val fontScale: Float = 1f,
) {
    private val regular = Array(HigTextStyle.entries.size) { build(it, false) }
    private val emphasized = Array(HigTextStyle.entries.size) { build(it, true) }

    fun spec(style: HigTextStyle): HigTypeSpec = DynamicTypeTable.specs[size.ordinal][style.ordinal]

    operator fun get(style: HigTextStyle): TextStyle = if (boldText) emphasized[style.ordinal] else regular[style.ordinal]

    fun emphasized(style: HigTextStyle): TextStyle = emphasized[style.ordinal]

    private fun build(style: Int, emph: Boolean): TextStyle {
        val s = DynamicTypeTable.specs[size.ordinal][style]
        val tracking = HigFonts.trackingPt(s.size, if (emph) s.emphasizedTracking else s.tracking)
        return TextStyle(
            fontFamily = fontFamily,
            fontSize = (s.size / fontScale).sp,
            fontWeight = FontWeight(if (emph) s.emphasizedWeight else s.weight),
            lineHeight = (s.lineHeight / fontScale).sp,
            letterSpacing = (tracking / fontScale).sp,
        )
    }
}

@Composable
fun rememberHigTypography(accessibility: HigAccessibility = rememberHigAccessibility()): HigTypography {
    val family = HigFonts.fontFamily()
    val fontScale = LocalDensity.current.fontScale
    return remember(family, accessibility.contentSize, accessibility.boldText, fontScale) {
        HigTypography(family, accessibility.contentSize, accessibility.boldText, fontScale)
    }
}
