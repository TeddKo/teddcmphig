package io.tedd.cmp.hig.components.status

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.HigIcon
import io.tedd.cmp.hig.icons.HigGlyph
import io.tedd.cmp.hig.tokens.type.HigTextStyle

/**
 * 빈 상태. 아이콘(secondaryLabel), 제목(Title2 굵게), 설명(Subheadline, secondaryLabel), 행동 슬롯을 가운데 정렬로 쌓는다.
 * 행동 슬롯은 [actions] 에 버튼 등을 넣는다(위 간격 [ActionsGap]).
 */
@Composable
fun HigContentUnavailable(
    title: String,
    modifier: Modifier = Modifier,
    icon: HigGlyph? = null,
    description: String? = null,
    actions: (@Composable ColumnScope.() -> Unit)? = null,
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            HigIcon(icon, contentDescription = null, size = IconSize, tint = HigTheme.colors.secondaryLabel)
            Spacer(Modifier.height(IconGap))
        }
        HigText(
            title, Modifier.semantics { heading() }, style = HigTextStyle.Title2, emphasized = true,
            textAlign = TextAlign.Center,
        )
        if (description != null) {
            Spacer(Modifier.height(TitleGap))
            HigText(description, style = HigTextStyle.Subheadline, color = HigTheme.colors.secondaryLabel, textAlign = TextAlign.Center)
        }
        if (actions != null) {
            Spacer(Modifier.height(ActionsGap))
            actions()
        }
    }
}

private val IconSize = 57.dp
private val IconGap = 13.dp
private val TitleGap = 3.dp
private val ActionsGap = 21.dp
