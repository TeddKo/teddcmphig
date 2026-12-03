package io.tedd.cmp.hig.sample.catalog

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.action.HigBackButton
import io.tedd.cmp.hig.components.foundation.HigScaffold
import io.tedd.cmp.hig.components.foundation.HigScrollColumn
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.list.HigList
import io.tedd.cmp.hig.components.list.HigListRow
import io.tedd.cmp.hig.components.list.HigListStyle
import io.tedd.cmp.hig.components.navigation.HigNavBarButton
import io.tedd.cmp.hig.components.navigation.HigNavBarGroup
import io.tedd.cmp.hig.components.navigation.HigNavigationBar
import io.tedd.cmp.hig.components.navigation.TitleDisplayMode
import io.tedd.cmp.hig.components.selection.HigSegmentedControl
import io.tedd.cmp.hig.icons.HigIcons

/** F6-F8 + N1 데모: 큰 제목/inline 전환, Lazy 목록·일반 스크롤 컬럼 두 콘텐츠, 리딩/트레일링 글래스 그룹, 스크롤 에지. */
@Composable
fun NavigationCatalogPage() {
    var mode by rememberSaveable { mutableStateOf(0) }
    var lazy by rememberSaveable { mutableStateOf(0) }
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        HigSegmentedControl(mode, { mode = it }, Modifier.fillMaxWidth()) { segment("Large"); segment("Inline") }
        HigSegmentedControl(lazy, { lazy = it }, Modifier.fillMaxWidth().padding(vertical = 12.dp)) { segment("HigList"); segment("ScrollColumn") }
        HigScaffold(
            Modifier.fillMaxWidth().height(560.dp).clip(RoundedCornerShape(24.dp)),
            topBar = {
                HigNavigationBar(
                    "Photos", displayMode = if (mode == 0) TitleDisplayMode.Large else TitleDisplayMode.Inline,
                    windowInsets = WindowInsets(0),
                    leading = { HigBackButton({}) },
                    trailing = {
                        HigNavBarGroup {
                            HigNavBarButton(HigIcons.Search, "Search", {})
                            HigNavBarButton(HigIcons.Plus, "Add", {})
                        }
                    },
                )
            },
            contentWindowInsets = WindowInsets(0),
        ) { pad ->
            if (lazy == 0) {
                HigList(Modifier.fillMaxWidth(), style = HigListStyle.Plain, contentPadding = pad) {
                    section { rows(60) { HigListRow("Row $it") } }
                }
            } else {
                HigScrollColumn(Modifier.fillMaxWidth(), contentPadding = pad) { repeat(60) { HigText("Row $it", Modifier.padding(16.dp)) } }
            }
        }
    }
}
