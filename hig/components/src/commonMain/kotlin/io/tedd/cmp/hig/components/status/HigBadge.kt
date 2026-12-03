package io.tedd.cmp.hig.components.status

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.tokens.type.HigTextStyle

/** 높이: Small = 탭 바 배지(iOS 26.5 실측 18.3), Regular = 목록·버튼 곁 배지. */
enum class HigBadgeSize(val height: Dp, internal val horizontalPadding: Dp, internal val dot: Dp) {
    Small(18.3.dp, 4.dp, 10.dp),
    Regular(24.dp, 7.dp, 12.dp),
}

/** [text] 가 null 이면 점 배지. 글자 색 흰색, 기본 배경 systemRed. 한 글자는 원, 길면 캡슐로 늘어남. */
@Composable
fun HigBadge(
    text: String?,
    modifier: Modifier = Modifier,
    size: HigBadgeSize = HigBadgeSize.Small,
    color: Color = HigTheme.colors.systemRed,
) {
    if (text == null) {
        Box(modifier.size(size.dot).background(color, CircleShape))
        return
    }
    Box(
        modifier.height(size.height).widthIn(min = size.height).background(color, CircleShape)
            .padding(horizontal = size.horizontalPadding).semantics { contentDescription = text },
        contentAlignment = Alignment.Center,
    ) {
        HigText(text, style = HigTextStyle.Caption1, emphasized = true, color = Color.White, maxLines = 1, overflow = TextOverflow.Clip)
    }
}

/** 개수 배지. 0 이하는 그리지 않고, [max] 초과는 `max+`. */
@Composable
fun HigBadge(
    count: Int,
    modifier: Modifier = Modifier,
    max: Int = 99,
    size: HigBadgeSize = HigBadgeSize.Small,
    color: Color = HigTheme.colors.systemRed,
) {
    val label = badgeLabel(count, max) ?: return
    HigBadge(label, modifier, size, color)
}
