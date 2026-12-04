package io.tedd.cmp.hig.sample.catalog

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigScaffold
import io.tedd.cmp.hig.components.navigation.HigNavigationBar
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.higTouchTarget
import io.tedd.cmp.hig.tokens.type.HigTextStyle
import io.tedd.cmp.hig.components.list.HigList
import io.tedd.cmp.hig.components.input.HigSearchField
import io.tedd.cmp.hig.components.input.HigSearchFieldStyle
import androidx.compose.foundation.text.input.rememberTextFieldState
import io.tedd.cmp.hig.components.list.HigListRow
import io.tedd.cmp.hig.components.navigation.higPrefetchOnPress
import io.tedd.cmp.hig.components.list.RowAccessory
import io.tedd.cmp.hig.components.foundation.higDimClickable

/** 홈: 분류별 페이지 목록(52개 컴포넌트를 페이지 단위로 묶음) + 검색. 설정과 같은 [HigList] 섹션 형식. */
@Composable
fun CatalogHome(onOpen: (CatalogEntry) -> Unit, onSettings: () -> Unit, onPrefetch: (CatalogEntry) -> Unit = {}, onPrefetchCancel: () -> Unit = {}) {
    val search = rememberTextFieldState()
    var searching by remember { mutableStateOf(false) }
    val query = search.text.toString().trim()
    val c = HigTheme.colors
    val shown = remember(query) { CatalogEntries.filter { it.matches(query) } }
    val listState = rememberLazyListState()
    LaunchedEffect(query) { listState.scrollToItem(0) }
    HigScaffold(
        Modifier.fillMaxSize(),
        topBar = {
            HigNavigationBar(
                "Catalog", windowInsets = WindowInsets(0),
                trailing = {
                    Box(
                        Modifier.higDimClickable(debounce = true, onClick = onSettings).higTouchTarget().padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) { HigText("Settings", color = c.accent) }
                },
            )
        },
        background = c.systemGroupedBackground,
        contentWindowInsets = WindowInsets(0),
    ) { pad ->
        HigList(Modifier.fillMaxSize(), state = listState, contentPadding = pad) {
            item("search") {
                HigSearchField(
                    search, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), placeholder = "Search 52 components",
                    active = searching, onActiveChange = { searching = it }, style = HigSearchFieldStyle.Fill,
                )
            }
            if (shown.isEmpty()) item("empty") { HigText("No results", Modifier.padding(20.dp), color = c.secondaryLabel) }
            for (category in CatalogCategory.entries) {
                val rows = shown.filter { it.category == category }
                if (rows.isEmpty()) continue
                section(category.title, key = category.name) {
                    rows(rows.size, key = { rows[it].id }) { i ->
                        val entry = rows[i]
                        HigListRow(
                            entry.name,
                            Modifier.higPrefetchOnPress({ onPrefetch(entry) }, onPrefetchCancel),
                            subtitle = entry.aliases.takeIf { it.isNotEmpty() }?.joinToString(" · ") { it.second },
                            icon = { HigText(entry.id, style = HigTextStyle.Subheadline, color = c.secondaryLabel, maxLines = 1) },
                            accessory = RowAccessory.Chevron,
                            onClick = { onOpen(entry) },
                        )
                    }
                }
            }
            item("bottom") { Box(Modifier.heightIn(min = 24.dp)) }
        }
    }
}
