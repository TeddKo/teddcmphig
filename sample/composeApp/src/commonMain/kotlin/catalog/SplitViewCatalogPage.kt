package io.tedd.cmp.hig.sample.catalog

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.action.HigBackButton
import io.tedd.cmp.hig.components.adaptive.HigSizeClass
import io.tedd.cmp.hig.components.adaptive.LocalHigSizeClass
import io.tedd.cmp.hig.components.foundation.HigScaffold
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.navigation.HigNavigationBar
import io.tedd.cmp.hig.components.navigation.HigSidebar
import io.tedd.cmp.hig.components.navigation.HigSplitView
import io.tedd.cmp.hig.components.navigation.SplitVisibility
import io.tedd.cmp.hig.components.navigation.TitleDisplayMode
import io.tedd.cmp.hig.components.navigation.rememberHigSplitState
import io.tedd.cmp.hig.components.selection.HigSegmentedControl
import io.tedd.cmp.hig.icons.HigIcons

/** N4 HigSidebar + N5 HigSplitView 데모: 컨테이너 폭(Compact 402 / Regular 820)과 열 수(2/3)를 바꿔 접힘·스택 pop·가장자리 스와이프를 확인한다. */
@Composable
fun SplitViewCatalogPage() {
    var width by rememberSaveable { mutableStateOf(0) }
    var columns by rememberSaveable { mutableStateOf(0) }
    var selected by rememberSaveable { mutableStateOf("fav") }
    val state = rememberHigSplitState()
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        HigSegmentedControl(width, { width = it }, Modifier.fillMaxWidth()) { segment("Compact 402"); segment("Regular 820") }
        HigSegmentedControl(columns, { columns = it }, Modifier.fillMaxWidth().padding(vertical = 12.dp)) { segment("2 columns"); segment("3 columns") }
        DemoWidthBox(if (width == 0) 402.dp else 820.dp, 640.dp) {
            HigSplitView(
                state = state, windowInsets = WindowInsets(0), columnVisibility = if (columns == 1) SplitVisibility.All else SplitVisibility.Automatic,
                sidebar = {
                    HigSidebar(selected, { selected = it.toString(); state.showDetail() }, header = { Box(Modifier.padding(top = 16.dp, bottom = 8.dp, start = 12.dp)) { HigText("Library", emphasized = true) } }) {
                        item("inbox", "Inbox", HigIcons.Mail)
                        item("fav", "Favorites", HigIcons.Star, badge = "3")
                        item("recent", "Recents", HigIcons.Clock)
                        section("Folders", collapsible = true) {
                            item("shared", "Shared", HigIcons.Person)
                            item("archive", "Archive", HigIcons.Folder)
                        }
                    }
                },
                content = if (columns == 1) { { Box(Modifier.fillMaxSize(), Alignment.Center) { HigText("Content: $selected") } } } else null,
                detail = {
                    HigScaffold(topBar = {
                        HigNavigationBar(
                            selected, displayMode = TitleDisplayMode.Inline, windowInsets = WindowInsets(0),
                            leading = { if (state.canPop && LocalHigSizeClass.current == HigSizeClass.Compact) HigBackButton({ state.pop() }) },
                        )
                    }, contentWindowInsets = WindowInsets(0)) { Box(Modifier.fillMaxSize().padding(it), Alignment.Center) { HigText("Detail: $selected") } }
                },
            )
        }
    }
}
