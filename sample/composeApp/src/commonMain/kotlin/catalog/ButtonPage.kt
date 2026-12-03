package io.tedd.cmp.hig.sample.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.action.HigBackButton
import io.tedd.cmp.hig.components.action.HigButton
import io.tedd.cmp.hig.components.action.HigButtonRole
import io.tedd.cmp.hig.components.action.HigButtonSize
import io.tedd.cmp.hig.components.action.HigButtonStyle
import io.tedd.cmp.hig.components.action.HigFloatingButton
import io.tedd.cmp.hig.components.action.HigIconButton
import io.tedd.cmp.hig.components.foundation.HigGlassContainer
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.tokens.type.HigTextStyle
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import io.tedd.cmp.hig.components.foundation.HigTheme

/** 버튼 계열(A1-A3, A6) 카탈로그 페이지: 스타일 x 크기, 역할, 비활성, 아이콘 전용, 플로팅, 뒤로. 글래스는 컨테이너 백드롭 위. */
@Composable
fun ButtonPage() {
    HigGlassContainer(background = { Box(Modifier.fillMaxSize().background(HigTheme.colors.systemBackground)) }) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            HigButtonStyle.entries.forEach { style ->
                HigText(style.name, style = HigTextStyle.Footnote)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HigButtonSize.entries.forEach { HigButton("Button", {}, style = style, size = it) }
                }
            }
            HigText("Role / disabled / icon", style = HigTextStyle.Footnote)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HigButton("Delete", {}, role = HigButtonRole.Destructive)
                HigButton("Delete", {}, style = HigButtonStyle.Tinted, role = HigButtonRole.Destructive)
                HigButton("Disabled", {}, enabled = false)
                HigButton("Add", {}, icon = HigIcons.Plus)
                HigIconButton({}, HigIcons.Share, "Share")
                HigBackButton({})
                HigFloatingButton({}, HigIcons.Plus, "Compose")
            }
        }
    }
}
