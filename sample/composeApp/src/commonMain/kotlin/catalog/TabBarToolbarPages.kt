package io.tedd.cmp.hig.sample.catalog

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigDivider
import io.tedd.cmp.hig.components.foundation.HigScaffold
import io.tedd.cmp.hig.components.foundation.ReportScroll
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.navigation.HigSearchTab
import io.tedd.cmp.hig.components.navigation.HigTabBar
import io.tedd.cmp.hig.components.navigation.HigToolbar
import io.tedd.cmp.hig.components.selection.HigSegmentedControl
import io.tedd.cmp.hig.icons.HigIcons

@Composable
internal fun DemoRows(pad: androidx.compose.foundation.layout.PaddingValues, label: String, scroll: LazyListState = rememberLazyListState()) {
    ReportScroll(scroll)
    LazyColumn(Modifier.fillMaxWidth(), scroll, pad) {
        items(40) { i ->
            Column {
                Box(Modifier.fillMaxWidth().height(52.dp), contentAlignment = Alignment.CenterStart) { HigText("$label $i", Modifier.padding(start = 20.dp)) }
                HigDivider(Modifier.padding(start = 20.dp))
            }
        }
    }
}

/** N3 HigTabBar 카탈로그 페이지: 3탭 + 배지 + 검색 탭, 위로 스크롤 최소화 토글. 플래터를 누른 채 끌면 렌즈가 따라온다. */
@Composable
fun TabBarCatalogPage(modifier: Modifier = Modifier) {
    var selected by remember { mutableIntStateOf(0) }
    var minimize by remember { mutableIntStateOf(1) }
    var search by remember { mutableIntStateOf(1) }
    val tabScrolls = List(4) { rememberLazyListState() }
    CatalogPageLayout(
        demo = {
            Box(Modifier.fillMaxWidth().height(520.dp).clip(RoundedCornerShape(12.dp))) {
                HigScaffold(
                    bottomBar = {
                        HigTabBar(
                            selected, { selected = it }, minimizeOnScroll = minimize == 1,
                            searchTab = if (search == 1) HigSearchTab() else null, windowInsets = WindowInsets(0),
                        ) {
                            item(HigIcons.Home, HigIcons.HomeFilled, "Home")
                            item(HigIcons.Search, "Explore", badge = "3")
                            item(HigIcons.Bell, HigIcons.BellFilled, "Alerts")
                        }
                    },
                    contentWindowInsets = WindowInsets(0),
                ) { pad -> DemoRows(pad, "Tab $selected row", tabScrolls[selected]) }
            }
        },
        properties = {
            PropertyRow("Minimize on scroll") { HigSegmentedControl(minimize, { minimize = it }, Modifier) { segment("Off"); segment("On") } }
            PropertyRow("Search tab") { HigSegmentedControl(search, { search = it }, Modifier) { segment("Off"); segment("On") } }
        },
    )
}

/** N2 HigToolbar 카탈로그 페이지: 그룹 글래스 캡슐 + 가운데 상태 글자, 프로미넌트 그룹. */
@Composable
fun ToolbarCatalogPage(modifier: Modifier = Modifier) {
    var prominent by remember { mutableIntStateOf(0) }
    var last by remember { mutableStateOf("-") }
    CatalogPageLayout(
        demo = {
            Box(Modifier.fillMaxWidth().height(520.dp).clip(RoundedCornerShape(12.dp))) {
                HigScaffold(
                    bottomBar = {
                        HigToolbar(windowInsets = WindowInsets(0)) {
                            group { button(HigIcons.Share, "Share") { last = "Share" } }
                            spacer()
                            title("12 items")
                            spacer()
                            group(prominent == 1) { button(HigIcons.Delete, "Delete") { last = "Delete" } }
                        }
                    },
                    contentWindowInsets = WindowInsets(0),
                ) { pad -> DemoRows(pad, "Photo") }
            }
        },
        properties = {
            PropertyRow("Prominent") { HigSegmentedControl(prominent, { prominent = it }, Modifier) { segment("Off"); segment("On") } }
            PropertyRow("Last action") { HigText(last) }
        },
    )
}
