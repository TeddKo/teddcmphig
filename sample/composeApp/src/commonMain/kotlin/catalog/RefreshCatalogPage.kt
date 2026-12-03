package io.tedd.cmp.hig.sample.catalog

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.tedd.cmp.hig.components.list.HigList
import io.tedd.cmp.hig.components.list.HigListRow
import io.tedd.cmp.hig.components.list.HigRefreshBox
import io.tedd.cmp.hig.components.list.HigRefreshDefaults
import io.tedd.cmp.hig.components.list.RowAccessory
import kotlinx.coroutines.delay

/** L5 데모: 당겨서 새로고침(Android·iOS 기본 켜짐, 데스크톱·웹은 행의 스위치로 켬). 2초 뒤 종료. */
@Composable
fun RefreshCatalogPage() {
    var refreshing by remember { mutableStateOf(false) }
    var count by remember { mutableStateOf(0) }
    var pull by remember { mutableStateOf(false) }
    LaunchedEffect(refreshing) { if (refreshing) { delay(2000); count++; refreshing = false } }
    HigRefreshBox(refreshing, { refreshing = true }, Modifier.fillMaxSize(), enabled = pull || HigRefreshDefaults.pullGestureEnabled) {
        HigList(Modifier.fillMaxSize()) {
            section("Pull to refresh", "Refreshed $count times. Desktop/web: enable the drag gesture below.") {
                row { HigListRow("Allow drag gesture", accessory = RowAccessory.Toggle(pull) { pull = it }) }
                rows(30, key = { "r$it" }) { HigListRow("Row ${it + 1}") }
            }
        }
    }
}
