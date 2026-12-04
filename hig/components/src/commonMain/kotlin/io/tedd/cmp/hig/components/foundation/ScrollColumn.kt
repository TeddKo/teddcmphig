package io.tedd.cmp.hig.components.foundation

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * 세로 스크롤 [Column] 에 [LocalScrollReporter] 등록을 더한 얇은 래퍼(F8). [HigList] 의 비-Lazy 판.
 * 자식을 한 번에 모두 합성·측정하므로 항목이 많은 긴 목록은 첫 프레임이 길어진다. 긴 내용에는 Lazy 인 [HigList] 나 `LazyColumn` + [ReportScroll] 을 권장.
 * iOS 바운스·Android 오버스크롤은 테마 루트의 `GlassHost` 가 제공한다.
 */
@Composable
fun HigScrollColumn(
    modifier: Modifier = Modifier,
    state: ScrollState = rememberScrollState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit,
) {
    ReportScroll(state)
    Column(modifier.verticalScroll(state).padding(contentPadding), verticalArrangement, horizontalAlignment, content)
}
