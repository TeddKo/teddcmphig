package io.tedd.cmp.hig.sample.catalog

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.adaptive.HigAdaptiveTabView
import io.tedd.cmp.hig.components.selection.HigSegmentedControl
import io.tedd.cmp.hig.icons.HigIcons

/** N6 HigAdaptiveTabView 데모: 컨테이너 폭(Compact 402 / Regular 820)에 따라 하단 탭 바 <-> 사이드바가 바뀐다. N3 와 같은 3탭 + 검색 탭 + 스크롤 최소화. */
@Composable
fun AdaptiveTabViewCatalogPage() {
    var width by rememberSaveable { mutableStateOf(0) }
    var selected by rememberSaveable { mutableStateOf("home") }
    val scrolls = listOf("home", "explore", "alerts", "search").associateWith { rememberLazyListState() }
    Column(Modifier.fillMaxWidth()) {
        HigSegmentedControl(width, { width = it }, Modifier.fillMaxWidth().padding(bottom = 12.dp)) { segment("Compact 402"); segment("Regular 820") }
        DemoWidthBox(if (width == 0) 402.dp else 820.dp, 640.dp, shrink = width != 0) {
            HigAdaptiveTabView(
                selected, { selected = it as String }, windowInsets = WindowInsets(0), minimizeOnScroll = true,
                tabs = {
                    tab("home", "Home", HigIcons.Home, HigIcons.HomeFilled)
                    tab("explore", "Explore", HigIcons.Search, badge = "3")
                    tab("alerts", "Alerts", HigIcons.Bell, HigIcons.BellFilled)
                    searchTab("search")
                },
            ) { key -> DemoRows(PaddingValues(0.dp), "Tab: $key row", scrolls.getValue(key as String)) }
        }
    }
}
