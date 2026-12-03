package io.tedd.cmp.hig.sample.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import io.tedd.cmp.hig.tokens.type.HigTextStyle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.input.HigSearchField
import io.tedd.cmp.hig.components.input.HigSearchFieldStyle

/** S11 HigSearchField 카탈로그 페이지. 위는 Glass(UISearchBar 44pt 글래스 캡슐), 아래는 Fill(UISearchTextField 36pt 회색 캡슐) 스타일. 등록: `"S11" to { CatalogPageLayout(demo = { SearchFieldPage() }) }`. */
@Composable
fun SearchFieldPage() {
    val query = remember { TextFieldState() }
    var active by remember { mutableStateOf(false) }
    var submitted by remember { mutableStateOf("") }
    val fillQuery = remember { TextFieldState() }
    var fillActive by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        HigText("Glass - UISearchBar (44pt)", style = HigTextStyle.Footnote, color = HigTheme.colors.secondaryLabel)
        HigSearchField(query, active = active, onActiveChange = { active = it }, onSubmit = { submitted = it })
        HigText("Fill - UISearchTextField (36pt)", style = HigTextStyle.Footnote, color = HigTheme.colors.secondaryLabel)
        HigSearchField(fillQuery, active = fillActive, onActiveChange = { fillActive = it }, style = HigSearchFieldStyle.Fill)
        HigText("Active: $active  Submitted: \"$submitted\"", color = HigTheme.colors.secondaryLabel)
    }
}
