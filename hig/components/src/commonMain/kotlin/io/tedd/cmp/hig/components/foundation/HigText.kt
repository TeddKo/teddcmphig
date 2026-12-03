package io.tedd.cmp.hig.components.foundation

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.icons.HigGlyph
import io.tedd.cmp.hig.icons.SymbolScale
import io.tedd.cmp.hig.icons.SymbolWeight
import io.tedd.cmp.hig.tokens.type.HigTextStyle

/** [style] null 이면 [LocalHigTextStyle]. 색 기본은 [LocalHigContentColor]. */
@Composable
fun HigText(
    text: String,
    modifier: Modifier = Modifier,
    style: HigTextStyle? = null,
    emphasized: Boolean = false,
    color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    textAlign: TextAlign? = null,
) {
    val typo = HigTheme.typography
    val base = when {
        style == null -> LocalHigTextStyle.current.let { if (emphasized) it.copy(fontWeight = FontWeight.SemiBold) else it }
        emphasized -> typo.emphasized(style)
        else -> typo[style]
    }
    val resolved = base.copy(
        color = if (color == Color.Unspecified) LocalHigContentColor.current else color,
        textAlign = textAlign ?: base.textAlign,
    )
    BasicText(text, modifier, resolved, overflow = overflow, maxLines = maxLines)
}

/** [size] 기본은 현재 텍스트 스타일 줄 높이(글자 크기와 함께 스케일). [contentDescription] null 이면 장식으로 숨김. */
@Composable
fun HigIcon(
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = Dp.Unspecified,
    tint: Color = LocalHigContentColor.current,
) {
    val resolved = if (size != Dp.Unspecified) size else with(LocalDensity.current) { LocalHigTextStyle.current.lineHeight.toDp() }
    val dp = if (resolved.value.isNaN() || resolved == Dp.Unspecified) icon.defaultWidth else resolved
    Image(
        rememberVectorPainter(icon), contentDescription, modifier.size(dp),
        colorFilter = ColorFilter.tint(tint),
    )
}

@Composable
fun HigIcon(
    glyph: HigGlyph,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = Dp.Unspecified,
    tint: Color = LocalHigContentColor.current,
    weight: SymbolWeight = SymbolWeight.Regular,
) = HigIcon(glyph.imageVector(weight, SymbolScale.Medium), contentDescription, modifier, size, tint)

enum class LabelStyle { TitleAndIcon, TitleOnly, IconOnly }

@Composable
fun HigLabel(
    title: String,
    icon: ImageVector?,
    modifier: Modifier = Modifier,
    style: LabelStyle = LabelStyle.TitleAndIcon,
) {
    when {
        style == LabelStyle.IconOnly && icon != null -> HigIcon(icon, title, modifier)
        style == LabelStyle.TitleOnly || icon == null -> HigText(title, modifier)
        else -> Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            HigIcon(icon, contentDescription = null)
            HigText(title)
        }
    }
}
